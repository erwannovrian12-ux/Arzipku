package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    fun schedulePeriodicJobs() {
        val onlineConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncPeriodic = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(onlineConstraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            "arzipku_periodic_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            syncPeriodic
        )

        val reminderPeriodic = PeriodicWorkRequestBuilder<ExpiryReminderWorker>(24, TimeUnit.HOURS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            "arzipku_expiry_reminder",
            ExistingPeriodicWorkPolicy.KEEP,
            reminderPeriodic
        )

        val trashCleanupPeriodic = PeriodicWorkRequestBuilder<TrashCleanupWorker>(24, TimeUnit.HOURS)
            .setConstraints(onlineConstraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            "arzipku_trash_cleanup",
            ExistingPeriodicWorkPolicy.KEEP,
            trashCleanupPeriodic
        )
    }

    fun enqueueImmediateSync() {
        val onlineConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncOnce = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(onlineConstraints)
            .build()

        workManager.enqueueUniqueWork(
            "arzipku_immediate_sync",
            ExistingWorkPolicy.REPLACE,
            syncOnce
        )
    }

    fun triggerExpiryCheckNow() {
        val checkOnce = OneTimeWorkRequestBuilder<ExpiryReminderWorker>().build()
        workManager.enqueue(checkOnce)
    }
}
