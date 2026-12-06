package app.pantryvault.android.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import app.pantryvault.android.PantryVaultApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_MARK_CONSUMED) return
        val batchId = intent.getLongExtra(EXTRA_BATCH_ID, -1L)
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, ExpirationAlertWorker.NOTIFICATION_ID_DIGEST)
        if (batchId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? PantryVaultApp
                app?.repository?.consumeBatchAll(batchId)
                NotificationManagerCompat.from(context).cancel(notifId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_CONSUMED = "app.pantryvault.android.action.MARK_BATCH_CONSUMED"
        const val EXTRA_BATCH_ID = "extra_batch_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
