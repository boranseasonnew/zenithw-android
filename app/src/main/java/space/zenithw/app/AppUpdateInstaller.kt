package space.zenithw.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal object AppUpdateInstaller {
    private const val MIME = "application/vnd.android.package-archive"
    private val downloadLock = Mutex()
    private val assetHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    suspend fun download(context: Context, asset: AppUpdateAsset, progress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            downloadLock.withLock {
                check(context.packageName == "space.zenithw.app.stable" && !BuildConfig.F_DROID)
                val dir = File(context.cacheDir, "app-updates")
                check(dir.isDirectory || dir.mkdirs())
                val staged = File(dir, "update.partial.apk")
                val target = File(dir, "ZenithW-update.apk")
                try {
                    val digest = MessageDigest.getInstance("SHA-256")
                    val deadline = SystemClock.elapsedRealtime() + 10 * 60_000L
                    val connection = openAsset(URL(asset.url))
                    try {
                        val contentLength = connection.contentLengthLong
                        if (contentLength >= 0 && contentLength != asset.bytes) throw IOException("APK size mismatch")
                        var total = 0L
                        var percent = -1
                        connection.inputStream.use { input ->
                            staged.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    if (SystemClock.elapsedRealtime() >= deadline) throw IOException("APK download timed out")
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > asset.bytes) throw IOException("APK size mismatch")
                                    digest.update(buffer, 0, count)
                                    output.write(buffer, 0, count)
                                    val next = (total * 100 / asset.bytes).toInt().coerceAtMost(99)
                                    if (next != percent) {
                                        percent = next
                                        progress(percent)
                                    }
                                }
                            }
                        }
                        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
                        if (total != asset.bytes || sha256 != asset.sha256) throw IOException("APK integrity check failed")
                    } finally {
                        connection.disconnect()
                    }
                    verifyApk(context, staged, asset.version)
                    currentCoroutineContext().ensureActive()
                    if (!staged.renameTo(target)) throw IOException("Could not prepare the verified APK")
                    progress(100)
                    target
                } finally {
                    staged.delete()
                }
            }
        }

    private fun openAsset(first: URL): HttpsURLConnection {
        var next = first
        repeat(6) {
            if (next.protocol != "https" || next.host !in assetHosts || next.userInfo != null ||
                next.port !in setOf(-1, 443)) throw IOException("Untrusted APK host")
            val connection = (next.openConnection() as HttpsURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", "ZenithW-Android/${BuildConfig.VERSION_NAME}")
            }
            try {
                val status = connection.responseCode
                if (status == 200) return connection
                if (status !in setOf(301, 302, 303, 307, 308)) throw IOException("APK download failed")
                next = URL(next, connection.getHeaderField("Location") ?: throw IOException("APK redirect has no target"))
            } catch (failure: Exception) {
                connection.disconnect()
                throw failure
            }
            connection.disconnect()
        }
        throw IOException("Too many APK redirects")
    }

    @Suppress("DEPRECATION")
    private fun verifyApk(context: Context, file: File, version: String) {
        // Android parses the signed archive through PackageManager before the update is offered.
        // Its package installer enforces update signatures again during installation.
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val incoming = manager.getPackageArchiveInfo(file.absolutePath, flags) ?: throw IOException("APK could not be read")
        val installed = manager.getPackageInfo(context.packageName, flags)
        fun code(info: PackageInfo): Long =
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        fun signers(info: PackageInfo) =
            (if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures)
                .orEmpty().toSet()
        val trusted = signers(installed)
        if (incoming.packageName != context.packageName || incoming.versionName != version ||
            code(incoming) <= code(installed) || trusted.isEmpty() || signers(incoming) != trusted) {
            throw IOException("APK does not match the installed app")
        }
    }

    @Suppress("DEPRECATION")
    fun installIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
