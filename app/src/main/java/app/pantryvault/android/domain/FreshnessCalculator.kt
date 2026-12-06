package app.pantryvault.android.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

enum class FreshnessLevel {
    EXPIRED,
    CRITICAL,
    EXPIRING_SOON,
    FRESH,
    LONG_TERM,
    NO_EXPIRY,
}

data class FreshnessInfo(
    val level: FreshnessLevel,
    val daysRemaining: Long?,
    val badgeText: String,
    val shortBadgeText: String,
    val accessibleDescription: String,
)

object FreshnessCalculator {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun formatEpochDay(epochDay: Long?): String {
        if (epochDay == null) return "No expiry"
        val date = LocalDate.ofEpochDay(epochDay)
        val today = LocalDate.now()
        return if (date.year == today.year) {
            date.format(shortDateFormatter)
        } else {
            date.format(fullDateFormatter)
        }
    }

    fun evaluate(
        expirationEpochDay: Long?,
        todayEpochDay: Long = todayEpochDay(),
    ): FreshnessInfo {
        if (expirationEpochDay == null) {
            return FreshnessInfo(
                level = FreshnessLevel.NO_EXPIRY,
                daysRemaining = null,
                badgeText = "No expiry",
                shortBadgeText = "—",
                accessibleDescription = "no expiration date",
            )
        }

        val diff = expirationEpochDay - todayEpochDay
        val dateStr = formatEpochDay(expirationEpochDay)

        return when {
            diff < 0L -> {
                val overdue = abs(diff)
                val badge = if (overdue == 1L) "Expired 1d ago" else "Expired ${overdue}d ago"
                val shortBadge = "-${overdue}d"
                val a11y = if (overdue == 1L) "expired yesterday" else "expired $overdue days ago"
                FreshnessInfo(FreshnessLevel.EXPIRED, diff, badge, shortBadge, a11y)
            }
            diff == 0L -> FreshnessInfo(
                level = FreshnessLevel.CRITICAL,
                daysRemaining = 0L,
                badgeText = "Expires today",
                shortBadgeText = "Today",
                accessibleDescription = "expires today",
            )
            diff == 1L -> FreshnessInfo(
                level = FreshnessLevel.CRITICAL,
                daysRemaining = 1L,
                badgeText = "Tomorrow",
                shortBadgeText = "1d",
                accessibleDescription = "expires tomorrow",
            )
            diff in 2L..3L -> FreshnessInfo(
                level = FreshnessLevel.EXPIRING_SOON,
                daysRemaining = diff,
                badgeText = "In ${diff}d",
                shortBadgeText = "${diff}d",
                accessibleDescription = "expires in $diff days",
            )
            diff in 4L..7L -> FreshnessInfo(
                level = FreshnessLevel.FRESH,
                daysRemaining = diff,
                badgeText = "In ${diff}d",
                shortBadgeText = "${diff}d",
                accessibleDescription = "expires in $diff days",
            )
            else -> FreshnessInfo(
                level = FreshnessLevel.LONG_TERM,
                daysRemaining = diff,
                badgeText = dateStr,
                shortBadgeText = dateStr,
                accessibleDescription = "expires on $dateStr",
            )
        }
    }

    fun formatQuantity(quantity: Double, unit: String): String {
        val formatted = if (quantity % 1.0 == 0.0) {
            quantity.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", quantity).trimEnd('0').trimEnd('.')
        }
        return "$formatted $unit"
    }
}
