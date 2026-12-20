package space.zenithw.app

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** A local fixture removes site/network variance. Timings are observations, never pass thresholds. */
class StartupTimingTest {
    @Test fun measureColdWarmCachedAndTransfer() = runBlocking {
        val runner = InstrumentationRegistry.getInstrumentation()
        val app = runner.targetContext.applicationContext as ZenithApplication
        val media = runner.context.assets.open("download-fixture.mp4").use { it.readBytes() }
        val first = AtomicLong()
        val root = File(app.cacheDir, "timing-${System.nanoTime()}").apply { mkdirs() }
        val times = org.json.JSONObject()
        try {
            app.engine.runtimeVersion()
            app.engine.releaseMetadataRuntime { true }
            MetadataFixture(media = media, beforeRespond = { path ->
                if (path == "/sample.mp4") first.compareAndSet(0L, SystemClock.elapsedRealtime())
            }).use { fixture ->
                val url = fixture.origin + "/captioned-warm"
                val options = DownloadOptions()
                for ((name, link) in listOf("cold" to fixture.origin+"/captioned-cold", "warm" to url, "cache" to url)) {
                    val start = SystemClock.elapsedRealtime()
                    assertTrue(app.engine.inspect(link, null, options).metadataReady)
                    times.put(name, SystemClock.elapsedRealtime() - start)
                }
                for ((name, link) in listOf("prepared" to url, "direct" to fixture.origin+"/captioned-direct")) {
                    val out = File(root, name).apply { mkdirs() }
                    val job = DownloadJob(url = link, title = "Fixture", options = options)
                    first.set(0)
                    val start = SystemClock.elapsedRealtime()
                    app.engine.download(job, out, {}, { _, _, _ -> })
                    assertTrue(first.get() >= start)
                    times.put(name+"_media_request", first.get() - start)
                    times.put(name+"_total", SystemClock.elapsedRealtime() - start)
                    times.put(name+"_snapshot", app.store.taskLogs.value[job.id].orEmpty().any { "snapshot_cache outcome=hit" in it })
                }
            }
            File(app.filesDir, "startup-timing.json").writeText(times.toString())
        } finally {
            root.deleteRecursively()
        }
        Unit
    }
}
