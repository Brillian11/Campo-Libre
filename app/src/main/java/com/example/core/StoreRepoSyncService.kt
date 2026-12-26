package com.example.core

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * OS-managed periodic JobService that refreshes cached Store repositories
 * (Kiwix OpenZIM, Hugging Face GGUF models, and Open-Access Research) once per day
 * when a network connection is available.
 */
class StoreRepoSyncJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        syncJob?.cancel()
        syncJob = serviceScope.launch {
            val rescan = runCatching {
                val detected = StoreLanguageManager.detectRegionFromLocation(applicationContext, null)
                val lang2 = detected.language.code2.ifBlank { "en" }
                val lang3 = detected.language.code3.ifBlank { "eng" }
                StoreRepositoryCache.syncDefaultRepositories(
                    context = applicationContext,
                    preferredLang2 = lang2,
                    preferredLang3 = lang3
                )
            }
            val needsRetry = rescan.isFailure
            jobFinished(params, needsRetry)
        }
        return true // running asynchronously on serviceScope
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        syncJob?.cancel()
        return true
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}

object StoreRepoSyncScheduler {
    private const val JOB_ID = 73021

    fun ensureDailyScheduled(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val alreadyScheduled = scheduler.allPendingJobs.any { it.id == JOB_ID }
        if (alreadyScheduled) return

        val component = ComponentName(context, StoreRepoSyncJobService::class.java)
        val builder = JobInfo.Builder(JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(TimeUnit.DAYS.toMillis(1))
            .setPersisted(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setRequiresBatteryNotLow(true)
        }
        runCatching { scheduler.schedule(builder.build()) }
    }
}
