package app.pantryvault.android.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pantryvault.android.PantryVaultApp
import app.pantryvault.android.data.backup.BackupException
import app.pantryvault.android.data.backup.BackupExportType
import app.pantryvault.android.data.backup.RestoreMode
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.DateType
import app.pantryvault.android.data.model.InventoryBatchEntity
import app.pantryvault.android.data.model.InventorySortMode
import app.pantryvault.android.data.model.ProductEntity
import app.pantryvault.android.data.model.ProductWithDetails
import app.pantryvault.android.data.model.RecipeEntity
import app.pantryvault.android.data.model.RecipeFilterMode
import app.pantryvault.android.data.model.RecipeIngredientEntity
import app.pantryvault.android.data.model.RecipeWithIngredients
import app.pantryvault.android.data.model.StorageLocation
import app.pantryvault.android.data.model.TagAliasEntity
import app.pantryvault.android.data.model.TagCategory
import app.pantryvault.android.data.model.TagEntity
import app.pantryvault.android.data.model.ThemeMode
import app.pantryvault.android.data.model.WasteStats
import app.pantryvault.android.data.prefs.AppSettings
import app.pantryvault.android.domain.BarcodeLookupResult
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.domain.RecipeMatcher
import app.pantryvault.android.domain.ScoredRecipe
import app.pantryvault.android.scanner.DecodedBarcode
import app.pantryvault.android.scanner.ScanMode
import app.pantryvault.android.worker.ExpirationAlertWorker
import app.pantryvault.android.worker.WorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

sealed interface UiMessage {
    data class Info(val text: String) : UiMessage
    data class UndoBatch(val text: String, val snapshot: InventoryBatchEntity) : UiMessage
}

sealed interface ScannerSheetState {
    data object Hidden : ScannerSheetState
    data class KnownAdd(val lookup: BarcodeLookupResult, val format: String) : ScannerSheetState
    data class UnknownAdd(val barcodeValue: String, val format: String) : ScannerSheetState
    data class QuickConsume(val lookup: BarcodeLookupResult) : ScannerSheetState
    data class UnknownConsume(val barcodeValue: String) : ScannerSheetState
}

data class PantryFilterState(
    val location: StorageLocation? = null,
    val expiringOnly: Boolean = false,
    val sortMode: InventorySortMode = InventorySortMode.EXPIRING_SOONEST,
    val searchQuery: String = "",
    val selectedBatchIds: Set<Long> = emptySet(),
)

data class RecipeUiState(
    val selectedSubTab: Int = 0, // 0 = Suggested, 1 = My Recipes
    val filterMode: RecipeFilterMode = RecipeFilterMode.RESCUE_EXPIRING,
    val filterTagId: Long? = null,
    val filterTagName: String? = null,
    val searchQuery: String = "",
)

class PantryVaultViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PantryVaultApp
    private val repository = app.repository
    private val settingsStore = app.settingsDataStore
    private val backupManager = app.backupManager

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val activeBatches: StateFlow<List<BatchWithProduct>> = repository.activeBatchesFefo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProducts: StateFlow<List<ProductWithDetails>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<TagEntity>> = repository.allTags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecipes: StateFlow<List<RecipeWithIngredients>> = repository.allRecipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wasteStats: StateFlow<WasteStats> = repository.observeWasteStats()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            WasteStats(0, 0, 0, 0, 0),
        )

    private val _tagAliases = MutableStateFlow<List<TagAliasEntity>>(emptyList())
    val tagAliases: StateFlow<List<TagAliasEntity>> = _tagAliases.asStateFlow()

    private val _pantryFilter = MutableStateFlow(PantryFilterState())
    val pantryFilter: StateFlow<PantryFilterState> = _pantryFilter.asStateFlow()

    private val _recipeUiState = MutableStateFlow(RecipeUiState())
    val recipeUiState: StateFlow<RecipeUiState> = _recipeUiState.asStateFlow()

    private val _scanMode = MutableStateFlow(ScanMode.ADD_STOCK)
    val scanMode: StateFlow<ScanMode> = _scanMode.asStateFlow()

    private val _scannerSheetState = MutableStateFlow<ScannerSheetState>(ScannerSheetState.Hidden)
    val scannerSheetState: StateFlow<ScannerSheetState> = _scannerSheetState.asStateFlow()

    private val _pendingRestoreJson = MutableStateFlow<String?>(null)
    val pendingRestoreJson: StateFlow<String?> = _pendingRestoreJson.asStateFlow()

    private val _uiMessages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<UiMessage> = _uiMessages.asSharedFlow()

    val filteredBatches: StateFlow<List<BatchWithProduct>> = combine(
        activeBatches,
        pantryFilter,
        settings,
    ) { batches, filter, prefs ->
        val today = FreshnessCalculator.todayEpochDay()
        val query = filter.searchQuery.trim().lowercase()
        val filtered = batches.filter { bwp ->
            val locMatch = filter.location == null || bwp.storageLocation == filter.location
            val expMatch = if (!filter.expiringOnly) {
                true
            } else {
                val exp = bwp.batch.expirationEpochDay
                exp != null && exp <= today + prefs.alertLeadDays.toLong()
            }
            val queryMatch = query.isEmpty() ||
                bwp.product.name.lowercase().contains(query) ||
                (bwp.product.brand?.lowercase()?.contains(query) == true) ||
                bwp.tags.any { it.displayName.lowercase().contains(query) } ||
                (bwp.batch.subLocation?.lowercase()?.contains(query) == true)
            locMatch && expMatch && queryMatch
        }

        when (filter.sortMode) {
            InventorySortMode.EXPIRING_SOONEST, InventorySortMode.GROUPED_BY_PRODUCT -> filtered.sortedWith(
                compareBy<BatchWithProduct> { it.batch.expirationEpochDay == null }
                    .thenBy { it.batch.expirationEpochDay ?: Long.MAX_VALUE }
                    .thenBy { it.product.name.lowercase() },
            )
            InventorySortMode.RECENTLY_ADDED -> filtered.sortedByDescending { it.batch.id }
            InventorySortMode.ALPHABETICAL -> filtered.sortedBy { it.product.name.lowercase() }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scoredRecipes: StateFlow<List<ScoredRecipe>> = combine(
        allRecipes,
        activeBatches,
        settings,
    ) { recipes, batches, prefs ->
        RecipeMatcher.scoreRecipes(
            recipes = recipes,
            activeBatches = batches,
            strictStaplesMode = prefs.strictStaplesMode,
            includeRecentlyExpired = prefs.includeRecentlyExpiredInRecipes,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            _tagAliases.value = repository.getAllTagAliases()
        }
    }

    // --- Pantry Filters & Multi-Select ---

    fun selectLocation(location: StorageLocation?) {
        _pantryFilter.update { it.copy(location = location) }
    }

    fun setExpiringOnly(enabled: Boolean) {
        _pantryFilter.update { it.copy(expiringOnly = enabled) }
    }

    fun setSortMode(mode: InventorySortMode) {
        _pantryFilter.update { it.copy(sortMode = mode) }
    }

    fun setPantrySearchQuery(query: String) {
        _pantryFilter.update { it.copy(searchQuery = query) }
    }

    fun toggleBatchSelection(batchId: Long) {
        _pantryFilter.update { state ->
            val next = state.selectedBatchIds.toMutableSet()
            if (!next.add(batchId)) next.remove(batchId)
            state.copy(selectedBatchIds = next)
        }
    }

    fun clearBatchSelection() {
        _pantryFilter.update { it.copy(selectedBatchIds = emptySet()) }
    }

    fun bulkConsumeSelected() {
        val ids = _pantryFilter.value.selectedBatchIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.bulkConsume(ids)
            clearBatchSelection()
            _uiMessages.tryEmit(UiMessage.Info("Consumed ${ids.size} batch(es)"))
        }
    }

    fun bulkDiscardSelected() {
        val ids = _pantryFilter.value.selectedBatchIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.bulkDiscard(ids)
            clearBatchSelection()
            _uiMessages.tryEmit(UiMessage.Info("Discarded ${ids.size} batch(es)"))
        }
    }

    fun bulkMoveSelected(target: StorageLocation) {
        val ids = _pantryFilter.value.selectedBatchIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.bulkMove(ids, target)
            clearBatchSelection()
            _uiMessages.tryEmit(UiMessage.Info("Moved ${ids.size} batch(es) to ${target.label}"))
        }
    }

    // --- Batch Operations ---

    fun addBatchForNewProduct(
        name: String,
        brand: String?,
        location: StorageLocation,
        subLocation: String?,
        quantity: Double,
        unit: String,
        expirationEpochDay: Long?,
        dateType: DateType,
        rememberShelfLife: Boolean,
        barcodeValue: String?,
        barcodeFormat: String?,
        tagIds: List<Long>,
        batchNotes: String?,
    ) {
        viewModelScope.launch {
            repository.addBatchForNewProduct(
                name = name,
                brand = brand,
                location = location,
                subLocation = subLocation,
                quantity = quantity,
                unit = unit,
                expirationEpochDay = expirationEpochDay,
                dateType = dateType,
                rememberShelfLife = rememberShelfLife,
                barcodeValue = barcodeValue,
                barcodeFormat = barcodeFormat,
                tagIds = tagIds,
                batchNotes = batchNotes,
            )
            _uiMessages.tryEmit(UiMessage.Info("Added $name to ${location.label}"))
        }
    }

    fun addBatchForExistingProduct(
        productId: Long,
        productName: String,
        location: StorageLocation,
        subLocation: String?,
        quantity: Double,
        unit: String,
        expirationEpochDay: Long?,
        dateType: DateType,
        batchNotes: String?,
        linkNewBarcode: String? = null,
        linkBarcodeFormat: String? = null,
    ) {
        viewModelScope.launch {
            repository.addBatchForExistingProduct(
                productId = productId,
                location = location,
                subLocation = subLocation,
                quantity = quantity,
                unit = unit,
                expirationEpochDay = expirationEpochDay,
                dateType = dateType,
                batchNotes = batchNotes,
                linkNewBarcode = linkNewBarcode,
                linkBarcodeFormat = linkBarcodeFormat,
            )
            _uiMessages.tryEmit(UiMessage.Info("Added batch of $productName"))
        }
    }

    fun consumeBatchAll(bwp: BatchWithProduct) {
        viewModelScope.launch {
            val prev = repository.consumeBatchAll(bwp.batch.id)
            if (prev != null) {
                _uiMessages.tryEmit(UiMessage.UndoBatch("Consumed ${bwp.product.name}", prev))
            }
        }
    }

    fun consumeBatchPartial(bwp: BatchWithProduct, amountUsed: Double) {
        viewModelScope.launch {
            val prev = repository.consumePartial(bwp.batch.id, amountUsed)
            if (prev != null) {
                val formatted = FreshnessCalculator.formatQuantity(amountUsed, bwp.batch.unit)
                _uiMessages.tryEmit(UiMessage.UndoBatch("Used $formatted of ${bwp.product.name}", prev))
            }
        }
    }

    fun discardBatch(bwp: BatchWithProduct) {
        viewModelScope.launch {
            val prev = repository.discardBatch(bwp.batch.id)
            if (prev != null) {
                _uiMessages.tryEmit(UiMessage.UndoBatch("Discarded ${bwp.product.name}", prev))
            }
        }
    }

    fun undoBatchChange(snapshot: InventoryBatchEntity) {
        viewModelScope.launch {
            repository.restoreBatchSnapshot(snapshot)
            _uiMessages.tryEmit(UiMessage.Info("Restored batch"))
        }
    }

    fun markBatchOpened(batchId: Long, newExpirationEpochDay: Long?) {
        viewModelScope.launch {
            repository.markBatchOpened(batchId, newExpirationEpochDay)
            _uiMessages.tryEmit(UiMessage.Info("Marked batch as opened"))
        }
    }

    fun moveBatchLocation(
        batchId: Long,
        target: StorageLocation,
        newExpirationEpochDay: Long?,
        newDateType: DateType? = null,
    ) {
        viewModelScope.launch {
            repository.moveBatchLocation(batchId, target, newExpirationEpochDay, newDateType)
            _uiMessages.tryEmit(UiMessage.Info("Moved to ${target.label}"))
        }
    }

    fun splitBatch(
        batchId: Long,
        splitQuantity: Double,
        targetLocation: StorageLocation,
        targetExpirationEpochDay: Long?,
    ) {
        viewModelScope.launch {
            repository.splitBatch(batchId, splitQuantity, targetLocation, targetExpirationEpochDay)
            _uiMessages.tryEmit(UiMessage.Info("Split batch into ${targetLocation.label}"))
        }
    }

    fun updateBatchDetails(batch: InventoryBatchEntity) {
        viewModelScope.launch {
            repository.updateBatchDetails(batch)
            _uiMessages.tryEmit(UiMessage.Info("Updated batch"))
        }
    }

    // --- Scanner Actions ---

    fun setScanMode(mode: ScanMode) {
        _scanMode.value = mode
    }

    fun onBarcodeDecoded(decoded: DecodedBarcode) {
        if (_scannerSheetState.value !is ScannerSheetState.Hidden) return
        viewModelScope.launch {
            val result = repository.lookupBarcode(decoded.value)
            _scannerSheetState.value = when (_scanMode.value) {
                ScanMode.ADD_STOCK -> {
                    if (result.product != null) {
                        ScannerSheetState.KnownAdd(result, decoded.format)
                    } else {
                        ScannerSheetState.UnknownAdd(result.barcodeValue, decoded.format)
                    }
                }
                ScanMode.QUICK_CONSUME -> {
                    if (result.product != null) {
                        ScannerSheetState.QuickConsume(result)
                    } else {
                        ScannerSheetState.UnknownConsume(result.barcodeValue)
                    }
                }
            }
        }
    }

    fun dismissScannerSheet() {
        _scannerSheetState.value = ScannerSheetState.Hidden
    }

    fun quickConsumeUnit(batchId: Long, productName: String) {
        viewModelScope.launch {
            val prev = repository.consumeOneUnitOrFinish(batchId)
            if (prev != null) {
                _uiMessages.tryEmit(UiMessage.UndoBatch("Deducted 1 unit of $productName", prev))
            }
            dismissScannerSheet()
        }
    }

    fun quickFinishBatch(batchId: Long, productName: String) {
        viewModelScope.launch {
            val prev = repository.consumeBatchAll(batchId)
            if (prev != null) {
                _uiMessages.tryEmit(UiMessage.UndoBatch("Finished $productName", prev))
            }
            dismissScannerSheet()
        }
    }

    // --- Tags & Local Dictionary ---

    suspend fun createOrGetTag(name: String, category: TagCategory = TagCategory.OTHER): TagEntity {
        val tag = repository.createOrGetTag(name, category)
        _tagAliases.value = repository.getAllTagAliases()
        return tag
    }

    fun deleteTag(tag: TagEntity) {
        viewModelScope.launch {
            repository.deleteTag(tag)
            _uiMessages.tryEmit(UiMessage.Info("Removed tag ${tag.displayName}"))
        }
    }

    fun updateProduct(product: ProductEntity, tagIds: List<Long>) {
        viewModelScope.launch {
            repository.updateProduct(product, tagIds)
            _uiMessages.tryEmit(UiMessage.Info("Updated ${product.name}"))
        }
    }

    fun linkBarcodeToProduct(barcodeValue: String, productId: Long) {
        viewModelScope.launch {
            repository.linkBarcodeToProduct(barcodeValue, "MANUAL", productId)
            _uiMessages.tryEmit(UiMessage.Info("Linked barcode $barcodeValue"))
        }
    }

    fun deleteBarcode(barcodeValue: String) {
        viewModelScope.launch {
            repository.deleteBarcode(barcodeValue)
            _uiMessages.tryEmit(UiMessage.Info("Removed barcode $barcodeValue"))
        }
    }

    suspend fun countActiveBatchesForProduct(productId: Long): Int =
        repository.countActiveBatchesForProduct(productId)

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            _uiMessages.tryEmit(UiMessage.Info("Deleted ${product.name}"))
        }
    }

    // --- Recipes ---

    fun setRecipeSubTab(index: Int) {
        _recipeUiState.update { it.copy(selectedSubTab = index) }
    }

    fun setRecipeFilterMode(mode: RecipeFilterMode) {
        _recipeUiState.update { it.copy(filterMode = mode) }
    }

    fun setRecipeSearchQuery(query: String) {
        _recipeUiState.update { it.copy(searchQuery = query) }
    }

    fun filterRecipesByTag(tagId: Long?, tagName: String?) {
        _recipeUiState.update {
            it.copy(
                selectedSubTab = 0,
                filterMode = RecipeFilterMode.ALL,
                filterTagId = tagId,
                filterTagName = tagName,
            )
        }
    }

    fun saveRecipe(recipe: RecipeEntity, ingredients: List<RecipeIngredientEntity>) {
        viewModelScope.launch {
            repository.saveRecipe(recipe, ingredients)
            _uiMessages.tryEmit(UiMessage.Info("Saved recipe \"${recipe.title}\""))
        }
    }

    fun toggleRecipeFavorite(recipe: RecipeEntity) {
        viewModelScope.launch {
            repository.toggleRecipeFavorite(recipe)
        }
    }

    fun deleteRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            repository.deleteRecipe(recipe)
            _uiMessages.tryEmit(UiMessage.Info("Deleted \"${recipe.title}\""))
        }
    }

    fun deductCookedBatches(deductions: Map<Long, Double>) {
        viewModelScope.launch {
            var count = 0
            deductions.forEach { (batchId, amount) ->
                if (amount > 0.0) {
                    repository.consumePartial(batchId, amount)
                    count++
                }
            }
            if (count > 0) {
                _uiMessages.tryEmit(UiMessage.Info("Updated $count pantry batch(es) after cooking!"))
            }
        }
    }

    // --- Settings & WorkManager ---

    fun setAlertLeadDays(days: Int) {
        viewModelScope.launch { settingsStore.setAlertLeadDays(days) }
    }

    fun setAlertTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsStore.setAlertTime(hour, minute)
            val s = settingsStore.getSettings()
            WorkScheduler.scheduleDailyExpirationAlert(app, hour, minute, s.notificationsEnabled)
            _uiMessages.tryEmit(UiMessage.Info(String.format(Locale.US, "Daily alert set for %02d:%02d", hour, minute)))
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setNotificationsEnabled(enabled)
            val s = settingsStore.getSettings()
            WorkScheduler.scheduleDailyExpirationAlert(app, s.alertHour, s.alertMinute, enabled)
        }
    }

    fun setUrgentTodayEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setUrgentTodayEnabled(enabled) }
    }

    fun setRapidUnpackMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setRapidUnpackMode(enabled) }
    }

    fun setScanBeepEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setScanBeepEnabled(enabled) }
    }

    fun setStrictStaplesMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setStrictStaplesMode(enabled) }
    }

    fun setIncludeRecentlyExpiredInRecipes(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setIncludeRecentlyExpiredInRecipes(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColorEnabled(enabled) }
    }

    fun markNotificationsPrompted() {
        viewModelScope.launch { settingsStore.setHasPromptedNotifications(true) }
    }

    fun triggerImmediateAlertCheck() {
        viewModelScope.launch {
            val request = androidx.work.OneTimeWorkRequestBuilder<ExpirationAlertWorker>().build()
            androidx.work.WorkManager.getInstance(app).enqueue(request)
            _uiMessages.tryEmit(UiMessage.Info("Checked expiring stock for alerts"))
        }
    }

    // --- SAF Backup & Restore ---

    fun exportBackupToUri(uri: Uri, type: BackupExportType) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) { backupManager.exportToJson(type) }
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw BackupException("Unable to open destination file.")
                }
                val label = if (type == BackupExportType.FULL) "Full backup" else "Barcode dictionary"
                _uiMessages.tryEmit(UiMessage.Info("$label exported successfully"))
            } catch (e: Exception) {
                _uiMessages.tryEmit(UiMessage.Info("Export failed: ${e.message}"))
            }
        }
    }

    fun stageImportFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw BackupException("Unable to read selected file.")
                }
                backupManager.parseAndValidate(json)
                _pendingRestoreJson.value = json
            } catch (e: Exception) {
                _uiMessages.tryEmit(UiMessage.Info(e.message ?: "Invalid backup file"))
            }
        }
    }

    fun dismissPendingRestore() {
        _pendingRestoreJson.value = null
    }

    fun confirmRestore(mode: RestoreMode) {
        val json = _pendingRestoreJson.value ?: return
        _pendingRestoreJson.value = null
        viewModelScope.launch {
            try {
                val summary = withContext(Dispatchers.IO) {
                    backupManager.importFromJson(json, mode)
                }
                repository.notifyWidget()
                _tagAliases.value = repository.getAllTagAliases()
                _uiMessages.tryEmit(
                    UiMessage.Info(
                        "Restored ${summary.productsImported} products, ${summary.barcodesImported} barcodes, ${summary.batchesImported} batches, ${summary.recipesImported} recipes",
                    ),
                )
            } catch (e: Exception) {
                _uiMessages.tryEmit(UiMessage.Info(e.message ?: "Restore failed"))
            }
        }
    }
}
