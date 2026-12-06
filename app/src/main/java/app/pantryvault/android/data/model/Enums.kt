package app.pantryvault.android.data.model

enum class StorageLocation(val label: String) {
    FRIDGE("Fridge"),
    FREEZER("Freezer"),
    PANTRY("Pantry"),
    ;

    companion object {
        fun fromString(value: String?): StorageLocation =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FRIDGE
    }
}

enum class BatchStatus {
    ACTIVE,
    CONSUMED,
    DISCARDED,
    ;

    companion object {
        fun fromString(value: String?): BatchStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ACTIVE
    }
}

enum class DateType(val label: String) {
    USE_BY("Use By"),
    BEST_BY("Best By"),
    FROZEN_ON("Frozen On"),
    OPENED_ON("Opened On"),
    ;

    companion object {
        fun fromString(value: String?): DateType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BEST_BY
    }
}

enum class TagCategory(val label: String) {
    PRODUCE("Produce"),
    DAIRY("Dairy"),
    PROTEIN("Protein"),
    GRAIN("Grain"),
    SPICE("Spice"),
    OTHER("Other"),
    ;

    companion object {
        fun fromString(value: String?): TagCategory =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OTHER
    }
}

enum class InventorySortMode(val label: String) {
    EXPIRING_SOONEST("Expiring Soonest"),
    RECENTLY_ADDED("Recently Added"),
    ALPHABETICAL("A–Z"),
    GROUPED_BY_PRODUCT("Grouped by Product"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class RecipeFilterMode(val label: String) {
    RESCUE_EXPIRING("Rescue Expiring"),
    READY_TO_COOK("Ready (100%)"),
    ALMOST_READY("Almost Ready"),
    ALL("All Recipes"),
}

object StandardUnits {
    val ALL = listOf("pcs", "g", "kg", "ml", "L", "oz", "lb", "pack", "bottle", "can", "bunch")
}
