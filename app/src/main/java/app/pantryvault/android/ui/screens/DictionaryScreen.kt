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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pantryvault.android.data.model.ProductEntity
import app.pantryvault.android.data.model.ProductWithDetails
import app.pantryvault.android.data.model.StorageLocation
import app.pantryvault.android.data.model.TagCategory
import app.pantryvault.android.data.model.TagEntity
import app.pantryvault.android.ui.components.TagSelectorSection
import app.pantryvault.android.ui.components.icon
import app.pantryvault.android.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DictionaryScreen(
    products: List<ProductWithDetails>,
    tags: List<TagEntity>,
    onUpdateProduct: (ProductEntity, List<Long>) -> Unit,
    onLinkBarcode: (String, Long) -> Unit,
    onDeleteBarcode: (String) -> Unit,
    onCountActiveBatches: suspend (Long) -> Int,
    onDeleteProduct: (ProductEntity) -> Unit,
    onCreateTag: suspend (String, TagCategory) -> TagEntity,
    onDeleteTag: (TagEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<ProductWithDetails?>(null) }
    var inspectingTag by remember { mutableStateOf<TagEntity?>(null) }
    var deletingProductPair by remember { mutableStateOf<Pair<ProductEntity, Int>?>(null) }
    var showCreateTagDialog by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) products
        else products.filter { p ->
            p.product.name.lowercase().contains(q) ||
                (p.product.brand?.lowercase()?.contains(q) == true) ||
                p.barcodes.any { it.barcodeValue.contains(q) } ||
                p.tags.any { it.displayName.lowercase().contains(q) }
        }
    }

    val filteredTags = remember(tags, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) tags
        else tags.filter { it.displayName.lowercase().contains(q) || it.name.contains(q) }
    }

    val totalBarcodes = remember(products) { products.sumOf { it.barcodes.size } }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("Local Catalog", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${products.size} products • $totalBarcodes learned barcodes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            actions = {
                if (selectedTab == 1) {
                    TextButton(
                        onClick = { showCreateTagDialog = true },
                        modifier = Modifier.testTag("add_new_tag_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Tag")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Barcodes & Products") },
                modifier = Modifier.testTag("dict_tab_products"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Tags (${tags.size})") },
                modifier = Modifier.testTag("dict_tab_tags"),
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(if (selectedTab == 0) "Search product, brand, or barcode digits..." else "Search ingredient tags...")
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("dictionary_search_input"),
        )

        if (selectedTab == 0) {
            if (filteredProducts.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.size(76.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Your Personal Barcode Dictionary", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Every grocery barcode you scan and name is stored here on-device so PantryVault recognizes it offline forever.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filteredProducts, key = { it.product.id }) { details ->
                        ProductDictionaryCard(
                            details = details,
                            onEdit = { editingProduct = details },
                            onRequestDelete = {
                                scope.launch {
                                    val activeCount = onCountActiveBatches(details.product.id)
                                    deletingProductPair = details.product to activeCount
                                }
                            },
                        )
                    }
                }
            }
        } else {
            val grouped = remember(filteredTags) {
                filteredTags.groupBy { TagCategory.fromString(it.category) }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TagCategory.entries.forEach { cat ->
                    val catTags = grouped[cat].orEmpty()
                    if (catTags.isNotEmpty()) {
                        item(key = "cat_${cat.name}") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${cat.label} (${catTags.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    catTags.forEach { tag ->
                                        InputChip(
                                            selected = inspectingTag?.id == tag.id,
                                            onClick = { inspectingTag = tag },
                                            label = { Text(tag.displayName) },
                                            leadingIcon = { Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = { onDeleteTag(tag) },
                                                    modifier = Modifier.size(20.dp),
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = "Delete ${tag.displayName}", modifier = Modifier.size(14.dp))
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingTag?.let { tag ->
        val usedByCount = remember(products, tag.id) {
            products.count { details -> details.tags.any { it.id == tag.id } }
        }
        AlertDialog(
            onDismissRequest = { inspectingTag = null },
            title = { Text(tag.displayName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category: ${TagCategory.fromString(tag.category).label}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Normalized key: ${tag.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Used on $usedByCount catalog product(s).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingTag = null }) {
                    Text("Close")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onDeleteTag(tag)
                        inspectingTag = null
                    },
                ) {
                    Text("Delete Tag", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    editingProduct?.let { prodDetails ->
        EditProductSheet(
            details = prodDetails,
            allTags = tags,
            onCreateTag = { name -> onCreateTag(name, TagCategory.OTHER) },
            onSave = { updated, tagIds ->
                onUpdateProduct(updated, tagIds)
                editingProduct = null
            },
            onLinkBarcode = { code ->
                onLinkBarcode(code, prodDetails.product.id)
                editingProduct = null
            },
            onDeleteBarcode = { code ->
                onDeleteBarcode(code)
                editingProduct = null
            },
            onDismiss = { editingProduct = null },
        )
    }

    deletingProductPair?.let { (product, activeCount) ->
        AlertDialog(
            onDismissRequest = { deletingProductPair = null },
            title = { Text("Delete \"${product.name}\"?") },
            text = {
                Text(
                    if (activeCount > 0) {
                        "Warning: This product currently has $activeCount active inventory batch(es). Deleting it will also remove those batches and linked barcodes."
                    } else {
                        "This removes the product definition and any linked offline barcodes from your catalog."
                    },
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteProduct(product)
                        deletingProductPair = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingProductPair = null }) { Text("Cancel") }
            },
        )
    }

    if (showCreateTagDialog) {
        var newTagName by remember { mutableStateOf("") }
        var selectedCat by remember { mutableStateOf(TagCategory.PRODUCE) }
        AlertDialog(
            onDismissRequest = { showCreateTagDialog = false },
            title = { Text("Create Ingredient Tag") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        label = { Text("Tag name") },
                        placeholder = { Text("e.g. Kimchi, Oat Milk") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_tag_name_input"),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TagCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = { selectedCat = cat },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = newTagName.trim().isNotEmpty(),
                    onClick = {
                        scope.launch {
                            onCreateTag(newTagName.trim(), selectedCat)
                            showCreateTagDialog = false
                        }
                    },
                ) { Text("Add Tag") }
            },
            dismissButton = { TextButton(onClick = { showCreateTagDialog = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductDictionaryCard(
    details: ProductWithDetails,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val p = details.product
    val loc = StorageLocation.fromString(p.defaultLocation)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("dict_product_${p.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val meta = buildList {
                        p.brand?.let { add(it) }
                        add(loc.label)
                        p.defaultShelfLifeDays?.let { add("Shelf life: ${it}d") }
                        p.defaultAlertDaysBefore?.let { add("Alert: ${it}d before") }
                    }.joinToString(" • ")
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit ${p.name}")
                    }
                    IconButton(onClick = onRequestDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${p.name}")
                    }
                }
            }

            if (details.barcodes.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    details.barcodes.forEach { bc ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "${bc.barcodeValue} (${bc.scanCount}×)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                )
                            }
                        }
                    }
                }
            }

            if (details.tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    details.tags.forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = tag.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditProductSheet(
    details: ProductWithDetails,
    allTags: List<TagEntity>,
    onCreateTag: suspend (String) -> TagEntity,
    onSave: (ProductEntity, List<Long>) -> Unit,
    onLinkBarcode: (String) -> Unit,
    onDeleteBarcode: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(details.product.name) }
    var brand by remember { mutableStateOf(details.product.brand ?: "") }
    var location by remember { mutableStateOf(StorageLocation.fromString(details.product.defaultLocation)) }
    var shelfLifeText by remember { mutableStateOf(details.product.defaultShelfLifeDays?.toString() ?: "") }
    var alertDaysText by remember { mutableStateOf(details.product.defaultAlertDaysBefore?.toString() ?: "") }
    var selectedTagIds by remember { mutableStateOf(details.tags.map { it.id }) }
    var newBarcodeText by remember { mutableStateOf("") }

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
            Text("Edit Product Defaults", style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Product Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = brand,
                onValueChange = { brand = it },
                label = { Text("Brand") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                StorageLocation.entries.forEachIndexed { idx, loc ->
                    SegmentedButton(
                        selected = location == loc,
                        onClick = { location = loc },
                        shape = SegmentedButtonDefaults.itemShape(idx, StorageLocation.entries.size),
                        icon = { Icon(loc.icon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                    ) { Text(loc.label) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = shelfLifeText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) shelfLifeText = it },
                    label = { Text("Default Shelf Life (d)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = alertDaysText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) alertDaysText = it },
                    label = { Text("Alert Override (d)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            TagSelectorSection(
                allTags = allTags,
                selectedTagIds = selectedTagIds,
                onToggleTag = { id ->
                    selectedTagIds = if (selectedTagIds.contains(id)) selectedTagIds - id else selectedTagIds + id
                },
                onCreateAndSelectTag = { newName ->
                    scope.launch {
                        val tag = onCreateTag(newName)
                        if (!selectedTagIds.contains(tag.id)) selectedTagIds = selectedTagIds + tag.id
                    }
                },
            )

            // Linked barcodes management
            Text("Linked Barcodes", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                details.barcodes.forEach { bc ->
                    InputChip(
                        selected = true,
                        onClick = { onDeleteBarcode(bc.barcodeValue) },
                        label = { Text(bc.barcodeValue, fontFamily = JetBrainsMonoFontFamily) },
                        trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove barcode", modifier = Modifier.size(16.dp)) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newBarcodeText,
                    onValueChange = { newBarcodeText = it },
                    label = { Text("Link additional barcode") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    enabled = newBarcodeText.trim().isNotEmpty(),
                    onClick = { onLinkBarcode(newBarcodeText.trim()) },
                ) { Text("Link") }
            }

            Button(
                onClick = {
                    onSave(
                        details.product.copy(
                            name = name.trim(),
                            brand = brand.trim().ifBlank { null },
                            defaultLocation = location.name,
                            defaultShelfLifeDays = shelfLifeText.toIntOrNull(),
                            defaultAlertDaysBefore = alertDaysText.toIntOrNull(),
                        ),
                        selectedTagIds,
                    )
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Save Changes") }
        }
    }
}
