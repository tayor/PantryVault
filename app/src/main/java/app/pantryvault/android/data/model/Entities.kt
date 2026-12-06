package app.pantryvault.android.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "brand") val brand: String? = null,
    @ColumnInfo(name = "default_location") val defaultLocation: String = StorageLocation.FRIDGE.name,
    @ColumnInfo(name = "default_unit") val defaultUnit: String = "pcs",
    @ColumnInfo(name = "default_quantity") val defaultQuantity: Double = 1.0,
    @ColumnInfo(name = "default_shelf_life_days") val defaultShelfLifeDays: Int? = null,
    @ColumnInfo(name = "default_alert_days_before") val defaultAlertDaysBefore: Int? = null,
    @ColumnInfo(name = "notes") val notes: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "product_barcodes",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["product_id"])],
)
data class ProductBarcodeEntity(
    @PrimaryKey @ColumnInfo(name = "barcode_value") val barcodeValue: String,
    @ColumnInfo(name = "barcode_format") val barcodeFormat: String,
    @ColumnInfo(name = "product_id") val productId: Long,
    @ColumnInfo(name = "scan_count") val scanCount: Int = 1,
    @ColumnInfo(name = "last_scanned_at") val lastScannedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "inventory_batches",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["product_id"]),
        Index(value = ["status", "expiration_epoch_day"], name = "idx_batches_active_expiry"),
        Index(value = ["status", "location"], name = "idx_batches_location"),
    ],
)
data class InventoryBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "product_id") val productId: Long,
    @ColumnInfo(name = "location") val location: String = StorageLocation.FRIDGE.name,
    @ColumnInfo(name = "sub_location") val subLocation: String? = null,
    @ColumnInfo(name = "quantity_remaining") val quantityRemaining: Double = 1.0,
    @ColumnInfo(name = "initial_quantity") val initialQuantity: Double = 1.0,
    @ColumnInfo(name = "unit") val unit: String = "pcs",
    @ColumnInfo(name = "expiration_epoch_day") val expirationEpochDay: Long? = null,
    @ColumnInfo(name = "date_type") val dateType: String = DateType.BEST_BY.name,
    @ColumnInfo(name = "opened_epoch_day") val openedEpochDay: Long? = null,
    @ColumnInfo(name = "added_epoch_day") val addedEpochDay: Long,
    @ColumnInfo(name = "status") val status: String = BatchStatus.ACTIVE.name,
    @ColumnInfo(name = "resolved_at") val resolvedAt: Long? = null,
    @ColumnInfo(name = "batch_notes") val batchNotes: String? = null,
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "category") val category: String = TagCategory.OTHER.name,
)

@Entity(
    tableName = "product_tags",
    primaryKeys = ["product_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["tag_id"], name = "idx_product_tags_tag")],
)
data class ProductTagCrossRef(
    @ColumnInfo(name = "product_id") val productId: Long,
    @ColumnInfo(name = "tag_id") val tagId: Long,
)

@Entity(
    tableName = "tag_aliases",
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["tag_id"])],
)
data class TagAliasEntity(
    @PrimaryKey @ColumnInfo(name = "alias") val alias: String,
    @ColumnInfo(name = "tag_id") val tagId: Long,
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "description") val description: String? = null,
    @ColumnInfo(name = "prep_time_minutes") val prepTimeMinutes: Int? = null,
    @ColumnInfo(name = "cook_time_minutes") val cookTimeMinutes: Int? = null,
    @ColumnInfo(name = "servings") val servings: Int = 2,
    @ColumnInfo(name = "instructions") val instructions: String = "",
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "recipe_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipe_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["recipe_id"], name = "idx_recipe_ingredients_recipe"),
        Index(value = ["tag_id"]),
    ],
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "recipe_id") val recipeId: Long,
    @ColumnInfo(name = "tag_id") val tagId: Long? = null,
    @ColumnInfo(name = "display_text") val displayText: String,
    @ColumnInfo(name = "is_optional") val isOptional: Boolean = false,
    @ColumnInfo(name = "is_pantry_staple") val isPantryStaple: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
)
