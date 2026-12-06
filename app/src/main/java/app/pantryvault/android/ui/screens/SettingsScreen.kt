package app.pantryvault.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pantryvault.android.data.backup.BackupExportType
import app.pantryvault.android.data.backup.RestoreMode
import app.pantryvault.android.data.model.ThemeMode
import app.pantryvault.android.data.model.WasteStats
import app.pantryvault.android.data.prefs.AppSettings
import app.pantryvault.android.ui.theme.JetBrainsMonoFontFamily
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    stats: WasteStats,
    pendingRestoreJson: String?,
    onSetAlertLeadDays: (Int) -> Unit,
    onSetAlertTime: (Int, Int) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetUrgentTodayEnabled: (Boolean) -> Unit,
    onSetRapidUnpackMode: (Boolean) -> Unit,
    onSetScanBeepEnabled: (Boolean) -> Unit,
    onSetStrictStaplesMode: (Boolean) -> Unit,
    onSetIncludeRecentlyExpired: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColorEnabled: (Boolean) -> Unit,
    onTestAlertCheck: () -> Unit,
    onExportToUri: (Uri, BackupExportType) -> Unit,
    onStageImportFromUri: (Uri) -> Unit,
    onConfirmRestore: (RestoreMode) -> Unit,
    onDismissRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showTimePicker by remember { mutableStateOf(false) }

    // Live OS-level manifest verification for Privacy Proof card
    val hasInternetPermission = remember(context) {
        try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
            pkgInfo.requestedPermissions?.any {
                it == Manifest.permission.INTERNET || it == Manifest.permission.ACCESS_NETWORK_STATE
            } == true
        } catch (_: Exception) {
            false
        }
    }

    val dateStamp = remember { LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) }

    val fullExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExportToUri(uri, BackupExportType.FULL)
    }

    val dictExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExportToUri(uri, BackupExportType.DICTIONARY_ONLY)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onStageImportFromUri(uri)
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text("Settings & Privacy", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Local Insights Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Local Kitchen Insights",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StatTile(
                                value = "${stats.saveRatePercent}%",
                                label = "30d Save Rate",
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                value = "${stats.rescuedCount}",
                                label = "Rescued ≤3d",
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                value = "${stats.barcodeDictionarySize}",
                                label = "Barcodes",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 2. Expiration Alerts
            item {
                SettingsSectionCard(title = "Expiration Alerts", icon = Icons.Default.Notifications) {
                    SettingsSwitchRow(
                        title = "Daily Expiration Digest",
                        subtitle = "Single local InboxStyle reminder — never spammy",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = onSetNotificationsEnabled,
                        tag = "setting_notifications_toggle",
                    )
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Daily Digest Time", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = String.format(Locale.US, "%02d:%02d local time", settings.alertHour, settings.alertMinute),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        FilledTonalButton(
                            onClick = { showTimePicker = true },
                            modifier = Modifier.testTag("setting_alert_time_button"),
                        ) { Text("Change") }
                    }
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Alert Lead Window", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${settings.alertLeadDays} day${if (settings.alertLeadDays == 1) "" else "s"} before",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = settings.alertLeadDays.toFloat(),
                            onValueChange = { onSetAlertLeadDays(it.roundToInt()) },
                            valueRange = 1f..7f,
                            steps = 5,
                            modifier = Modifier.testTag("setting_lead_days_slider"),
                        )
                    }
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Urgent Channel for Items Expiring Today",
                        subtitle = "Elevates notification priority when food expires today",
                        checked = settings.urgentTodayEnabled,
                        onCheckedChange = onSetUrgentTodayEnabled,
                        tag = "setting_urgent_today_toggle",
                    )
                    OutlinedButton(
                        onClick = onTestAlertCheck,
                        modifier = Modifier.fillMaxWidth().testTag("setting_test_alert_button"),
                    ) {
                        Text("Run Expiration Check Now")
                    }
                }
            }

            // 3. Scanner & Recipe Matching
            item {
                SettingsSectionCard(title = "Scanner & Recipe Matching", icon = Icons.Default.QrCode2) {
                    SettingsSwitchRow(
                        title = "Rapid Unpack Mode",
                        subtitle = "Keep camera live after saving to scan full grocery hauls",
                        checked = settings.rapidUnpackMode,
                        onCheckedChange = onSetRapidUnpackMode,
                        tag = "setting_rapid_unpack_toggle",
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Scan Confirmation Beep",
                        subtitle = "Play subtle audio tone alongside haptic pulse",
                        checked = settings.scanBeepEnabled,
                        onCheckedChange = onSetScanBeepEnabled,
                        tag = "setting_scan_beep_toggle",
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Strict Pantry Staples Mode",
                        subtitle = "Require salt, oil, and water in inventory for 100% recipe match",
                        checked = settings.strictStaplesMode,
                        onCheckedChange = onSetStrictStaplesMode,
                        tag = "setting_strict_staples_toggle",
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Include 1–2d Expired in Recipes",
                        subtitle = "Allow recently past best-by items in recipe suggestions",
                        checked = settings.includeRecentlyExpiredInRecipes,
                        onCheckedChange = onSetIncludeRecentlyExpired,
                        tag = "setting_include_expired_recipes_toggle",
                    )
                }
            }

            // 4. Local Backup & Portability (SAF)
            item {
                SettingsSectionCard(title = "Local Backup & Portability (Zero-Cloud)", icon = Icons.Default.Restore) {
                    Text(
                        text = "Export or restore your entire vault as a versioned JSON file using Android Storage Access Framework (zero storage permissions needed).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { fullExportLauncher.launch("pantryvault_backup_$dateStamp.json") },
                        modifier = Modifier.fillMaxWidth().testTag("export_full_backup_button"),
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Full Backup (JSON)")
                    }
                    FilledTonalButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("import_backup_button"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import / Restore Backup")
                    }
                    OutlinedButton(
                        onClick = { dictExportLauncher.launch("pantryvault_dictionary_$dateStamp.json") },
                        modifier = Modifier.fillMaxWidth().testTag("export_dictionary_button"),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Shareable Barcode Dictionary Only")
                    }
                }
            }

            // 5. Appearance
            item {
                SettingsSectionCard(title = "Appearance", icon = Icons.Default.Palette) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                            ) { Text(mode.label) }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider()
                        SettingsSwitchRow(
                            title = "Material You Dynamic Color",
                            subtitle = "Adapt colors from your wallpaper (Android 12+)",
                            checked = settings.dynamicColorEnabled,
                            onCheckedChange = onSetDynamicColorEnabled,
                            tag = "setting_dynamic_color_toggle",
                        )
                    }
                }
            }

            // 6. Privacy Proof Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_proof_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Verifiable Zero-Cloud Guarantee", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (!hasInternetPermission) {
                                        "Network Permission: None (Verified)"
                                    } else {
                                        "Network Permission Detected"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Text(
                            text = "PantryVault declares zero network permissions in AndroidManifest.xml. No accounts, no telemetry, no remote barcode APIs — your kitchen inventory stays exclusively on your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val state = rememberTimePickerState(
            initialHour = settings.alertHour,
            initialMinute = settings.alertMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Daily Expiration Alert Time") },
            text = { TimePicker(state = state) },
            confirmButton = {
                Button(
                    onClick = {
                        onSetAlertTime(state.hour, state.minute)
                        showTimePicker = false
                    },
                ) { Text("Save Time") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } },
        )
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = onDismissRestore,
            title = { Text("Choose Restore Mode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backup file validated cleanly (Schema v1). How would you like to import it?")
                    Text(
                        "• Merge: Keeps your current pantry stock and adds missing barcodes, products, tags, and recipes.\n• Replace All: Wipes current data for a clean phone restore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmRestore(RestoreMode.MERGE) },
                    modifier = Modifier.testTag("restore_merge_button"),
                ) { Text("Merge Safely") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onDismissRestore) { Text("Cancel") }
                    TextButton(
                        onClick = { onConfirmRestore(RestoreMode.REPLACE_ALL) },
                        modifier = Modifier.testTag("restore_replace_all_button"),
                    ) { Text("Replace All") }
                }
            },
        )
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.padding(horizontal = 4.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}
