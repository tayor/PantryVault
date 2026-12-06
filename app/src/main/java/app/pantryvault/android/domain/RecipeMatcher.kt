package app.pantryvault.android.domain

import app.pantryvault.android.data.model.BatchStatus
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.RecipeFilterMode
import app.pantryvault.android.data.model.RecipeWithIngredients
import app.pantryvault.android.data.model.TagAliasEntity
import app.pantryvault.android.data.model.TagEntity

data class ActiveTagStatus(
    val tag: TagEntity,
    val minDaysUntilExpiry: Long,
    val hasUrgentBatch: Boolean,
    val earliestBatch: BatchWithProduct,
)

data class UrgentTagMatch(
    val tag: TagEntity,
    val daysUntilExpiry: Long,
)

data class ScoredRecipe(
    val recipeWithIngredients: RecipeWithIngredients,
    val coverageScore: Double,
    val urgencyBonus: Double,
    val compositeRankScore: Double,
    val matchedRequiredCount: Int,
    val totalRequiredCount: Int,
    val missingRequiredTags: List<TagEntity>,
    val urgentMatches: List<UrgentTagMatch>,
    val matchedTagIds: Set<Long>,
) {
    val missingCount: Int get() = missingRequiredTags.size
    val isReadyToCook: Boolean get() = totalRequiredCount > 0 && missingRequiredTags.isEmpty()
}

data class ParsedPlainTextRecipe(
    val title: String,
    val ingredientLines: List<String>,
    val instructions: String,
)

object RecipeMatcher {

    private val commonStapleKeywords = setOf(
        "salt", "sea salt", "kosher salt", "black pepper", "pepper",
        "water", "warm water", "cold water", "cooking oil", "vegetable oil",
        "canola oil", "olive oil", "neutral oil", "oil", "sugar",
    )

    fun buildActiveTagMap(
        activeBatches: List<BatchWithProduct>,
        todayEpochDay: Long = FreshnessCalculator.todayEpochDay(),
        includeRecentlyExpired: Boolean = false,
    ): Map<Long, ActiveTagStatus> {
        val minAllowedEpochDay = if (includeRecentlyExpired) todayEpochDay - 2L else todayEpochDay
        val eligible = activeBatches.filter { bwp ->
            bwp.batchStatus == BatchStatus.ACTIVE &&
                bwp.batch.quantityRemaining > 0.0 &&
                (bwp.batch.expirationEpochDay == null || bwp.batch.expirationEpochDay >= minAllowedEpochDay)
        }

        val map = mutableMapOf<Long, ActiveTagStatus>()
        for (bwp in eligible) {
            val daysUntilExpiry = bwp.batch.expirationEpochDay?.let { it - todayEpochDay } ?: Long.MAX_VALUE
            val isUrgent = daysUntilExpiry <= 3L
            for (tag in bwp.tags) {
                val existing = map[tag.id]
                if (existing == null || daysUntilExpiry < existing.minDaysUntilExpiry) {
                    map[tag.id] = ActiveTagStatus(
                        tag = tag,
                        minDaysUntilExpiry = daysUntilExpiry,
                        hasUrgentBatch = isUrgent,
                        earliestBatch = bwp,
                    )
                }
            }
        }
        return map
    }

    fun scoreRecipes(
        recipes: List<RecipeWithIngredients>,
        activeBatches: List<BatchWithProduct>,
        todayEpochDay: Long = FreshnessCalculator.todayEpochDay(),
        strictStaplesMode: Boolean = false,
        includeRecentlyExpired: Boolean = false,
    ): List<ScoredRecipe> {
        val activeTagMap = buildActiveTagMap(
            activeBatches = activeBatches,
            todayEpochDay = todayEpochDay,
            includeRecentlyExpired = includeRecentlyExpired,
        )

        return recipes.map { rwi ->
            val requiredIngredients = rwi.ingredients.filter { item ->
                val ing = item.ingredient
                !ing.isOptional && (strictStaplesMode || !ing.isPantryStaple) && item.tag != null
            }

            val requiredTagsById = linkedMapOf<Long, TagEntity>()
            requiredIngredients.forEach { item ->
                val tag = item.tag ?: return@forEach
                requiredTagsById.putIfAbsent(tag.id, tag)
            }

            val matchedRequiredIds = requiredTagsById.keys.filter { activeTagMap.containsKey(it) }.toSet()
            val missingRequired = requiredTagsById.filterKeys { !matchedRequiredIds.contains(it) }.values.toList()

            val allLinkedTagIds = rwi.ingredients.mapNotNull { it.tag?.id }.toSet()
            val allMatchedTagIds = allLinkedTagIds.filter { activeTagMap.containsKey(it) }.toSet()

            val coverage = when {
                requiredTagsById.isNotEmpty() -> matchedRequiredIds.size.toDouble() / requiredTagsById.size.toDouble()
                allLinkedTagIds.isNotEmpty() -> allMatchedTagIds.size.toDouble() / allLinkedTagIds.size.toDouble()
                else -> 0.0
            }

            val urgentMatches = allMatchedTagIds
                .mapNotNull { tagId ->
                    val status = activeTagMap[tagId] ?: return@mapNotNull null
                    if (status.hasUrgentBatch) {
                        UrgentTagMatch(status.tag, status.minDaysUntilExpiry)
                    } else {
                        null
                    }
                }
                .sortedBy { it.daysUntilExpiry }

            val urgencyBonus = urgentMatches.sumOf { match ->
                val clampedDays = match.daysUntilExpiry.coerceAtLeast(0L).coerceAtMost(3L)
                (4.0 - clampedDays.toDouble()) / 4.0
            }

            val composite = (coverage * 100.0) + (urgencyBonus * 25.0)

            ScoredRecipe(
                recipeWithIngredients = rwi,
                coverageScore = coverage,
                urgencyBonus = urgencyBonus,
                compositeRankScore = composite,
                matchedRequiredCount = matchedRequiredIds.size,
                totalRequiredCount = requiredTagsById.size,
                missingRequiredTags = missingRequired,
                urgentMatches = urgentMatches,
                matchedTagIds = allMatchedTagIds,
            )
        }.sortedWith(
            compareByDescending<ScoredRecipe> { it.compositeRankScore }
                .thenByDescending { it.urgencyBonus }
                .thenByDescending { it.coverageScore }
                .thenBy { it.recipeWithIngredients.recipe.title.lowercase() },
        )
    }

    fun filterScoredRecipes(
        scored: List<ScoredRecipe>,
        mode: RecipeFilterMode,
        requiredTagId: Long? = null,
    ): List<ScoredRecipe> {
        val tagFiltered = if (requiredTagId != null) {
            scored.filter { sr ->
                sr.recipeWithIngredients.ingredients.any { it.ingredient.tagId == requiredTagId }
            }
        } else {
            scored
        }

        return when (mode) {
            RecipeFilterMode.RESCUE_EXPIRING -> {
                val rescue = tagFiltered.filter { it.urgencyBonus > 0.0 && it.coverageScore >= 0.5 }
                if (rescue.isNotEmpty()) rescue else tagFiltered.filter { it.urgencyBonus > 0.0 }
            }
            RecipeFilterMode.READY_TO_COOK -> tagFiltered.filter { it.coverageScore >= 0.999 && it.totalRequiredCount > 0 }
            RecipeFilterMode.ALMOST_READY -> tagFiltered.filter { it.missingCount in 1..2 && it.totalRequiredCount > 0 }
            RecipeFilterMode.ALL -> tagFiltered
        }
    }

    /**
     * Locally matches free-text ingredient lines against known tags and culinary aliases.
     */
    fun suggestTagForIngredientText(
        displayText: String,
        tags: List<TagEntity>,
        aliases: List<TagAliasEntity>,
    ): TagEntity? {
        val normalized = " ${displayText.lowercase().replace(Regex("[^a-z0-9\\s]"), " ")} "
            .replace(Regex("\\s+"), " ")
        if (normalized.isBlank()) return null

        val tagsById = tags.associateBy { it.id }

        // Build candidate phrases sorted longest-first so multi-word ingredients win (e.g. "bell pepper" over "pepper")
        val phraseToTag = mutableListOf<Pair<String, TagEntity>>()
        tags.forEach { tag ->
            phraseToTag.add(tag.name.lowercase() to tag)
            if (tag.displayName.lowercase() != tag.name.lowercase()) {
                phraseToTag.add(tag.displayName.lowercase() to tag)
            }
        }
        aliases.forEach { alias ->
            val target = tagsById[alias.tagId]
            if (target != null) {
                phraseToTag.add(alias.alias.lowercase() to target)
            }
        }

        val sorted = phraseToTag.sortedByDescending { it.first.length }
        for ((phrase, tag) in sorted) {
            if (phrase.isBlank()) continue
            if (normalized.contains(" $phrase ") || normalized.contains(" ${phrase}s ") || normalized.contains(" ${phrase}es ")) {
                return tag
            }
        }
        return null
    }

    fun isLikelyStaple(displayText: String): Boolean {
        val lower = displayText.lowercase().trim()
        return commonStapleKeywords.any { staple ->
            lower == staple || lower.endsWith(" $staple") || lower.contains(" $staple,") || lower.contains(" $staple ")
        }
    }

    /**
     * Parses a plain-text recipe pasted from the local clipboard into title, ingredients, and instructions.
     */
    fun parsePlainTextRecipe(rawText: String): ParsedPlainTextRecipe {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return ParsedPlainTextRecipe("", emptyList(), "")
        }

        var title = ""
        val ingredients = mutableListOf<String>()
        val instructions = mutableListOf<String>()
        var section = "AUTO"

        val ingredientHeaderRegex = Regex("^(ingredients|what you need|you will need)[:\\s-]*$", RegexOption.IGNORE_CASE)
        val instructionHeaderRegex = Regex("^(instructions|directions|method|steps|preparation)[:\\s-]*$", RegexOption.IGNORE_CASE)
        val numberedStepRegex = Regex("^(\\d+[.)]|step\\s+\\d+[:.)]?)\\s+.+", RegexOption.IGNORE_CASE)
        val bulletPrefixRegex = Regex("^[-*•+]\\s*")
        val measurementRegex = Regex(
            "^(\\d+([./]\\d+)?|\\d+\\s+\\d+/\\d+|[¼½¾⅓⅔])\\s*(cup|cups|tbsp|tsp|oz|lb|lbs|g|kg|ml|l|clove|cloves|can|cans|slice|slices|bunch|pinch|dash|pack|pkg)?\\b",
            RegexOption.IGNORE_CASE,
        )

        lines.forEachIndexed { idx, line ->
            when {
                ingredientHeaderRegex.matches(line) -> section = "INGREDIENTS"
                instructionHeaderRegex.matches(line) -> section = "INSTRUCTIONS"
                idx == 0 && !measurementRegex.containsMatchIn(line) && !numberedStepRegex.matches(line) && line.length <= 80 -> {
                    title = line.removePrefix("#").trim()
                }
                section == "INGREDIENTS" -> {
                    ingredients.add(line.replace(bulletPrefixRegex, "").trim())
                }
                section == "INSTRUCTIONS" -> {
                    instructions.add(line)
                }
                else -> {
                    val cleaned = line.replace(bulletPrefixRegex, "").trim()
                    if (numberedStepRegex.matches(cleaned) || cleaned.length > 70) {
                        instructions.add(cleaned)
                    } else if (measurementRegex.containsMatchIn(cleaned) || line.startsWith("-") || line.startsWith("•") || line.startsWith("*")) {
                        ingredients.add(cleaned)
                    } else if (instructions.isEmpty() && ingredients.size < 20) {
                        ingredients.add(cleaned)
                    } else {
                        instructions.add(cleaned)
                    }
                }
            }
        }

        val formattedInstructions = instructions.mapIndexed { idx, step ->
            val stripped = step.replace(Regex("^\\d+[.)]\\s*"), "").trim()
            "${idx + 1}. $stripped"
        }.joinToString("\n")

        return ParsedPlainTextRecipe(
            title = title,
            ingredientLines = ingredients,
            instructions = formattedInstructions,
        )
    }
}
