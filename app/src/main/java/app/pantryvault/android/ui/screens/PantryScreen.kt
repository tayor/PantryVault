package app.pantryvault.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.InventorySortMode
import app.pantryvault.android.data.model.StorageLocation
import app.pantryvault.android.data.model.TagEntity
import app.pantryvault.android.data.prefs.AppSettings
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.ui.components.FreshnessBadge
import app.pantryvault.android.ui.components.icon
import app.pantryvault.android.ui.viewmodel.PantryFilterState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryScreen(
    allActiveBatches: List<BatchWithProduct>,
    filteredBatches: List<BatchWithProduct>,
    filterState: PantryFilterState,
    settings: AppSettings,
    onSelectLocation: (StorageLocation?) -> Unit,
    onSetExpiringOnly: (Boolean) -> Unit,
    onSetSortMode: (InventorySortMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleBatchSelection: (Long) -> Unit,
    onClearSelection: () -> Unit,
    onBulkConsume: () -> Unit,
    onBulkDiscard: () -> Unit,
    onBulkMove: (StorageLocation) -> Unit,
    onSwipeConsume: (BatchWithProduct) -> Unit,
    onSwipeDiscard: (BatchWithProduct) -> Unit,
    onOpenBatchDetail: (BatchWithProduct) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenManualAdd: () -> Unit,
    onOpenCookRescue: () -> Unit,
    onDismissNotificationBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val today = remember { FreshnessCalculator.todayEpochDay() }
    var showSearchBar by remember { mutableStateOf(filterState.searchQuery.isNotEmpty()) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showBulkMoveMenu by remember { mutableStateOf(false) }
    val expandedProducts = remember { mutableStateMapOf<Long, Boolean>() }

    val expiringWithin3DaysCount = remember(allActiveBatches, today) {
        allActiveBatches.count { bwp ->
            val exp = bwp.batch.expirationEpochDay ?: return@count false
            exp <= today + 3L
        }
    }
    val overdueCount = remember(allActiveBatches, today) {
        allActiveBatches.count { bwp ->
            val exp = bwp.batch.expirationEpochDay ?: return@count false
            exp < today
        }
    }
    val hasAnyExpiringItem = remember(allActiveBatches) {
        allActiveBatches.any { it.batch.expirationEpochDay != null }
    }

    var notificationPermissionGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            },
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationPermissionGranted = granted
        onDismissNotificationBanner()
    }

    val isMultiSelect = filterState.selectedBatchIds.isNotEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isMultiSelect) {
                TopAppBar(
                    title = { Text("${filterState.selectedBatchIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = onBulkConsume, modifier = Modifier.testTag("bulk_consume_button")) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Consume selected")
                        }
                        Box {
                            IconButton(onClick = { showBulkMoveMenu = true }, modifier = Modifier.testTag("bulk_move_button")) {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Move selected")
                            }
                            DropdownMenu(expanded = showBulkMoveMenu, onDismissRequest = { showBulkMoveMenu = false }) {
                                StorageLocation.entries.forEach { loc ->
                                    DropdownMenuItem(
                                        text = { Text("Move to ${loc.label}") },
                                        leadingIcon = { Icon(loc.icon(), contentDescription = null) },
                                        onClick = {
                                            showBulkMoveMenu = false
                                            onBulkMove(loc)
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onBulkDiscard, modifier = Modifier.testTag("bulk_discard_button")) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Discard selected")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "PantryVault",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${allActiveBatches.size} active batch${if (allActiveBatches.size == 1) "" else "es"} • Offline Vault",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) onSearchQueryChange("")
                            },
                            modifier = Modifier.testTag("pantry_search_toggle"),
                        ) {
                            Icon(
                                imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search pantry",
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.testTag("pantry_sort_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort inventory")
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                InventorySortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.label) },
                                        trailingIcon = {
                                            if (filterState.sortMode == mode) {
                                                Icon(Icons.Default.Check, contentDescription = null)
                                            }
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSetSortMode(mode)
                                        },
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            }

            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search name, brand, tag, or shelf...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filterState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("pantry_search_input"),
                )
            }

            // Location Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = filterState.location == null && !filterState.expiringOnly,
                        onClick = {
                            onSelectLocation(null)
                            onSetExpiringOnly(false)
                        },
                        label = { Text("All (${allActiveBatches.size})") },
                        modifier = Modifier.testTag("filter_loc_all"),
                    )
                }
                items(StorageLocation.entries) { loc ->
                    val count = allActiveBatches.count { it.storageLocation == loc }
                    FilterChip(
                        selected = filterState.location == loc,
                        onClick = {
                            onSelectLocation(if (filterState.location == loc) null else loc)
                        },
                        leadingIcon = { Icon(loc.icon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("${loc.label} ($count)") },
                        modifier = Modifier.testTag("filter_loc_${loc.name.lowercase()}"),
                    )
                }
                if (expiringWithin3DaysCount > 0) {
                    item {
                        FilterChip(
                            selected = filterState.expiringOnly,
                            onClick = { onSetExpiringOnly(!filterState.expiringOnly) },
                            leadingIcon = { Icon(Icons.Default.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Expiring ($expiringWithin3DaysCount)") },
                            modifier = Modifier.testTag("filter_expiring_only"),
                        )
                    }
                }
            }

            if (allActiveBatches.isEmpty()) {
                PantryEmptyState(
                    onOpenScanner = onOpenScanner,
                    onOpenManualAdd = onOpenManualAdd,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Modern Freshness Overview Hero Card
                    item(key = "freshness_hero_card") {
                        val freshCount = (allActiveBatches.size - expiringWithin3DaysCount).coerceAtLeast(0)
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f),
                                            ),
                                        ),
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "FRESHNESS PULSE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = if (overdueCount > 0) "$overdueCount expired • $expiringWithin3DaysCount due soon"
                                        else if (expiringWithin3DaysCount > 0) "$expiringWithin3DaysCount due within 3 days"
                                        else "All $freshCount batches looking fresh",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Surface(
                                    color = if (expiringWithin3DaysCount > 0) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(
                                        text = "$freshCount Fresh",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (expiringWithin3DaysCount > 0) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Just-in-time notification opt-in banner (Android 13+) after adding first expiring item
                    if (
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        hasAnyExpiringItem &&
                        !notificationPermissionGranted &&
                        !settings.hasPromptedNotifications
                    ) {
                        item(key = "notif_banner") {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Get daily expiration digests?",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                        Text(
                                            text = "100% local reminders before food spoils.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                        )
                                    }
                                    TextButton(onClick = onDismissNotificationBanner) { Text("Later") }
                                    Button(
                                        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        modifier = Modifier.testTag("enable_notifications_banner_btn"),
                                    ) { Text("Allow") }
                                }
                            }
                        }
                    }

                    // Expiring Soon Hero Summary Banner
                    if (expiringWithin3DaysCount > 0) {
                        item(key = "expiring_hero") {
                            ExpiringHeroBanner(
                                expiringCount = expiringWithin3DaysCount,
                                overdueCount = overdueCount,
                                isFilteringExpiring = filterState.expiringOnly,
                                onToggleFilter = { onSetExpiringOnly(!filterState.expiringOnly) },
                                onCookRescue = onOpenCookRescue,
                            )
                        }
                    }

                    if (filteredBatches.isEmpty()) {
                        item(key = "no_filter_matches") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("No matching batches", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Try clearing your search or switching storage filters.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(
                                        onClick = {
                                            onSelectLocation(null)
                                            onSetExpiringOnly(false)
                                            onSearchQueryChange("")
                                        },
                                    ) { Text("Reset Filters") }
                                }
                            }
                        }
                    } else if (filterState.sortMode == InventorySortMode.GROUPED_BY_PRODUCT) {
                        val grouped = filteredBatches.groupBy { it.product.id }
                        items(grouped.entries.toList(), key = { "group_${it.key}" }) { (productId, batches) ->
                            val isExpanded = expandedProducts[productId] ?: false
                            GroupedProductBatchCard(
                                batches = batches,
                                isExpanded = isExpanded,
                                onToggleExpand = { expandedProducts[productId] = !isExpanded },
                                onClickBatch = onOpenBatchDetail,
                            )
                        }
                    } else {
                        items(filteredBatches, key = { it.batch.id }) { bwp ->
                            val isSelected = filterState.selectedBatchIds.contains(bwp.batch.id)
                            SwipeableBatchCard(
                                bwp = bwp,
                                isSelected = isSelected,
                                isMultiSelectMode = isMultiSelect,
                                onConsume = { onSwipeConsume(bwp) },
                                onDiscard = { onSwipeDiscard(bwp) },
                                onClick = {
                                    if (isMultiSelect) onToggleBatchSelection(bwp.batch.id)
                                    else onOpenBatchDetail(bwp)
                                },
                                onLongClick = { onToggleBatchSelection(bwp.batch.id) },
                            )
                        }
                    }
                }
            }
        }

        // Dual Action FABs: Small Manual Add + Prominent Primary Scan FAB
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallFloatingActionButton(
                onClick = onOpenManualAdd,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.testTag("pantry_manual_add_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add item manually")
            }
            ExtendedFloatingActionButton(
                onClick = onOpenScanner,
                icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                text = { Text("Scan") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("pantry_scan_fab"),
            )
        }
    }
}

@Composable
private fun ExpiringHeroBanner(
    expiringCount: Int,
    overdueCount: Int,
    isFilteringExpiring: Boolean,
    onToggleFilter: () -> Unit,
    onCookRescue: () -> Unit,
) {
    val brush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.secondaryContainer,
        ),
    )
    Surface(
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier
                .background(brush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$expiringCount batch${if (expiringCount == 1) "" else "es"} expiring within 3 days",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = if (overdueCount > 0) {
                            "$overdueCount overdue — check and rescue before waste"
                        } else {
                            "Prioritized first by FEFO (First-Expired, First-Out)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onToggleFilter,
                    modifier = Modifier.testTag("hero_filter_expiring_button"),
                ) {
                    Text(if (isFilteringExpiring) "Show All Stock" else "View Expiring")
                }
                Button(
                    onClick = onCookRescue,
                    modifier = Modifier.testTag("hero_cook_rescue_button"),
                ) {
                    Icon(Icons.Default.RestaurantMenu, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rescue Recipes")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SwipeableBatchCard(
    bwp: BatchWithProduct,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    onConsume: () -> Unit,
    onDiscard: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onConsume()
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onDiscard()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !isMultiSelectMode,
        enableDismissFromEndToStart = !isMultiSelectMode,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            }
            val align = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = align,
            ) {
                if (dir == SwipeToDismissBoxValue.StartToEnd) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Consume", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Discard", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        },
    ) {
        BatchCardContent(
            bwp = bwp,
            isSelected = isSelected,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BatchCardContent(
    bwp: BatchWithProduct,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val freshness = remember(bwp.batch.expirationEpochDay) {
        FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay)
    }
    val qtyText = remember(bwp.batch.quantityRemaining, bwp.batch.unit) {
        FreshnessCalculator.formatQuantity(bwp.batch.quantityRemaining, bwp.batch.unit)
    }
    val ratio = if (bwp.batch.initialQuantity > 0.0) {
        (bwp.batch.quantityRemaining / bwp.batch.initialQuantity).toFloat().coerceIn(0f, 1f)
    } else {
        1f
    }

    val a11y = "${bwp.product.name}, ${bwp.storageLocation.label}, $qtyText remaining, ${freshness.accessibleDescription}"

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = a11y }
            .testTag("batch_card_${bwp.batch.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.Check else bwp.storageLocation.icon(),
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bwp.product.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = buildString {
                            append(bwp.storageLocation.label)
                            if (!bwp.batch.subLocation.isNullOrBlank()) append(" • ${bwp.batch.subLocation}")
                            append(" • $qtyText")
                            if (bwp.batch.openedEpochDay != null) append(" • Opened")
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FreshnessBadge(freshness)
            }

            if (ratio < 0.99f) {
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }

            if (bwp.tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bwp.tags.take(3).forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = tag.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedProductBatchCard(
    batches: List<BatchWithProduct>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onClickBatch: (BatchWithProduct) -> Unit,
) {
    val first = batches.first()
    val earliest = remember(batches) {
        batches.minByOrNull { it.batch.expirationEpochDay ?: Long.MAX_VALUE } ?: first
    }
    val earliestFreshness = FreshnessCalculator.evaluate(earliest.batch.expirationEpochDay)
    val totalQty = batches.sumOf { it.batch.quantityRemaining }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(first.product.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${batches.size} batch${if (batches.size == 1) "" else "es"} • Total ${FreshnessCalculator.formatQuantity(totalQty, first.batch.unit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FreshnessBadge(earliestFreshness)
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse batches" else "Expand batches",
                    )
                }
            }
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    batches.forEach { bwp ->
                        Surface(
                            onClick = { onClickBatch(bwp) },
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "${bwp.storageLocation.label} • ${FreshnessCalculator.formatQuantity(bwp.batch.quantityRemaining, bwp.batch.unit)}",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "Added ${FreshnessCalculator.formatEpochDay(bwp.batch.addedEpochDay)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FreshnessBadge(FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PantryEmptyState(
    onOpenScanner: () -> Unit,
    onOpenManualAdd: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.size(88.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Your Zero-Cloud Pantry Vault",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Track fridge, freezer, and pantry batches offline with FEFO freshness alerts, your personal barcode dictionary, and rescue recipes.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onOpenScanner,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("empty_scan_first_item_button"),
        ) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Scan First Item")
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenManualAdd,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("empty_add_manually_button"),
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Manually")
        }
    }
}
