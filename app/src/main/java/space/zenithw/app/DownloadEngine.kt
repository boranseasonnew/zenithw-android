package space.zenithw.app

import android.content.Context
import android.os.SystemClock
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import space.zenithw.app.MetadataSnapshotPolicy.Miss

data class EngineStatus(val ready: Boolean=false, val updating: Boolean=false,
    val label: String="Motor hazırlanıyor", val version: String="", val warning: String?=null)

private const val FINAL_OUTPUT_PREFIX = "ZENITHW_FINAL_OUTPUT\t"
private const val MERGE_INPUT_PREFIX = "ZENITHW_MERGE_INPUTS\t"

class DownloadEngine(private val context: Context, private val store: LocalStore, private val vault: CookieVault,
    private val updateHttp: EngineHttp=EngineHttp(), private val requestWarmup: () -> Unit = {}) {
    private val gate=Mutex()
    private val updateGate=Mutex()
    private val inspectionGate=Mutex()
    private val ffmpegGate = Mutex()
    @Volatile private var ffmpegReady = false
    private val metadataRuntime=MetadataRuntime(context)
    private val basicPreview=BasicPreviewFetcher()
    private var activeProcesses=0
    private var idle=CompletableDeferred<Unit>().apply { complete(Unit) }
    private data class PreviewRequest(
        val url: String,
        val cookieId: String?,
        val options: MetadataSnapshotPolicy.ExtractionOptions,
    )
    private data class PreviewCacheKey(
        val request: PreviewRequest,
        val sessionRevision: Long,
        val sessionUserAgent: String,
        val engineVersion: String,
    )
    private data class Snapshot(val json: String, val created: Long, val linkExpirySeconds: Long = 0) {
        fun staleReason() = MetadataSnapshotPolicy.staleReason(
            SystemClock.elapsedRealtime() - created, linkExpirySeconds, System.currentTimeMillis() / 1000,
        )
    }

    private data class CachedPreview(
        val created: Long,
        val preview: MediaPreview,
        val snapshot: Snapshot?,
        val missingSnapshot: Miss? = null,
    )

    private data class SnapshotLookup(val snapshot: Snapshot? = null, val miss: Miss? = null)
    private class ActiveInspection(val owner: Job?, val deadline: Long) {
        val finished = CompletableDeferred<Unit>()
    }
    private data class CachedCollection(val created: Long,val entries: List<PlaylistEntry>)
    private val previews=linkedMapOf<PreviewCacheKey,CachedPreview>()
    private val collections=linkedMapOf<PreviewCacheKey,CachedCollection>()
    private val evictedPreviewHashes = linkedSetOf<Int>()
    private val invalidatedRequestReasons = linkedMapOf<Int, Miss>()
    private val activeInspections = ConcurrentHashMap<PreviewCacheKey, ActiveInspection>()
    private val metadataWarming = AtomicBoolean(false)
    private var initialized=false
    private val mutableStatus=MutableStateFlow(EngineStatus())
    val status=mutableStatus.asStateFlow()
    private suspend fun <T> withEngine(block: suspend ()->T): T=withContext(Dispatchers.IO) {
        gate.withLock {
            init()
            if(activeProcesses++==0) idle=CompletableDeferred()
        }
        try { block() }
        finally { withContext(NonCancellable) { gate.withLock { if(--activeProcesses==0) idle.complete(Unit) } } }
    }
    private suspend fun installWhenIdle(block: ()->Unit) {
        while(true) {
            val wait=gate.withLock {
                if(activeProcesses==0) { block(); null } else idle
            }
            if(wait==null) return
            wait.await()
        }
    }
    private fun previewRequest(url: String, cookieId: String?, options: DownloadOptions) =
        PreviewRequest(normalizeUrl(url), cookieId, MetadataSnapshotPolicy.extractionOptions(options))

    private fun cacheKey(request: PreviewRequest): PreviewCacheKey {
        val session = vault.identity(request.cookieId)
        return PreviewCacheKey(request, session?.revision ?: 0L, session?.userAgent.orEmpty(), store.lastEngineVersion)
    }

    private fun cached(key: PreviewCacheKey): CachedPreview? = synchronized(previews) {
        previews[key]?.takeIf {
            android.os.SystemClock.elapsedRealtime() - it.created < MetadataSnapshotPolicy.PREVIEW_TTL_MS
        }
    }

    private fun reusableSnapshot(key: PreviewCacheKey): SnapshotLookup = synchronized(previews) {
        val entry = previews[key]
        if (entry != null) {
            val age = SystemClock.elapsedRealtime() - entry.created
            if (age !in 0 until MetadataSnapshotPolicy.PREVIEW_TTL_MS)
                return@synchronized SnapshotLookup(miss = Miss.PREVIEW_EXPIRED)
            val snapshot = entry.snapshot ?: return@synchronized SnapshotLookup(miss = entry.missingSnapshot ?: Miss.UNAVAILABLE)
            val stale = snapshot.staleReason()
            return@synchronized if (stale == null) SnapshotLookup(snapshot = snapshot) else SnapshotLookup(miss = stale)
        }
        val related = previews.keys.lastOrNull { it.request == key.request }
            ?: previews.keys.lastOrNull { it.request.url == key.request.url }
        val miss = when {
            key.hashCode() in evictedPreviewHashes -> Miss.EVICTED
            key.request.hashCode() in invalidatedRequestReasons -> invalidatedRequestReasons.getValue(key.request.hashCode())
            related == null -> Miss.NOT_CACHED
            related.request.cookieId != key.request.cookieId || related.sessionRevision != key.sessionRevision ||
                related.sessionUserAgent != key.sessionUserAgent -> Miss.SESSION_CHANGED
            related.engineVersion != key.engineVersion -> Miss.ENGINE_CHANGED
            related.request.options != key.request.options -> Miss.OPTIONS_CHANGED
            else -> Miss.NOT_CACHED
        }
        SnapshotLookup(miss = miss)
    }

    private fun rememberMiss(hashes: MutableSet<Int>, hash: Int) {
        hashes.remove(hash)
        hashes.add(hash)
        if (hashes.size > 16) hashes.remove(hashes.first())
    }

    private fun rememberInvalidation(request: PreviewRequest, reason: Miss) {
        val hash = request.hashCode()
        invalidatedRequestReasons.remove(hash)
        invalidatedRequestReasons[hash] = reason
        if (invalidatedRequestReasons.size > 16) invalidatedRequestReasons.remove(invalidatedRequestReasons.keys.first())
    }

    internal fun isInspectionInFlight(owner: Job): Boolean =
        activeInspections.values.any { it.owner === owner }

    private suspend fun cachedDownloadSnapshot(job: DownloadJob, trace: AnalysisTrace, preparationStarted: Long): Snapshot? {
        val skip = when {
            job.options.customArguments.isNotBlank() -> Miss.CUSTOM_COMMAND
            job.options.playlist -> Miss.PLAYLIST
            else -> null
        }
        if (skip != null) {
            store.log("snapshot_cache outcome=bypassed reason=${skip.name.lowercase()}", job.id)
            return null
        }
        val request = previewRequest(job.url, job.options.cookieId, job.options)
        val key = cacheKey(request)
        var lookup = reusableSnapshot(key)
        if (lookup.snapshot == null) {
            activeInspections[key]?.let { pending ->
                val started = SystemClock.elapsedRealtime()
                trace.mark("metadata_wait_start")
                // The preview already runs independently while FFmpeg and the session initialize.
                val remaining = InspectionPolicy.downloadPreviewWaitMillis(pending.deadline, started, preparationStarted)
                val completed = pending.finished.isCompleted ||
                    withTimeoutOrNull(remaining) {
                        pending.finished.await()
                        true
                    } == true
                val outcome = if (completed) "completed" else "continuing_direct"
                val duration = SystemClock.elapsedRealtime() - started
                trace.sample("metadata_wait", duration)
                store.log("metadata_wait outcome=$outcome duration_ms=$duration", job.id)
                lookup = reusableSnapshot(cacheKey(request))
            }
        }
        val miss = lookup.miss
        trace.mark(if (miss == null) "cache_hit" else "cache_miss")
        store.log(if (miss == null) "snapshot_cache outcome=hit" else "snapshot_cache outcome=miss reason=${miss.name.lowercase()}", job.id)
        return lookup.snapshot
    }

    private fun forgetDownloadSnapshot(job: DownloadJob, rejected: Snapshot) {
        val request = previewRequest(job.url, job.options.cookieId, job.options)
        synchronized(previews) {
            // Preserve the display preview and any newer snapshot fetched during this download.
            previews.entries.filter { it.key.request == request && it.value.snapshot === rejected }.forEach { entry ->
                entry.setValue(entry.value.copy(snapshot = null, missingSnapshot = Miss.TRANSFER_REJECTED))
            }
        }
    }

    internal fun invalidateSessionSnapshots(cookieId: String) {
        synchronized(previews) {
            previews.keys.filter { it.request.cookieId == cookieId }.forEach {
                rememberInvalidation(it.request, Miss.SESSION_CHANGED)
                previews.remove(it)
            }
            collections.keys.removeAll { it.request.cookieId == cookieId }
        }
    }
    private fun init() {
        if(initialized) return
        YoutubeDL.getInstance().init(context)
        installBundledFloor()
        BrowserTransport.prepare(context)
        initialized=true
    }
    private fun binaryVersion(file: File): String? = runCatching { EngineArchive.version(file) }.getOrNull()
    private fun installBundledFloor() {
        val directory=File(context.noBackupFilesDir,"youtubedl-android/yt-dlp").apply { mkdirs() }
        val destination=File(directory,"yt-dlp")
        var version=binaryVersion(destination)
        if(version==null || version < BundledEngine.VERSION) {
            val staged=File(directory,"yt-dlp.bundle")
            try {
                context.resources.openRawResource(R.raw.ytdlp).use { input ->
                    java.io.FileOutputStream(staged).use { output -> input.copyTo(output); output.fd.sync() }
                }
                val digest=MessageDigest.getInstance("SHA-256")
                staged.inputStream().use { input ->
                    val buffer=ByteArray(32768)
                    while(true) {
                        val count=input.read(buffer); if(count<0) break
                        digest.update(buffer,0,count)
                    }
                }
                require(digest.digest().joinToString("") { "%02x".format(it) } == BundledEngine.SHA256) { "BUNDLE_CHECKSUM: bundled engine is damaged" }
                require(staged.renameTo(destination)) { "BUNDLE_INSTALL: cannot replace engine file" }
                version=BundledEngine.VERSION
                store.lastEngineVersion="stable · $version"
            } finally { staged.delete() }
        }
        if(store.lastEngineVersion=="Birlikte gelen sürüm" || store.lastEngineVersion.isBlank())
            store.lastEngineVersion="stable · $version"
    }
    suspend fun initializeAndUpdate(force: Boolean=false)=withContext(Dispatchers.IO) {
        updateGate.withLock {
            try {
                gate.withLock { init() }
                val shouldUpdate = !BuildConfig.F_DROID && InspectionPolicy.shouldCheckUpdate(force,store.autoUpdate,
                    System.currentTimeMillis(),store.lastEngineCheck,store.updateIntervalHours)
                mutableStatus.value=EngineStatus(true,shouldUpdate,
                    if(shouldUpdate) "Güncellemeler kontrol ediliyor" else "İndirmeye hazır",store.lastEngineVersion)
                if(shouldUpdate) { store.log("ENGINE  ${store.channel} kontrol ediliyor");updateVerifiedBinary() }
                store.log("ENGINE  Hazır · ${store.lastEngineVersion}")
                mutableStatus.value=EngineStatus(true,false,"İndirmeye hazır",store.lastEngineVersion)
            } catch(cancelled: CancellationException) {
                throw cancelled
            } catch(e: Exception) {
                store.log("ENGINE  ${store.channel} güncellemesi başarısız: ${EngineUpdateSource.diagnostic(e)}")
                android.util.Log.w("ZenithEngine", "Engine update failed for ${store.channel}",e)
                mutableStatus.value=EngineStatus(initialized,false,
                    if(initialized) "İndirmeye hazır" else "Motor başlatılamadı",store.lastEngineVersion,
                    if(initialized) "${if(store.channel=="nightly") "Nightly" else "Kararlı sürüm"} güncellenemedi. Tekrar dene." else "Motoru hazırlamak için tekrar dene.")
            }
        }
    }
    private suspend fun updateVerifiedBinary() {
        val channel=store.channel
        val tag=EngineUpdateSource.latestTag(channel,updateHttp)
        val version="$channel · $tag"
        val installed=File(context.noBackupFilesDir,"youtubedl-android/yt-dlp/yt-dlp")
        if(store.lastEngineVersion==version && binaryVersion(installed)==tag) {
            store.lastEngineCheck=System.currentTimeMillis(); return
        }
        val sums=String(EngineUpdateSource.asset(channel,tag,"SHA2-256SUMS",1024*1024,updateHttp),Charsets.UTF_8)
        val checksum=sums.lineSequence().map { it.trim().split(Regex("\\s+"),limit=2) }
            .firstOrNull { it.size==2 && it[1].removePrefix("*")=="yt-dlp" }?.first()
            ?: error("UPDATE_CHECKSUM: missing executable checksum")
        require(checksum.matches(Regex("[a-fA-F0-9]{64}"))) { "UPDATE_CHECKSUM: invalid checksum format" }
        val binary=EngineUpdateSource.asset(channel,tag,"yt-dlp",32*1024*1024,updateHttp)
        val actual=MessageDigest.getInstance("SHA-256").digest(binary).joinToString("") { "%02x".format(it) }
        require(actual.equals(checksum,ignoreCase=true)) { "UPDATE_CHECKSUM: downloaded file does not match SHA-256" }
        // Fetch and verify outside the download lock. Startup update requests must
        // not prevent a download from starting on an already usable engine.
        installWhenIdle {
            if(store.channel!=channel) return@installWhenIdle
            val directory=File(context.noBackupFilesDir,"youtubedl-android/yt-dlp").apply { mkdirs() }
            val staged=File(directory,"yt-dlp.download")
            val destination=File(directory,"yt-dlp")
            try {
                java.io.FileOutputStream(staged).use { it.write(binary); it.fd.sync() }
                val downloadedVersion=EngineArchive.version(staged)
                require(downloadedVersion==tag) { "UPDATE_VERSION: expected=$tag actual=$downloadedVersion" }
                require(tag >= BundledEngine.VERSION) { "UPDATE_VERSION: $tag is older than bundled ${BundledEngine.VERSION}" }
                metadataRuntime.close()
                requestWarmup()
                synchronized(previews) {
                    previews.keys.forEach { rememberInvalidation(it.request, Miss.ENGINE_CHANGED) }
                    previews.clear()
                    collections.clear()
                }
                require(staged.renameTo(destination)) { "UPDATE_INSTALL: cannot replace engine file" }
                store.lastEngineVersion=version
                store.lastEngineCheck=System.currentTimeMillis()
            } finally { if(staged.exists()) staged.delete() }
        }
    }
    suspend fun runtimeVersion(): String=withContext(Dispatchers.IO) {
        withEngine {
            val request=YoutubeDLRequest(listOf<String>()).apply { addOption("--version") }
            runInterruptible { YoutubeDL.getInstance().execute(request).out.trim() }
        }
    }
    private fun baseRequest(url: String?)=YoutubeDLRequest(url?.let { listOf(normalizeUrl(it)) } ?: emptyList<String>()).apply {
        addOption("--ignore-config")
        addOption("--socket-timeout","20")
        addOption("--cache-dir",File(context.cacheDir,"yt-dlp-cache").apply { mkdirs() }.absolutePath)
        if(!BuildConfig.F_DROID) addOption("--remote-components","ejs:github")
        url?.let { BrowserTransport.apply(context,this,it) }
    }
    private fun applyNetwork(request: YoutubeDLRequest,o: DownloadOptions,cookieId: String?=o.cookieId) {
        when(o.networkMode) { "ipv4" -> request.addOption("--force-ipv4"); "ipv6" -> request.addOption("--force-ipv6") }
        if(o.proxy.isNotBlank()) {
            require(o.proxy.matches(Regex("^(https?|socks5h?)://[^\\s]+$")));request.addOption("--proxy",o.proxy)
        }
        val userAgent=o.userAgent.ifBlank { vault.userAgent(cookieId) }
        if(userAgent.isNotBlank()) { require(!userAgent.any { it.isISOControl() });request.addOption("--user-agent",userAgent) }
    }
    private fun metadataRequest(cookieId: String?,options: DownloadOptions,directory: File,slow: Boolean,collection: Boolean,limit: Int)=baseRequest(null).apply {
        addOption("--skip-download");addOption("--playlist-end",limit.toString())
        if(collection) { addOption("--flat-playlist");addOption("--yes-playlist") } else addOption("--no-playlist")
        addOption("--socket-timeout",InspectionPolicy.socketTimeout(slow).toString())
        addOption("--extractor-retries",InspectionPolicy.extractorRetries(slow).toString());addOption("--retries","1")
        if(!options.autoSubtitles) addOption("--extractor-args","youtube:skip=translated_subs")
        addOption("--js-runtimes","quickjs:${File(context.applicationInfo.nativeLibraryDir,"libqjs.so").absolutePath}")
        addOption("--ffmpeg-location",File(context.applicationInfo.nativeLibraryDir,"libffmpeg.so").absolutePath)
        applyNetwork(this,options,cookieId)
        vault.temporaryFile(cookieId,directory)?.let { addOption("--cookies",it.absolutePath) }
    }
    internal suspend fun releaseMetadataRuntime(shouldRelease: () -> Boolean) {
        inspectionGate.withLock {
            if (shouldRelease()) metadataRuntime.close()
        }
    }

    suspend fun prepareMetadataRuntime(shouldWarm: () -> Boolean = { true }) {
        if (!metadataWarming.compareAndSet(false, true)) return
        try {
            inspectionGate.withLock {
                // Visibility can change while an extraction owns the gate.
                if (!shouldWarm()) return@withLock
                // A first import on slower phones can exceed 10 s. Give it the normal
                // inspection budget so a queued request can reuse the interpreter.
                withTimeoutOrNull(InspectionPolicy.totalTimeoutMillis(slow = false)) {
                    withEngine {
                        if (!shouldWarm()) return@withEngine
                        val trace = AnalysisTrace(store)
                        metadataRuntime.execute(null) { event -> metadataRuntimeEvent(event, trace) }
                    }
                } ?: store.log("ENGINE metadata_warmup_timeout")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            store.log("ENGINE metadata_warmup_failed kind=${failure.javaClass.simpleName}")
        } finally {
            metadataWarming.set(false)
        }
    }

    private fun metadataRuntimeEvent(event: JSONObject, trace: AnalysisTrace) {
        when (event.optString("event")) {
            "runtime_process" -> {
                trace.sample("python_queue", event.optLong("queue_ms"))
                trace.sample("python_spawn", event.optLong("spawn_ms"))
                when (event.optString("state")) {
                    "reused" -> trace.mark("python_reused")
                    "engine_changed" -> trace.mark("python_engine_changed")
                    "idle_or_exited" -> trace.mark("python_idle_restart")
                    else -> trace.mark("python_cold_start")
                }
            }
            "runtime_probe" -> trace.sample("python_probe", event.optLong("duration_ms"))
            "runtime_ready" -> {
                trace.sample("python_import",event.optLong("import_ms"))
                store.log("ENGINE metadata Python=${event.optString("python_version","unknown")} TLS=${event.optString("openssl_version","unknown")}")
            }
        }
    }
    suspend fun inspect(url: String,cookieId: String?,options: DownloadOptions=store.defaultOptions,slow: Boolean=false,
        onUpdate: (AnalysisState,MediaPreview?)->Unit={ _,_ -> },trace: AnalysisTrace?=null): MediaPreview {
        val request = previewRequest(url, vault.idForUrl(cookieId, url), options)
        val owner = coroutineContext[Job]
        val budget = InspectionPolicy.totalTimeoutMillis(slow)
        val deadline = SystemClock.elapsedRealtime() + budget
        return try {
            withTimeout(budget) {
                withContext(Dispatchers.IO) { inspectPreview(request, options, slow, onUpdate, trace, owner, deadline) }
            }
        } catch (timeout: TimeoutCancellationException) {
            requestWarmup()
            coroutineContext.ensureActive()
            throw java.io.IOException("Metadata request timed out", timeout)
        } catch (cancelled: CancellationException) {
            requestWarmup()
            throw cancelled
        }
    }

    private suspend fun inspectPreview(request: PreviewRequest, options: DownloadOptions, slow: Boolean,
        onUpdate: (AnalysisState, MediaPreview?) -> Unit, trace: AnalysisTrace?, owner: Job?, deadline: Long): MediaPreview {
        val normalized = request.url
        val cookieId = request.cookieId
        val timing=trace ?: AnalysisTrace(store)
        timing.mark("metadata_start")
        val queued = SystemClock.elapsedRealtime()
        // Serialize access and recheck the cache after waiting: duplicate callers
        // cannot start a second extractor for a completed/in-flight request.
        return inspectionGate.withLock {
            timing.sample("metadata_lock_wait", SystemClock.elapsedRealtime() - queued)
            cached(cacheKey(request))?.let {
                timing.mark("preview_cache_hit");timing.mark("cache_hit");timing.preview(it.preview);timing.mark("metadata_ready");timing.mark("metadata_total");onUpdate(AnalysisState.Ready,it.preview)
                return@withLock it.preview
            }
            timing.mark("preview_cache_miss");timing.mark("cache_miss")
            coroutineScope {
                val basicReady=AtomicBoolean(false)
                val hint=launch {
                    withTimeoutOrNull(2500) { basicPreview.fetch(normalized,cookieId,options) }?.let {
                        basicReady.set(true)
                        timing.preview(it);onUpdate(AnalysisState.BasicInfoReady,it)
                        onUpdate(AnalysisState.FetchingFormats,null)
                    }
                }
                try { withEngine {
                    timing.mark("engine_ready");onUpdate(if(basicReady.get()) AnalysisState.FetchingFormats else AnalysisState.FetchingMetadata,null)
                    val identity=cacheKey(request)
                    val directory=File(context.cacheDir,"inspect-${java.util.UUID.randomUUID()}").apply { mkdirs() }
                    val listLink=PreviewPolicy.isPlaylistOnly(normalized)
                    val pending = ActiveInspection(owner, deadline)
                    try {
                        val command=metadataRequest(cookieId,options,directory,slow,listLink,1)
                        store.log("INSPECT session=${if(cookieId==null) "none" else "selected"}")
                        val snapshot=File(directory,"source-info.json")
                        val result=metadataRuntime.execute(command,normalized,snapshot) { event ->
                            when(event.optString("event")) {
                                "runtime_process" -> {
                                    if (!listLink) activeInspections.compute(identity) { _, current ->
                                        if (pending.finished.isCompleted) current else pending
                                    }
                                    metadataRuntimeEvent(event, timing)
                                }
                                "runtime_probe", "runtime_ready" -> metadataRuntimeEvent(event,timing)
                                "extracting" -> {
                                    timing.sample("ydl_object",event.optLong("construct_ms"));timing.mark("extractor_started")
                                    store.log("INSPECT handlers=${event.optJSONArray("handlers") ?: "[]"}")
                                }
                                "network" -> timing.sample("http_headers",event.optLong("headers_ms"))
                                "js_challenge" -> timing.mark("js_challenge")
                                "error" -> timing.sample("extraction_error",event.optLong("elapsed_ms"))
                            }
                        }
                        coroutineContext.ensureActive()
                        hint.cancel()
                        val json=result.getJSONObject("info")
                        val preview=mediaPreview(json,normalized,listLink || json.has("entries") || PreviewPolicy.isCollection(normalized))
                        timing.sample("extraction",result.optLong("extract_ms"))
                        timing.sample("serialization",result.optLong("serialize_ms"))
                        timing.preview(preview);timing.mark("metadata_ready");timing.mark("metadata_total")
                        store.log("INSPECT requests=${result.optInt("network_count")} headers_ms=${result.optLong("network_headers_ms")} metadata_worker=true")
                        val currentIdentity = cacheKey(request)
                        if (identity == currentIdentity) {
                            val serialized = snapshot.takeIf {
                                !json.has("entries") && it.isFile && it.length() in 1L..4L*1024*1024
                            }?.readText()
                            val missing = when (result.optString("snapshot_status")) {
                                "collection" -> Miss.COLLECTION
                                "live" -> Miss.LIVE
                                "too_large" -> Miss.TOO_LARGE
                                else -> Miss.UNAVAILABLE
                            }
                            val created = SystemClock.elapsedRealtime()
                            coroutineContext.ensureActive()
                            synchronized(previews) {
                                if (identity != cacheKey(request)) return@synchronized
                                while(previews.isNotEmpty() && (previews.size >= 8 ||
                                            previews.values.sumOf { it.snapshot?.json?.length ?: 0 } + (serialized?.length ?: 0) > 8*1024*1024)) {
                                    val evicted = previews.keys.first()
                                    rememberMiss(evictedPreviewHashes, evicted.hashCode())
                                    previews.remove(evicted)
                                }
                                invalidatedRequestReasons.remove(request.hashCode())
                                val ready = serialized?.let { Snapshot(it, created, result.optLong("link_expiry_seconds")) }
                                previews[identity] = CachedPreview(created, preview, ready, missing.takeIf { ready == null })
                            }
                        }
                        onUpdate(AnalysisState.Ready,preview)
                        preview
                    } finally {
                        pending.finished.complete(Unit)
                        activeInspections.remove(identity, pending)
                        directory.deleteRecursively()
                    }
                } } finally { hint.cancel() }
            }
        }
    }
    suspend fun playlist(url: String,cookieId: String?,options: DownloadOptions=store.defaultOptions): List<PlaylistEntry> =
        withContext(Dispatchers.IO) {
            val trace = AnalysisTrace(store)
            val queued = SystemClock.elapsedRealtime()
            try {
                withTimeout(InspectionPolicy.totalTimeoutMillis(slow = true)) {
                    inspectionGate.withLock {
                        trace.sample("playlist_lock_wait", SystemClock.elapsedRealtime() - queued)
                        val selection = previewRequest(url, vault.idForUrl(cookieId, url), options)
                        val key = cacheKey(selection)
                        synchronized(previews) {
                            collections[key]?.takeIf { SystemClock.elapsedRealtime() - it.created < 90_000 }
                        }?.let { return@withLock it.entries }
                        withEngine {
                            val identity = cacheKey(selection)
                            val directory = File(context.cacheDir, "playlist-${java.util.UUID.randomUUID()}").apply { mkdirs() }
                            try {
                                val request = metadataRequest(selection.cookieId, options, directory, true, true, 200)
                                val response = metadataRuntime.execute(request, selection.url, File(directory, "source-info.json")) {
                                    metadataRuntimeEvent(it, trace)
                                }
                                coroutineContext.ensureActive()
                                val entries = playlistEntries(response.getJSONObject("info"), url)
                                if (identity == cacheKey(selection)) synchronized(previews) {
                                    while (collections.size >= 8) collections.remove(collections.keys.first())
                                    collections[identity] = CachedCollection(SystemClock.elapsedRealtime(), entries)
                                }
                                entries
                            } finally {
                                directory.deleteRecursively()
                            }
                        }
                    }
                }
            } catch (timeout: TimeoutCancellationException) {
                requestWarmup()
                coroutineContext.ensureActive()
                throw java.io.IOException("Playlist request timed out after 90 seconds", timeout)
            } catch (cancelled: CancellationException) {
                requestWarmup()
                throw cancelled
            }
        }
    suspend fun download(job: DownloadJob, directory: File, started: ()->Unit,
                         progress: (Float,Long,String)->Unit): DownloadOutcome {
        val trace = AnalysisTrace(store, jobId = job.id)
        return withEngine {
            val scoped = job.copy(options = job.options.copy(cookieId = vault.idForUrl(job.options.cookieId, job.url)))
            downloadReady(scoped, directory, started, progress, trace)
        }
    }

    internal suspend fun prepareDownloadTools() {
        if (ffmpegReady) return
        withContext(Dispatchers.IO) {
            ffmpegGate.withLock {
                if (!ffmpegReady) {
                    FFmpeg.getInstance().init(context)
                    ffmpegReady = true
                }
            }
        }
    }

    private suspend fun downloadReady(job: DownloadJob, directory: File, started: ()->Unit,
        progress: (Float,Long,String)->Unit, trace: AnalysisTrace): DownloadOutcome {
        trace.mark("download_engine_ready")
        started()
        progress(0f,-1,"ZenithWPreparing")
        val ffmpegStarted = SystemClock.elapsedRealtime()
        prepareDownloadTools()
        trace.sample("ffmpeg_init", SystemClock.elapsedRealtime() - ffmpegStarted)
        val notes=mutableListOf<String>()
        val plan=DownloadPolicy.thumbnailPlan(job.options.mode.name,job.options.container,
            job.options.audioFormat,job.options.embedThumbnail,job.options.downloadThumbnail,job.options.thumbnailFormat)
        if(job.options.customArguments.isBlank()) plan.note?.let { notes.add(it) }
        val options = job.options
        val sessionStarted = SystemClock.elapsedRealtime()
        val session = vault.identity(options.cookieId)
        val cookie = vault.temporaryFile(options.cookieId, directory)
        trace.sample("download_session_prepare", SystemClock.elapsedRealtime() - sessionStarted)
        val managed = options.customArguments.isBlank()
        val optionalSubtitles = managed && options.mode != MediaMode.SUBTITLES && (options.subtitles || options.autoSubtitles)
        try {
            var useAria=job.options.useAria2 && job.options.mode!=MediaMode.SUBTITLES
            if(useAria) {
                val ariaStarted = SystemClock.elapsedRealtime()
                try {
                    Aria2c.getInstance().init(context)
                    require(File(context.applicationInfo.nativeLibraryDir,"libaria2c.so").canExecute())
                    require(ariaCertificate().isFile)
                } catch(cancelled: CancellationException) { throw cancelled }
                catch(e: Exception) {
                    useAria=false
                    notes.add("Aria2c hazırlanamadı; normal indirme motoru kullanıldı.")
                } finally {
                    trace.sample("aria_init", SystemClock.elapsedRealtime() - ariaStarted)
                }
            }
            var metadata = cachedDownloadSnapshot(job, trace, ffmpegStarted)
            val mergeInputs = linkedSetOf<String>()
            val finalInputs = linkedMapOf<String, Set<String>>()
            val root = directory.canonicalFile
            fun fileName(path: String): String? {
                val file = File(path)
                return file.name.takeIf { file.isAbsolute && file.parentFile?.canonicalFile == root }
            }
            fun recordOutputEvidence(line: String): Boolean {
                val isFinal = line.startsWith(FINAL_OUTPUT_PREFIX)
                if (!isFinal && !line.startsWith(MERGE_INPUT_PREFIX)) return false
                runCatching {
                    val fields = line.substringAfter('\t').split('\t', limit = 2)
                    val names = JSONArray(fields.last()).let { inputs ->
                        (0 until inputs.length()).mapNotNullTo(mutableSetOf()) { fileName(inputs.getString(it)) }
                    }
                    mergeInputs.addAll(names)
                    if (isFinal && fields.size == 2) {
                        val name = fileName(JSONArray("[${fields.first()}]").getString(0))
                        if (name != null) finalInputs[name] = finalInputs[name].orEmpty() + names
                    }
                }
                return true
            }
            var attemptNumber = 0
            val fallbackMarker = File(directory, ".subtitle-fallback")
            val priorSubtitleStatus = fallbackMarker.takeIf { optionalSubtitles && it.isFile && it.length() in 1L..16L }
                ?.readText()?.toIntOrNull()
            var withSubtitles = priorSubtitleStatus == null
            priorSubtitleStatus?.let { status ->
                notes.add(0, DownloadPolicy.subtitleWarning(RecoveryFailure(RecoveryKind.SUBTITLE, status.takeIf { it in 100..599 })))
            }
            suspend fun execute(aria: Boolean): com.yausername.youtubedl_android.YoutubeDLResponse {
                if (vault.identity(options.cookieId)?.revision != session?.revision) throw CookieSessionException()
                val tracker = DownloadProgress()
                val attempt = ++attemptNumber
                val attemptStarted = SystemClock.elapsedRealtime()
                var subtitleStarted: Long? = null
                var metadataReadyAt: Long? = null
                var transferStartedAt: Long? = null
                var lastTransferProgressAt: Long? = null
                var firstOutput = true
                var subtitleProcessing = false
                var transferReady = false
                var mediaStarted = false
                var jsChallenge = false
                fun stage(name: String, detail: String = "") {
                    val elapsed = android.os.SystemClock.elapsedRealtime() - attemptStarted
                    store.log("$name attempt=$attempt elapsed_ms=$elapsed$detail", job.id)
                }
                metadata?.staleReason()?.let { stale ->
                    metadata = null
                    stage("snapshot_discarded", " reason=${stale.name.lowercase()}")
                }
                val snapshot = metadata?.let { File(directory, ".source-info.json") }
                val captured = if (snapshot == null && optionalSubtitles && withSubtitles && !options.playlist)
                    File(directory, ".source-capture.json") else null
                try {
                    captured?.delete()
                    if (snapshot != null) {
                        // yt-dlp otherwise re-extracts automatically on every DownloadError.
                        // Restore the page URL on each per-format copy in the video stage.
                        val info = JSONObject(requireNotNull(metadata).json)
                        val page = info.optString("webpage_url")
                        if (page.isNotBlank()) info.put("zenith_page", page)
                        info.remove("webpage_url")
                        snapshot.writeText(info.toString())
                    }
                    val command = request(job, directory, cookie, aria, snapshot, withSubtitles, captured)
                    stage("download_command_ready")
                    return runInterruptible(Dispatchers.IO) {
                        val processStarted = SystemClock.elapsedRealtime()
                        stage("metadata_start", if (snapshot == null) " source=extract" else " source=cache")
                        YoutubeDL.getInstance().execute(command, processId = job.id, redirectErrorStream = false,
                            callback = output@{ _, _, line ->
                                if (firstOutput) {
                                    firstOutput = false
                                    stage("download_first_stdout", " process_ms=${SystemClock.elapsedRealtime() - processStarted}")
                                }
                                if (recordOutputEvidence(line)) return@output
                                if (!jsChallenge && (line.contains("[jsc:") || line.contains("[jsc]"))) {
                                    jsChallenge = true
                                    stage("js_challenge")
                                }
                                if (line == "ZenithWMetadataReady" && metadataReadyAt == null) {
                                    val readyAt = SystemClock.elapsedRealtime()
                                    metadataReadyAt = readyAt
                                    stage("metadata_ready", " process_ms=${readyAt - processStarted}")
                                }
                                if (line.startsWith("[info] Writing video subtitles to:")) {
                                    if (subtitleStarted == null) subtitleStarted = android.os.SystemClock.elapsedRealtime()
                                    stage("subtitle_fetch", " state=start")
                                }
                                if (line.startsWith("ZENITHW_PROCESS\t")) {
                                    runCatching {
                                        val postprocessor = JSONObject(line.substringAfter('\t'))
                                        subtitleProcessing = postprocessor.optString("status") != "finished" &&
                                            postprocessor.optString("postprocessor") in setOf("EmbedSubtitle", "SubtitlesConvertor")
                                    }
                                }
                                if (line.startsWith("ZenithWMetadata:")) {
                                    transferReady = true
                                    subtitleStarted?.let { startedAt ->
                                        stage("subtitle_fetch", " state=ready duration_ms=${android.os.SystemClock.elapsedRealtime() - startedAt}")
                                    }
                                    subtitleStarted = null
                                    runCatching {
                                        val data = JSONObject(line.removePrefix("ZenithWMetadata:"))
                                        store.change(job.id) { downloadMetadata(it, data) }
                                    }
                                } else {
                                    if (!mediaStarted && transferReady &&
                                        (line.startsWith("[download] Destination:") || line.startsWith("ZENITHW_PROGRESS\t"))) {
                                        mediaStarted = true
                                        val transferAt = SystemClock.elapsedRealtime()
                                        transferStartedAt = transferAt
                                        val afterMetadata = metadataReadyAt?.let { " after_metadata_ms=${transferAt - it}" }.orEmpty()
                                        stage("media_transfer_start", afterMetadata)
                                    }
                                    if (mediaStarted && line.startsWith("ZENITHW_PROGRESS\t"))
                                        lastTransferProgressAt = SystemClock.elapsedRealtime()
                                    if (line != "ZenithWMetadataReady" && !line.startsWith("ZENITHW_")) store.log(line, job.id)
                                }
                                tracker.accept(line)?.let { progress(it.percent, it.eta, it.line) }
                            })
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    coroutineContext.ensureActive()
                    val message = error.message.orEmpty()
                    val failure = RecoveryPolicy.failure(message)
                    // A downloader may report only a raw HTTP or network error
                    // while the callback has already identified the subtitle stage.
                    val subtitleTransportError = failure.httpStatus == 401 || failure.kind in setOf(RecoveryKind.FORBIDDEN, RecoveryKind.RATE_LIMIT, RecoveryKind.NETWORK, RecoveryKind.UNKNOWN)
                    val subtitleFailure = subtitleStarted != null && subtitleTransportError ||
                        subtitleProcessing && failure.kind in setOf(RecoveryKind.CONVERSION, RecoveryKind.UNKNOWN)
                    val classified = if (subtitleFailure)
                        failure.copy(kind = RecoveryKind.SUBTITLE) else failure
                    subtitleStarted?.let { startedAt ->
                        stage("subtitle_fetch", " state=failed duration_ms=${android.os.SystemClock.elapsedRealtime() - startedAt} code=${classified.code}")
                    }
                    if (classified.kind == RecoveryKind.SUBTITLE && captured != null) {
                        // Cold requests capture the resolved source before writing
                        // subtitles, so fallback can keep the same extraction.
                        metadata = runCatching {
                            if (captured.length() !in 1L..(4L * 1024 * 1024)) return@runCatching null
                            val source = JSONObject(captured.readText())
                            val hasMedia = source.optString("url").startsWith("http") || (source.optJSONArray("formats")?.length() ?: 0) > 0
                            source.takeIf { hasMedia && it.optString("_type", "video") == "video" && !it.has("entries") }
                                ?.let { Snapshot(it.toString(), SystemClock.elapsedRealtime()) }
                        }.getOrNull()
                        if (metadata != null) stage("cache_hit", " source=current_attempt")
                    }
                    throw DownloadFailureException(classified, message, error)
                } finally {
                    val transferEnd = lastTransferProgressAt
                    val transferStart = transferStartedAt
                    if (transferStart != null && transferEnd != null)
                        stage("media_transfer_progress_end", " observed_transfer_ms=${transferEnd - transferStart}")
                    stage("download_attempt_end")
                    snapshot?.delete()
                    captured?.delete()
                }
            }
            var refreshed=false
            var response: com.yausername.youtubedl_android.YoutubeDLResponse
            while(true) {
                try { response=execute(useAria);break }
                catch(cancelled: CancellationException) { throw cancelled }
                catch(e: Exception) {
                    coroutineContext.ensureActive()
                    cancel(job.id)
                    val failure = (e as? DownloadFailureException)?.failure ?: RecoveryPolicy.failure(e.message.orEmpty())
                    if (optionalSubtitles && withSubtitles && failure.kind == RecoveryKind.SUBTITLE) {
                        withSubtitles = false
                        fallbackMarker.writeText((failure.httpStatus ?: 0).toString())
                        notes.add(0, DownloadPolicy.subtitleWarning(failure))
                        store.log("retry_reason kind=SUBTITLE code=${failure.code} strategy=media_only", job.id)
                        progress(-1f, -1, "ZenithWSubtitleFallback")
                        continue
                    }
                    if (metadata != null && !refreshed && failure.kind == RecoveryKind.FORBIDDEN && failure.httpStatus in setOf(403, 410)) {
                        metadata?.let { forgetDownloadSnapshot(job, it) }
                        metadata = null
                        refreshed = true
                        store.log("retry_reason kind=FORBIDDEN code=${failure.code} strategy=refresh_snapshot", job.id)
                        progress(0f,-1,"ZenithWRefreshing");continue
                    }
                    if (useAria && failure.kind in setOf(RecoveryKind.UNKNOWN, RecoveryKind.ENGINE, RecoveryKind.NETWORK) && DownloadPolicy.isAriaDownloadFailure(e.message.orEmpty())) {
                        useAria=false;notes.add("Aria2c indirmesi tamamlanamadı; normal motorla yeniden denendi.")
                        store.log("retry_reason kind=${failure.kind.name} code=${failure.code} strategy=native_downloader", job.id)
                        progress(-1f,-1,"ZenithWNativeFallback");continue
                    }
                    throw e
                }
            }
            val output = response.out + "\n" + response.err
            response.err.lineSequence().filter(String::isNotBlank).take(100).forEach { store.log(it,job.id) }
            val localProcessing = SystemClock.elapsedRealtime()
            // The completed stdout also covers a marker missed by the progress callback.
            response.out.lineSequence().forEach { recordOutputEvidence(it) }
            val keepOriginal = DownloadPolicy.keepOriginalOutputs(
                options.keepOriginal, if (managed) emptyList() else parseCustomArguments(options.customArguments)
            )
            val evidence = DownloadPolicy.outputEvidence(directory, mergeInputs, finalInputs, keepOriginal)
            val hasExpectedOutput = DownloadPolicy.normalizeOutputs(directory, evidence.finalNames, evidence.excludedNames).any {
                DownloadPolicy.isExpectedOutput(it.name, options.mode.name, !managed)
            }
            if (DownloadPolicy.archiveSkipped(output) && !hasExpectedOutput)
                return DownloadOutcome(notes.distinct(),archiveSkipped=true)
            if (!hasExpectedOutput && options.mode == MediaMode.SUBTITLES && managed) {
                throw DownloadFailureException(RecoveryFailure(RecoveryKind.SUBTITLE), "NO_SUBTITLE_OUTPUT")
            }
            if (!hasExpectedOutput) throw DownloadFailureException(RecoveryFailure(RecoveryKind.OUTPUT), "No output files")
            if (optionalSubtitles) DownloadPolicy.subtitleWarning(output)?.let { notes.add(it) }
            if(job.options.mergeClips && job.options.clipRanges.size>1 && job.options.customArguments.isBlank()) {
                try { LocalMediaTools(context).mergeClips(directory, job.options.mode, evidence.excludedNames) }
                catch(cancelled: CancellationException) { throw cancelled }
                catch(e: Exception) { notes.add(AppLanguage.context(context).getString(R.string.feature_merge_failed)) }
            }
            // EmbedThumbnail can finish without embedding when the source has no usable image.
            DownloadPolicy.thumbnailWarning(response.out+"\n"+response.err)?.let { notes.add(it) }
            if(job.options.customArguments.isBlank() && job.options.embedThumbnail && job.options.mode!=MediaMode.SUBTITLES) {
                progress(-1f,-1,"ZenithWSquareCover")
                notes.addAll(SquareCover(context).applyTo(directory, job.id, evidence.excludedNames))
            }
            trace.sample("download_local_processing", SystemClock.elapsedRealtime() - localProcessing)
            return DownloadOutcome(notes.distinct(), excludedOutputNames = evidence.excludedNames)
        } finally { cookie?.delete(); cancel(job.id) }
    }
    private fun ariaCertificate()=File(context.noBackupFilesDir,"youtubedl-android/packages/python/usr/etc/tls/cert.pem")
    fun cancel(id: String) {
        // The adapter can remove its process entry while cancellation is in flight.
        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
    }
    private fun request(job: DownloadJob, directory: File, cookie: File?, useAria: Boolean, snapshot: File?, withSubtitles: Boolean, capture: File?): YoutubeDLRequest {
        val o=job.options
        require(!o.filenameTemplate.contains('/') && !o.filenameTemplate.contains('\\') && !o.filenameTemplate.contains(".."))
        val r=baseRequest(if(snapshot==null) job.url else null)
        snapshot?.let {
            r.addOption("--load-info-json",it.absolutePath)
            r.addOption("--parse-metadata", "video:zenith_page:%(webpage_url)s")
            BrowserTransport.apply(context, r, job.url)
        }
        capture?.let { r.addCommands(listOf("--print-to-file", "pre_process:%()j", it.absolutePath.replace("%", "%%"))) }
        val nameBase=if(o.filenameOverride.isNotBlank()) InspectionPolicy.literalFilename(o.filenameOverride)
            else o.filenameTemplate.ifBlank { "%(title).150B [%(id)s].%(ext)s" }
        val name=if(o.clipRanges.isNotEmpty()) nameBase.replace(".%(ext)s"," - %(section_number)03d.%(ext)s") else nameBase
        r.addOption("-o",File(directory,name).absolutePath)
        if(o.restrictFilenames) r.addOption("--restrict-filenames")
        if(o.formatSort.isNotBlank()) { require(o.formatSort.matches(Regex("[a-zA-Z0-9_:+.,~/-]+")));r.addOption("--format-sort",o.formatSort) }
        if(o.maxFilesizeMb>0) r.addOption("--max-filesize","${o.maxFilesizeMb}M")
        if(o.clipRanges.isNotEmpty()) {
            require(o.clipRanges.size<=20 && o.mode!=MediaMode.SUBTITLES && !o.playlist)
            o.clipRanges.forEach { it.validate();r.addOption("--download-sections","*${it.start}-${it.end}") }
        } else InspectionPolicy.section(o.clipStart,o.clipEnd)?.let { r.addOption("--download-sections",it) }
        if(o.exactCuts) r.addOption("--force-keyframes-at-cuts")
        r.addOption("--newline"); r.addOption("--no-mtime")
        r.addOption("--progress");r.addOption("--progress-delta","0.2");r.addOption("--no-simulate")
        r.addOption("--output-na-placeholder","null")
        r.addOption("--progress-template",DownloadProgress.TEMPLATE)
        r.addOption("--progress-template",DownloadProgress.POST)
        r.addOption("--print",DownloadProgress.PLAN)
        if (o.customArguments.isBlank()) r.addOption("--print", "pre_process:ZenithWMetadataReady")
        r.addOption("--print", "post_process:$MERGE_INPUT_PREFIX%(requested_formats.:.filepath)j")
        r.addOption("--print", "after_move:$FINAL_OUTPUT_PREFIX%(filepath)j\t%(requested_formats.:.filepath)j")
        r.addOption("--print","before_dl:ZenithWMetadata:%(.{title,thumbnail,thumbnails,duration})j")
        // --print otherwise implies quiet mode, whose progress screen is stderr.
        // The 0.18.1 wrapper forwards every stdout line to our callback; keep
        // stderr separate so its original HTTP errors remain available for retry.
        r.addOption("--no-quiet");r.addOption("--color","never")
        r.addOption("--retries",o.retries.toString()); r.addOption("--fragment-retries",o.fragmentRetries.toString())
        r.addOption("--concurrent-fragments",o.fragments.toString())
        r.addOption(if(o.playlist) "--yes-playlist" else "--no-playlist")
        if(o.playlist && o.playlistItems.isNotBlank()) {
            require(o.playlistItems.matches(Regex("[0-9,: -]+"))); r.addOption("--playlist-items",o.playlistItems)
        }
        r.addOption("--socket-timeout",o.timeout.toString())
        r.addOption(if(o.skipUnavailable) "--skip-unavailable-fragments" else "--abort-on-unavailable-fragments")
        if(o.playlist) {
            when(o.playlistOrder) { "reverse" -> r.addOption("--playlist-reverse"); "random" -> r.addOption("--playlist-random") }
            if(o.playlistErrors=="continue") r.addOption("--ignore-errors")
        }
        if(o.writeInfoJson) r.addOption("--write-info-json")
        if(o.writeDescription) r.addOption("--write-description")
        if(o.downloadArchive) r.addOption("--download-archive",File(context.noBackupFilesDir,"download-archive.txt").absolutePath)
        if(o.keepOriginal) r.addOption("--keep-video")
        if(o.sleepSeconds>0) r.addOption("--sleep-interval",o.sleepSeconds.toString())
        cookie?.let { r.addOption("--cookies",it.absolutePath) }
        applyNetwork(r,o)
        if(useAria) {
            // The protocol-qualified absolute path also avoids the library's three
            // repeated aria2c args: yt-dlp replaces earlier values for the same downloader.
            val binary=File(context.applicationInfo.nativeLibraryDir,"libaria2c.so")
            r.addOption("--downloader","http,ftp:${binary.absolutePath}")
            r.addOption("--downloader","dash,m3u8:native")
            r.addOption("--downloader-args",DownloadPolicy.ariaArguments(
                o.ariaConnections,o.retries,o.speedLimitKbps,ariaCertificate().absolutePath,o.timeout))
        } else if(o.speedLimitKbps>0) r.addOption("--limit-rate","${o.speedLimitKbps}K")
        if(o.sponsorBlock && o.mode!=MediaMode.AUDIO) {
            require(o.sponsorCategories.matches(Regex("[a-z_,]+"))); r.addOption(if(o.sponsorAction=="mark") "--sponsorblock-mark" else "--sponsorblock-remove",o.sponsorCategories)
        }
        // A command task supplies its own media pipeline. In particular, -x must
        // not inherit the normal video's --remux-video or default format selector.
        if(o.customArguments.isBlank()) {
        // Retain previously downloaded bytes and completed sidecars on retries.
        r.addOption("--continue")
        r.addOption("--no-overwrites")
        if (!o.playlist || o.playlistErrors != "continue") r.addOption("--abort-on-error")
        if (!o.autoSubtitles || !withSubtitles) r.addOption("--extractor-args", "youtube:skip=translated_subs")
        when(o.mode) {
            MediaMode.AUDIO -> {
                r.addOption("-f",o.selectedFormat.ifBlank { "bestaudio/best" }); r.addOption("-x")
                require(o.audioFormat in listOf("m4a","mp3","opus","wav","flac"))
                r.addOption("--audio-format",o.audioFormat)
                r.addOption("--audio-quality",if(o.audioBitrate>0) "${o.audioBitrate}K" else "0")
            }
            MediaMode.VIDEO -> {
                val height=if(o.height>0) "[height<=${o.height}]" else ""
                val codec=when(o.codec) { "h264"->"[vcodec^=avc]";"av1"->"[vcodec^=av01]";"vp9"->"[vcodec^=vp9]"; else->"" }
                r.addOption("-f",o.selectedFormat.ifBlank { "bv*$height$codec+ba/b$height" })
                require(o.container in listOf("mp4","mkv","webm"))
                // Prefer a stream-copy WebM merge when the selected codecs allow it.
                // MKV keeps incompatible tracks available for the conversion below.
                r.addOption("--merge-output-format",if(o.container=="webm") "webm/mkv" else o.container)
                // Merge format alone is ignored for a single combined video/audio stream.
                r.addOption(if(o.container=="webm") "--recode-video" else "--remux-video",o.container)
            }
            MediaMode.SUBTITLES -> r.addOption("--skip-download")
        }
        if(withSubtitles && (o.subtitles || o.mode==MediaMode.SUBTITLES)) r.addOption("--write-subs")
        if(withSubtitles && o.autoSubtitles) r.addOption("--write-auto-subs")
        if(withSubtitles && (o.subtitles || o.autoSubtitles || o.mode==MediaMode.SUBTITLES)) {
            r.addOption("--sub-langs",o.subtitleLanguages.ifBlank { "all,-live_chat" })
            r.addOption("--sub-format","best")
            require(o.subtitleFormat in listOf("srt","vtt","ass","lrc"))
            r.addOption("--convert-subs",o.subtitleFormat)
            if(o.embedSubtitles && o.mode==MediaMode.VIDEO) r.addOption("--embed-subs")
        }
        if(o.embedMetadata) r.addOption("--embed-metadata")
        if(o.embedChapters) r.addOption("--embed-chapters")
        if(o.embedUploader) r.addOption("--parse-metadata","uploader:%(meta_artist)s")
        val thumbnail=DownloadPolicy.thumbnailPlan(o.mode.name,o.container,o.audioFormat,
            o.embedThumbnail,o.downloadThumbnail,o.thumbnailFormat)
        if(thumbnail.embed) r.addOption("--embed-thumbnail")
        if(thumbnail.write) r.addOption("--write-thumbnail")
        thumbnail.convert?.let { r.addOption("--convert-thumbnails",it) }
        }
        if(o.customArguments.isNotBlank()) r.addCommands(parseCustomArguments(o.customArguments))
        return r
    }
}
