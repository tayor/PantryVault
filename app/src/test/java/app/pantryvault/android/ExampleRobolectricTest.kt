package app.pantryvault.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.pantryvault.android.data.backup.BackupException
import app.pantryvault.android.data.backup.BackupExportType
import app.pantryvault.android.data.backup.BackupManager
import app.pantryvault.android.data.backup.RestoreMode
import app.pantryvault.android.data.db.PantryDatabase
import app.pantryvault.android.data.model.DateType
import app.pantryvault.android.data.model.RecipeEntity
import app.pantryvault.android.data.model.RecipeIngredientEntity
import app.pantryvault.android.data.model.StorageLocation
import app.pantryvault.android.domain.BarcodeNormalizer
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.domain.FreshnessLevel
import app.pantryvault.android.domain.PantryRepository
import app.pantryvault.android.domain.RecipeMatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: PantryDatabase
    private lateinit var repo: PantryRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PantryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PantryRepository(context, db.pantryDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name and zero network permissions verified`() {
        assertEquals("PantryVault", context.getString(R.string.app_name))
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val perms = pkgInfo.requestedPermissions?.toSet() ?: emptySet()
        assertFalse("INTERNET permission must never be present", perms.contains(Manifest.permission.INTERNET))
        assertFalse("ACCESS_NETWORK_STATE must never be present", perms.contains(Manifest.permission.ACCESS_NETWORK_STATE))
    }

    @Test
    fun `barcode normalization handles UPC-A and EAN-13 leading zero equivalence`() {
        val upcCandidates = BarcodeNormalizer.lookupCandidates("049000028904")
        assertTrue(upcCandidates.contains("049000028904"))
        assertTrue(upcCandidates.contains("0049000028904"))

        val eanCandidates = BarcodeNormalizer.lookupCandidates("0049000028904")
        assertTrue(eanCandidates.contains("0049000028904"))
        assertTrue(eanCandidates.contains("049000028904"))
    }

    @Test
    fun `FEFO batch isolation, local barcode learning, and 3-day widget window`() = runTest {
        val today = FreshnessCalculator.todayEpochDay()
        val milkTag = repo.createOrGetTag("Milk")

        // Teach unknown barcode with batch expiring in 4 days (outside 3d widget window)
        repo.addBatchForNewProduct(
            name = "Whole Milk 1L",
            brand = "FarmFresh",
            location = StorageLocation.FRIDGE,
            subLocation = "Door",
            quantity = 1.0,
            unit = "bottle",
            expirationEpochDay = today + 4L,
            dateType = DateType.USE_BY,
            rememberShelfLife = true,
            barcodeValue = "049000028904",
            barcodeFormat = "UPC_A",
            tagIds = listOf(milkTag.id),
            batchNotes = null,
        )

        // Lookup with EAN-13 leading zero variant -> must hit offline dictionary!
        val hit = repo.lookupBarcode("0049000028904")
        assertNotNull(hit.product)
        assertEquals("Whole Milk 1L", hit.product!!.product.name)

        // Add second batch of same product expiring in 2 days (inside 3d widget window)
        repo.addBatchForExistingProduct(
            productId = hit.product.product.id,
            location = StorageLocation.FRIDGE,
            subLocation = "Top Shelf",
            quantity = 2.0,
            unit = "bottle",
            expirationEpochDay = today + 2L,
            dateType = DateType.USE_BY,
            batchNotes = null,
        )

        val fefo = repo.activeBatchesFefo.first()
        assertEquals(2, fefo.size)
        assertEquals(today + 2L, fefo[0].batch.expirationEpochDay)
        assertEquals(today + 4L, fefo[1].batch.expirationEpochDay)

        // Widget 3-day window includes +2d batch and excludes +4d batch
        val widgetBatches = repo.getExpiringBatchesForWidget(today)
        assertEquals(1, widgetBatches.size)
        assertEquals(today + 2L, widgetBatches.first().batch.expirationEpochDay)
    }

    @Test
    fun `recipe rescue matching ranks expiring ingredients highest and excludes staples`() = runTest {
        val today = FreshnessCalculator.todayEpochDay()
        val spinachTag = repo.createOrGetTag("Spinach")
        val eggsTag = repo.createOrGetTag("Eggs")
        val saltTag = repo.createOrGetTag("Salt")

        repo.addBatchForNewProduct(
            name = "Baby Spinach",
            brand = null,
            location = StorageLocation.FRIDGE,
            subLocation = null,
            quantity = 1.0,
            unit = "pack",
            expirationEpochDay = today + 1L, // Tomorrow -> urgent!
            dateType = DateType.USE_BY,
            rememberShelfLife = true,
            barcodeValue = null,
            barcodeFormat = null,
            tagIds = listOf(spinachTag.id),
            batchNotes = null,
        )
        repo.addBatchForNewProduct(
            name = "Pasture Eggs",
            brand = null,
            location = StorageLocation.FRIDGE,
            subLocation = null,
            quantity = 12.0,
            unit = "pcs",
            expirationEpochDay = today + 10L, // Fresh
            dateType = DateType.BEST_BY,
            rememberShelfLife = true,
            barcodeValue = null,
            barcodeFormat = null,
            tagIds = listOf(eggsTag.id),
            batchNotes = null,
        )

        repo.saveRecipe(
            recipe = RecipeEntity(title = "Spinach Scramble", servings = 2, instructions = "1. Cook spinach and eggs."),
            ingredients = listOf(
                RecipeIngredientEntity(recipeId = 0, tagId = spinachTag.id, displayText = "2 cups spinach"),
                RecipeIngredientEntity(recipeId = 0, tagId = eggsTag.id, displayText = "3 eggs"),
                RecipeIngredientEntity(recipeId = 0, tagId = saltTag.id, displayText = "Pinch of salt", isPantryStaple = true),
            ),
        )

        val scored = RecipeMatcher.scoreRecipes(
            recipes = repo.allRecipes.first(),
            activeBatches = repo.activeBatchesFefo.first(),
            todayEpochDay = today,
            strictStaplesMode = false,
        )
        assertEquals(1, scored.size)
        val top = scored.first()
        assertEquals(1.0, top.coverageScore, 0.001)
        assertEquals(0.75, top.urgencyBonus, 0.001) // Tomorrow = (4-1)/4 = 0.75
        assertEquals(1, top.urgentMatches.size)
        assertEquals("Spinach", top.urgentMatches.first().tag.displayName)
    }

    @Test
    fun `JSON backup export and restore roundtrip preserves data and rejects future schema`() = runTest {
        val today = FreshnessCalculator.todayEpochDay()
        val tag = repo.createOrGetTag("Pasta")
        repo.addBatchForNewProduct(
            name = "Bronze Cut Penne",
            brand = "DeCecco",
            location = StorageLocation.PANTRY,
            subLocation = null,
            quantity = 500.0,
            unit = "g",
            expirationEpochDay = today + 180L,
            dateType = DateType.BEST_BY,
            rememberShelfLife = false,
            barcodeValue = "8001250120410",
            barcodeFormat = "EAN_13",
            tagIds = listOf(tag.id),
            batchNotes = null,
        )

        val backupManager = BackupManager(db)
        val json = backupManager.exportToJson(BackupExportType.FULL)
        val summary = backupManager.importFromJson(json, RestoreMode.REPLACE_ALL)

        assertEquals(1, summary.productsImported)
        assertEquals(1, summary.barcodesImported)
        assertEquals(1, summary.batchesImported)

        val lookup = repo.lookupBarcode("8001250120410")
        assertNotNull(lookup.product)
        assertEquals("Bronze Cut Penne", lookup.product!!.product.name)

        // Verify future schema version rejected cleanly
        try {
            backupManager.parseAndValidate("""{"schema_version": 2, "export_type": "FULL"}""")
            fail("Expected BackupException for schema_version 2")
        } catch (e: BackupException) {
            assertTrue(e.message!!.contains("v2"))
        }
    }

    @Test
    fun `freshness calculator evaluates boundary days accurately`() {
        val today = 20_000L
        assertEquals(FreshnessLevel.EXPIRED, FreshnessCalculator.evaluate(today - 2, today).level)
        assertEquals(FreshnessLevel.CRITICAL, FreshnessCalculator.evaluate(today, today).level)
        assertEquals(FreshnessLevel.CRITICAL, FreshnessCalculator.evaluate(today + 1, today).level)
        assertEquals(FreshnessLevel.EXPIRING_SOON, FreshnessCalculator.evaluate(today + 3, today).level)
        assertEquals(FreshnessLevel.FRESH, FreshnessCalculator.evaluate(today + 5, today).level)
        assertEquals(FreshnessLevel.LONG_TERM, FreshnessCalculator.evaluate(today + 20, today).level)
        assertEquals(FreshnessLevel.NO_EXPIRY, FreshnessCalculator.evaluate(null, today).level)
    }
}
