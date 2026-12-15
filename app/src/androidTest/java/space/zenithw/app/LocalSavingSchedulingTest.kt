package space.zenithw.app

import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.WorkInfo
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class LocalSavingSchedulingTest {
    private val saving = DownloadJob(
        url = "https://example.org/video",
        title = "Fixture",
        state = JobState.SAVING,
        options = DownloadOptions(
            wifiOnly = true, unmeteredOnly = true, chargingOnly = true,
            scheduledAt = System.currentTimeMillis() + 3_600_000,
        ),
    )
    private val safTarget = "content://provider/tree/remote"

    @Test fun onlyDefaultDestinationSavingDropsAcquisitionRestrictions() {
        val queued = saving.copy(state = JobState.QUEUED)
        assertTrue(DownloadWorker.isLocalSaving(saving, ""))
        assertFalse(DownloadWorker.isLocalSaving(saving, safTarget))
        assertFalse(DownloadWorker.isLocalSaving(queued, ""))

        val local = DownloadWorker.downloadWorkRequest(saving, "")
        assertEquals(NetworkType.NOT_REQUIRED, local.workSpec.constraints.requiredNetworkType)
        assertFalse(local.workSpec.constraints.requiresCharging())
        assertEquals(0L, local.workSpec.initialDelay)

        for (request in listOf(DownloadWorker.downloadWorkRequest(saving, safTarget),
                DownloadWorker.downloadWorkRequest(queued, ""))) {
            assertEquals(NetworkType.UNMETERED, request.workSpec.constraints.requiredNetworkType)
            assertTrue(request.workSpec.constraints.requiresCharging())
            assertTrue(request.workSpec.initialDelay > 0)
        }
    }

    @Test fun legacyWorkIsUpdatedWithTheSameUuidEvenWithFinishedHistory() {
        val legacy = work(WorkInfo.State.ENQUEUED, NetworkType.CONNECTED)
        val finished = work(WorkInfo.State.SUCCEEDED, NetworkType.CONNECTED)
        val updateId = DownloadWorker.savingWorkToUpdate(listOf(finished, legacy))
        assertEquals(legacy.id, updateId)
        val request = DownloadWorker.downloadWorkRequest(saving, "", updateId)
        assertEquals(legacy.id, request.id)
        assertEquals(saving.id, request.workSpec.input.getString("jobId"))
        assertEquals(NetworkType.NOT_REQUIRED, request.workSpec.constraints.requiredNetworkType)
    }

    @Test fun failedReadFinishedAndAmbiguousResultsDoNotSupplyAnUpdateTarget() {
        val terminal = work(WorkInfo.State.SUCCEEDED, NetworkType.CONNECTED)
        val legacy = work(WorkInfo.State.RUNNING, NetworkType.CONNECTED)
        val other = work(WorkInfo.State.ENQUEUED, NetworkType.UNMETERED)
        val local = work(WorkInfo.State.ENQUEUED, NetworkType.NOT_REQUIRED)

        assertNull(DownloadWorker.savingWorkToUpdate(null))
        assertNull(DownloadWorker.savingWorkToUpdate(listOf(terminal)))
        assertNull(DownloadWorker.savingWorkToUpdate(listOf(legacy, other)))
        assertNull(DownloadWorker.savingWorkToUpdate(listOf(local)))
    }

    @Test fun onlyAnEligibleCapacityWaiterWithLocalConstraintsWakesImmediately() {
        val waiting = saving.copy(phase = "queue_wait")
        val local = work(WorkInfo.State.ENQUEUED, NetworkType.NOT_REQUIRED)
        val legacy = work(WorkInfo.State.ENQUEUED, NetworkType.CONNECTED)
        val ready = setOf(saving.id)
        assertTrue(DownloadWorker.canWakeLocalSaving(waiting, listOf(local), ready))
        assertFalse(DownloadWorker.canWakeLocalSaving(waiting, listOf(legacy), ready))
        assertFalse(DownloadWorker.canWakeLocalSaving(waiting, listOf(local), emptySet()))
        assertFalse(DownloadWorker.canWakeLocalSaving(saving, listOf(local), ready))
    }

    private fun work(state: WorkInfo.State, network: NetworkType): WorkInfo =
        WorkInfo(
            id = UUID.randomUUID(),
            state = state,
            tags = setOf("zenithw-job-${saving.id}"),
            constraints = Constraints.Builder().setRequiredNetworkType(network).build(),
        )
}
