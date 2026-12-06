package app.pantryvault.android.data.model

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class ProductWithDetails(
    @Embedded val product: ProductEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "product_id",
    )
    val barcodes: List<ProductBarcodeEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = ProductTagCrossRef::class,
            parentColumn = "product_id",
            entityColumn = "tag_id",
        ),
    )
    val tags: List<TagEntity>,
)

data class BatchWithProduct(
    @Embedded val batch: InventoryBatchEntity,
    @Relation(
        entity = ProductEntity::class,
        parentColumn = "product_id",
        entityColumn = "id",
    )
    val productWithDetails: ProductWithDetails,
) {
    val product: ProductEntity get() = productWithDetails.product
    val tags: List<TagEntity> get() = productWithDetails.tags
    val barcodes: List<ProductBarcodeEntity> get() = productWithDetails.barcodes
    val storageLocation: StorageLocation get() = StorageLocation.fromString(batch.location)
    val batchStatus: BatchStatus get() = BatchStatus.fromString(batch.status)
    val dateTypeEnum: DateType get() = DateType.fromString(batch.dateType)
}

data class RecipeIngredientWithTag(
    @Embedded val ingredient: RecipeIngredientEntity,
    @Relation(
        parentColumn = "tag_id",
        entityColumn = "id",
    )
    val tag: TagEntity?,
)

data class RecipeWithIngredients(
    @Embedded val recipe: RecipeEntity,
    @Relation(
        entity = RecipeIngredientEntity::class,
        parentColumn = "id",
        entityColumn = "recipe_id",
    )
    val ingredients: List<RecipeIngredientWithTag>,
)

data class WasteStats(
    val consumedLast30Days: Int,
    val discardedLast30Days: Int,
    val rescuedCount: Int,
    val barcodeDictionarySize: Int,
    val totalProducts: Int,
) {
    val saveRatePercent: Int
        get() {
            val total = consumedLast30Days + discardedLast30Days
            return if (total == 0) 100 else ((consumedLast30Days.toDouble() / total) * 100.0).toInt()
        }
}
