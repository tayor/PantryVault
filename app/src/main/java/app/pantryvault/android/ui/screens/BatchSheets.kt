package app.pantryvault.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.data.model.DateType
import app.pantryvault.android.data.model.ProductWithDetails
import app.pantryvault.android.data.model.StorageLocation
import app.pantryvault.android.data.model.TagEntity
import app.pantryvault.android.domain.BarcodeLookupResult
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.ui.components.ExpirationDateSelector
import app.pantryvault.android.ui.components.FreshnessBadge
import app.pantryvault.android.ui.components.QuantityAndUnitRow
import app.pantryvault.android.ui.components.TagSelectorSection
import app.pantryvault.android.ui.components.icon
import app.pantryvault.android.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddBatchSheet(
    allProducts: List<ProductWithDetails>,
    allTags: List<TagEntity>,
    initialBarcode: String? = null,
    initialBarcodeFormat: String? = null,
    knownProduct: ProductWithDetails? = null,
    onCreateTag: suspend (String) -> TagEntity,
    onSaveNewProductBatch: (
        name: String,
        brand: String?,
        location: StorageLocation,
        subLocation: String?,
        quantity: Double,
        unit: String,
        expirationEpochDay: Long?,
        dateType: DateType,
        rememberShelfLife: Boolean,
        barcodeValue: String?,
        barcodeFormat: String?,
        tagIds: List<Long>,
        batchNotes: String?,
    ) -> Unit,
    onSaveExistingProductBatch: (
        productId: Long,
        productName: String,
        location: StorageLocation,
        subLocation: String?,
        quantity: Double,
        unit: String,
        expirationEpochDay: Long?,
        dateType: DateType,
        batchNotes: String?,
        linkNewBarcode: String?,
        linkBarcodeFormat: String?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    var linkedExistingProduct by remember(knownProduct) { mutableStateOf(knownProduct) }
    var showLinkExistingPicker by remember { mutableStateOf(false) }

    var name by remember(knownProduct) { mutableStateOf(knownProduct?.product?.name ?: "") }
    var brand by remember(knownProduct) { mutableStateOf(knownProduct?.product?.brand ?: "") }
    var location by remember(knownProduct) {
        mutableStateOf(StorageLocation.fromString(knownProduct?.product?.defaultLocation))
    }
    var subLocation by remember { mutableStateOf("") }
    var quantityText by remember(knownProduct) {
        val def = knownProduct?.product?.defaultQuantity ?: 1.0
        mutableStateOf(if (def % 1.0 == 0.0) def.toLong().toString() else def.toString())
    }
    var unit by remember(knownProduct) { mutableStateOf(knownProduct?.product?.defaultUnit ?: "pcs") }
    var expirationEpochDay by remember(knownProduct) {
        val shelfLife = knownProduct?.product?.defaultShelfLifeDays
        mutableStateOf<Long?>(
            if (shelfLife != null && shelfLife > 0) {
                today.plusDays(shelfLife.toLong()).toEpochDay()
            } else {
                today.plusDays(7).toEpochDay()
            },
        )
    }
    var dateType by remember { mutableStateOf(DateType.BEST_BY) }
    var rememberShelfLife by remember { mutableStateOf(true) }
    var selectedTagIds by remember(knownProduct) {
        mutableStateOf(knownProduct?.tags?.map { it.id } ?: emptyList())
    }
    var batchNotes by remember { mutableStateOf("") }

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            knownProduct != null -> "Quick Add Batch"
                            initialBarcode != null -> "New Local Product"
                            else -> "Add Pantry Item"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (initialBarcode != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            Icon(
                                Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = initialBarcode,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (knownProduct == null && allProducts.isNotEmpty()) {
                    TextButton(
                        onClick = { showLinkExistingPicker = true },
                        modifier = Modifier.testTag("link_existing_product_button"),
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (initialBarcode != null) "Link Existing" else "Pick Saved")
                    }
                }
            }

            // Show linked product banner or product fields
            val activeExisting = linkedExistingProduct
            if (activeExisting != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeExisting.product.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (!activeExisting.product.brand.isNullOrBlank()) {
                                Text(
                                    text = activeExisting.product.brand,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (activeExisting.tags.isNotEmpty()) {
                                Text(
                                    text = activeExisting.tags.joinToString(" • ") { it.displayName },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                        if (knownProduct == null) {
                            TextButton(onClick = { linkedExistingProduct = null }) {
                                Text("Change")
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name *") },
                    placeholder = { Text("e.g. Organic Baby Spinach, Whole Milk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input"),
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Brand (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_brand_input"),
                )
            }

            // Storage Location Segmented Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Storage Location", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    StorageLocation.entries.forEachIndexed { index, loc ->
                        SegmentedButton(
                            selected = location == loc,
                            onClick = { location = loc },
                            shape = SegmentedButtonDefaults.itemShape(index, StorageLocation.entries.size),
                            icon = { Icon(loc.icon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("location_seg_${loc.name.lowercase()}"),
                        ) {
                            Text(loc.label)
                        }
                    }
                }
            }

            // Expiration Date + Quick Chips
            ExpirationDateSelector(
                selectedEpochDay = expirationEpochDay,
                onSelectedEpochDayChange = { expirationEpochDay = it },
            )

            // Date Type Chips
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DateType.entries.forEach { dt ->
                    FilterChip(
                        selected = dateType == dt,
                        onClick = { dateType = dt },
                        label = { Text(dt.label) },
                    )
                }
            }

            // Quantity & Unit
            QuantityAndUnitRow(
                quantityText = quantityText,
                onQuantityTextChange = { quantityText = it },
                selectedUnit = unit,
                onUnitChange = { unit = it },
            )

            // Tags (only when creating a new product)
            if (activeExisting == null) {
                TagSelectorSection(
                    allTags = allTags,
                    selectedTagIds = selectedTagIds,
                    onToggleTag = { id ->
                        selectedTagIds = if (selectedTagIds.contains(id)) {
                            selectedTagIds - id
                        } else {
                            selectedTagIds + id
                        }
                    },
                    onCreateAndSelectTag = { newName ->
                        scope.launch {
                            val tag = onCreateTag(newName)
                            if (!selectedTagIds.contains(tag.id)) {
                                selectedTagIds = selectedTagIds + tag.id
                            }
                        }
                    },
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = rememberShelfLife,
                        onCheckedChange = { rememberShelfLife = it },
                        modifier = Modifier.testTag("remember_shelf_life_checkbox"),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Remember shelf life for future scans",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = subLocation,
                    onValueChange = { subLocation = it },
                    label = { Text("Shelf / Drawer") },
                    placeholder = { Text("Crisper, Top") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = batchNotes,
                    onValueChange = { batchNotes = it },
                    label = { Text("Batch Note") },
                    placeholder = { Text("Half pack...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Button(
                onClick = {
                    val qty = (quantityText.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.05)
                    val existing = linkedExistingProduct
                    if (existing != null) {
                        onSaveExistingProductBatch(
                            existing.product.id,
                            existing.product.name,
                            location,
                            subLocation.ifBlank { null },
                            qty,
                            unit,
                            expirationEpochDay,
                            dateType,
                            batchNotes.ifBlank { null },
                            if (knownProduct == null) initialBarcode else null,
                            initialBarcodeFormat,
                        )
                    } else {
                        onSaveNewProductBatch(
                            name.trim(),
                            brand.ifBlank { null },
                            location,
                            subLocation.ifBlank { null },
                            qty,
                            unit,
                            expirationEpochDay,
                            dateType,
                            rememberShelfLife,
                            initialBarcode,
                            initialBarcodeFormat,
                            selectedTagIds,
                            batchNotes.ifBlank { null },
                        )
                    }
                    onDismiss()
                },
                enabled = linkedExistingProduct != null || name.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_batch_button"),
            ) {
                Text(
                    text = if (linkedExistingProduct != null) "Save Batch" else "Save to Pantry & Dictionary",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }

    if (showLinkExistingPicker) {
        var search by remember { mutableStateOf("") }
        val matches = remember(allProducts, search) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) allProducts.take(12)
            else allProducts.filter { it.product.name.lowercase().contains(q) }.take(12)
        }
        AlertDialog(
            onDismissRequest = { showLinkExistingPicker = false },
            title = { Text("Choose Saved Product") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Filter local catalog...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        matches.forEach { prod ->
                            Surface(
                                onClick = {
                                    linkedExistingProduct = prod
                                    location = StorageLocation.fromString(prod.product.defaultLocation)
                                    unit = prod.product.defaultUnit
                                    quantityText = if (prod.product.defaultQuantity % 1.0 == 0.0) {
                                        prod.product.defaultQuantity.toLong().toString()
                                    } else {
                                        prod.product.defaultQuantity.toString()
                                    }
                                    prod.product.defaultShelfLifeDays?.let { days ->
                                        if (days > 0) expirationEpochDay = today.plusDays(days.toLong()).toEpochDay()
                                    }
                                    showLinkExistingPicker = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(prod.product.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${StorageLocation.fromString(prod.product.defaultLocation).label} • ${prod.product.defaultUnit}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLinkExistingPicker = false }) { Text("Close") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickConsumeScanSheet(
    lookup: BarcodeLookupResult,
    onConsumeOneUnit: (Long, String) -> Unit,
    onFinishBatch: (Long, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val product = lookup.product ?: return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "Quick Consume (FEFO)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text(text = product.product.name, style = MaterialTheme.typography.headlineSmall)

            if (lookup.activeBatches.isEmpty()) {
                Text(
                    text = "No active batches of this product are currently in stock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Done")
                }
            } else {
                Text(
                    text = if (lookup.activeBatches.size == 1) {
                        "1 active batch found:"
                    } else {
                        "${lookup.activeBatches.size} active batches — earliest expiring highlighted first:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                lookup.activeBatches.forEachIndexed { index, bwp ->
                    val freshness = FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay)
                    Surface(
                        color = if (index == 0) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "${bwp.storageLocation.label} • ${FreshnessCalculator.formatQuantity(bwp.batch.quantityRemaining, bwp.batch.unit)}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    if (index == 0 && lookup.activeBatches.size > 1) {
                                        Text(
                                            text = "Grab this batch first (FEFO)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                                FreshnessBadge(freshness)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (bwp.batch.quantityRemaining > 1.001) {
                                    FilledTonalButton(
                                        onClick = { onConsumeOneUnit(bwp.batch.id, product.product.name) },
                                        modifier = Modifier.weight(1f).testTag("quick_consume_one_${bwp.batch.id}"),
                                    ) {
                                        Text("Use 1 ${bwp.batch.unit}")
                                    }
                                }
                                Button(
                                    onClick = { onFinishBatch(bwp.batch.id, product.product.name) },
                                    modifier = Modifier.weight(1f).testTag("quick_finish_batch_${bwp.batch.id}"),
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Finish Batch")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BatchActionDetailSheet(
    batchWithProduct: BatchWithProduct,
    onConsumeAll: () -> Unit,
    onConsumePartial: (Double) -> Unit,
    onDiscard: () -> Unit,
    onMarkOpened: (Long?) -> Unit,
    onMoveLocation: (StorageLocation, Long?, DateType?) -> Unit,
    onSplitBatch: (Double, StorageLocation, Long?) -> Unit,
    onFindRecipesByTag: (TagEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val batch = batchWithProduct.batch
    val product = batchWithProduct.product
    val freshness = remember(batch.expirationEpochDay) {
        FreshnessCalculator.evaluate(batch.expirationEpochDay)
    }

    var showCustomUseDialog by remember { mutableStateOf(false) }
    var showOpenedDialog by remember { mutableStateOf(false) }
    var pendingMoveTarget by remember { mutableStateOf<StorageLocation?>(null) }
    var showSplitDialog by remember { mutableStateOf(false) }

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
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(product.name, style = MaterialTheme.typography.headlineSmall)
                    val meta = buildString {
                        append(batchWithProduct.storageLocation.label)
                        if (!batch.subLocation.isNullOrBlank()) append(" • ${batch.subLocation}")
                        append(" • ${FreshnessCalculator.formatQuantity(batch.quantityRemaining, batch.unit)} left")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (batch.openedEpochDay != null) {
                        Text(
                            text = "Opened on ${FreshnessCalculator.formatEpochDay(batch.openedEpochDay)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (!batch.batchNotes.isNullOrBlank()) {
                        Text(
                            text = batch.batchNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FreshnessBadge(freshness)
            }

            // Quick Partial Use Controls (messy-hands friendly)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Use Partial Amount", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onConsumePartial((batch.quantityRemaining * 0.25).coerceAtLeast(0.1))
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).testTag("use_quarter_button"),
                        ) { Text("¼") }

                        FilledTonalButton(
                            onClick = {
                                onConsumePartial((batch.quantityRemaining * 0.5).coerceAtLeast(0.1))
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).testTag("use_half_button"),
                        ) { Text("½") }

                        if (batch.quantityRemaining > 1.001) {
                            FilledTonalButton(
                                onClick = {
                                    onConsumePartial(1.0)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f).testTag("use_one_unit_button"),
                            ) { Text("-1") }
                        }

                        OutlinedButton(
                            onClick = { showCustomUseDialog = true },
                            modifier = Modifier.weight(1.2f).testTag("use_custom_button"),
                        ) { Text("Custom") }
                    }
                }
            }

            // Primary Resolve Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = {
                        onConsumeAll()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_consume_all_button"),
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Consume All")
                }
                OutlinedButton(
                    onClick = {
                        onDiscard()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_discard_button"),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Discard")
                }
            }

            HorizontalDivider()

            // Kitchen Actions: Mark Opened, Split Batch, Move Location
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalButton(
                    onClick = { showOpenedDialog = true },
                    modifier = Modifier.weight(1f).testTag("mark_opened_button"),
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark Opened")
                }
                FilledTonalButton(
                    onClick = { showSplitDialog = true },
                    enabled = batch.quantityRemaining > 0.2,
                    modifier = Modifier.weight(1f).testTag("split_batch_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Split Batch")
                }
            }

            // Move Location (Smart Freeze / Smart Thaw)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Move Location", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    StorageLocation.entries
                        .filter { it != batchWithProduct.storageLocation }
                        .forEach { target ->
                            OutlinedButton(
                                onClick = { pendingMoveTarget = target },
                                modifier = Modifier.weight(1f).testTag("move_to_${target.name.lowercase()}"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(target.label)
                            }
                        }
                }
            }

            // Find Recipes with Tag
            if (batchWithProduct.tags.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Default.RestaurantMenu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Find Recipes Using This Item", style = MaterialTheme.typography.labelLarge)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        batchWithProduct.tags.forEach { tag ->
                            FilledTonalButton(
                                onClick = {
                                    onFindRecipesByTag(tag)
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("find_recipes_tag_${tag.name}"),
                            ) {
                                Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cook with ${tag.displayName}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomUseDialog) {
        var amountText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomUseDialog = false },
            title = { Text("Use Custom Amount") },
            text = {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) amountText = it },
                    label = { Text("Amount used (${batch.unit})") },
                    supportingText = { Text("Remaining: ${FreshnessCalculator.formatQuantity(batch.quantityRemaining, batch.unit)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull()
                        if (amt != null && amt > 0.0) {
                            onConsumePartial(amt)
                            showCustomUseDialog = false
                            onDismiss()
                        }
                    },
                ) { Text("Deduct") }
            },
            dismissButton = { TextButton(onClick = { showCustomUseDialog = false }) { Text("Cancel") } },
        )
    }

    if (showOpenedDialog) {
        val today = LocalDate.now()
        AlertDialog(
            onDismissRequest = { showOpenedDialog = false },
            title = { Text("Mark as Opened") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shorten expiration window after opening?")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3L to "+3 days", 5L to "+5 days", 7L to "+7 days").forEach { (days, label) ->
                            FilledTonalButton(
                                onClick = {
                                    onMarkOpened(today.plusDays(days).toEpochDay())
                                    showOpenedDialog = false
                                    onDismiss()
                                },
                            ) { Text(label) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMarkOpened(null)
                        showOpenedDialog = false
                        onDismiss()
                    },
                ) { Text("Keep Current Date") }
            },
            dismissButton = { TextButton(onClick = { showOpenedDialog = false }) { Text("Cancel") } },
        )
    }

    pendingMoveTarget?.let { target ->
        val today = LocalDate.now()
        val isSmartFreeze = target == StorageLocation.FREEZER && batchWithProduct.storageLocation != StorageLocation.FREEZER
        val isSmartThaw = batchWithProduct.storageLocation == StorageLocation.FREEZER && target == StorageLocation.FRIDGE

        if (isSmartFreeze || isSmartThaw) {
            AlertDialog(
                onDismissRequest = { pendingMoveTarget = null },
                title = {
                    Text(if (isSmartFreeze) "Extend Expiration for Freezing?" else "Set Thawed Use-By Window?")
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isSmartFreeze) {
                                "Moving ${product.name} to the Freezer. Pick a new frozen best-by window:"
                            } else {
                                "Thawing ${product.name} in the Fridge. Pick a safe use-by window:"
                            },
                        )
                        val options = if (isSmartFreeze) {
                            listOf(
                                "+1 month" to today.plusMonths(1).toEpochDay(),
                                "+3 months" to today.plusMonths(3).toEpochDay(),
                                "+6 months" to today.plusMonths(6).toEpochDay(),
                            )
                        } else {
                            listOf(
                                "+1 day" to today.plusDays(1).toEpochDay(),
                                "+2 days" to today.plusDays(2).toEpochDay(),
                                "+3 days" to today.plusDays(3).toEpochDay(),
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            options.forEach { (label, epoch) ->
                                FilledTonalButton(
                                    onClick = {
                                        onMoveLocation(
                                            target,
                                            epoch,
                                            if (isSmartFreeze) DateType.FROZEN_ON else DateType.USE_BY,
                                        )
                                        pendingMoveTarget = null
                                        onDismiss()
                                    },
                                ) { Text(label) }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onMoveLocation(target, null, null)
                            pendingMoveTarget = null
                            onDismiss()
                        },
                    ) { Text("Keep Current") }
                },
                dismissButton = { TextButton(onClick = { pendingMoveTarget = null }) { Text("Cancel") } },
            )
        } else {
            onMoveLocation(target, null, null)
            pendingMoveTarget = null
            onDismiss()
        }
    }

    if (showSplitDialog) {
        val half = batch.quantityRemaining / 2.0
        var splitAmount by remember {
            mutableStateOf(if (half % 1.0 == 0.0) half.toLong().toString() else String.format(Locale.US, "%.1f", half))
        }
        var targetLoc by remember {
            mutableStateOf(
                if (batchWithProduct.storageLocation == StorageLocation.FREEZER) StorageLocation.FRIDGE else StorageLocation.FREEZER,
            )
        }
        var targetExp by remember {
            mutableStateOf(
                if (targetLoc == StorageLocation.FREEZER) LocalDate.now().plusMonths(3).toEpochDay()
                else batch.expirationEpochDay,
            )
        }

        AlertDialog(
            onDismissRequest = { showSplitDialog = false },
            title = { Text("Split Batch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Current: ${FreshnessCalculator.formatQuantity(batch.quantityRemaining, batch.unit)} in ${batchWithProduct.storageLocation.label}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = splitAmount,
                        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) splitAmount = it },
                        label = { Text("Amount to split (${batch.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StorageLocation.entries.forEach { loc ->
                            FilterChip(
                                selected = targetLoc == loc,
                                onClick = {
                                    targetLoc = loc
                                    if (loc == StorageLocation.FREEZER) {
                                        targetExp = LocalDate.now().plusMonths(3).toEpochDay()
                                    }
                                },
                                label = { Text(loc.label) },
                            )
                        }
                    }
                    ExpirationDateSelector(
                        selectedEpochDay = targetExp,
                        onSelectedEpochDayChange = { targetExp = it },
                    )
                }
            },
            confirmButton = {
                val parsed = splitAmount.toDoubleOrNull()
                Button(
                    enabled = parsed != null && parsed > 0.0 && parsed < batch.quantityRemaining,
                    onClick = {
                        if (parsed != null) {
                            onSplitBatch(parsed, targetLoc, targetExp)
                            showSplitDialog = false
                            onDismiss()
                        }
                    },
                ) { Text("Split") }
            },
            dismissButton = { TextButton(onClick = { showSplitDialog = false }) { Text("Cancel") } },
        )
    }
}
