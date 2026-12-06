package app.pantryvault.android.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pantryvault.android.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pantryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pantryvault_settings",
)

data class AppSettings(
    val alertLeadDays: Int = 3,
    val alertHour: Int = 8,
    val alertMinute: Int = 30,
    val notificationsEnabled: Boolean = true,
    val urgentTodayEnabled: Boolean = true,
    val rapidUnpackMode: Boolean = false,
    val scanBeepEnabled: Boolean = true,
    val strictStaplesMode: Boolean = false,
    val includeRecentlyExpiredInRecipes: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val hasPromptedNotifications: Boolean = false,
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ALERT_LEAD_DAYS = intPreferencesKey("alert_lead_days")
        val ALERT_HOUR = intPreferencesKey("alert_hour")
        val ALERT_MINUTE = intPreferencesKey("alert_minute")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val URGENT_TODAY_ENABLED = booleanPreferencesKey("urgent_today_enabled")
        val RAPID_UNPACK_MODE = booleanPreferencesKey("rapid_unpack_mode")
        val SCAN_BEEP_ENABLED = booleanPreferencesKey("scan_beep_enabled")
        val STRICT_STAPLES_MODE = booleanPreferencesKey("strict_staples_mode")
        val INCLUDE_RECENTLY_EXPIRED = booleanPreferencesKey("include_recently_expired_recipes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val HAS_PROMPTED_NOTIFICATIONS = booleanPreferencesKey("has_prompted_notifications")
    }

    val settingsFlow: Flow<AppSettings> = context.pantryDataStore.data.map { prefs ->
        AppSettings(
            alertLeadDays = (prefs[Keys.ALERT_LEAD_DAYS] ?: 3).coerceIn(1, 7),
            alertHour = (prefs[Keys.ALERT_HOUR] ?: 8).coerceIn(0, 23),
            alertMinute = (prefs[Keys.ALERT_MINUTE] ?: 30).coerceIn(0, 59),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            urgentTodayEnabled = prefs[Keys.URGENT_TODAY_ENABLED] ?: true,
            rapidUnpackMode = prefs[Keys.RAPID_UNPACK_MODE] ?: false,
            scanBeepEnabled = prefs[Keys.SCAN_BEEP_ENABLED] ?: true,
            strictStaplesMode = prefs[Keys.STRICT_STAPLES_MODE] ?: false,
            includeRecentlyExpiredInRecipes = prefs[Keys.INCLUDE_RECENTLY_EXPIRED] ?: false,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: ThemeMode.SYSTEM,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: false,
            hasPromptedNotifications = prefs[Keys.HAS_PROMPTED_NOTIFICATIONS] ?: false,
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun setAlertLeadDays(days: Int) {
        context.pantryDataStore.edit { it[Keys.ALERT_LEAD_DAYS] = days.coerceIn(1, 7) }
    }

    suspend fun setAlertTime(hour: Int, minute: Int) {
        context.pantryDataStore.edit {
            it[Keys.ALERT_HOUR] = hour.coerceIn(0, 23)
            it[Keys.ALERT_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.pantryDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setUrgentTodayEnabled(enabled: Boolean) {
        context.pantryDataStore.edit { it[Keys.URGENT_TODAY_ENABLED] = enabled }
    }

    suspend fun setRapidUnpackMode(enabled: Boolean) {
        context.pantryDataStore.edit { it[Keys.RAPID_UNPACK_MODE] = enabled }
    }

    suspend fun setScanBeepEnabled(enabled: Boolean) {
        context.pantryDataStore.edit { it[Keys.SCAN_BEEP_ENABLED] = enabled }
    }

    suspend fun setStrictStaplesMode(enabled: Boolean) {
        context.pantryDataStore.edit { it[Keys.STRICT_STAPLES_MODE] = enabled }
    }

    suspend fun setIncludeRecentlyExpiredInRecipes(enabled: Boolean) {
        context.pantryDataStore.edit { it[Keys.INCLUDE_RECENTLY_EXPIRED] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.pantryDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.pantryDataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    suspend fun setHasPromptedNotifications(prompted: Boolean) {
        context.pantryDataStore.edit { it[Keys.HAS_PROMPTED_NOTIFICATIONS] = prompted }
    }
}
