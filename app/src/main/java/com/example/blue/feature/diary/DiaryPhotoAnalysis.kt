package com.example.blue.feature.diary

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Scale
import com.example.blue.LifeRecordApplication
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.dao.DiaryDao
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

private const val RECENT = 47801
private const val HISTORY = 47802
internal data class PhotoOptions(val enabled: Boolean = true, val charging: Boolean = true)

class DiaryPhotoAnalysis internal constructor(private val app: Context, private val dao: DiaryDao) {
    private val prefs = app.getSharedPreferences("diary_photo_ai", Context.MODE_PRIVATE)
    private val jobs = app.getSystemService(JobScheduler::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val control = Mutex()
    private val inference = Mutex()
    private val storage = DiaryImageStorage(app)
    private val settings = MutableStateFlow(PhotoOptions(prefs.getBoolean("enabled", true), prefs.getBoolean("charging", true)))
    internal val options = settings.asStateFlow()
    internal val stats = dao.photoStats().distinctUntilChanged()
    internal val analyzing = MutableStateFlow(false)
    private val problem = MutableStateFlow<String?>(null)
    internal val failure = problem.asStateFlow()
    private var generation = 0

    // Keep scheduled work finite. No resident service or timer when the queue is empty.
    internal fun request(fresh: Boolean = false) {
        scope.launch {
            control.withLock { schedule() }
            if (fresh) {
                try {
                    runBatch(false, 20)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The persisted job can retry if initialization was temporarily unavailable.
                }
            }
        }
    }

    private suspend fun schedule() {
        if (!settings.value.enabled) return
        val counts = stats.first()
        for ((id, count) in listOf(RECENT to counts.recent, HISTORY to counts.history)) {
            if (count == 0 || jobs.getPendingJob(id) != null) continue
            val job = JobInfo.Builder(id, ComponentName(app, DiaryLabelJob::class.java))
                .setPersisted(true)
                .setMinimumLatency(if (id == RECENT) 1500L else 0L)
                .setRequiresCharging(id == HISTORY && settings.value.charging)
                .build()
            if (jobs.schedule(job) != JobScheduler.RESULT_SUCCESS) {
                problem.value = "系统暂未安排分析"
            }
        }
    }

    internal fun configure(value: PhotoOptions, resetAll: Boolean = false, retry: Boolean = false) {
        scope.launch {
            control.withLock {
                generation++
                problem.value = null
                jobs.cancel(RECENT)
                jobs.cancel(HISTORY)
                settings.value = value
                prefs.edit().putBoolean("enabled", value.enabled).putBoolean("charging", value.charging).commit()
                if (resetAll || retry) dao.resetLabels(resetAll)
                schedule()
            }
        }
    }

    internal suspend fun runBatch(history: Boolean, limit: Int = 128): Boolean = withContext(Dispatchers.IO) {
        inference.withLock {
            val epoch = control.withLock { generation }
            if (!settings.value.enabled || dao.pendingPhotos(history).isEmpty()) return@withLock false
            problem.value = null
            analyzing.value = true
            try {
                val options = ImageLabelerOptions.Builder().setConfidenceThreshold(.55f).build()
                val labeler = ImageLabeling.getClient(options)
                try {
                    var remaining = limit
                    while (remaining > 0) {
                        val batch = dao.pendingPhotos(history).take(remaining)
                        if (batch.isEmpty()) return@withLock false
                        for (item in batch) {
                            ensureActive()
                            if (control.withLock { generation != epoch }) return@withLock false
                            val result = try {
                                // Decode a bounded software bitmap with EXIF orientation, never the entire album.
                                val request = ImageRequest.Builder(app).data(storage.fileFor(item.localPath))
                                    .size(512, 512).scale(Scale.FIT).allowHardware(false)
                                    .memoryCachePolicy(coil.request.CachePolicy.DISABLED).build()
                                val bitmap = app.imageLoader.execute(request).drawable?.toBitmap() ?: error("无法读取照片")
                                val input = InputImage.fromBitmap(bitmap, 0)
                                Tasks.await(labeler.process(input), 30, TimeUnit.SECONDS)
                                    .filter { PhotoLabels.keep(it.index, it.confidence) }
                                    .sortedByDescending { it.confidence }.map { it.index }.distinct().take(8).joinToString(",")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) { "!" }
                            ensureActive()
                            control.withLock {
                                if (epoch == generation) dao.setLabels(item.id, item.localPath, result)
                            }
                            remaining--
                        }
                    }
                    dao.pendingPhotos(history).isNotEmpty()
                } finally { labeler.close() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LinkageError) {
                problem.value = "本地识别组件加载失败"
                throw IllegalStateException("Local image labeler unavailable", e)
            } catch (e: Exception) {
                problem.value = "本地分析暂时中断"
                android.util.Log.w("DiaryPhotoAnalysis", "Batch interrupted: ${e.javaClass.name}")
                throw e
            } finally { analyzing.value = false }
        }
    }
}

class DiaryLabelJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val running = mutableMapOf<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        running[params.jobId] = scope.launch {
            val analysis = (application as LifeRecordApplication).container.diaryPhotoAnalysis
            val retry = try {
                // Yield the model between batches so new entries can be indexed promptly.
                while (analysis.runBatch(params.jobId == HISTORY, 32)) yield()
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) { true }
            running.remove(params.jobId)
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId)?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
