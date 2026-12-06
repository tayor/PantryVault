package app.pantryvault.android.worker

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
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.pantryvault.android.MainActivity
import app.pantryvault.android.PantryVaultApp
import app.pantryvault.android.R
import app.pantryvault.android.domain.FreshnessCalculator

class ExpirationAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PantryVaultApp ?: return Result.success()
        val settings = app.settingsDataStore.getSettings()
        if (!settings.notificationsEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        ensureChannels(applicationContext)

        val today = FreshnessCalculator.todayEpochDay()
        val expiring = app.repository.getExpiringBatchesForAlerts(
            globalLeadDays = settings.alertLeadDays,
            todayEpochDay = today,
        )
        if (expiring.isEmpty()) return Result.success()

        val expiringToday = expiring.filter { (it.batch.expirationEpochDay ?: Long.MAX_VALUE) <= today }
        val channelId = if (settings.urgentTodayEnabled && expiringToday.isNotEmpty()) {
            CHANNEL_URGENT_TODAY
        } else {
            CHANNEL_EXPIRING_DIGEST
        }

        val openPantryIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_EXPIRING)
        }
        val openPantryPending = PendingIntent.getActivity(
            applicationContext,
            1001,
            openPantryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val cookIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_COOK_RESCUE)
        }
        val cookPending = PendingIntent.getActivity(
            applicationContext,
            1002,
            cookIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (expiring.size == 1) {
            "1 item expiring soon"
        } else {
            "${expiring.size} items expiring soon"
        }

        val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(title)
        expiring.take(6).forEach { bwp ->
            val freshness = FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay, today)
            inboxStyle.addLine("${bwp.product.name} — ${freshness.badgeText}")
        }
        if (expiring.size > 6) {
            inboxStyle.setSummaryText("+${expiring.size - 6} more items")
        }

        val firstSummary = expiring.first().let { bwp ->
            val freshness = FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay, today)
            "${bwp.product.name} (${freshness.badgeText})"
        }

        val builder = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(if (expiring.size == 1) firstSummary else "$firstSummary & ${expiring.size - 1} more")
            .setStyle(inboxStyle)
            .setContentIntent(openPantryPending)
            .setAutoCancel(true)
            .setPriority(
                if (channelId == CHANNEL_URGENT_TODAY) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT,
            )
            .addAction(0, "Cook Ideas", cookPending)

        if (expiring.size == 1) {
            val consumeIntent = Intent(applicationContext, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_MARK_CONSUMED
                putExtra(NotificationActionReceiver.EXTRA_BATCH_ID, expiring.first().batch.id)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, NOTIFICATION_ID_DIGEST)
            }
            val consumePending = PendingIntent.getBroadcast(
                applicationContext,
                1003,
                consumeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Mark Consumed", consumePending)
        }

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(NOTIFICATION_ID_DIGEST, builder.build())
        }

        return Result.success()
    }

    companion object {
        const val CHANNEL_EXPIRING_DIGEST = "expiring_soon_digest"
        const val CHANNEL_URGENT_TODAY = "expired_today_alert"
        const val NOTIFICATION_ID_DIGEST = 4201

        fun ensureChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val digest = NotificationChannel(
                CHANNEL_EXPIRING_DIGEST,
                context.getString(R.string.channel_expiring_digest_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.channel_expiring_digest_desc)
            }
            val urgent = NotificationChannel(
                CHANNEL_URGENT_TODAY,
                context.getString(R.string.channel_expired_today_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.channel_expired_today_desc)
            }
            nm.createNotificationChannel(digest)
            nm.createNotificationChannel(urgent)
        }
    }
}
