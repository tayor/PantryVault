package app.pantryvault.android.data.backup

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

const val CURRENT_BACKUP_SCHEMA_VERSION = 1

enum class BackupExportType {
    FULL,
    DICTIONARY_ONLY,
}

enum class RestoreMode {
    REPLACE_ALL,
    MERGE,
}

@JsonClass(generateAdapter = true)
data class PantryBackupEnvelope(
    @Json(name = "schema_version") val schemaVersion: Int = CURRENT_BACKUP_SCHEMA_VERSION,
    @Json(name = "export_type") val exportType: String = BackupExportType.FULL.name,
    @Json(name = "exported_at") val exportedAt: Long = System.currentTimeMillis(),
    @Json(name = "tags") val tags: List<TagBackupDto> = emptyList(),
    @Json(name = "tag_aliases") val tagAliases: List<TagAliasBackupDto> = emptyList(),
    @Json(name = "products") val products: List<ProductBackupDto> = emptyList(),
    @Json(name = "product_barcodes") val productBarcodes: List<ProductBarcodeBackupDto> = emptyList(),
    @Json(name = "product_tags") val productTags: List<ProductTagBackupDto> = emptyList(),
    @Json(name = "inventory_batches") val inventoryBatches: List<BatchBackupDto> = emptyList(),
    @Json(name = "recipes") val recipes: List<RecipeBackupDto> = emptyList(),
    @Json(name = "recipe_ingredients") val recipeIngredients: List<RecipeIngredientBackupDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class TagBackupDto(
    val id: Long,
    val name: String,
    @Json(name = "display_name") val displayName: String,
    val category: String,
)

@JsonClass(generateAdapter = true)
data class TagAliasBackupDto(
    val alias: String,
    @Json(name = "tag_id") val tagId: Long,
)

@JsonClass(generateAdapter = true)
data class ProductBackupDto(
    val id: Long,
    val name: String,
    val brand: String? = null,
    @Json(name = "default_location") val defaultLocation: String,
    @Json(name = "default_unit") val defaultUnit: String,
    @Json(name = "default_quantity") val defaultQuantity: Double,
    @Json(name = "default_shelf_life_days") val defaultShelfLifeDays: Int? = null,
    @Json(name = "default_alert_days_before") val defaultAlertDaysBefore: Int? = null,
    val notes: String? = null,
    @Json(name = "created_at") val createdAt: Long,
    @Json(name = "updated_at") val updatedAt: Long,
)

@JsonClass(generateAdapter = true)
data class ProductBarcodeBackupDto(
    @Json(name = "barcode_value") val barcodeValue: String,
    @Json(name = "barcode_format") val barcodeFormat: String,
    @Json(name = "product_id") val productId: Long,
    @Json(name = "scan_count") val scanCount: Int,
    @Json(name = "last_scanned_at") val lastScannedAt: Long,
)

@JsonClass(generateAdapter = true)
data class ProductTagBackupDto(
    @Json(name = "product_id") val productId: Long,
    @Json(name = "tag_id") val tagId: Long,
)

@JsonClass(generateAdapter = true)
data class BatchBackupDto(
    val id: Long,
    @Json(name = "product_id") val productId: Long,
    val location: String,
    @Json(name = "sub_location") val subLocation: String? = null,
    @Json(name = "quantity_remaining") val quantityRemaining: Double,
    @Json(name = "initial_quantity") val initialQuantity: Double,
    val unit: String,
    @Json(name = "expiration_epoch_day") val expirationEpochDay: Long? = null,
    @Json(name = "date_type") val dateType: String,
    @Json(name = "opened_epoch_day") val openedEpochDay: Long? = null,
    @Json(name = "added_epoch_day") val addedEpochDay: Long,
    val status: String,
    @Json(name = "resolved_at") val resolvedAt: Long? = null,
    @Json(name = "batch_notes") val batchNotes: String? = null,
)

@JsonClass(generateAdapter = true)
data class RecipeBackupDto(
    val id: Long,
    val title: String,
    val description: String? = null,
    @Json(name = "prep_time_minutes") val prepTimeMinutes: Int? = null,
    @Json(name = "cook_time_minutes") val cookTimeMinutes: Int? = null,
    val servings: Int,
    val instructions: String,
    @Json(name = "is_favorite") val isFavorite: Boolean,
    @Json(name = "created_at") val createdAt: Long,
    @Json(name = "updated_at") val updatedAt: Long,
)

@JsonClass(generateAdapter = true)
data class RecipeIngredientBackupDto(
    val id: Long,
    @Json(name = "recipe_id") val recipeId: Long,
    @Json(name = "tag_id") val tagId: Long? = null,
    @Json(name = "display_text") val displayText: String,
    @Json(name = "is_optional") val isOptional: Boolean,
    @Json(name = "is_pantry_staple") val isPantryStaple: Boolean,
    @Json(name = "sort_order") val sortOrder: Int,
)

data class RestoreSummary(
    val productsImported: Int,
    val barcodesImported: Int,
    val batchesImported: Int,
    val recipesImported: Int,
    val tagsImported: Int,
)
