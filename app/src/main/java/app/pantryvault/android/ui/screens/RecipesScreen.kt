package app.pantryvault.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.RecipeEntity
import app.pantryvault.android.data.model.RecipeFilterMode
import app.pantryvault.android.data.model.RecipeIngredientEntity
import app.pantryvault.android.data.model.RecipeWithIngredients
import app.pantryvault.android.data.model.TagAliasEntity
import app.pantryvault.android.data.model.TagEntity
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.domain.RecipeMatcher
import app.pantryvault.android.domain.ScoredRecipe
import app.pantryvault.android.ui.theme.LocalFreshnessColors
import app.pantryvault.android.ui.viewmodel.RecipeUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipesScreen(
    uiState: RecipeUiState,
    scoredRecipes: List<ScoredRecipe>,
    activeBatches: List<BatchWithProduct>,
    allTags: List<TagEntity>,
    tagAliases: List<TagAliasEntity>,
    onSelectSubTab: (Int) -> Unit,
    onSelectFilterMode: (RecipeFilterMode) -> Unit,
    onClearTagFilter: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCreateTag: suspend (String) -> TagEntity,
    onSaveRecipe: (RecipeEntity, List<RecipeIngredientEntity>) -> Unit,
    onToggleFavorite: (RecipeEntity) -> Unit,
    onDeleteRecipe: (RecipeEntity) -> Unit,
    onDeductCookedBatches: (Map<Long, Double>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedRecipeForDetail by remember { mutableStateOf<ScoredRecipe?>(null) }
    var editingRecipe by remember { mutableStateOf<RecipeWithIngredients?>(null) }
    var showCreateRecipeSheet by remember { mutableStateOf(false) }

    val displayedRecipes = remember(scoredRecipes, uiState) {
        val base = if (uiState.selectedSubTab == 0) {
            RecipeMatcher.filterScoredRecipes(
                scored = scoredRecipes,
                mode = uiState.filterMode,
                requiredTagId = uiState.filterTagId,
            )
        } else {
            scoredRecipes.sortedWith(
                compareByDescending<ScoredRecipe> { it.recipeWithIngredients.recipe.isFavorite }
                    .thenBy { it.recipeWithIngredients.recipe.title.lowercase() },
            )
        }
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) base
        else base.filter { sr ->
            sr.recipeWithIngredients.recipe.title.lowercase().contains(q) ||
                sr.recipeWithIngredients.ingredients.any {
                    it.ingredient.displayText.lowercase().contains(q) ||
                        (it.tag?.displayName?.lowercase()?.contains(q) == true)
                }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text("Cook & Rescue", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Local tag-matched suggestions from your cookbook",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )

            SecondaryTabRow(selectedTabIndex = uiState.selectedSubTab) {
                Tab(
                    selected = uiState.selectedSubTab == 0,
                    onClick = { onSelectSubTab(0) },
                    text = { Text("Suggested") },
                    modifier = Modifier.testTag("recipes_tab_suggested"),
                )
                Tab(
                    selected = uiState.selectedSubTab == 1,
                    onClick = { onSelectSubTab(1) },
                    text = { Text("My Recipes (${scoredRecipes.size})") },
                    modifier = Modifier.testTag("recipes_tab_my_recipes"),
                )
            }

            if (uiState.selectedSubTab == 0) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(RecipeFilterMode.entries) { mode ->
                        FilterChip(
                            selected = uiState.filterMode == mode,
                            onClick = { onSelectFilterMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("recipe_filter_${mode.name.lowercase()}"),
                        )
                    }
                }
                if (uiState.filterTagName != null) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        InputChip(
                            selected = true,
                            onClick = onClearTagFilter,
                            label = { Text("Filtered by: ${uiState.filterTagName}") },
                            leadingIcon = { Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear tag filter", modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search your saved recipes...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("recipe_search_input"),
                )
            }

            if (scoredRecipes.isEmpty()) {
                RecipeEmptyState(onAddRecipe = { showCreateRecipeSheet = true })
            } else if (displayedRecipes.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("No recipes match this filter yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (uiState.filterMode == RecipeFilterMode.RESCUE_EXPIRING) {
                            "No saved recipes currently use ingredients expiring within 3 days."
                        } else {
                            "Try switching filter modes or adding more recipes to your personal cookbook."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(onClick = { onSelectFilterMode(RecipeFilterMode.ALL) }) {
                        Text("Show All Recipes")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(displayedRecipes, key = { it.recipeWithIngredients.recipe.id }) { scored ->
                        ScoredRecipeCard(
                            scored = scored,
                            onClick = { selectedRecipeForDetail = scored },
                            onToggleFavorite = { onToggleFavorite(scored.recipeWithIngredients.recipe) },
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showCreateRecipeSheet = true },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("New Recipe") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_recipe_fab"),
        )
    }

    selectedRecipeForDetail?.let { current ->
        val freshScored = scoredRecipes.firstOrNull {
            it.recipeWithIngredients.recipe.id == current.recipeWithIngredients.recipe.id
        } ?: current
        RecipeDetailSheet(
            scored = freshScored,
            activeBatches = activeBatches,
            onToggleFavorite = { onToggleFavorite(freshScored.recipeWithIngredients.recipe) },
            onEdit = {
                selectedRecipeForDetail = null
                editingRecipe = freshScored.recipeWithIngredients
            },
            onDelete = {
                onDeleteRecipe(freshScored.recipeWithIngredients.recipe)
                selectedRecipeForDetail = null
            },
            onDeductCooked = onDeductCookedBatches,
            onDismiss = { selectedRecipeForDetail = null },
        )
    }

    if (showCreateRecipeSheet || editingRecipe != null) {
        RecipeEditorSheet(
            existing = editingRecipe,
            allTags = allTags,
            tagAliases = tagAliases,
            onCreateTag = onCreateTag,
            onSave = { recipe, ingredients ->
                onSaveRecipe(recipe, ingredients)
                showCreateRecipeSheet = false
                editingRecipe = null
            },
            onDismiss = {
                showCreateRecipeSheet = false
                editingRecipe = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoredRecipeCard(
    scored: ScoredRecipe,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val recipe = scored.recipeWithIngredients.recipe
    val freshnessColors = LocalFreshnessColors.current
    val pct = (scored.coverageScore * 100).toInt()

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("recipe_card_${recipe.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(recipe.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val meta = buildList {
                        recipe.prepTimeMinutes?.let { add("Prep ${it}m") }
                        recipe.cookTimeMinutes?.let { add("Cook ${it}m") }
                        add("${recipe.servings} servings")
                    }.joinToString(" • ")
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (recipe.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (recipe.isFavorite) "Remove favorite" else "Favorite recipe",
                        tint = if (recipe.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (scored.urgentMatches.isNotEmpty()) {
                val summary = scored.urgentMatches.joinToString(", ") { match ->
                    val label = when {
                        match.daysUntilExpiry <= 0L -> "Today"
                        match.daysUntilExpiry == 1L -> "Tomorrow"
                        else -> "${match.daysUntilExpiry}d"
                    }
                    "${match.tag.displayName} ($label)"
                }
                Surface(
                    color = freshnessColors.soonBg,
                    contentColor = freshnessColors.soonFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Uses ${scored.urgentMatches.size} expiring: $summary",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Coverage Match Bar
            if (scored.totalRequiredCount > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (scored.isReadyToCook) {
                                "Ready to cook (100% matched)"
                            } else {
                                "${scored.matchedRequiredCount}/${scored.totalRequiredCount} required ingredients on hand"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (scored.isReadyToCook) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { scored.coverageScore.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                    )
                }
            }

            if (scored.missingRequiredTags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    scored.missingRequiredTags.take(4).forEach { missing ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "Missing: ${missing.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipeDetailSheet(
    scored: ScoredRecipe,
    activeBatches: List<BatchWithProduct>,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDeductCooked: (Map<Long, Double>) -> Unit,
    onDismiss: () -> Unit,
) {
    val recipe = scored.recipeWithIngredients.recipe
    val activeTagMap = remember(activeBatches) { RecipeMatcher.buildActiveTagMap(activeBatches) }
    val freshnessColors = LocalFreshnessColors.current
    var showCookedConfirmDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (recipe.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (recipe.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("recipe_detail_edit_btn")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit recipe")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("recipe_detail_delete_btn")) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete recipe")
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                recipe.prepTimeMinutes?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Prep ${it}m", style = MaterialTheme.typography.bodySmall)
                    }
                }
                recipe.cookTimeMinutes?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Cook ${it}m", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("${recipe.servings} servings", style = MaterialTheme.typography.bodySmall)
            }

            if (!recipe.description.isNullOrBlank()) {
                Text(recipe.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            HorizontalDivider()

            Text("Ingredients", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            scored.recipeWithIngredients.ingredients.sortedBy { it.ingredient.sortOrder }.forEach { item ->
                val tag = item.tag
                val status = tag?.let { activeTagMap[it.id] }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val (icon, tint) = when {
                        status != null && status.hasUrgentBatch -> Icons.Default.Schedule to freshnessColors.soonFg
                        status != null -> Icons.Default.CheckCircle to MaterialTheme.colorScheme.primary
                        item.ingredient.isPantryStaple -> Icons.Default.CheckCircle to MaterialTheme.colorScheme.onSurfaceVariant
                        else -> Icons.Default.RadioButtonUnchecked to MaterialTheme.colorScheme.outline
                    }
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.ingredient.displayText, style = MaterialTheme.typography.bodyMedium)
                        val note = buildList {
                            tag?.let { add("#${it.displayName}") }
                            if (item.ingredient.isPantryStaple) add("Staple")
                            if (item.ingredient.isOptional) add("Optional")
                            if (status != null && status.hasUrgentBatch) {
                                add("Expiring soon!")
                            }
                        }.joinToString(" • ")
                        if (note.isNotEmpty()) {
                            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (recipe.instructions.isNotBlank()) {
                HorizontalDivider()
                Text("Instructions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(recipe.instructions, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = { showCookedConfirmDialog = true },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("i_cooked_this_button"),
            ) {
                Icon(Icons.Default.Restaurant, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("I Cooked This — Deduct Stock")
            }
        }
    }

    if (showCookedConfirmDialog) {
        val matchedBatches = remember(scored, activeTagMap) {
            scored.matchedTagIds.mapNotNull { activeTagMap[it]?.earliestBatch }.distinctBy { it.batch.id }
        }
        val selectedMap = remember(matchedBatches) {
            mutableStateMapOf<Long, Boolean>().apply {
                matchedBatches.forEach { put(it.batch.id, true) }
            }
        }

        AlertDialog(
            onDismissRequest = { showCookedConfirmDialog = false },
            title = { Text("Deduct Used Stock (FEFO)") },
            text = {
                if (matchedBatches.isEmpty()) {
                    Text("No active inventory batches matched this recipe's ingredient tags.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Check the earliest-expiring batches you used (deducts 1 unit or finishes batch):",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        matchedBatches.forEach { bwp ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Checkbox(
                                    checked = selectedMap[bwp.batch.id] == true,
                                    onCheckedChange = { selectedMap[bwp.batch.id] = it },
                                )
                                Column {
                                    Text(bwp.product.name, style = MaterialTheme.typography.titleSmall)
                                    val fresh = FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay)
                                    Text(
                                        "${bwp.storageLocation.label} • ${FreshnessCalculator.formatQuantity(bwp.batch.quantityRemaining, bwp.batch.unit)} • ${fresh.badgeText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val deductions = matchedBatches
                            .filter { selectedMap[it.batch.id] == true }
                            .associate { bwp ->
                                val amt = if (bwp.batch.quantityRemaining > 1.0) 1.0 else bwp.batch.quantityRemaining
                                bwp.batch.id to amt
                            }
                        onDeductCooked(deductions)
                        showCookedConfirmDialog = false
                        onDismiss()
                    },
                ) { Text("Confirm Deduction") }
            },
            dismissButton = {
                TextButton(onClick = { showCookedConfirmDialog = false }) { Text("Cancel") }
            },
        )
    }
}

private data class EditableIngredientRow(
    val displayText: String = "",
    val tagId: Long? = null,
    val tagName: String? = null,
    val isOptional: Boolean = false,
    val isStaple: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecipeEditorSheet(
    existing: RecipeWithIngredients?,
    allTags: List<TagEntity>,
    tagAliases: List<TagAliasEntity>,
    onCreateTag: suspend (String) -> TagEntity,
    onSave: (RecipeEntity, List<RecipeIngredientEntity>) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var title by remember(existing) { mutableStateOf(existing?.recipe?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.recipe?.description ?: "") }
    var prepMinutes by remember(existing) { mutableStateOf(existing?.recipe?.prepTimeMinutes?.toString() ?: "") }
    var cookMinutes by remember(existing) { mutableStateOf(existing?.recipe?.cookTimeMinutes?.toString() ?: "") }
    var servings by remember(existing) { mutableStateOf((existing?.recipe?.servings ?: 2).toString()) }
    var instructions by remember(existing) { mutableStateOf(existing?.recipe?.instructions ?: "") }
    var showPasteDialog by remember { mutableStateOf(false) }

    val ingredients = remember(existing) {
        mutableStateListOf<EditableIngredientRow>().apply {
            if (existing != null && existing.ingredients.isNotEmpty()) {
                existing.ingredients.sortedBy { it.ingredient.sortOrder }.forEach { item ->
                    add(
                        EditableIngredientRow(
                            displayText = item.ingredient.displayText,
                            tagId = item.ingredient.tagId,
                            tagName = item.tag?.displayName,
                            isOptional = item.ingredient.isOptional,
                            isStaple = item.ingredient.isPantryStaple,
                        ),
                    )
                }
            } else {
                add(EditableIngredientRow())
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (existing == null) "Create Local Recipe" else "Edit Recipe",
                    style = MaterialTheme.typography.headlineSmall,
                )
                FilledTonalButton(
                    onClick = { showPasteDialog = true },
                    modifier = Modifier.testTag("paste_recipe_text_button"),
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Paste Text")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Recipe Title *") },
                placeholder = { Text("e.g. Spinach & Cheddar Frittata") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("recipe_title_input"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = prepMinutes,
                    onValueChange = { if (it.all { c -> c.isDigit() }) prepMinutes = it },
                    label = { Text("Prep (m)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = cookMinutes,
                    onValueChange = { if (it.all { c -> c.isDigit() }) cookMinutes = it },
                    label = { Text("Cook (m)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = servings,
                    onValueChange = { if (it.all { c -> c.isDigit() }) servings = it },
                    label = { Text("Servings") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Text("Ingredients (auto-linked to inventory tags)", style = MaterialTheme.typography.titleSmall)

            ingredients.forEachIndexed { index, row ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = row.displayText,
                                onValueChange = { newText ->
                                    val suggested = RecipeMatcher.suggestTagForIngredientText(newText, allTags, tagAliases)
                                    val staple = RecipeMatcher.isLikelyStaple(newText)
                                    ingredients[index] = row.copy(
                                        displayText = newText,
                                        tagId = suggested?.id ?: row.tagId,
                                        tagName = suggested?.displayName ?: row.tagName,
                                        isStaple = staple,
                                    )
                                },
                                placeholder = { Text("e.g. 2 cups fresh spinach") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("recipe_ingredient_input_$index"),
                            )
                            if (ingredients.size > 1) {
                                IconButton(onClick = { ingredients.removeAt(index) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove ingredient")
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (row.tagName != null) {
                                InputChip(
                                    selected = true,
                                    onClick = { ingredients[index] = row.copy(tagId = null, tagName = null) },
                                    label = { Text("Tag: ${row.tagName}") },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                )
                            } else if (row.displayText.trim().length >= 3) {
                                TextButton(
                                    onClick = {
                                        val word = row.displayText.trim().split(" ").lastOrNull().orEmpty()
                                        if (word.isNotBlank()) {
                                            scope.launch {
                                                val created = onCreateTag(word)
                                                ingredients[index] = row.copy(tagId = created.id, tagName = created.displayName)
                                            }
                                        }
                                    },
                                ) { Text("+ Create Tag") }
                            }
                            FilterChip(
                                selected = row.isOptional,
                                onClick = { ingredients[index] = row.copy(isOptional = !row.isOptional) },
                                label = { Text("Optional") },
                            )
                            FilterChip(
                                selected = row.isStaple,
                                onClick = { ingredients[index] = row.copy(isStaple = !row.isStaple) },
                                label = { Text("Staple") },
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { ingredients.add(EditableIngredientRow()) },
                modifier = Modifier.fillMaxWidth().testTag("add_ingredient_row_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Ingredient")
            }

            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text("Instructions") },
                placeholder = { Text("1. Sauté spinach in olive oil...\n2. Whisk eggs and fold in...") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("recipe_instructions_input"),
            )

            Button(
                onClick = {
                    val entity = (existing?.recipe ?: RecipeEntity(title = title.trim())).copy(
                        title = title.trim(),
                        description = description.trim().ifBlank { null },
                        prepTimeMinutes = prepMinutes.toIntOrNull(),
                        cookTimeMinutes = cookMinutes.toIntOrNull(),
                        servings = (servings.toIntOrNull() ?: 2).coerceAtLeast(1),
                        instructions = instructions.trim(),
                    )
                    val ingredientEntities = ingredients
                        .filter { it.displayText.isNotBlank() }
                        .mapIndexed { idx, row ->
                            RecipeIngredientEntity(
                                recipeId = entity.id,
                                tagId = row.tagId,
                                displayText = row.displayText.trim(),
                                isOptional = row.isOptional,
                                isPantryStaple = row.isStaple,
                                sortOrder = idx,
                            )
                        }
                    onSave(entity, ingredientEntities)
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_recipe_button"),
            ) {
                Text("Save Recipe")
            }
        }
    }

    if (showPasteDialog) {
        var rawPaste by remember { mutableStateOf(clipboard.getText()?.text ?: "") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Paste Plain-Text Recipe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Parsed 100% locally — ingredients are automatically matched to your inventory tags.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = rawPaste,
                        onValueChange = { rawPaste = it },
                        minLines = 6,
                        placeholder = { Text("Paste recipe title, ingredients, and steps...") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = RecipeMatcher.parsePlainTextRecipe(rawPaste)
                        if (parsed.title.isNotBlank() && title.isBlank()) title = parsed.title
                        if (parsed.instructions.isNotBlank()) instructions = parsed.instructions
                        if (parsed.ingredientLines.isNotEmpty()) {
                            ingredients.clear()
                            parsed.ingredientLines.forEach { line ->
                                val tag = RecipeMatcher.suggestTagForIngredientText(line, allTags, tagAliases)
                                ingredients.add(
                                    EditableIngredientRow(
                                        displayText = line,
                                        tagId = tag?.id,
                                        tagName = tag?.displayName,
                                        isStaple = RecipeMatcher.isLikelyStaple(line),
                                    ),
                                )
                            }
                        }
                        showPasteDialog = false
                    },
                    enabled = rawPaste.isNotBlank(),
                ) { Text("Parse Locally") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RecipeEmptyState(onAddRecipe: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.size(80.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Restaurant,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text("Your Personal Offline Cookbook", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Save your favorite meals and PantryVault will automatically rank recipes that rescue ingredients closest to expiring.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onAddRecipe, modifier = Modifier.testTag("empty_add_recipe_button")) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create First Recipe")
        }
    }
}
