package space.zenithw.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

class ZenithApplication : Application() {
    lateinit var store: LocalStore
        private set
    lateinit var vault: CookieVault
        private set
    lateinit var engine: DownloadEngine
        private set
    val applicationScope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val metadataWake = Channel<Unit>(Channel.CONFLATED)
    @Volatile private var visible = false
    @Volatile private var memoryPressure = false

    fun metadataVisibility(started: Boolean) {
        visible = started
        if (started) memoryPressure = false
        metadataWake.trySend(Unit)
    }

    fun requestMetadataWarmup() {
        if (visible && !memoryPressure) metadataWake.trySend(Unit)
    }

    private fun maintenance() = InspectionPolicy.maintenance(visible, memoryPressure)

    private suspend fun maintainMetadata() {
        metadataWake.receive()
        while (true) {
            when (maintenance()) {
                InspectionPolicy.Maintenance.RELEASE -> {
                    engine.releaseMetadataRuntime { memoryPressure }
                    metadataWake.receive()
                }
                InspectionPolicy.Maintenance.WARM -> {
                    engine.prepareMetadataRuntime { maintenance() == InspectionPolicy.Maintenance.WARM }
                    withTimeoutOrNull(InspectionPolicy.FOREGROUND_PING_MS) { metadataWake.receive() }
                }
                InspectionPolicy.Maintenance.WAIT -> metadataWake.receive()
            }
        }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level in TRIM_MEMORY_RUNNING_LOW..TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_MODERATE) {
            memoryPressure = true
            metadataWake.trySend(Unit)
        }
    }
    private var networkWake=0L
    private val networkCallback=object: android.net.ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: android.net.Network,caps: android.net.NetworkCapabilities) {
            val now=android.os.SystemClock.elapsedRealtime()
            if(now-networkWake<1000) return
            networkWake=now
            applicationScope.launch { DownloadWorker.resumeQueue(this@ZenithApplication,true) }
        }
    }
    override fun onCreate() {
        super.onCreate()
        store=LocalStore(this)
        vault=CookieVault(this)
        engine=DownloadEngine(this,store,vault,requestWarmup=::requestMetadataWarmup)
        applicationScope.launch { DownloadWorker.resumeQueue(this@ZenithApplication) }
        (getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).registerDefaultNetworkCallback(networkCallback)
        applicationScope.launch { engine.initializeAndUpdate() }
        applicationScope.launch { maintainMetadata() }
    }
}
