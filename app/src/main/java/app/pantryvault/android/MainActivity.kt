package app.pantryvault.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.RecipeFilterMode
import app.pantryvault.android.data.model.ThemeMode
import app.pantryvault.android.scanner.ScanMode
import app.pantryvault.android.scanner.ScannerScreen
import app.pantryvault.android.ui.screens.AddBatchSheet
import app.pantryvault.android.ui.screens.BatchActionDetailSheet
import app.pantryvault.android.ui.screens.DictionaryScreen
import app.pantryvault.android.ui.screens.PantryScreen
import app.pantryvault.android.ui.screens.QuickConsumeScanSheet
import app.pantryvault.android.ui.screens.RecipesScreen
import app.pantryvault.android.ui.screens.SettingsScreen
import app.pantryvault.android.ui.theme.PantryVaultTheme
import app.pantryvault.android.ui.viewmodel.PantryVaultViewModel
import app.pantryvault.android.ui.viewmodel.ScannerSheetState
import app.pantryvault.android.ui.viewmodel.UiMessage

const val ROUTE_PANTRY = "pantry"
const val ROUTE_COOK = "cook"
const val ROUTE_DICTIONARY = "dictionary"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_SCANNER = "scanner"

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val topDestinations = listOf(
    TopLevelDestination(ROUTE_PANTRY, "Pantry", Icons.Filled.Kitchen, Icons.Outlined.Kitchen),
    TopLevelDestination(ROUTE_COOK, "Cook", Icons.Filled.RestaurantMenu, Icons.Outlined.RestaurantMenu),
    TopLevelDestination(ROUTE_DICTIONARY, "Catalog", Icons.Filled.Book, Icons.Outlined.Book),
    TopLevelDestination(ROUTE_SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {

    private var deepLinkTrigger by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkTrigger = intent?.getStringExtra(EXTRA_START_DESTINATION)

        setContent {
            val viewModel: PantryVaultViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            PantryVaultTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColorEnabled,
            ) {
                PantryVaultRoot(
                    viewModel = viewModel,
                    pendingDeepLink = deepLinkTrigger,
                    onConsumeDeepLink = { deepLinkTrigger = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkTrigger = intent.getStringExtra(EXTRA_START_DESTINATION)
    }

    companion object {
        const val EXTRA_START_DESTINATION = "extra_start_destination"
        const val DEST_SCAN = "dest_scan"
        const val DEST_COOK_RESCUE = "dest_cook_rescue"
        const val DEST_EXPIRING = "dest_expiring"
    }
}

@Composable
private fun PantryVaultRoot(
    viewModel: PantryVaultViewModel,
    pendingDeepLink: String?,
    onConsumeDeepLink: () -> Unit,
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeBatches by viewModel.activeBatches.collectAsStateWithLifecycle()
    val filteredBatches by viewModel.filteredBatches.collectAsStateWithLifecycle()
    val pantryFilter by viewModel.pantryFilter.collectAsStateWithLifecycle()
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val tagAliases by viewModel.tagAliases.collectAsStateWithLifecycle()
    val scoredRecipes by viewModel.scoredRecipes.collectAsStateWithLifecycle()
    val recipeUiState by viewModel.recipeUiState.collectAsStateWithLifecycle()
    val wasteStats by viewModel.wasteStats.collectAsStateWithLifecycle()
    val scanMode by viewModel.scanMode.collectAsStateWithLifecycle()
    val scannerSheetState by viewModel.scannerSheetState.collectAsStateWithLifecycle()
    val pendingRestoreJson by viewModel.pendingRestoreJson.collectAsStateWithLifecycle()

    var showManualAddSheet by remember { mutableStateOf(false) }
    var selectedBatchForDetail by remember { mutableStateOf<BatchWithProduct?>(null) }

    // Collect one-shot UI snackbar & Undo messages
    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            when (msg) {
                is UiMessage.Info -> {
                    snackbarHostState.showSnackbar(
                        message = msg.text,
                        duration = SnackbarDuration.Short,
                    )
                }
                is UiMessage.UndoBatch -> {
                    val result = snackbarHostState.showSnackbar(
                        message = msg.text,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoBatchChange(msg.snapshot)
                    }
                }
            }
        }
    }

    // Handle deep links from Glance Widget & Expiration Notifications
    LaunchedEffect(pendingDeepLink) {
        when (pendingDeepLink) {
            MainActivity.DEST_SCAN -> {
                navController.navigate(ROUTE_SCANNER)
                onConsumeDeepLink()
            }
            MainActivity.DEST_COOK_RESCUE -> {
                viewModel.setRecipeSubTab(0)
                viewModel.setRecipeFilterMode(RecipeFilterMode.RESCUE_EXPIRING)
                navController.navigate(ROUTE_COOK) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
                onConsumeDeepLink()
            }
            MainActivity.DEST_EXPIRING -> {
                viewModel.selectLocation(null)
                viewModel.setExpiringOnly(true)
                navController.navigate(ROUTE_PANTRY) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
                onConsumeDeepLink()
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_PANTRY
    val isScannerOpen = currentRoute == ROUTE_SCANNER

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && !isScannerOpen) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    topDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label) },
                            modifier = Modifier.testTag("nav_rail_${dest.route}"),
                        )
                    }
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useNavRail && !isScannerOpen) {
                        Column {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                tonalElevation = 0.dp,
                            ) {
                                topDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        modifier = Modifier.testTag("nav_bar_${dest.route}"),
                                    )
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_PANTRY,
                    ) {
                        composable(ROUTE_PANTRY) {
                            PantryScreen(
                                allActiveBatches = activeBatches,
                                filteredBatches = filteredBatches,
                                filterState = pantryFilter,
                                settings = settings,
                                onSelectLocation = viewModel::selectLocation,
                                onSetExpiringOnly = viewModel::setExpiringOnly,
                                onSetSortMode = viewModel::setSortMode,
                                onSearchQueryChange = viewModel::setPantrySearchQuery,
                                onToggleBatchSelection = viewModel::toggleBatchSelection,
                                onClearSelection = viewModel::clearBatchSelection,
                                onBulkConsume = viewModel::bulkConsumeSelected,
                                onBulkDiscard = viewModel::bulkDiscardSelected,
                                onBulkMove = viewModel::bulkMoveSelected,
                                onSwipeConsume = viewModel::consumeBatchAll,
                                onSwipeDiscard = viewModel::discardBatch,
                                onOpenBatchDetail = { selectedBatchForDetail = it },
                                onOpenScanner = { navController.navigate(ROUTE_SCANNER) },
                                onOpenManualAdd = { showManualAddSheet = true },
                                onOpenCookRescue = {
                                    viewModel.setRecipeSubTab(0)
                                    viewModel.setRecipeFilterMode(RecipeFilterMode.RESCUE_EXPIRING)
                                    navigateTopLevel(ROUTE_COOK)
                                },
                                onDismissNotificationBanner = viewModel::markNotificationsPrompted,
                            )
                        }

                        composable(ROUTE_COOK) {
                            RecipesScreen(
                                uiState = recipeUiState,
                                scoredRecipes = scoredRecipes,
                                activeBatches = activeBatches,
                                allTags = allTags,
                                tagAliases = tagAliases,
                                onSelectSubTab = viewModel::setRecipeSubTab,
                                onSelectFilterMode = viewModel::setRecipeFilterMode,
                                onClearTagFilter = { viewModel.filterRecipesByTag(null, null) },
                                onSearchQueryChange = viewModel::setRecipeSearchQuery,
                                onCreateTag = { name -> viewModel.createOrGetTag(name) },
                                onSaveRecipe = viewModel::saveRecipe,
                                onToggleFavorite = viewModel::toggleRecipeFavorite,
                                onDeleteRecipe = viewModel::deleteRecipe,
                                onDeductCookedBatches = viewModel::deductCookedBatches,
                            )
                        }

                        composable(ROUTE_DICTIONARY) {
                            DictionaryScreen(
                                products = allProducts,
                                tags = allTags,
                                onUpdateProduct = viewModel::updateProduct,
                                onLinkBarcode = viewModel::linkBarcodeToProduct,
                                onDeleteBarcode = viewModel::deleteBarcode,
                                onCountActiveBatches = viewModel::countActiveBatchesForProduct,
                                onDeleteProduct = viewModel::deleteProduct,
                                onCreateTag = viewModel::createOrGetTag,
                                onDeleteTag = viewModel::deleteTag,
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                stats = wasteStats,
                                pendingRestoreJson = pendingRestoreJson,
                                onSetAlertLeadDays = viewModel::setAlertLeadDays,
                                onSetAlertTime = viewModel::setAlertTime,
                                onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                                onSetUrgentTodayEnabled = viewModel::setUrgentTodayEnabled,
                                onSetRapidUnpackMode = viewModel::setRapidUnpackMode,
                                onSetScanBeepEnabled = viewModel::setScanBeepEnabled,
                                onSetStrictStaplesMode = viewModel::setStrictStaplesMode,
                                onSetIncludeRecentlyExpired = viewModel::setIncludeRecentlyExpiredInRecipes,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetDynamicColorEnabled = viewModel::setDynamicColorEnabled,
                                onTestAlertCheck = viewModel::triggerImmediateAlertCheck,
                                onExportToUri = viewModel::exportBackupToUri,
                                onStageImportFromUri = viewModel::stageImportFromUri,
                                onConfirmRestore = viewModel::confirmRestore,
                                onDismissRestore = viewModel::dismissPendingRestore,
                            )
                        }

                        composable(ROUTE_SCANNER) {
                            BackHandler {
                                viewModel.dismissScannerSheet()
                                navController.popBackStack()
                            }
                            ScannerScreen(
                                isPaused = scannerSheetState !is ScannerSheetState.Hidden,
                                rapidUnpackMode = settings.rapidUnpackMode,
                                scanBeepEnabled = settings.scanBeepEnabled,
                                scanMode = scanMode,
                                onScanModeChange = viewModel::setScanMode,
                                onToggleRapidMode = { viewModel.setRapidUnpackMode(!settings.rapidUnpackMode) },
                                onBarcodeDetected = viewModel::onBarcodeDecoded,
                                onAddManualWithoutBarcode = {
                                    navController.popBackStack()
                                    showManualAddSheet = true
                                },
                                onClose = {
                                    viewModel.dismissScannerSheet()
                                    navController.popBackStack()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // Manual Add Batch Sheet
    if (showManualAddSheet) {
        AddBatchSheet(
            allProducts = allProducts,
            allTags = allTags,
            onCreateTag = { name -> viewModel.createOrGetTag(name) },
            onSaveNewProductBatch = viewModel::addBatchForNewProduct,
            onSaveExistingProductBatch = viewModel::addBatchForExistingProduct,
            onDismiss = { showManualAddSheet = false },
        )
    }

    // Batch Action Detail Sheet
    selectedBatchForDetail?.let { bwp ->
        BatchActionDetailSheet(
            batchWithProduct = bwp,
            onConsumeAll = { viewModel.consumeBatchAll(bwp) },
            onConsumePartial = { amt -> viewModel.consumeBatchPartial(bwp, amt) },
            onDiscard = { viewModel.discardBatch(bwp) },
            onMarkOpened = { newExp -> viewModel.markBatchOpened(bwp.batch.id, newExp) },
            onMoveLocation = { target, newExp, dateType ->
                viewModel.moveBatchLocation(bwp.batch.id, target, newExp, dateType)
            },
            onSplitBatch = { qty, targetLoc, targetExp ->
                viewModel.splitBatch(bwp.batch.id, qty, targetLoc, targetExp)
            },
            onFindRecipesByTag = { tag ->
                viewModel.filterRecipesByTag(tag.id, tag.displayName)
                navigateTopLevel(ROUTE_COOK)
            },
            onDismiss = { selectedBatchForDetail = null },
        )
    }

    // Scanner Result Sheets (Known Add / Unknown New Product / Quick Consume)
    when (val sheet = scannerSheetState) {
        ScannerSheetState.Hidden -> Unit
        is ScannerSheetState.KnownAdd -> {
            AddBatchSheet(
                allProducts = allProducts,
                allTags = allTags,
                initialBarcode = sheet.lookup.barcodeValue,
                initialBarcodeFormat = sheet.format,
                knownProduct = sheet.lookup.product,
                onCreateTag = { name -> viewModel.createOrGetTag(name) },
                onSaveNewProductBatch = { name, brand, loc, sub, qty, unit, exp, dt, rem, bc, fmt, tags, notes ->
                    viewModel.addBatchForNewProduct(name, brand, loc, sub, qty, unit, exp, dt, rem, bc, fmt, tags, notes)
                    if (!settings.rapidUnpackMode && isScannerOpen) navController.popBackStack()
                },
                onSaveExistingProductBatch = { pid, pname, loc, sub, qty, unit, exp, dt, notes, linkBc, linkFmt ->
                    viewModel.addBatchForExistingProduct(pid, pname, loc, sub, qty, unit, exp, dt, notes, linkBc, linkFmt)
                    if (!settings.rapidUnpackMode && isScannerOpen) navController.popBackStack()
                },
                onDismiss = viewModel::dismissScannerSheet,
            )
        }
        is ScannerSheetState.UnknownAdd -> {
            AddBatchSheet(
                allProducts = allProducts,
                allTags = allTags,
                initialBarcode = sheet.barcodeValue,
                initialBarcodeFormat = sheet.format,
                knownProduct = null,
                onCreateTag = { name -> viewModel.createOrGetTag(name) },
                onSaveNewProductBatch = { name, brand, loc, sub, qty, unit, exp, dt, rem, bc, fmt, tags, notes ->
                    viewModel.addBatchForNewProduct(name, brand, loc, sub, qty, unit, exp, dt, rem, bc, fmt, tags, notes)
                    if (!settings.rapidUnpackMode && isScannerOpen) navController.popBackStack()
                },
                onSaveExistingProductBatch = { pid, pname, loc, sub, qty, unit, exp, dt, notes, linkBc, linkFmt ->
                    viewModel.addBatchForExistingProduct(pid, pname, loc, sub, qty, unit, exp, dt, notes, linkBc, linkFmt)
                    if (!settings.rapidUnpackMode && isScannerOpen) navController.popBackStack()
                },
                onDismiss = viewModel::dismissScannerSheet,
            )
        }
        is ScannerSheetState.QuickConsume -> {
            QuickConsumeScanSheet(
                lookup = sheet.lookup,
                onConsumeOneUnit = { batchId, name ->
                    viewModel.quickConsumeUnit(batchId, name)
                    if (!settings.rapidUnpackMode && isScannerOpen) navController.popBackStack()
                },
                onFinishBatch = { batchId, name ->
                    viewModel.quickFinishBatch(batchId, name)
                    if (!settings.rapidUnpackMode && isScannerOpen) navController.popBackStack()
                },
                onDismiss = viewModel::dismissScannerSheet,
            )
        }
        is ScannerSheetState.UnknownConsume -> {
            AlertDialog(
                onDismissRequest = viewModel::dismissScannerSheet,
                title = { Text("Barcode Not in Dictionary") },
                text = {
                    Text("Barcode ${sheet.barcodeValue} hasn't been learned yet. Switch to Add Stock to teach it to your local catalog?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.setScanMode(ScanMode.ADD_STOCK)
                            viewModel.dismissScannerSheet()
                        },
                    ) { Text("Switch to Add Stock") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissScannerSheet) { Text("Keep Scanning") }
                },
            )
        }
    }
}
