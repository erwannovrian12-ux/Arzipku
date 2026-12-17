package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.dao.DocumentDao
import com.example.util.Formatters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class ExpiryReminderWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val documentDao: DocumentDao
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val CHANNEL_ID = "arzipku_expiry_channel"
    }

    override suspend fun doWork(): Result {
        ensureNotificationChannel(appContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val activeDocs = documentDao.getActiveOnce()
        val now = System.currentTimeMillis()
        val notificationManager = NotificationManagerCompat.from(appContext)

        for (doc in activeDocs) {
            val expiry = doc.expiryDateMillis ?: continue
            val daysLeft = Formatters.daysUntil(expiry, now)
            if (daysLeft < 0L) continue

            // Stage weight: 1 = H-90, 2 = H-30, 3 = H-7
            val (stageWeight, stageLabel) = when {
                daysLeft <= 7L -> 3 to "H-7 ($daysLeft hari lagi)"
                daysLeft <= 30L -> 2 to "H-30 ($daysLeft hari lagi)"
                daysLeft <= 90L -> 1 to "H-90 ($daysLeft hari lagi)"
                else -> 0 to ""
            }

            if (stageWeight > doc.lastNotifiedStage) {
                val intent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_document_id", doc.id)
                }
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    doc.id.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("Masa Berlaku Segera Habis")
                    .setContentText("${doc.name} berakhir dalam $stageLabel. Segera perbarui dokumen Anda.")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()

                runCatching {
                    notificationManager.notify(doc.id.hashCode(), notification)
                    documentDao.updateLastNotifiedStage(doc.id, stageWeight)
                }
            }
        }
        return Result.success()
    }

    object ChannelHelper {
        fun createChannel(context: Context) {
            ensureNotificationChannel(context)
        }
    }
}

private fun ensureNotificationChannel(context: Context) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val existing = manager.getNotificationChannel(ExpiryReminderWorker.CHANNEL_ID)
    if (existing == null) {
        val channel = NotificationChannel(
            ExpiryReminderWorker.CHANNEL_ID,
            context.getString(R.string.expiry_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.expiry_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }
}
