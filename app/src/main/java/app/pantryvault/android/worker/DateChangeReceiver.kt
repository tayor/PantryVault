package app.pantryvault.android.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.pantryvault.android.widget.ExpiringWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DateChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_DATE_CHANGED && intent.action != Intent.ACTION_TIMEZONE_CHANGED) {
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ExpiringWidgetUpdater.refreshAll(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
