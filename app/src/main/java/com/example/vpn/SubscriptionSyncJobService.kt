package com.example.vpn

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.data.ConfigRepository
import com.example.data.ConfigStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight zero-dependency periodic subscription auto-sync powered by native Android JobScheduler.
 * Avoids WorkManager APK bloat while reliably refreshing saved feeds on network availability.
 */
class SubscriptionSyncJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        jobScope.launch {
            try {
                CoreLogBuffer.info("SYNC", "Background subscription auto-sync started")
                val fetched = ConfigRepository.fetchFromAllSources(
                    sources = ConfigRepository.defaultSources.take(4),
                    perSourceLimit = 50
                )
                if (fetched.configs.isNotEmpty()) {
                    val existing = ConfigStorage.loadConfigs(applicationContext).orEmpty()
                    val merged = (fetched.configs + existing).distinctBy { it.deduplicationKey }
                    ConfigStorage.saveConfigs(applicationContext, merged)
                    CoreLogBuffer.ok("SYNC", "Synced ${fetched.configs.size} fresh nodes (total ${merged.size})")
                } else {
                    CoreLogBuffer.warn("SYNC", "Auto-sync completed with 0 new nodes")
                }
            } catch (e: Throwable) {
                CoreLogBuffer.error("SYNC", e.message?.take(80) ?: "Auto-sync failed")
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        jobScope.cancel()
        return true
    }

    override fun onDestroy() {
        jobScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 4401

        fun schedule(context: Context, intervalHours: Int) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (intervalHours <= 0) {
                scheduler.cancel(JOB_ID)
                CoreLogBuffer.info("SYNC", "Periodic auto-sync disabled")
                return
            }
            val periodMs = intervalHours.coerceIn(1, 72) * 60L * 60L * 1000L
            val component = ComponentName(context, SubscriptionSyncJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(periodMs)
                .setPersisted(false)
                .build()
            val result = scheduler.schedule(info)
            if (result == JobScheduler.RESULT_SUCCESS) {
                CoreLogBuffer.ok("SYNC", "Auto-sync scheduled every ${intervalHours}h")
            }
        }
    }
}
