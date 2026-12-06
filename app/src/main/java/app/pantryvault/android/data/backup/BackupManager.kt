package app.pantryvault.android.data.backup

import androidx.room.withTransaction
import app.pantryvault.android.data.db.PantryDatabase
import app.pantryvault.android.data.model.InventoryBatchEntity
import app.pantryvault.android.data.model.ProductBarcodeEntity
import app.pantryvault.android.data.model.ProductEntity
import app.pantryvault.android.data.model.ProductTagCrossRef
import app.pantryvault.android.data.model.RecipeEntity
import app.pantryvault.android.data.model.RecipeIngredientEntity
import app.pantryvault.android.data.model.TagAliasEntity
import app.pantryvault.android.data.model.TagEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class BackupException(message: String) : Exception(message)

class BackupManager(private val database: PantryDatabase) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(PantryBackupEnvelope::class.java).indent("  ")

    suspend fun exportToJson(type: BackupExportType): String {
        val dao = database.pantryDao()
        val tags = dao.getAllTags().map {
            TagBackupDto(it.id, it.name, it.displayName, it.category)
        }
        val aliases = dao.getAllTagAliases().map {
            TagAliasBackupDto(it.alias, it.tagId)
        }
        val products = dao.getAllProductsRaw().map {
            ProductBackupDto(
                id = it.id,
                name = it.name,
                brand = it.brand,
                defaultLocation = it.defaultLocation,
                defaultUnit = it.defaultUnit,
                defaultQuantity = it.defaultQuantity,
                defaultShelfLifeDays = it.defaultShelfLifeDays,
                defaultAlertDaysBefore = it.defaultAlertDaysBefore,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt,
            )
        }
        val barcodes = dao.getAllBarcodesRaw().map {
            ProductBarcodeBackupDto(
                barcodeValue = it.barcodeValue,
                barcodeFormat = it.barcodeFormat,
                productId = it.productId,
                scanCount = it.scanCount,
                lastScannedAt = it.lastScannedAt,
            )
        }
        val productTags = dao.getAllProductTagsRaw().map {
            ProductTagBackupDto(it.productId, it.tagId)
        }

        val batches = if (type == BackupExportType.FULL) {
            dao.getAllBatchesRaw().map {
                BatchBackupDto(
                    id = it.id,
                    productId = it.productId,
                    location = it.location,
                    subLocation = it.subLocation,
                    quantityRemaining = it.quantityRemaining,
                    initialQuantity = it.initialQuantity,
                    unit = it.unit,
                    expirationEpochDay = it.expirationEpochDay,
                    dateType = it.dateType,
                    openedEpochDay = it.openedEpochDay,
                    addedEpochDay = it.addedEpochDay,
                    status = it.status,
                    resolvedAt = it.resolvedAt,
                    batchNotes = it.batchNotes,
                )
            }
        } else {
            emptyList()
        }

        val recipes = if (type == BackupExportType.FULL) {
            dao.getAllRecipesRaw().map {
                RecipeBackupDto(
                    id = it.id,
                    title = it.title,
                    description = it.description,
                    prepTimeMinutes = it.prepTimeMinutes,
                    cookTimeMinutes = it.cookTimeMinutes,
                    servings = it.servings,
                    instructions = it.instructions,
                    isFavorite = it.isFavorite,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            }
        } else {
            emptyList()
        }

        val recipeIngredients = if (type == BackupExportType.FULL) {
            dao.getAllRecipeIngredientsRaw().map {
                RecipeIngredientBackupDto(
                    id = it.id,
                    recipeId = it.recipeId,
                    tagId = it.tagId,
                    displayText = it.displayText,
                    isOptional = it.isOptional,
                    isPantryStaple = it.isPantryStaple,
                    sortOrder = it.sortOrder,
                )
            }
        } else {
            emptyList()
        }

        val envelope = PantryBackupEnvelope(
            schemaVersion = CURRENT_BACKUP_SCHEMA_VERSION,
            exportType = type.name,
            exportedAt = System.currentTimeMillis(),
            tags = tags,
            tagAliases = aliases,
            products = products,
            productBarcodes = barcodes,
            productTags = productTags,
            inventoryBatches = batches,
            recipes = recipes,
            recipeIngredients = recipeIngredients,
        )
        return adapter.toJson(envelope)
    }

    fun parseAndValidate(json: String): PantryBackupEnvelope {
        val envelope = try {
            adapter.fromJson(json)
        } catch (e: Exception) {
            throw BackupException("Invalid or corrupted PantryVault backup file.")
        } ?: throw BackupException("Backup file is empty or unreadable.")

        if (envelope.schemaVersion > CURRENT_BACKUP_SCHEMA_VERSION) {
            throw BackupException(
                "Backup created by a newer version of PantryVault (v${envelope.schemaVersion}). Please update the app.",
            )
        }
        if (envelope.schemaVersion < 1) {
            throw BackupException("Unsupported backup schema version (${envelope.schemaVersion}).")
        }
        return envelope
    }

    suspend fun importFromJson(
        json: String,
        mode: RestoreMode,
    ): RestoreSummary {
        val envelope = parseAndValidate(json)
        val dao = database.pantryDao()

        return database.withTransaction {
            if (mode == RestoreMode.REPLACE_ALL) {
                dao.deleteAllRecipeIngredients()
                dao.deleteAllRecipes()
                dao.deleteAllBatches()
                dao.deleteAllBarcodes()
                dao.deleteAllProductTags()
                dao.deleteAllProducts()
                dao.deleteAllTagAliases()
                dao.deleteAllTags()

                val tagIdMap = mutableMapOf<Long, Long>()
                envelope.tags.forEach { dto ->
                    val newId = dao.insertTagReplace(
                        TagEntity(
                            id = dto.id,
                            name = dto.name.trim().lowercase(),
                            displayName = dto.displayName.trim(),
                            category = dto.category,
                        ),
                    )
                    tagIdMap[dto.id] = if (newId > 0) newId else dto.id
                }
                envelope.tagAliases.forEach { dto ->
                    val mappedTagId = tagIdMap[dto.tagId] ?: return@forEach
                    dao.insertTagAlias(TagAliasEntity(dto.alias.trim().lowercase(), mappedTagId))
                }

                val productIdMap = mutableMapOf<Long, Long>()
                envelope.products.forEach { dto ->
                    val newId = dao.insertProduct(
                        ProductEntity(
                            id = dto.id,
                            name = dto.name,
                            brand = dto.brand,
                            defaultLocation = dto.defaultLocation,
                            defaultUnit = dto.defaultUnit,
                            defaultQuantity = dto.defaultQuantity,
                            defaultShelfLifeDays = dto.defaultShelfLifeDays,
                            defaultAlertDaysBefore = dto.defaultAlertDaysBefore,
                            notes = dto.notes,
                            createdAt = dto.createdAt,
                            updatedAt = dto.updatedAt,
                        ),
                    )
                    productIdMap[dto.id] = newId
                }

                envelope.productBarcodes.forEach { dto ->
                    val pid = productIdMap[dto.productId] ?: return@forEach
                    dao.insertBarcode(
                        ProductBarcodeEntity(
                            barcodeValue = dto.barcodeValue,
                            barcodeFormat = dto.barcodeFormat,
                            productId = pid,
                            scanCount = dto.scanCount,
                            lastScannedAt = dto.lastScannedAt,
                        ),
                    )
                }

                envelope.productTags.forEach { dto ->
                    val pid = productIdMap[dto.productId] ?: return@forEach
                    val tid = tagIdMap[dto.tagId] ?: return@forEach
                    dao.insertProductTag(ProductTagCrossRef(pid, tid))
                }

                envelope.inventoryBatches.forEach { dto ->
                    val pid = productIdMap[dto.productId] ?: return@forEach
                    dao.insertBatch(
                        InventoryBatchEntity(
                            id = dto.id,
                            productId = pid,
                            location = dto.location,
                            subLocation = dto.subLocation,
                            quantityRemaining = dto.quantityRemaining,
                            initialQuantity = dto.initialQuantity,
                            unit = dto.unit,
                            expirationEpochDay = dto.expirationEpochDay,
                            dateType = dto.dateType,
                            openedEpochDay = dto.openedEpochDay,
                            addedEpochDay = dto.addedEpochDay,
                            status = dto.status,
                            resolvedAt = dto.resolvedAt,
                            batchNotes = dto.batchNotes,
                        ),
                    )
                }

                val recipeIdMap = mutableMapOf<Long, Long>()
                envelope.recipes.forEach { dto ->
                    val newId = dao.insertRecipe(
                        RecipeEntity(
                            id = dto.id,
                            title = dto.title,
                            description = dto.description,
                            prepTimeMinutes = dto.prepTimeMinutes,
                            cookTimeMinutes = dto.cookTimeMinutes,
                            servings = dto.servings,
                            instructions = dto.instructions,
                            isFavorite = dto.isFavorite,
                            createdAt = dto.createdAt,
                            updatedAt = dto.updatedAt,
                        ),
                    )
                    recipeIdMap[dto.id] = newId
                }

                envelope.recipeIngredients.forEach { dto ->
                    val rid = recipeIdMap[dto.recipeId] ?: return@forEach
                    val tid = dto.tagId?.let { tagIdMap[it] }
                    dao.insertRecipeIngredient(
                        RecipeIngredientEntity(
                            id = dto.id,
                            recipeId = rid,
                            tagId = tid,
                            displayText = dto.displayText,
                            isOptional = dto.isOptional,
                            isPantryStaple = dto.isPantryStaple,
                            sortOrder = dto.sortOrder,
                        ),
                    )
                }

                RestoreSummary(
                    productsImported = envelope.products.size,
                    barcodesImported = envelope.productBarcodes.size,
                    batchesImported = envelope.inventoryBatches.size,
                    recipesImported = envelope.recipes.size,
                    tagsImported = envelope.tags.size,
                )
            } else {
                // Non-destructive merge: adds missing tags, products, barcodes, and recipes without wiping existing stock
                val existingTagsByName = dao.getAllTags().associateBy { it.name.lowercase() }.toMutableMap()
                val tagIdMap = mutableMapOf<Long, Long>()
                var tagsImported = 0

                envelope.tags.forEach { dto ->
                    val norm = dto.name.trim().lowercase()
                    val existing = existingTagsByName[norm]
                    if (existing != null) {
                        tagIdMap[dto.id] = existing.id
                    } else {
                        val insertedId = dao.insertTag(
                            TagEntity(
                                name = norm,
                                displayName = dto.displayName.trim(),
                                category = dto.category,
                            ),
                        )
                        val resolvedId = if (insertedId > 0) insertedId else dao.getTagByName(norm)?.id ?: return@forEach
                        existingTagsByName[norm] = TagEntity(resolvedId, norm, dto.displayName.trim(), dto.category)
                        tagIdMap[dto.id] = resolvedId
                        tagsImported++
                    }
                }
                envelope.tagAliases.forEach { dto ->
                    val mapped = tagIdMap[dto.tagId] ?: return@forEach
                    dao.insertTagAlias(TagAliasEntity(dto.alias.trim().lowercase(), mapped))
                }

                val existingBarcodes = dao.getAllBarcodesRaw().associateBy { it.barcodeValue }
                val existingProductsByKey = dao.getAllProductsRaw()
                    .associateBy { "${it.name.trim().lowercase()}|${it.brand?.trim()?.lowercase().orEmpty()}" }
                    .toMutableMap()
                val productIdMap = mutableMapOf<Long, Long>()
                var productsImported = 0

                envelope.products.forEach { dto ->
                    val key = "${dto.name.trim().lowercase()}|${dto.brand?.trim()?.lowercase().orEmpty()}"
                    val existing = existingProductsByKey[key]
                    if (existing != null) {
                        productIdMap[dto.id] = existing.id
                    } else {
                        val newId = dao.insertProduct(
                            ProductEntity(
                                name = dto.name,
                                brand = dto.brand,
                                defaultLocation = dto.defaultLocation,
                                defaultUnit = dto.defaultUnit,
                                defaultQuantity = dto.defaultQuantity,
                                defaultShelfLifeDays = dto.defaultShelfLifeDays,
                                defaultAlertDaysBefore = dto.defaultAlertDaysBefore,
                                notes = dto.notes,
                                createdAt = dto.createdAt,
                                updatedAt = dto.updatedAt,
                            ),
                        )
                        existingProductsByKey[key] = ProductEntity(id = newId, name = dto.name, brand = dto.brand)
                        productIdMap[dto.id] = newId
                        productsImported++
                    }
                }

                var barcodesImported = 0
                envelope.productBarcodes.forEach { dto ->
                    if (!existingBarcodes.containsKey(dto.barcodeValue)) {
                        val pid = productIdMap[dto.productId] ?: return@forEach
                        dao.insertBarcode(
                            ProductBarcodeEntity(
                                barcodeValue = dto.barcodeValue,
                                barcodeFormat = dto.barcodeFormat,
                                productId = pid,
                                scanCount = dto.scanCount,
                                lastScannedAt = dto.lastScannedAt,
                            ),
                        )
                        barcodesImported++
                    }
                }

                envelope.productTags.forEach { dto ->
                    val pid = productIdMap[dto.productId] ?: return@forEach
                    val tid = tagIdMap[dto.tagId] ?: return@forEach
                    dao.insertProductTag(ProductTagCrossRef(pid, tid))
                }

                val existingRecipeTitles = dao.getAllRecipesRaw().map { it.title.trim().lowercase() }.toMutableSet()
                val ingredientsByRecipe = envelope.recipeIngredients.groupBy { it.recipeId }
                var recipesImported = 0

                envelope.recipes.forEach { dto ->
                    val normTitle = dto.title.trim().lowercase()
                    if (!existingRecipeTitles.contains(normTitle)) {
                        val newRecipeId = dao.insertRecipe(
                            RecipeEntity(
                                title = dto.title,
                                description = dto.description,
                                prepTimeMinutes = dto.prepTimeMinutes,
                                cookTimeMinutes = dto.cookTimeMinutes,
                                servings = dto.servings,
                                instructions = dto.instructions,
                                isFavorite = dto.isFavorite,
                                createdAt = dto.createdAt,
                                updatedAt = dto.updatedAt,
                            ),
                        )
                        ingredientsByRecipe[dto.id].orEmpty().forEachIndexed { idx, ing ->
                            dao.insertRecipeIngredient(
                                RecipeIngredientEntity(
                                    recipeId = newRecipeId,
                                    tagId = ing.tagId?.let { tagIdMap[it] },
                                    displayText = ing.displayText,
                                    isOptional = ing.isOptional,
                                    isPantryStaple = ing.isPantryStaple,
                                    sortOrder = idx,
                                ),
                            )
                        }
                        existingRecipeTitles.add(normTitle)
                        recipesImported++
                    }
                }

                RestoreSummary(
                    productsImported = productsImported,
                    barcodesImported = barcodesImported,
                    batchesImported = 0,
                    recipesImported = recipesImported,
                    tagsImported = tagsImported,
                )
            }
        }
    }
}
