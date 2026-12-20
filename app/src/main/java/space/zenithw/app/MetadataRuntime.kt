package space.zenithw.app

import android.content.Context
import android.os.SystemClock
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Own metadata-only process. Downloads continue to use the upstream CLI adapter.
 * One executor serializes worker access; cancellation destroys the owning process
 * immediately so a blocked pipe cannot delay a replacement URL. */
internal class MetadataRuntime(private val context: Context) {
    private data class Worker(
        val process: Process, val input: DataInputStream, val revision: String, var lastReply: Long,
    )
    private val executor=Executors.newSingleThreadExecutor { task -> Thread(task,"ZenithMetadata").apply { isDaemon=true } }
    @Volatile private var worker: Worker?=null
    private val guard=Any()
    private fun revision(): String {
        val engine=File(context.noBackupFilesDir,"youtubedl-android/yt-dlp/yt-dlp")
        return "${engine.lastModified()}:${engine.length()}"
    }
    private fun reusable(value: Worker?, version: String): Boolean =
        value != null && value.revision == version && alive(value.process)

    private fun start(version: String, now: Long): Worker = synchronized(guard) {
        worker?.takeIf { reusable(it, version) }?.let { return@synchronized it }
        worker?.process?.destroy()
        worker = null
        val native=File(context.applicationInfo.nativeLibraryDir)
        val packages=File(context.noBackupFilesDir,"youtubedl-android/packages")
        val script=File(context.cacheDir,"metadata-worker.py")
        context.resources.openRawResource(R.raw.metadata_worker).use { input -> script.outputStream().use { input.copyTo(it) } }
        val command=listOf(File(native,"libpython.so").absolutePath,"-u",script.absolutePath,
            File(context.noBackupFilesDir,"youtubedl-android/yt-dlp/yt-dlp").absolutePath,
            File(BrowserTransport.prepare(context),"zenith/yt_dlp_plugins/extractor/zenith_browser.py").absolutePath)
        val process=ProcessBuilder(command).apply {
            environment().apply {
                put("PYTHONHOME",File(packages,"python/usr").absolutePath)
                put("HOME",File(packages,"python/usr").absolutePath)
                put("SSL_CERT_FILE",File(packages,"python/usr/etc/tls/cert.pem").absolutePath)
                put("LD_LIBRARY_PATH",listOf("python","ffmpeg","aria2c").joinToString(":") { File(packages,"$it/usr/lib").absolutePath })
                put("PATH",System.getenv("PATH").orEmpty()+":"+native.absolutePath)
                put("TMPDIR",context.cacheDir.absolutePath)
                put("PYTHONUNBUFFERED","1")
            }
            // Python's private worker suppresses raw diagnostics. Drain remaining
            // native stderr without retaining potentially sensitive strings.
        }.start()
        Thread({ runCatching { process.errorStream.use { stream -> val bytes=ByteArray(4096);while(stream.read(bytes)>=0) Unit } } },"ZenithMetadataStderr").apply { isDaemon=true;start() }
        Worker(process,DataInputStream(BufferedInputStream(process.inputStream,32768)),version,now).also { worker=it }
    }
    private fun alive(process: Process)=try { process.exitValue();false } catch(_: IllegalThreadStateException) { true }
    private fun stop(value: Worker) { synchronized(guard) { if(worker===value) worker=null;value.process.destroy() } }
    fun close() { synchronized(guard) { worker?.process?.destroy();worker=null } }
    private fun read(value: Worker): JSONObject {
        val size=value.input.readInt()
        require(size in 1..16*1024*1024) { "Metadata protocol frame is too large" }
        return JSONObject(String(ByteArray(size).also(value.input::readFully),Charsets.UTF_8))
    }
    private fun write(value: Worker, body: JSONObject) {
        value.process.outputStream.apply { write((body.toString()+"\n").toByteArray(Charsets.UTF_8)); flush() }
    }

    private fun ping() = JSONObject().put("operation", "ping")

    suspend fun execute(request: YoutubeDLRequest?,url: String="",snapshot: File?=null,onEvent: (JSONObject)->Unit={}): JSONObject =
        suspendCancellableCoroutine { continuation ->
            val owned=AtomicReference<Worker?>()
            // Cancellation and executor cleanup can race. Finish detaching the
            // process before the executor can hand it to the next request.
            fun stopOwned() = synchronized(owned) {
                owned.getAndSet(null)?.let(::stop)
            }
            val enqueued=SystemClock.elapsedRealtime()
            val future=executor.submit {
                try {
                    if(!continuation.isActive) return@submit
                    val previous=worker
                    val started=SystemClock.elapsedRealtime()
                    val version=revision()
                    var current = start(version, started)
                    var spawnMs = SystemClock.elapsedRealtime() - started
                    if (current === previous && !continuation.isActive) return@submit
                    owned.set(current)
                    if (!continuation.isActive) { stopOwned(); return@submit }
                    if (current === previous && (request == null || InspectionPolicy.shouldProbeWorker(current.lastReply, started))) {
                        val beganProbe = SystemClock.elapsedRealtime()
                        val reply = try {
                            write(current, ping())
                            read(current).also {
                                if (it.optString("event") != "pong") throw IOException("Metadata liveness probe failed")
                            }
                        } catch (_: IOException) {
                            // No inspect command went out. A worker that exited
                            // after the liveness check can be replaced safely.
                            stopOwned()
                            if (!continuation.isActive) return@submit
                            val restartedAt = SystemClock.elapsedRealtime()
                            current = start(version, restartedAt)
                            spawnMs += SystemClock.elapsedRealtime() - restartedAt
                            owned.set(current)
                            null
                        }
                        if (reply != null) {
                            current.lastReply = SystemClock.elapsedRealtime()
                            onEvent(JSONObject().put("event", "runtime_probe")
                                .put("duration_ms", current.lastReply - beganProbe))
                            if (request == null) {
                                owned.compareAndSet(current, null)
                                continuation.resume(reply)
                                return@submit
                            }
                        }
                    }
                    val state = when {
                        current === previous -> "reused"
                        previous == null -> "cold"
                        previous.revision != version -> "engine_changed"
                        else -> "idle_or_exited"
                    }
                    onEvent(JSONObject().put("event","runtime_process").put("reused",current===previous)
                        .put("state",state).put("queue_ms",started-enqueued)
                        .put("spawn_ms",spawnMs))
                    if(!continuation.isActive) { stopOwned();return@submit }
                    val body=if(request==null) ping() else
                        JSONObject().put("operation","inspect").put("url",url)
                            .put("snapshot",requireNotNull(snapshot).absolutePath).put("args",JSONArray(request.buildCommand()))
                    write(current, body)
                    while(continuation.isActive) {
                        val event=read(current)
                        val kind = event.getString("event")
                        // Once a terminal frame is consumed even a cancelled
                        // UI callback cannot leave unread data in this pipe.
                        if (kind == "pong" || kind == "result" || kind == "error") {
                            current.lastReply = SystemClock.elapsedRealtime()
                            owned.compareAndSet(current, null)
                        }
                        onEvent(event)
                        when(kind) {
                            "pong","result" -> {
                                continuation.resume(event)
                                return@submit
                            }
                            "error" -> {
                                // A valid source error leaves the protocol aligned.
                                // Keep imports alive for a corrected URL or login retry.
                                val capability=if(event.optBoolean("impersonation_unavailable")) " BROWSER_IMPERSONATION_UNAVAILABLE" else ""
                                continuation.resumeWithException(IOException("ERROR: metadata ${event.optString("code","failed")}$capability"))
                                return@submit
                            }
                        }
                    }
                } catch(error: Throwable) {
                    if(continuation.isActive) continuation.resumeWithException(error)
                } finally {
                    stopOwned()
                }
            }
            continuation.invokeOnCancellation { stopOwned();future.cancel(true) }
        }
}
