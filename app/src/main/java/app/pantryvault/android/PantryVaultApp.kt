package app.pantryvault.android

import android.app.Application
import androidx.work.Configuration
import app.pantryvault.android.data.backup.BackupManager
import app.pantryvault.android.data.db.PantryDatabase
import app.pantryvault.android.data.prefs.SettingsDataStore
import app.pantryvault.android.domain.PantryRepository
import app.pantryvault.android.worker.ExpirationAlertWorker
import app.pantryvault.android.worker.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PantryVaultApp : Application(), Configuration.Provider {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    lateinit var database: PantryDatabase
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var repository: PantryRepository
        private set
    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = PantryDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        repository = PantryRepository(this, database.pantryDao())
        backupManager = BackupManager(database)

        ExpirationAlertWorker.ensureChannels(this)
        runCatching { WorkScheduler.scheduleMidnightWidgetRefresh(this) }

        appScope.launch {
            val settings = settingsDataStore.getSettings()
            runCatching {
                WorkScheduler.scheduleDailyExpirationAlert(
                    context = this@PantryVaultApp,
                    hour = settings.alertHour,
                    minute = settings.alertMinute,
                    enabled = settings.notificationsEnabled,
                )
            }
        }
    }
}
