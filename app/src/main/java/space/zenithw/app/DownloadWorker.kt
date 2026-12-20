package space.zenithw.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.system.Os
import androidx.annotation.RequiresApi
import android.provider.MediaStore
import android.provider.DocumentsContract
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.work.*
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

class DownloadWorker(context: Context,params: WorkerParameters): CoroutineWorker(context,params) {
    private val app=applicationContext as ZenithApplication
    override suspend fun doWork(): Result=withContext(Dispatchers.IO) {
        val jobId = inputData.getString("jobId") ?: id.toString()
        val queuedJob = app.store.get(jobId) ?: return@withContext Result.failure()
        if (queuedJob.state !in workStates) return@withContext Result.success()
        // Independent WorkRequests keep cancelling one item from cancelling the
        // rest of a dependency chain. Claim the oldest currently eligible item.
        val claimStartedAt = android.os.SystemClock.elapsedRealtime()
        if (!claimTurn(queuedJob)) {
            resumeQueue(app)
            return@withContext if (app.store.get(jobId)?.state in workStates) Result.retry() else Result.success()
        }
        val job = app.store.get(jobId) ?: queuedJob
        val directory = File(applicationContext.noBackupFilesDir, "downloads/${job.id}")
        val startedAt = android.os.SystemClock.elapsedRealtime()
        var lastProgress=0L
        var lastPhase=""
        var publishedAll=false
        var excludedNames=emptySet<String>()
        val saved=app.store.get(job.id)?.files.orEmpty().toMutableList()
        try {
            if (job.state !in workStates || app.store.get(job.id)?.state !in workStates) return@withContext Result.success()
            check(directory.isDirectory || directory.mkdirs()) { "output_permission" }
            val claimMs = startedAt - claimStartedAt
            val queueAge = (System.currentTimeMillis() - job.createdAt).takeIf {
                job.createdAt > 0 && it >= 0 && runAttemptCount == 0 && job.retryCount == 0 &&
                    job.phase in setOf("queued", "queue_wait")
            }?.let { " queue_age_ms=$it" }.orEmpty()
            app.store.log("task_started attempt=${job.retryCount + 1} claim_ms=$claimMs$queueAge", job.id)
            val foregroundStartedAt = android.os.SystemClock.elapsedRealtime()
            setForeground(foreground(job.title,0))
            val targetCheckStartedAt = android.os.SystemClock.elapsedRealtime()
            val outputDirectory=resolveOutputDirectory(applicationContext.contentResolver, app.store.outputDirectory)
            val targetCheckMs = android.os.SystemClock.elapsedRealtime() - targetCheckStartedAt
            app.store.log("task_worker_ready foreground_ms=${targetCheckStartedAt - foregroundStartedAt} output_check_ms=$targetCheckMs", job.id)
            // A process stop while publishing can resume local copies without a
            // second source request. A selected session is required only to fetch.
            val resumingPublication = job.state == JobState.SAVING
            val outcome = if (resumingPublication) DownloadOutcome(job.notes, excludedOutputNames = readOutputExclusions(directory))
                else app.engine.download(job,directory,started={
                app.store.change(job.id) {
                    if (it.state == JobState.CANCELLED) it else it.copy(state=JobState.RUNNING,phase="preparing",progress=0f,progressKnown=false,etaSeconds=-1,detail="Bağlantı ve medya hazırlanıyor")
                }
                if (app.store.get(job.id)?.state == JobState.CANCELLED) throw CancellationException("Download cancelled")
            },progress={ percent,eta,line ->
                if(app.store.get(job.id)?.state==JobState.CANCELLED) app.engine.cancel(job.id)
                val now=android.os.SystemClock.elapsedRealtime()
                val phase=if(line.startsWith("ZenithWTransfer")) "downloading" else if(line.startsWith("[" ) || line in setOf("ZenithWSquareCover","ZenithWProcessing")) "processing" else "preparing"
                if(now-lastProgress>200 || phase!=lastPhase || percent==0f) {
                    lastProgress=now
                    lastPhase=phase
                    val bytes=if(line.startsWith("ZenithWTransfer:")) line.split(':') else emptyList()
                    app.store.change(job.id) { it.copy(progress=percent.coerceIn(0f,99f),progressKnown=percent>=0,phase=phase,
                        etaSeconds=if(phase=="downloading") eta else -1,
                        bytesDownloaded=bytes.getOrNull(1)?.toLongOrNull() ?: it.bytesDownloaded,
                        totalBytes=bytes.getOrNull(2)?.toLongOrNull() ?: it.totalBytes,
                        speedBytes=bytes.getOrNull(3)?.toLongOrNull() ?: 0,
                        detail=DownloadPolicy.progressDetail(percent,eta,line)) }
                    setForegroundAsync(foreground(app.store.get(job.id)?.title ?: job.title,percent.toInt().coerceIn(0,99),percent<0 || phase!="downloading"))
                }
            })
            currentCoroutineContext().ensureActive()
            if (app.store.get(job.id)?.state == JobState.CANCELLED) throw CancellationException("Download cancelled")
            if(outcome.archiveSkipped) {
                var skipped = false
                app.store.change(job.id) {
                    if (it.state != JobState.RUNNING) it else it.copy(state=JobState.SKIPPED,phase="archive_skipped",progress=0f,
                        progressKnown=false,etaSeconds=-1,detail="İndirme arşivinde kayıtlı; atlandı. Yeniden indirmek için tekrar dene.")
                        .also { skipped = true }
                }
                if (!skipped) throw CancellationException("Download stopped before marking archive skip")
                app.store.log("task_completed outcome=archive_skipped elapsed_ms=${android.os.SystemClock.elapsedRealtime() - startedAt}", job.id)
                return@withContext Result.success()
            }
            excludedNames=outcome.excludedOutputNames
            if (!resumingPublication) writeOutputExclusions(directory, excludedNames)
            if (!enterSaving(app.store, job.id, outcome.notes)) throw CancellationException("Download stopped before saving")
            ensureSaving(job.id)
            app.store.log("TASK  Saving output files",job.id)
            val publishingStartedAt = android.os.SystemClock.elapsedRealtime()
            val outputs=DownloadPolicy.normalizeOutputs(directory, excludedNames = excludedNames).sortedWith(compareBy<File> {
                when {
                    DownloadPolicy.isMediaOutput(it.name) -> 0
                    DownloadPolicy.isSubtitleOutput(it.name) -> 1
                    else -> 2
                }
            }.thenBy { it.name })
            if (outputs.isEmpty() && saved.isEmpty()) {
                throw DownloadFailureException(RecoveryFailure(RecoveryKind.OUTPUT), "No output files")
            }
            // Read the embedded/sidecar cover before the temporary media is moved.
            // This is local file work; no second extraction or network request.
            if (outputs.isNotEmpty()) JobArtwork(applicationContext).retain(job.id, outputs)
            val mediaBytes=outputs.filter { DownloadPolicy.isMediaOutput(it.name) }.sumOf { it.length() }
            for(output in outputs) {
                saved.add(publish(output,job,outputDirectory).toString())
                // Preserve each successful URI even if a later copy fails.
                if(!app.store.recordPublishedFiles(job.id,saved)) {
                    ensureSaving(job.id)
                    throw DownloadFailureException(RecoveryFailure(RecoveryKind.OUTPUT), "Cannot persist published file")
                }
                output.delete()
            }
            publishedAll=true
            val publishingMs = android.os.SystemClock.elapsedRealtime() - publishingStartedAt
            app.store.log("task_publish_complete duration_ms=$publishingMs", job.id)
            app.store.change(job.id) { if (it.state == JobState.CANCELLED) it else it.copy(state=JobState.COMPLETED,phase="complete",progressKnown=true,etaSeconds=-1,progress=100f,
                bytesDownloaded=mediaBytes.takeIf { size -> size>0 } ?: it.bytesDownloaded,
                totalBytes=mediaBytes.takeIf { size -> size>0 } ?: it.totalBytes,
                detail=outcome.notes.firstOrNull() ?: "Kaydedildi",files=saved.toList(),notes=outcome.notes) }
            app.store.log("task_completed files=${saved.size} elapsed_ms=${android.os.SystemClock.elapsedRealtime() - startedAt}", job.id)
            Result.success()
        } catch(cancelled: CancellationException) {
            app.store.change(job.id) {
                when (it.state) {
                    JobState.CANCELLED -> it.copy(phase = "cancelled", progressKnown = false, etaSeconds = -1, files = saved.toList(), detail = "İptal edildi",
                        notes = (it.notes + recoveryNotes(directory)).distinct())
                    JobState.RUNNING, JobState.QUEUED -> it.copy(state = JobState.QUEUED, phase = "interrupted", progressKnown = false, etaSeconds = -1, files = saved.toList(), detail = "Bağlantı veya sistem koşulları bekleniyor")
                    else -> it
                }
            }
            app.store.log("task_interrupted elapsed_ms=${android.os.SystemClock.elapsedRealtime() - startedAt}", job.id)
            throw cancelled
        } catch(e: Exception) {
            val cancelled=app.store.get(job.id)?.state==JobState.CANCELLED
            val publishing = app.store.get(job.id)?.state == JobState.SAVING
            val classified = RecoveryPolicy.failure(e)
            val failure = if (publishing && classified.kind == RecoveryKind.UNKNOWN) {
                RecoveryFailure(RecoveryKind.OUTPUT_DESTINATION)
            } else classified
            val retryLimit = RecoveryPolicy.downloadRetryLimit(failure.kind)
            val detail = DownloadPolicy.failureDetail(failure, e.message.orEmpty())
            if (!cancelled && !publishing && saved.isEmpty() && job.retryCount < retryLimit) {
                app.store.change(job.id) {
                    if (it.state == JobState.CANCELLED) it else it.copy(state=JobState.QUEUED,phase="retry_wait",retryCount=it.retryCount+1,
                        progressKnown=false,etaSeconds=-1,detail=detail,failureKind=failure.kind.name)
                }
                app.store.log("retry_reason kind=${failure.kind.name} code=${failure.code} attempt=${job.retryCount + 1}/$retryLimit strategy=workmanager", job.id)
                return@withContext Result.retry()
            }
            if(cancelled) app.store.log("TASK  Cancelled",job.id)
            else (e.message ?: e.javaClass.simpleName).lineSequence().filter { it.isNotBlank() }.toList().takeLast(20)
                .forEach { app.store.log("ERROR  $it",job.id) }
            if (!cancelled) app.store.log("task_failed kind=${failure.kind.name} code=${failure.code} elapsed_ms=${android.os.SystemClock.elapsedRealtime() - startedAt}", job.id)
            app.store.change(job.id) {
                val stopped = cancelled || it.state == JobState.CANCELLED
                it.copy(state=if(stopped) JobState.CANCELLED else JobState.FAILED,phase=if(stopped) "cancelled" else "failed",etaSeconds=-1,
                    failureKind=failure.kind.name,files=saved.toList(),notes=(it.notes + recoveryNotes(directory)).distinct(),
                    detail=if(stopped) "İptal edildi" else detail)
            }
            Result.success()
        } finally {
            try {
                app.engine.cancel(job.id)
                val root = File(applicationContext.noBackupFilesDir, "downloads").canonicalFile
                if (directory.canonicalFile.parentFile == root) {
                    // Private metadata/cookies are never retained with recoverable media.
                    val state = app.store.get(job.id)?.state
                    val localEntries = directory.listFiles()
                    localEntries.orEmpty().filter {
                        DownloadPolicy.isInternalOutput(it.name) && (state !in workStates || it.name !in setOf(
                            ".subtitle-fallback", DownloadPolicy.OUTPUT_EXCLUSIONS, DownloadPolicy.STAGED_OUTPUT_EXCLUSIONS
                        ))
                    }.forEach { it.delete() }
                    // A failed listing is inconclusive. Keep files (including partial downloads)
                    // after failures and only remove a directory known to contain no local data.
                    val hasLocalData = localEntries?.any {
                        !DownloadPolicy.isInternalOutput(it.name) && (it.isDirectory || it.length() > 0)
                    }
                    val hasExcludedCopies = localEntries?.any { it.name in excludedNames && it.isFile && it.length() > 0 }
                    if ((publishedAll && hasExcludedCopies == false) || (hasLocalData == false && state != JobState.QUEUED)) {
                        directory.deleteRecursively()
                    }
                }
            } finally {
                withContext(NonCancellable) { turn.withLock { activeWorkers.remove(job.id) }; resumeQueue(app) }
            }
        }
    }
    private fun recoveryNotes(directory: File): List<String> =
        if (DownloadPolicy.hasRecoveryCopy(directory))
            listOf("Kaydedilemeyen dosyalar cihazdaki özel kurtarma klasöründe korundu.") else emptyList()
    private suspend fun claimTurn(job: DownloadJob): Boolean=turn.withLock {
        currentCoroutineContext().ensureActive()
        if (job.id in activeWorkers || app.store.get(job.id)?.state !in workStates) return@withLock false
        val next=eligible(app, claimingId = job.id).filterNot { it.id in activeWorkers }
            .take((app.store.concurrentDownloads-activeWorkers.size).coerceAtLeast(0))
        if (next.none { it.id == job.id }) {
            // Record contention before releasing the lock so a finishing worker
            // can wake this request even if its doWork has not returned yet.
            app.store.change(job.id) {
                // A retry request that has reached doWork already served its
                // error delay. Only capacity is holding it up now.
                if (it.state !in workStates || it.phase == "queue_wait") it
                else it.copy(phase = "queue_wait")
            }
            return@withLock false
        }
        activeWorkers.add(job.id)
        true
    }
    private fun jobIdHash()=(inputData.getString("jobId") ?: id.toString()).hashCode()
    private fun foreground(title: String,percent: Int,indeterminate: Boolean=true): ForegroundInfo {
        val texts=AppLanguage.context(applicationContext)
        val manager=applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(NotificationChannel(
            "downloads",texts.getString(R.string.downloads),NotificationManager.IMPORTANCE_LOW))
        val intent=Intent(applicationContext,MainActivity::class.java).putExtra("showQueue",true)
        val pending=PendingIntent.getActivity(applicationContext,0,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val cancel=PendingIntent.getBroadcast(applicationContext,jobIdHash(),Intent(applicationContext,DownloadActionReceiver::class.java).putExtra("jobId",inputData.getString("jobId")),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification=NotificationCompat.Builder(applicationContext,"downloads")
            .setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(title.take(80))
            .setContentText(if(percent>0) "%$percent" else texts.getString(R.string.queued_preparing))
            .setProgress(100,percent,indeterminate).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(pending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,texts.getString(R.string.cancel_notification),cancel).build()
        val notificationId=(id.hashCode() and Int.MAX_VALUE).coerceAtLeast(1)
        return if(Build.VERSION.SDK_INT>=29) ForegroundInfo(notificationId,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else ForegroundInfo(notificationId,notification)
    }
    private suspend fun ensureSaving(jobId: String) {
        currentCoroutineContext().ensureActive()
        if (app.store.get(jobId)?.state != JobState.SAVING) throw CancellationException("Download stopped while saving")
    }
    private suspend fun publish(file: File,job: DownloadJob,outputDirectory: Uri?): Uri {
        ensureSaving(job.id)
        val mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        val subfolder=FilenamePolicy.folder(job.options.outputFolder).ifBlank { if(app.store.separateMediaFolders) when {
            mime.startsWith("video/") -> "Video"
            mime.startsWith("audio/") -> "Audio"
            else -> "Other"
        } else "" }
        if(outputDirectory!=null) {
            val resolver=applicationContext.contentResolver
            val tree=outputDirectory
            var parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
            if(subfolder.isNotBlank()) {
                val children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getDocumentId(parent))
                val existing=resolver.query(children,arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE),null,null,null)?.use { cursor ->
                    var document: Uri?=null
                    while(cursor.moveToNext()) {
                        if(cursor.getString(1)==subfolder && cursor.getString(2)==DocumentsContract.Document.MIME_TYPE_DIR) {
                            document=DocumentsContract.buildDocumentUriUsingTree(tree,cursor.getString(0));break
                        }
                    }
                    document
                }
                parent=existing ?: DocumentsContract.createDocument(resolver,parent,DocumentsContract.Document.MIME_TYPE_DIR,subfolder)
                    ?: throw destinationFailure("Cannot create output folder")
            }
            val uri=DocumentsContract.createDocument(resolver,parent,mime,file.name) ?: throw destinationFailure("Cannot create output file")
            try {
                val size=file.length()
                writePublishedFile(resolver, uri, file, size)
                ensureSaving(job.id)
                verifyPublishedFile(resolver, uri, size)
                ensureSaving(job.id)
                return uri
            } catch(e: Exception) {
                runCatching { DocumentsContract.deleteDocument(resolver,uri) }
                throw e
            }
        }
        if(Build.VERSION.SDK_INT>=29) {
            val values=ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME,file.name)
                put(MediaStore.MediaColumns.MIME_TYPE,mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/ZenithW"+if(subfolder.isNotBlank()) "/$subfolder" else "")
                put(MediaStore.MediaColumns.IS_PENDING,1)
            }
            return publishToMediaStore(applicationContext.contentResolver, MediaStore.Downloads.EXTERNAL_CONTENT_URI, values, file) {
                ensureSaving(job.id)
            }
        }
        val external=applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: throw destinationFailure("Cannot create output folder")
        val directory=File(external,"ZenithW"+if(subfolder.isNotBlank()) "/$subfolder" else "")
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw destinationFailure("Cannot create output folder")
        }
        var safeTarget=File(directory,file.name)
        var suffix=2
        while (!safeTarget.createNewFile()) {
            safeTarget=File(directory,"${suffix++}-${file.name}")
        }
        try {
            val size=file.length()
            val copied=safeTarget.outputStream().use { copyOutput(file,it) }
            if (copied!=size || safeTarget.length()!=size || size<=0) {
                throw destinationFailure("Saved file size does not match source")
            }
            ensureSaving(job.id)
            return FileProvider.getUriForFile(applicationContext,"${applicationContext.packageName}.fileprovider",safeTarget)
        } catch(e: Exception) { safeTarget.delete();throw e }
    }
    companion object {
        private val turn=Mutex()
        private val savingReconciliation=Mutex()
        private const val WORK_INFO_TIMEOUT_MS = 1_000L
        private val activeWorkers=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val workStates = setOf(JobState.QUEUED, JobState.RUNNING, JobState.SAVING)
        private val queueStates=setOf(JobState.QUEUED,JobState.RUNNING,JobState.SAVING,JobState.PAUSED)
        internal fun enterSaving(store: LocalStore, jobId: String, notes: List<String>): Boolean {
            var entered = false
            store.change(jobId) {
                if (it.state != JobState.RUNNING && it.state != JobState.SAVING) it
                else it.copy(state=JobState.SAVING,phase="saving",progressKnown=false,etaSeconds=-1,detail="Cihaza kaydediliyor",notes=notes)
                    .also { entered = true }
            }
            return entered
        }
        internal fun hasQueueCapacity(jobs: List<DownloadJob>, additional: Int): Boolean =
            additional in 0..200 && jobs.count { it.state in queueStates } <= 200 - additional

        fun enqueue(app: ZenithApplication,job: DownloadJob) = enqueueBatch(app, listOf(job))

        @Synchronized internal fun enqueueBatch(app: ZenithApplication, jobs: List<DownloadJob>) {
            require(hasQueueCapacity(app.store.jobs.value, jobs.size)) { "queue_capacity" }
            jobs.forEach { job ->
                app.store.put(job)
                schedule(app, job)
            }
        }
        internal fun isLocalSaving(job: DownloadJob, outputDirectory: String): Boolean =
            job.state == JobState.SAVING && outputDirectory.isBlank()

        private fun workName(jobId: String) = "download-3-$jobId"
        private fun workTag(jobId: String) = "zenithw-job-$jobId"

        internal fun downloadWorkRequest(
            job: DownloadJob, outputDirectory: String, existingId: UUID? = null,
        ): OneTimeWorkRequest {
            val localSaving = isLocalSaving(job, outputDirectory)
            val constraints = if (localSaving) Constraints.NONE else Constraints.Builder()
                .setRequiredNetworkType(if (job.options.unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresCharging(job.options.chargingOnly).build()
            // A replacement clears WorkManager's attempt count. Retain the
            // download's existing error backoff for any subsequent failure.
            val backoffSeconds = 30L * (1L shl job.retryCount.coerceIn(0, 2))
            return OneTimeWorkRequestBuilder<DownloadWorker>().setInputData(workDataOf("jobId" to job.id))
                .setConstraints(constraints).addTag("zenithw-download").addTag(workTag(job.id))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, backoffSeconds, TimeUnit.SECONDS)
                .setInitialDelay(if (localSaving) 0 else (job.options.scheduledAt - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
                .apply { if (existingId != null) setId(existingId) }
                .build()
        }

        private fun schedule(app: ZenithApplication,job: DownloadJob,replaceWaiting: Boolean=false): Operation =
            WorkManager.getInstance(app).enqueueUniqueWork(workName(job.id),
                if (replaceWaiting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                downloadWorkRequest(job, app.store.outputDirectory))

        internal fun savingWorkToUpdate(activeWork: List<WorkInfo>?): UUID? =
            activeWork.orEmpty().filterNot { it.state.isFinished }.singleOrNull()?.takeIf {
                it.constraints.requiredNetworkType != NetworkType.NOT_REQUIRED || it.constraints.requiresCharging()
            }?.id

        internal fun canWakeLocalSaving(job: DownloadJob, work: List<WorkInfo>, ready: Set<String>): Boolean =
            job.phase == "queue_wait" && job.id in ready &&
                work.singleOrNull()?.let { !it.state.isFinished && it.constraints == Constraints.NONE } == true

        private suspend fun reconcileLocalSaving(app: ZenithApplication, jobIds: List<String>) {
            if (jobIds.isEmpty()) return
            savingReconciliation.withLock {
                val candidates = turn.withLock {
                    val outputDirectory = app.store.outputDirectory
                    jobIds.filter { id ->
                        id !in activeWorkers && app.store.get(id)?.let { isLocalSaving(it, outputDirectory) } == true
                    }
                }
                if (candidates.isEmpty()) return@withLock
                val manager = WorkManager.getInstance(app)
                val workInfo = try {
                    withTimeoutOrNull(WORK_INFO_TIMEOUT_MS) {
                        manager.getWorkInfos(WorkQuery.fromUniqueWorkNames(candidates.map(::workName))).awaitWorkResult()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                val known = workInfo?.filterNot { it.state.isFinished }?.flatMap { info ->
                    info.tags.filter { it.startsWith("zenithw-job-") }.map { it to info }
                }?.groupBy({ it.first }, { it.second })
                val updates = turn.withLock {
                    val freeSlots = (app.store.concurrentDownloads - activeWorkers.size).coerceAtLeast(0)
                    val ready = eligible(app).filterNot { it.id in activeWorkers }.take(freeSlots).map { it.id }.toSet()
                    val localWakes = mutableListOf<Pair<String, Operation>>()
                    val migrations = candidates.mapNotNull { id ->
                        val job = app.store.get(id) ?: return@mapNotNull null
                        val currentOutputDirectory = app.store.outputDirectory
                        if (job.id in activeWorkers || !isLocalSaving(job, currentOutputDirectory)) return@mapNotNull null
                        val existing = known?.get(workTag(id))
                        if (existing.isNullOrEmpty()) {
                            // KEEP is safe on a failed read and also fills genuinely missing work.
                            schedule(app, job)
                            return@mapNotNull null
                        }
                        val oldId = savingWorkToUpdate(existing)
                        if (oldId != null) return@mapNotNull id to manager.updateWork(
                            downloadWorkRequest(job, currentOutputDirectory, oldId),
                        )
                        if (canWakeLocalSaving(job, existing, ready)) {
                            localWakes.add(id to schedule(app, job, replaceWaiting = true))
                        }
                        null
                    }
                    // Keep the claim gate closed until each known capacity waiter
                    // has been replaced, as for ordinary queue wakeups.
                    withTimeoutOrNull(WORK_INFO_TIMEOUT_MS) {
                        for ((jobId, operation) in localWakes) {
                            try {
                                operation.await()
                                app.store.change(jobId) {
                                    if (it.state == JobState.SAVING && it.phase == "queue_wait") it.copy(phase = "saving") else it
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                app.store.log("queue_reschedule_failed", jobId)
                            }
                        }
                    }
                    migrations
                }
                withTimeoutOrNull(WORK_INFO_TIMEOUT_MS) {
                    for ((jobId, update) in updates) {
                        try {
                            // A finished request returns NOT_APPLIED. There is no replacement
                            // in this pass, including when WorkManager reports a missing UUID.
                            update.awaitWorkResult()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            app.store.log("saving_schedule_update_failed", jobId)
                        }
                    }
                }
            }
        }

        internal fun eligible(app: ZenithApplication, claimingId: String? = null): List<DownloadJob> {
            val manager=app.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val unmetered=!manager.isActiveNetworkMetered
            val capabilities = manager.getNetworkCapabilities(manager.activeNetwork)
            val wifi = capabilities?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
            val online = capabilities?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val battery=app.registerReceiver(null,android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status=battery?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS,-1)
            val charging=status==android.os.BatteryManager.BATTERY_STATUS_CHARGING || status==android.os.BatteryManager.BATTERY_STATUS_FULL
            val now=System.currentTimeMillis()
            val outputDirectory = app.store.outputDirectory
            return app.store.jobs.value.filter { it.state in workStates &&
                // WorkManager only invokes a backed-off task once its timer has elapsed.
                (it.phase != "retry_wait" || it.id == claimingId) &&
                (isLocalSaving(it, outputDirectory) ||
                    (online &&
                        it.options.scheduledAt <= now && (!it.options.wifiOnly || wifi) &&
                        (!it.options.unmeteredOnly || unmetered) && (!it.options.chargingOnly || charging))) }
                .sortedWith(compareByDescending<DownloadJob> { it.priority }.thenBy { it.queueOrder }.thenBy { it.createdAt })
        }
        fun resumeQueue(app: ZenithApplication,reconsiderNetwork: Boolean=false) {
            app.applicationScope.launch {
                val localSaving = turn.withLock {
                    val local = mutableListOf<String>()
                    val freeSlots = (app.store.concurrentDownloads - activeWorkers.size).coerceAtLeast(0)
                    val ready = eligible(app).filterNot { it.id in activeWorkers }.take(freeSlots)
                    val wake = ready.filter { it.phase == "queue_wait" }.map { it.id }.toSet()
                    val networkReady = if (reconsiderNetwork) ready.filter { it.state == JobState.QUEUED && it.phase != "queue_wait" }
                        .map { it.id }.toSet() else emptySet()
                    for (job in app.store.jobs.value.filter { it.state in workStates }) {
                        if (isLocalSaving(job, app.store.outputDirectory)) {
                            if (job.id !in activeWorkers) local.add(job.id)
                            continue
                        }
                        val replace = job.id in wake || job.id in networkReady
                        val operation = schedule(app, job, replace)
                        if (!replace) continue
                        try {
                            // The enqueue is asynchronous. Keep claims locked until
                            // WorkManager has cancelled the superseded request.
                            operation.await()
                            if (job.id in wake) app.store.change(job.id) {
                                if (it.state in workStates && it.phase == "queue_wait")
                                    it.copy(phase = if (it.state == JobState.SAVING) "saving" else "queued") else it
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            app.store.log("queue_reschedule_failed", job.id)
                        }
                    }
                    local
                }
                reconcileLocalSaving(app, localSaving)
            }
        }
        suspend fun pauseQueued(app: ZenithApplication,id: String) {
            val paused=turn.withLock {
                app.store.change(id) { if(it.state==JobState.QUEUED && id !in activeWorkers) it.copy(state=JobState.PAUSED) else it }
                app.store.get(id)?.state==JobState.PAUSED
            }
            if(paused) WorkManager.getInstance(app).cancelUniqueWork("download-3-$id").result.get()
        }
        fun resumeQueued(app: ZenithApplication,id: String) {
            app.store.change(id) { if(it.state==JobState.PAUSED) it.copy(state=JobState.QUEUED) else it }
            app.store.get(id)?.takeIf { it.state==JobState.QUEUED }?.let { schedule(app,it) }
        }
        fun cancel(app: ZenithApplication,id: String) {
            app.store.change(id) { if(it.state in queueStates) it.copy(state=JobState.CANCELLED,detail="İptal edildi") else it }
            if(app.store.get(id)?.state!=JobState.CANCELLED) return
            app.engine.cancel(id)
            WorkManager.getInstance(app).cancelAllWorkByTag("zenithw-job-$id")
            // Also cancel requests persisted by versions using the old unique name.
            WorkManager.getInstance(app).cancelUniqueWork("download-$id")
            WorkManager.getInstance(app).cancelUniqueWork("download-3-$id")
            resumeQueue(app)
        }
    }
}

private suspend fun <T> ListenableFuture<T>.awaitWorkResult(): T = suspendCancellableCoroutine { continuation ->
    // A timed-out waiter must not cancel an update already submitted to WorkManager.
    addListener({ continuation.resumeWith(runCatching { get() }) }, Executor { it.run() })
}

private const val MAX_OUTPUT_EXCLUSION_BYTES = 4L * 1024 * 1024

internal fun readOutputExclusions(directory: File): Set<String> {
    val root = directory.canonicalFile
    val plan = File(root, DownloadPolicy.OUTPUT_EXCLUSIONS)
    // A SAVING job from an older build has no plan.
    if (!plan.exists()) return emptySet()
    return try {
        check(plan.canonicalFile == plan && plan.isFile && plan.length() in 2..MAX_OUTPUT_EXCLUSION_BYTES)
        val names = JSONArray(plan.readText())
        (0 until names.length()).mapTo(mutableSetOf()) { names.getString(it) }
    } catch (error: Exception) {
        throw DownloadFailureException(RecoveryFailure(RecoveryKind.OUTPUT_DESTINATION), "Cannot read output selection", error)
    }
}

internal fun writeOutputExclusions(directory: File, names: Set<String>) {
    val root = directory.canonicalFile
    val plan = File(root, DownloadPolicy.OUTPUT_EXCLUSIONS)
    if (names.isEmpty() && !plan.exists()) return
    val staged = File(root, DownloadPolicy.STAGED_OUTPUT_EXCLUSIONS)
    try {
        val data = JSONArray(names.sorted()).toString().toByteArray()
        check(data.size.toLong() <= MAX_OUTPUT_EXCLUSION_BYTES)
        if (staged.exists()) check(staged.delete())
        check(staged.createNewFile())
        FileOutputStream(staged).use { file ->
            file.write(data)
            file.fd.sync()
        }
        // The worker holds the job claim and records SAVING only after this atomic replacement.
        Os.rename(staged.absolutePath, plan.absolutePath)
    } catch (error: Exception) {
        staged.delete()
        throw DownloadFailureException(RecoveryFailure(RecoveryKind.OUTPUT_DESTINATION), "Cannot store output selection", error)
    }
}

@RequiresApi(29)
internal suspend fun publishToMediaStore(
    resolver: ContentResolver,
    collection: Uri,
    values: ContentValues,
    source: File,
    ensureSaving: suspend () -> Unit
): Uri {
    val size=source.length()
    val uri=resolver.insert(collection,values) ?: throw destinationFailure("Cannot create output file")
    try {
        writePublishedFile(resolver, uri, source, size)
        verifyPublishedFile(resolver, uri, size)
        ensureSaving()
        val changed=resolver.update(uri,ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING,0) },null,null)
        if (changed!=1) throw destinationFailure("Could not publish MediaStore output")
        verifyPublishedFile(resolver, uri, size)
        ensureSaving()
        return uri
    } catch (error: Exception) {
        runCatching { resolver.delete(uri,null,null) }
        throw error
    }
}

private fun destinationFailure(message: String): DownloadFailureException =
    DownloadFailureException(RecoveryFailure(RecoveryKind.OUTPUT_DESTINATION), message)

private suspend fun writePublishedFile(resolver: ContentResolver, uri: Uri, source: File, expectedSize: Long) {
    val copied=resolver.openOutputStream(uri,"w")?.use { copyOutput(source,it) }
        ?: throw destinationFailure("Cannot write output file")
    if (expectedSize<=0 || copied!=expectedSize) throw destinationFailure("Saved file size does not match source")
}

private fun verifyPublishedFile(resolver: ContentResolver, uri: Uri, expectedSize: Long) {
    val descriptor=resolver.openAssetFileDescriptor(uri,"r")
        ?: throw destinationFailure("Cannot reopen saved output file")
    descriptor.use {
        val size=it.length
        // A provider that pipes data may not report a length. We already counted the bytes written.
        if (size>=0 && size!=expectedSize) throw destinationFailure("Saved file size does not match source")
    }
}

private suspend fun copyOutput(file: File, output: OutputStream): Long {
    var copied=0L
    file.inputStream().use { input ->
        val buffer=ByteArray(65536)
        while (true) {
            currentCoroutineContext().ensureActive()
            val count=input.read(buffer)
            if (count<0) break
            output.write(buffer,0,count)
            copied+=count
        }
    }
    return copied
}
