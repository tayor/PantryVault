package app.pantryvault.android.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import app.pantryvault.android.data.model.InventoryBatchEntity
import app.pantryvault.android.data.model.ProductBarcodeEntity
import app.pantryvault.android.data.model.ProductEntity
import app.pantryvault.android.data.model.ProductTagCrossRef
import app.pantryvault.android.data.model.RecipeEntity
import app.pantryvault.android.data.model.RecipeIngredientEntity
import app.pantryvault.android.data.model.TagAliasEntity
import app.pantryvault.android.data.model.TagCategory
import app.pantryvault.android.data.model.TagEntity

@Database(
    entities = [
        ProductEntity::class,
        ProductBarcodeEntity::class,
        InventoryBatchEntity::class,
        TagEntity::class,
        ProductTagCrossRef::class,
        TagAliasEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PantryDatabase : RoomDatabase() {
    abstract fun pantryDao(): PantryDao

    companion object {
        @Volatile
        private var INSTANCE: PantryDatabase? = null

        fun getInstance(context: Context): PantryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PantryDatabase::class.java,
                    "pantryvault.db",
                )
                    .addCallback(SeedTaxonomyCallback)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

private object SeedTaxonomyCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seedDefaultTaxonomy(db)
    }

    fun seedDefaultTaxonomy(db: SupportSQLiteDatabase) {
        val seeds = listOf(
            // Produce
            Triple("spinach", "Spinach", TagCategory.PRODUCE),
            Triple("tomato", "Tomato", TagCategory.PRODUCE),
            Triple("onion", "Onion", TagCategory.PRODUCE),
            Triple("garlic", "Garlic", TagCategory.PRODUCE),
            Triple("carrot", "Carrot", TagCategory.PRODUCE),
            Triple("potato", "Potato", TagCategory.PRODUCE),
            Triple("sweet potato", "Sweet Potato", TagCategory.PRODUCE),
            Triple("broccoli", "Broccoli", TagCategory.PRODUCE),
            Triple("bell pepper", "Bell Pepper", TagCategory.PRODUCE),
            Triple("mushroom", "Mushroom", TagCategory.PRODUCE),
            Triple("zucchini", "Zucchini", TagCategory.PRODUCE),
            Triple("cucumber", "Cucumber", TagCategory.PRODUCE),
            Triple("lettuce", "Lettuce", TagCategory.PRODUCE),
            Triple("kale", "Kale", TagCategory.PRODUCE),
            Triple("avocado", "Avocado", TagCategory.PRODUCE),
            Triple("lemon", "Lemon", TagCategory.PRODUCE),
            Triple("lime", "Lime", TagCategory.PRODUCE),
            Triple("apple", "Apple", TagCategory.PRODUCE),
            Triple("banana", "Banana", TagCategory.PRODUCE),
            Triple("berries", "Berries", TagCategory.PRODUCE),
            Triple("celery", "Celery", TagCategory.PRODUCE),
            Triple("cabbage", "Cabbage", TagCategory.PRODUCE),
            Triple("cauliflower", "Cauliflower", TagCategory.PRODUCE),
            Triple("corn", "Corn", TagCategory.PRODUCE),
            Triple("peas", "Peas", TagCategory.PRODUCE),
            Triple("green beans", "Green Beans", TagCategory.PRODUCE),
            Triple("green onion", "Green Onion", TagCategory.PRODUCE),
            Triple("cilantro", "Cilantro", TagCategory.PRODUCE),
            Triple("parsley", "Parsley", TagCategory.PRODUCE),
            Triple("basil", "Basil", TagCategory.PRODUCE),
            Triple("ginger", "Ginger", TagCategory.PRODUCE),
            Triple("jalapeno", "Jalapeno", TagCategory.PRODUCE),
            // Dairy
            Triple("milk", "Milk", TagCategory.DAIRY),
            Triple("eggs", "Eggs", TagCategory.DAIRY),
            Triple("butter", "Butter", TagCategory.DAIRY),
            Triple("cheese", "Cheese", TagCategory.DAIRY),
            Triple("cheddar", "Cheddar", TagCategory.DAIRY),
            Triple("mozzarella", "Mozzarella", TagCategory.DAIRY),
            Triple("parmesan", "Parmesan", TagCategory.DAIRY),
            Triple("yogurt", "Yogurt", TagCategory.DAIRY),
            Triple("sour cream", "Sour Cream", TagCategory.DAIRY),
            Triple("heavy cream", "Heavy Cream", TagCategory.DAIRY),
            Triple("cream cheese", "Cream Cheese", TagCategory.DAIRY),
            Triple("feta", "Feta", TagCategory.DAIRY),
            // Protein
            Triple("chicken", "Chicken", TagCategory.PROTEIN),
            Triple("beef", "Beef", TagCategory.PROTEIN),
            Triple("pork", "Pork", TagCategory.PROTEIN),
            Triple("bacon", "Bacon", TagCategory.PROTEIN),
            Triple("sausage", "Sausage", TagCategory.PROTEIN),
            Triple("salmon", "Salmon", TagCategory.PROTEIN),
            Triple("tuna", "Tuna", TagCategory.PROTEIN),
            Triple("shrimp", "Shrimp", TagCategory.PROTEIN),
            Triple("tofu", "Tofu", TagCategory.PROTEIN),
            Triple("black beans", "Black Beans", TagCategory.PROTEIN),
            Triple("chickpeas", "Chickpeas", TagCategory.PROTEIN),
            Triple("lentils", "Lentils", TagCategory.PROTEIN),
            Triple("turkey", "Turkey", TagCategory.PROTEIN),
            Triple("ham", "Ham", TagCategory.PROTEIN),
            // Grain & Bakery
            Triple("rice", "Rice", TagCategory.GRAIN),
            Triple("pasta", "Pasta", TagCategory.GRAIN),
            Triple("bread", "Bread", TagCategory.GRAIN),
            Triple("tortilla", "Tortilla", TagCategory.GRAIN),
            Triple("oats", "Oats", TagCategory.GRAIN),
            Triple("flour", "Flour", TagCategory.GRAIN),
            Triple("quinoa", "Quinoa", TagCategory.GRAIN),
            Triple("noodles", "Noodles", TagCategory.GRAIN),
            Triple("breadcrumbs", "Breadcrumbs", TagCategory.GRAIN),
            // Pantry & Spices
            Triple("olive oil", "Olive Oil", TagCategory.SPICE),
            Triple("soy sauce", "Soy Sauce", TagCategory.SPICE),
            Triple("tomato sauce", "Tomato Sauce", TagCategory.OTHER),
            Triple("chicken broth", "Chicken Broth", TagCategory.OTHER),
            Triple("vegetable broth", "Vegetable Broth", TagCategory.OTHER),
            Triple("coconut milk", "Coconut Milk", TagCategory.OTHER),
            Triple("peanut butter", "Peanut Butter", TagCategory.OTHER),
            Triple("honey", "Honey", TagCategory.OTHER),
            Triple("vinegar", "Vinegar", TagCategory.SPICE),
            Triple("mustard", "Mustard", TagCategory.SPICE),
            Triple("salsa", "Salsa", TagCategory.OTHER),
            Triple("pesto", "Pesto", TagCategory.OTHER),
            Triple("hummus", "Hummus", TagCategory.OTHER),
        )

        val insertedIds = mutableMapOf<String, Long>()
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "INSERT OR IGNORE INTO tags (name, display_name, category) VALUES (?, ?, ?)",
            )
            seeds.forEachIndexed { idx, (name, display, cat) ->
                stmt.clearBindings()
                stmt.bindString(1, name)
                stmt.bindString(2, display)
                stmt.bindString(3, cat.name)
                val rowId = stmt.executeInsert()
                if (rowId > 0) {
                    insertedIds[name] = rowId
                } else {
                    insertedIds[name] = (idx + 1).toLong()
                }
            }

            val aliases = listOf(
                "scallions" to "green onion",
                "scallion" to "green onion",
                "spring onion" to "green onion",
                "coriander" to "cilantro",
                "egg" to "eggs",
                "tomatoes" to "tomato",
                "potatoes" to "potato",
                "onions" to "onion",
                "carrots" to "carrot",
                "mushrooms" to "mushroom",
                "peppers" to "bell pepper",
                "baby spinach" to "spinach",
                "greek yogurt" to "yogurt",
                "whipping cream" to "heavy cream",
                "chicken breast" to "chicken",
                "chicken thighs" to "chicken",
                "ground beef" to "beef",
                "spaghetti" to "pasta",
                "penne" to "pasta",
                "macaroni" to "pasta",
                "garbanzo beans" to "chickpeas",
                "marinara" to "tomato sauce",
                "pasta sauce" to "tomato sauce",
            )
            val aliasStmt = db.compileStatement(
                "INSERT OR IGNORE INTO tag_aliases (alias, tag_id) VALUES (?, ?)",
            )
            aliases.forEach { (alias, targetName) ->
                val tagId = insertedIds[targetName]
                if (tagId != null) {
                    aliasStmt.clearBindings()
                    aliasStmt.bindString(1, alias)
                    aliasStmt.bindLong(2, tagId)
                    aliasStmt.executeInsert()
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
