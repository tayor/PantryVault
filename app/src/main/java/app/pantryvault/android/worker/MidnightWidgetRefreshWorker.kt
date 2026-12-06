package app.pantryvault.android.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.pantryvault.android.widget.ExpiringWidgetUpdater

class MidnightWidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        ExpiringWidgetUpdater.refreshAll(applicationContext)
        return Result.success()
    }
}
