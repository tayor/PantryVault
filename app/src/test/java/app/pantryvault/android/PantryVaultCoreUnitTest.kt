package app.pantryvault.android

import app.pantryvault.android.domain.BarcodeNormalizer
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.domain.FreshnessLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PantryVaultCoreUnitTest {

    @Test
    fun barcodeNormalizerHandlesUpcAAndEan13() {
        val upcA = BarcodeNormalizer.lookupCandidates(" 012345678905 ")
        assertEquals(listOf("012345678905", "0012345678905"), upcA)

        val ean13 = BarcodeNormalizer.lookupCandidates("0012345678905")
        assertEquals(listOf("0012345678905", "012345678905"), ean13)

        assertTrue(BarcodeNormalizer.lookupCandidates("   ").isEmpty())
    }

    @Test
    fun freshnessCalculatorClassifiesNoExpiryAndExpired() {
        val noExpiry = FreshnessCalculator.evaluate(expirationEpochDay = null, todayEpochDay = 20_000L)
        assertEquals(FreshnessLevel.NO_EXPIRY, noExpiry.level)

        val expired = FreshnessCalculator.evaluate(expirationEpochDay = 19_998L, todayEpochDay = 20_000L)
        assertEquals(FreshnessLevel.EXPIRED, expired.level)
        assertEquals(-2L, expired.daysRemaining)
    }

    @Test
    fun freshnessCalculatorClassifiesCriticalAndFresh() {
        val today = FreshnessCalculator.evaluate(expirationEpochDay = 20_000L, todayEpochDay = 20_000L)
        assertEquals(FreshnessLevel.CRITICAL, today.level)

        val fresh = FreshnessCalculator.evaluate(expirationEpochDay = 20_020L, todayEpochDay = 20_000L)
        assertTrue(fresh.level == FreshnessLevel.FRESH || fresh.level == FreshnessLevel.LONG_TERM)
    }
}
