package app.pantryvault.android.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object WorkScheduler {

    private const val WORK_EXPIRATION_ALERTS = "pantryvault_daily_expiration_alerts"
    private const val WORK_MIDNIGHT_WIDGET = "pantryvault_midnight_widget_refresh"

    fun scheduleDailyExpirationAlert(
        context: Context,
        hour: Int,
        minute: Int,
        enabled: Boolean,
    ) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_EXPIRATION_ALERTS)
            return
        }
        val initialDelay = computeDelayUntilNext(hour, minute)
        val request = PeriodicWorkRequestBuilder<ExpirationAlertWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        wm.enqueueUniquePeriodicWork(
            WORK_EXPIRATION_ALERTS,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun scheduleMidnightWidgetRefresh(context: Context) {
        val wm = WorkManager.getInstance(context)
        val initialDelay = computeDelayUntilNext(0, 5)
        val request = PeriodicWorkRequestBuilder<MidnightWidgetRefreshWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        wm.enqueueUniquePeriodicWork(
            WORK_MIDNIGHT_WIDGET,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private fun computeDelayUntilNext(hour: Int, minute: Int): Duration {
        val now = LocalDateTime.now()
        var target = now.toLocalDate().atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target)
    }
}
