package app.pantryvault.android.domain

import android.content.Context
import app.pantryvault.android.data.db.PantryDao
import app.pantryvault.android.data.model.BatchStatus
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.DateType
import app.pantryvault.android.data.model.InventoryBatchEntity
import app.pantryvault.android.data.model.ProductBarcodeEntity
import app.pantryvault.android.data.model.ProductEntity
import app.pantryvault.android.data.model.ProductWithDetails
import app.pantryvault.android.data.model.RecipeEntity
import app.pantryvault.android.data.model.RecipeIngredientEntity
import app.pantryvault.android.data.model.RecipeWithIngredients
import app.pantryvault.android.data.model.StorageLocation
import app.pantryvault.android.data.model.TagAliasEntity
import app.pantryvault.android.data.model.TagCategory
import app.pantryvault.android.data.model.TagEntity
import app.pantryvault.android.data.model.WasteStats
import app.pantryvault.android.widget.ExpiringWidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.max

data class BarcodeLookupResult(
    val barcodeValue: String,
    val matchedBarcode: ProductBarcodeEntity?,
    val product: ProductWithDetails?,
    val activeBatches: List<BatchWithProduct>,
)

class PantryRepository(
    private val appContext: Context,
    private val dao: PantryDao,
) {
    val activeBatchesFefo: Flow<List<BatchWithProduct>> = dao.observeActiveBatchesFefo()
    val allProducts: Flow<List<ProductWithDetails>> = dao.observeAllProductsWithDetails()
    val allTags: Flow<List<TagEntity>> = dao.observeAllTags()
    val allRecipes: Flow<List<RecipeWithIngredients>> = dao.observeAllRecipesWithIngredients()

    fun observeWasteStats(): Flow<WasteStats> {
        val thirtyDaysAgoMillis = System.currentTimeMillis() - (30L * 24L * 60L * 60L * 1000L)
        return combine(
            dao.observeConsumedSince(thirtyDaysAgoMillis),
            dao.observeDiscardedSince(thirtyDaysAgoMillis),
            dao.observeRescuedCount(),
            dao.observeBarcodeCount(),
            dao.observeProductCount(),
        ) { consumed, discarded, rescued, barcodeCount, productCount ->
            WasteStats(
                consumedLast30Days = consumed,
                discardedLast30Days = discarded,
                rescuedCount = rescued,
                barcodeDictionarySize = barcodeCount,
                totalProducts = productCount,
            )
        }
    }

    suspend fun getAllTagAliases(): List<TagAliasEntity> = dao.getAllTagAliases()

    suspend fun getExpiringBatchesForWidget(todayEpochDay: Long = FreshnessCalculator.todayEpochDay()): List<BatchWithProduct> =
        dao.getExpiringBatchesUpTo(todayEpochDay + 3L)

    suspend fun getExpiringBatchesForAlerts(
        globalLeadDays: Int,
        todayEpochDay: Long = FreshnessCalculator.todayEpochDay(),
    ): List<BatchWithProduct> {
        val allActive = dao.getActiveBatchesFefo()
        return allActive.filter { bwp ->
            val expiry = bwp.batch.expirationEpochDay ?: return@filter false
            val lead = bwp.product.defaultAlertDaysBefore ?: globalLeadDays
            expiry <= todayEpochDay + lead.toLong()
        }
    }

    suspend fun lookupBarcode(rawBarcode: String): BarcodeLookupResult {
        val candidates = BarcodeNormalizer.lookupCandidates(rawBarcode)
        val matched = if (candidates.isEmpty()) null else dao.findBarcodeByCandidates(candidates)
        if (matched == null) {
            return BarcodeLookupResult(
                barcodeValue = BarcodeNormalizer.clean(rawBarcode),
                matchedBarcode = null,
                product = null,
                activeBatches = emptyList(),
            )
        }
        dao.incrementBarcodeScanCount(matched.barcodeValue, System.currentTimeMillis())
        val product = dao.getProductWithDetailsById(matched.productId)
        val batches = dao.getActiveBatchesForProduct(matched.productId)
        return BarcodeLookupResult(
            barcodeValue = matched.barcodeValue,
            matchedBarcode = matched,
            product = product,
            activeBatches = batches,
        )
    }

    suspend fun createOrGetTag(displayName: String, category: TagCategory = TagCategory.OTHER): TagEntity {
        val trimmed = displayName.trim()
        val normalized = trimmed.lowercase()
        val existing = dao.getTagByName(normalized)
        if (existing != null) return existing
        val id = dao.insertTag(
            TagEntity(
                name = normalized,
                displayName = trimmed.replaceFirstChar { it.uppercase() },
                category = category.name,
            ),
        )
        return if (id > 0) {
            TagEntity(id = id, name = normalized, displayName = trimmed.replaceFirstChar { it.uppercase() }, category = category.name)
        } else {
            dao.getTagByName(normalized) ?: TagEntity(
                id = 0,
                name = normalized,
                displayName = trimmed.replaceFirstChar { it.uppercase() },
                category = category.name,
            )
        }
    }

    suspend fun deleteTag(tag: TagEntity) {
        dao.deleteTag(tag)
    }

    suspend fun addBatchForNewProduct(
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
    ): Long {
        val today = FreshnessCalculator.todayEpochDay()
        val shelfLife = if (rememberShelfLife && expirationEpochDay != null) {
            (expirationEpochDay - today).toInt().takeIf { it > 0 }
        } else {
            null
        }
        val product = ProductEntity(
            name = name.trim(),
            brand = brand?.trim()?.ifBlank { null },
            defaultLocation = location.name,
            defaultUnit = unit,
            defaultQuantity = quantity,
            defaultShelfLifeDays = shelfLife,
        )
        val batch = InventoryBatchEntity(
            productId = 0L,
            location = location.name,
            subLocation = subLocation?.trim()?.ifBlank { null },
            quantityRemaining = quantity,
            initialQuantity = quantity,
            unit = unit,
            expirationEpochDay = expirationEpochDay,
            dateType = dateType.name,
            addedEpochDay = today,
            status = BatchStatus.ACTIVE.name,
            batchNotes = batchNotes?.trim()?.ifBlank { null },
        )
        val batchId = dao.saveNewProductWithBarcodeAndBatch(
            product = product,
            barcodeValue = barcodeValue,
            barcodeFormat = barcodeFormat,
            tagIds = tagIds,
            batch = batch,
        )
        notifyWidget()
        return batchId
    }

    suspend fun addBatchForExistingProduct(
        productId: Long,
        location: StorageLocation,
        subLocation: String?,
        quantity: Double,
        unit: String,
        expirationEpochDay: Long?,
        dateType: DateType,
        batchNotes: String?,
        linkNewBarcode: String? = null,
        linkBarcodeFormat: String? = null,
    ): Long {
        val today = FreshnessCalculator.todayEpochDay()
        if (!linkNewBarcode.isNullOrBlank()) {
            dao.insertBarcode(
                ProductBarcodeEntity(
                    barcodeValue = BarcodeNormalizer.clean(linkNewBarcode),
                    barcodeFormat = linkBarcodeFormat ?: "MANUAL",
                    productId = productId,
                ),
            )
        }
        val batchId = dao.insertBatch(
            InventoryBatchEntity(
                productId = productId,
                location = location.name,
                subLocation = subLocation?.trim()?.ifBlank { null },
                quantityRemaining = quantity,
                initialQuantity = quantity,
                unit = unit,
                expirationEpochDay = expirationEpochDay,
                dateType = dateType.name,
                addedEpochDay = today,
                status = BatchStatus.ACTIVE.name,
                batchNotes = batchNotes?.trim()?.ifBlank { null },
            ),
        )
        notifyWidget()
        return batchId
    }

    suspend fun consumeBatchAll(batchId: Long): InventoryBatchEntity? {
        val previous = dao.getBatchById(batchId) ?: return null
        dao.updateBatch(
            previous.copy(
                quantityRemaining = 0.0,
                status = BatchStatus.CONSUMED.name,
                resolvedAt = System.currentTimeMillis(),
            ),
        )
        notifyWidget()
        return previous
    }

    suspend fun consumePartial(batchId: Long, amountUsed: Double): InventoryBatchEntity? {
        val previous = dao.getBatchById(batchId) ?: return null
        val remaining = max(0.0, previous.quantityRemaining - amountUsed)
        val updated = if (remaining <= 0.001) {
            previous.copy(
                quantityRemaining = 0.0,
                status = BatchStatus.CONSUMED.name,
                resolvedAt = System.currentTimeMillis(),
            )
        } else {
            previous.copy(quantityRemaining = remaining)
        }
        dao.updateBatch(updated)
        notifyWidget()
        return previous
    }

    suspend fun consumeOneUnitOrFinish(batchId: Long): InventoryBatchEntity? {
        val previous = dao.getBatchById(batchId) ?: return null
        return if (previous.quantityRemaining > 1.001) {
            consumePartial(batchId, 1.0)
        } else {
            consumeBatchAll(batchId)
        }
    }

    suspend fun discardBatch(batchId: Long): InventoryBatchEntity? {
        val previous = dao.getBatchById(batchId) ?: return null
        dao.updateBatch(
            previous.copy(
                quantityRemaining = 0.0,
                status = BatchStatus.DISCARDED.name,
                resolvedAt = System.currentTimeMillis(),
            ),
        )
        notifyWidget()
        return previous
    }

    suspend fun restoreBatchSnapshot(snapshot: InventoryBatchEntity) {
        dao.updateBatch(snapshot)
        notifyWidget()
    }

    suspend fun markBatchOpened(batchId: Long, newExpirationEpochDay: Long?) {
        val existing = dao.getBatchById(batchId) ?: return
        val today = FreshnessCalculator.todayEpochDay()
        dao.updateBatch(
            existing.copy(
                openedEpochDay = today,
                dateType = DateType.OPENED_ON.name,
                expirationEpochDay = newExpirationEpochDay ?: existing.expirationEpochDay,
            ),
        )
        notifyWidget()
    }

    suspend fun moveBatchLocation(
        batchId: Long,
        targetLocation: StorageLocation,
        newExpirationEpochDay: Long?,
        newDateType: DateType? = null,
    ) {
        val existing = dao.getBatchById(batchId) ?: return
        dao.updateBatch(
            existing.copy(
                location = targetLocation.name,
                expirationEpochDay = newExpirationEpochDay ?: existing.expirationEpochDay,
                dateType = newDateType?.name ?: existing.dateType,
            ),
        )
        notifyWidget()
    }

    suspend fun splitBatch(
        batchId: Long,
        splitQuantity: Double,
        targetLocation: StorageLocation,
        targetExpirationEpochDay: Long?,
    ) {
        val original = dao.getBatchById(batchId) ?: return
        if (splitQuantity <= 0.0 || splitQuantity >= original.quantityRemaining) return
        val remaining = original.quantityRemaining - splitQuantity
        val newBatch = original.copy(
            id = 0L,
            location = targetLocation.name,
            quantityRemaining = splitQuantity,
            initialQuantity = splitQuantity,
            expirationEpochDay = targetExpirationEpochDay,
            dateType = if (targetLocation == StorageLocation.FREEZER) DateType.FROZEN_ON.name else original.dateType,
            addedEpochDay = FreshnessCalculator.todayEpochDay(),
        )
        dao.splitBatch(original, remaining, newBatch)
        notifyWidget()
    }

    suspend fun updateBatchDetails(batch: InventoryBatchEntity) {
        dao.updateBatch(batch)
        notifyWidget()
    }

    suspend fun bulkConsume(batchIds: Collection<Long>) {
        val now = System.currentTimeMillis()
        batchIds.forEach { id ->
            val b = dao.getBatchById(id) ?: return@forEach
            dao.updateBatch(
                b.copy(
                    quantityRemaining = 0.0,
                    status = BatchStatus.CONSUMED.name,
                    resolvedAt = now,
                ),
            )
        }
        notifyWidget()
    }

    suspend fun bulkDiscard(batchIds: Collection<Long>) {
        val now = System.currentTimeMillis()
        batchIds.forEach { id ->
            val b = dao.getBatchById(id) ?: return@forEach
            dao.updateBatch(
                b.copy(
                    quantityRemaining = 0.0,
                    status = BatchStatus.DISCARDED.name,
                    resolvedAt = now,
                ),
            )
        }
        notifyWidget()
    }

    suspend fun bulkMove(batchIds: Collection<Long>, targetLocation: StorageLocation) {
        batchIds.forEach { id ->
            val b = dao.getBatchById(id) ?: return@forEach
            dao.updateBatch(b.copy(location = targetLocation.name))
        }
        notifyWidget()
    }

    // --- Dictionary / Product Management ---

    suspend fun updateProduct(product: ProductEntity, tagIds: List<Long>) {
        dao.updateProduct(product.copy(updatedAt = System.currentTimeMillis()))
        dao.replaceProductTags(product.id, tagIds)
        notifyWidget()
    }

    suspend fun linkBarcodeToProduct(barcodeValue: String, format: String, productId: Long) {
        dao.insertBarcode(
            ProductBarcodeEntity(
                barcodeValue = BarcodeNormalizer.clean(barcodeValue),
                barcodeFormat = format,
                productId = productId,
            ),
        )
    }

    suspend fun deleteBarcode(barcodeValue: String) {
        dao.deleteBarcode(barcodeValue)
    }

    suspend fun countActiveBatchesForProduct(productId: Long): Int =
        dao.countActiveBatchesForProduct(productId)

    suspend fun deleteProduct(product: ProductEntity) {
        dao.deleteProduct(product)
        notifyWidget()
    }

    // --- Recipe Management ---

    suspend fun saveRecipe(
        recipe: RecipeEntity,
        ingredients: List<RecipeIngredientEntity>,
    ): Long {
        return dao.saveRecipeWithIngredients(
            recipe = recipe.copy(updatedAt = System.currentTimeMillis()),
            ingredients = ingredients,
        )
    }

    suspend fun toggleRecipeFavorite(recipe: RecipeEntity) {
        dao.updateRecipe(recipe.copy(isFavorite = !recipe.isFavorite))
    }

    suspend fun deleteRecipe(recipe: RecipeEntity) {
        dao.deleteRecipe(recipe)
    }

    suspend fun getRecipeById(recipeId: Long): RecipeWithIngredients? =
        dao.getRecipeWithIngredientsById(recipeId)

    suspend fun notifyWidget() {
        ExpiringWidgetUpdater.refreshAll(appContext)
    }
}
