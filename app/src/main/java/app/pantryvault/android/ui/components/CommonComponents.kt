package app.pantryvault.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.pantryvault.android.data.model.StandardUnits
import app.pantryvault.android.data.model.StorageLocation
import app.pantryvault.android.data.model.TagEntity
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.domain.FreshnessInfo
import app.pantryvault.android.domain.FreshnessLevel
import app.pantryvault.android.ui.theme.LocalFreshnessColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

fun StorageLocation.icon(): ImageVector = when (this) {
    StorageLocation.FRIDGE -> Icons.Default.Kitchen
    StorageLocation.FREEZER -> Icons.Default.AcUnit
    StorageLocation.PANTRY -> Icons.Default.Inventory2
}

@Composable
fun FreshnessBadge(
    freshness: FreshnessInfo,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFreshnessColors.current
    val (bg, fg, icon) = when (freshness.level) {
        FreshnessLevel.EXPIRED -> Triple(palette.expiredBg, palette.expiredFg, Icons.Default.WarningAmber)
        FreshnessLevel.CRITICAL -> Triple(palette.criticalBg, palette.criticalFg, Icons.Default.ErrorOutline)
        FreshnessLevel.EXPIRING_SOON -> Triple(palette.soonBg, palette.soonFg, Icons.Default.Schedule)
        FreshnessLevel.FRESH -> Triple(palette.freshBg, palette.freshFg, Icons.Default.Verified)
        FreshnessLevel.LONG_TERM -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.CalendarMonth,
        )
        FreshnessLevel.NO_EXPIRY -> Triple(
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.Inventory2,
        )
    }

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.75.dp, fg.copy(alpha = 0.25f)),
        modifier = modifier.semantics { contentDescription = freshness.accessibleDescription },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = freshness.badgeText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExpirationDateSelector(
    selectedEpochDay: Long?,
    onSelectedEpochDayChange: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    var showDatePicker by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Expiration Date",
                style = MaterialTheme.typography.labelLarge,
            )
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.testTag("pick_calendar_date_button"),
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(FreshnessCalculator.formatEpochDay(selectedEpochDay))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val quickOffsets = listOf(
            "+3d" to today.plusDays(3).toEpochDay(),
            "+7d" to today.plusDays(7).toEpochDay(),
            "+14d" to today.plusDays(14).toEpochDay(),
            "+1m" to today.plusMonths(1).toEpochDay(),
            "+6m" to today.plusMonths(6).toEpochDay(),
            "No Expiry" to null,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            quickOffsets.forEach { (label, epochDay) ->
                FilterChip(
                    selected = selectedEpochDay == epochDay,
                    onClick = { onSelectedEpochDayChange(epochDay) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("quick_expiry_${label.lowercase().replace(" ", "_")}"),
                )
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = (selectedEpochDay ?: today.plusDays(7).toEpochDay()) * 86_400_000L
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            val localDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onSelectedEpochDayChange(localDate.toEpochDay())
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Set Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuantityAndUnitRow(
    quantityText: String,
    onQuantityTextChange: (String) -> Unit,
    selectedUnit: String,
    onUnitChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val numeric = quantityText.toDoubleOrNull() ?: 1.0
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Quantity & Unit",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilledTonalIconButton(
                onClick = {
                    val next = (numeric - 1.0).coerceAtLeast(0.5)
                    onQuantityTextChange(if (next % 1.0 == 0.0) next.toLong().toString() else next.toString())
                },
                modifier = Modifier.size(48.dp).testTag("qty_decrement_button"),
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
            }

            OutlinedTextField(
                value = quantityText,
                onValueChange = { input ->
                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                        onQuantityTextChange(input)
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text("Qty") },
                modifier = Modifier.weight(1f).testTag("qty_input_field"),
            )

            FilledTonalIconButton(
                onClick = {
                    val next = numeric + 1.0
                    onQuantityTextChange(if (next % 1.0 == 0.0) next.toLong().toString() else next.toString())
                },
                modifier = Modifier.size(48.dp).testTag("qty_increment_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase quantity")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StandardUnits.ALL.forEach { unit ->
                FilterChip(
                    selected = selectedUnit == unit,
                    onClick = { onUnitChange(unit) },
                    label = { Text(unit) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagSelectorSection(
    allTags: List<TagEntity>,
    selectedTagIds: List<Long>,
    onToggleTag: (Long) -> Unit,
    onCreateAndSelectTag: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tagQuery by remember { mutableStateOf("") }
    val selectedSet = remember(selectedTagIds) { selectedTagIds.toSet() }
    val selectedTags = remember(allTags, selectedSet) { allTags.filter { selectedSet.contains(it.id) } }

    val suggestions = remember(allTags, selectedSet, tagQuery) {
        val q = tagQuery.trim().lowercase()
        if (q.isEmpty()) {
            allTags.filter { !selectedSet.contains(it.id) }.take(8)
        } else {
            allTags.filter {
                !selectedSet.contains(it.id) &&
                    (it.displayName.lowercase().contains(q) || it.name.lowercase().contains(q))
            }.take(8)
        }
    }

    val exactExists = remember(allTags, tagQuery) {
        val q = tagQuery.trim().lowercase()
        q.isNotEmpty() && allTags.any { it.name == q || it.displayName.lowercase() == q }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Ingredient Tags (for Recipe Matching)",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.height(6.dp))

        if (selectedTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                selectedTags.forEach { tag ->
                    InputChip(
                        selected = true,
                        onClick = { onToggleTag(tag.id) },
                        label = { Text(tag.displayName) },
                        leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove tag", modifier = Modifier.size(16.dp)) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        OutlinedTextField(
            value = tagQuery,
            onValueChange = { tagQuery = it },
            placeholder = { Text("Search or add tag (e.g. spinach, milk)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    val trimmed = tagQuery.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreateAndSelectTag(trimmed)
                        tagQuery = ""
                    }
                },
            ),
            modifier = Modifier.fillMaxWidth().testTag("tag_search_input"),
        )

        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (tagQuery.trim().isNotEmpty() && !exactExists) {
                AssistChip(
                    onClick = {
                        onCreateAndSelectTag(tagQuery.trim())
                        tagQuery = ""
                    },
                    label = { Text("Create \"${tagQuery.trim()}\"") },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("create_inline_tag_chip"),
                )
            }
            suggestions.forEach { tag ->
                AssistChip(
                    onClick = {
                        onToggleTag(tag.id)
                        tagQuery = ""
                    },
                    label = { Text(tag.displayName) },
                )
            }
        }
    }
}
