package app.pantryvault.android.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.InventoryBatchEntity
import app.pantryvault.android.data.model.ProductBarcodeEntity
import app.pantryvault.android.data.model.ProductEntity
import app.pantryvault.android.data.model.ProductTagCrossRef
import app.pantryvault.android.data.model.ProductWithDetails
import app.pantryvault.android.data.model.RecipeEntity
import app.pantryvault.android.data.model.RecipeIngredientEntity
import app.pantryvault.android.data.model.RecipeWithIngredients
import app.pantryvault.android.data.model.TagAliasEntity
import app.pantryvault.android.data.model.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PantryDao {

    // --- Active Inventory Queries ---

    @Transaction
    @Query(
        """
        SELECT * FROM inventory_batches
        WHERE status = 'ACTIVE' AND quantity_remaining > 0
        ORDER BY
            CASE WHEN expiration_epoch_day IS NULL THEN 1 ELSE 0 END ASC,
            expiration_epoch_day ASC,
            added_epoch_day DESC
        """,
    )
    fun observeActiveBatchesFefo(): Flow<List<BatchWithProduct>>

    @Transaction
    @Query(
        """
        SELECT * FROM inventory_batches
        WHERE status = 'ACTIVE' AND quantity_remaining > 0
        ORDER BY
            CASE WHEN expiration_epoch_day IS NULL THEN 1 ELSE 0 END ASC,
            expiration_epoch_day ASC
        """,
    )
    suspend fun getActiveBatchesFefo(): List<BatchWithProduct>

    @Transaction
    @Query(
        """
        SELECT * FROM inventory_batches
        WHERE status = 'ACTIVE'
          AND quantity_remaining > 0
          AND expiration_epoch_day IS NOT NULL
          AND expiration_epoch_day <= :maxEpochDay
        ORDER BY expiration_epoch_day ASC, id ASC
        """,
    )
    suspend fun getExpiringBatchesUpTo(maxEpochDay: Long): List<BatchWithProduct>

    @Transaction
    @Query("SELECT * FROM inventory_batches WHERE id = :batchId")
    suspend fun getBatchWithProductById(batchId: Long): BatchWithProduct?

    @Query("SELECT * FROM inventory_batches WHERE id = :batchId")
    suspend fun getBatchById(batchId: Long): InventoryBatchEntity?

    @Transaction
    @Query(
        """
        SELECT * FROM inventory_batches
        WHERE product_id = :productId AND status = 'ACTIVE' AND quantity_remaining > 0
        ORDER BY
            CASE WHEN expiration_epoch_day IS NULL THEN 1 ELSE 0 END ASC,
            expiration_epoch_day ASC
        """,
    )
    suspend fun getActiveBatchesForProduct(productId: Long): List<BatchWithProduct>

    @Query("SELECT COUNT(*) FROM inventory_batches WHERE product_id = :productId AND status = 'ACTIVE' AND quantity_remaining > 0")
    suspend fun countActiveBatchesForProduct(productId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: InventoryBatchEntity): Long

    @Update
    suspend fun updateBatch(batch: InventoryBatchEntity)

    @Delete
    suspend fun deleteBatch(batch: InventoryBatchEntity)

    @Query("SELECT * FROM inventory_batches")
    suspend fun getAllBatchesRaw(): List<InventoryBatchEntity>

    // --- Waste / Save Stats Queries ---

    @Query("SELECT COUNT(*) FROM inventory_batches WHERE status = 'CONSUMED' AND resolved_at >= :sinceMillis")
    fun observeConsumedSince(sinceMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM inventory_batches WHERE status = 'DISCARDED' AND resolved_at >= :sinceMillis")
    fun observeDiscardedSince(sinceMillis: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM inventory_batches
        WHERE status = 'CONSUMED'
          AND expiration_epoch_day IS NOT NULL
          AND resolved_at IS NOT NULL
          AND ((resolved_at / 86400000) BETWEEN (expiration_epoch_day - 3) AND expiration_epoch_day)
        """,
    )
    fun observeRescuedCount(): Flow<Int>

    // --- Products & Barcodes (Personal Local Dictionary) ---

    @Transaction
    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE ASC")
    fun observeAllProductsWithDetails(): Flow<List<ProductWithDetails>>

    @Transaction
    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllProductsWithDetails(): List<ProductWithDetails>

    @Transaction
    @Query("SELECT * FROM products WHERE id = :productId")
    suspend fun getProductWithDetailsById(productId: Long): ProductWithDetails?

    @Query("SELECT * FROM products")
    suspend fun getAllProductsRaw(): List<ProductEntity>

    @Query("SELECT * FROM product_barcodes")
    suspend fun getAllBarcodesRaw(): List<ProductBarcodeEntity>

    @Query("SELECT COUNT(*) FROM product_barcodes")
    fun observeBarcodeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM products")
    fun observeProductCount(): Flow<Int>

    @Query("SELECT * FROM product_barcodes WHERE barcode_value IN (:candidates) LIMIT 1")
    suspend fun findBarcodeByCandidates(candidates: List<String>): ProductBarcodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Delete
    suspend fun deleteProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBarcode(barcode: ProductBarcodeEntity)

    @Query("UPDATE product_barcodes SET scan_count = scan_count + 1, last_scanned_at = :now WHERE barcode_value = :barcodeValue")
    suspend fun incrementBarcodeScanCount(barcodeValue: String, now: Long)

    @Query("DELETE FROM product_barcodes WHERE barcode_value = :barcodeValue")
    suspend fun deleteBarcode(barcodeValue: String)

    // --- Tags & Aliases ---

    @Query("SELECT * FROM tags ORDER BY display_name COLLATE NOCASE ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY display_name COLLATE NOCASE ASC")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE name = :normalizedName LIMIT 1")
    suspend fun getTagByName(normalizedName: String): TagEntity?

    @Query("SELECT * FROM tag_aliases")
    suspend fun getAllTagAliases(): List<TagAliasEntity>

    @Query("SELECT * FROM product_tags")
    suspend fun getAllProductTagsRaw(): List<ProductTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTagReplace(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTagAlias(alias: TagAliasEntity)

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProductTag(crossRef: ProductTagCrossRef)

    @Query("DELETE FROM product_tags WHERE product_id = :productId")
    suspend fun clearTagsForProduct(productId: Long)

    // --- Recipes ---

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY is_favorite DESC, updated_at DESC")
    fun observeAllRecipesWithIngredients(): Flow<List<RecipeWithIngredients>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId")
    suspend fun getRecipeWithIngredientsById(recipeId: Long): RecipeWithIngredients?

    @Query("SELECT * FROM recipes")
    suspend fun getAllRecipesRaw(): List<RecipeEntity>

    @Query("SELECT * FROM recipe_ingredients ORDER BY sort_order ASC")
    suspend fun getAllRecipeIngredientsRaw(): List<RecipeIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: RecipeEntity): Long

    @Update
    suspend fun updateRecipe(recipe: RecipeEntity)

    @Delete
    suspend fun deleteRecipe(recipe: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeIngredient(ingredient: RecipeIngredientEntity): Long

    @Query("DELETE FROM recipe_ingredients WHERE recipe_id = :recipeId")
    suspend fun clearIngredientsForRecipe(recipeId: Long)

    // --- Atomic Transactions ---

    @Transaction
    suspend fun saveNewProductWithBarcodeAndBatch(
        product: ProductEntity,
        barcodeValue: String?,
        barcodeFormat: String?,
        tagIds: List<Long>,
        batch: InventoryBatchEntity,
    ): Long {
        val productId = insertProduct(product)
        if (!barcodeValue.isNullOrBlank()) {
            insertBarcode(
                ProductBarcodeEntity(
                    barcodeValue = barcodeValue.trim(),
                    barcodeFormat = barcodeFormat ?: "MANUAL",
                    productId = productId,
                ),
            )
        }
        tagIds.distinct().forEach { tagId ->
            insertProductTag(ProductTagCrossRef(productId = productId, tagId = tagId))
        }
        return insertBatch(batch.copy(productId = productId))
    }

    @Transaction
    suspend fun replaceProductTags(productId: Long, tagIds: List<Long>) {
        clearTagsForProduct(productId)
        tagIds.distinct().forEach { tagId ->
            insertProductTag(ProductTagCrossRef(productId = productId, tagId = tagId))
        }
    }

    @Transaction
    suspend fun saveRecipeWithIngredients(
        recipe: RecipeEntity,
        ingredients: List<RecipeIngredientEntity>,
    ): Long {
        val recipeId = if (recipe.id == 0L) {
            insertRecipe(recipe)
        } else {
            updateRecipe(recipe)
            recipe.id
        }
        clearIngredientsForRecipe(recipeId)
        ingredients.forEachIndexed { index, item ->
            insertRecipeIngredient(
                item.copy(
                    id = 0,
                    recipeId = recipeId,
                    sortOrder = index,
                ),
            )
        }
        return recipeId
    }

    @Transaction
    suspend fun splitBatch(
        original: InventoryBatchEntity,
        remainingQuantity: Double,
        splitBatch: InventoryBatchEntity,
    ) {
        updateBatch(original.copy(quantityRemaining = remainingQuantity))
        insertBatch(splitBatch)
    }

    @Query("DELETE FROM recipe_ingredients")
    suspend fun deleteAllRecipeIngredients()

    @Query("DELETE FROM recipes")
    suspend fun deleteAllRecipes()

    @Query("DELETE FROM inventory_batches")
    suspend fun deleteAllBatches()

    @Query("DELETE FROM product_barcodes")
    suspend fun deleteAllBarcodes()

    @Query("DELETE FROM product_tags")
    suspend fun deleteAllProductTags()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Query("DELETE FROM tag_aliases")
    suspend fun deleteAllTagAliases()

    @Query("DELETE FROM tags")
    suspend fun deleteAllTags()
}
