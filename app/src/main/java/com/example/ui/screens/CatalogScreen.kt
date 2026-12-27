package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.labelForUnit
import com.example.data.model.AppLanguage
import com.example.data.model.PriceUnit
import com.example.data.model.PriceUnitCategory
import com.example.data.model.Product
import com.example.data.model.ProductPrices
import com.example.ui.components.EmptyStateIllustratedCard
import com.example.ui.components.MultiUnitPriceFieldsSection
import com.example.ui.components.PriceFormState
import com.example.ui.components.QuantityStepper
import com.example.ui.components.TwoSecondHoldContainer
import com.example.ui.theme.JetBrainsMono
import com.example.util.VoiceAction
import com.example.util.VoiceCommandParser
import com.example.util.formatRupiah

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
    strings: AppStrings,
    language: AppLanguage,
    allProducts: List<Product>,
    filteredProducts: List<Product>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAddToCart: (Product, PriceUnit, Long, Long) -> Unit,
    onUpdateProduct: (
        productId: String,
        name: String,
        prices: ProductPrices,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteProduct: (productId: String) -> Unit,
    onNavigateToCreate: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedProductId by remember { mutableStateOf<String?>(null) }
    val draftQtyMap = remember { mutableStateMapOf<String, String>() }
    val selectedUnitMap = remember { mutableStateMapOf<String, PriceUnit>() }

    var actionSheetProduct by remember { mutableStateOf<Product?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                when (val action = VoiceCommandParser.parse(spoken, allProducts)) {
                    is VoiceAction.SearchOnly -> {
                        onSearchQueryChange(action.query)
                    }
                    is VoiceAction.AddToCart -> {
                        onAddToCart(action.product, action.unit, action.unitPrice, action.quantity)
                        onSearchQueryChange("")
                        expandedProductId = null
                    }
                    is VoiceAction.Ambiguous -> {
                        onSearchQueryChange(action.searchQuery)
                        onShowMessage(
                            strings.voiceAmbiguousFormat.format(action.matchCount, action.searchQuery)
                        )
                    }
                    is VoiceAction.UnitNotAvailable -> {
                        onSearchQueryChange(action.product.name)
                        expandedProductId = action.product.id
                        onShowMessage(
                            strings.voiceUnitMissingFormat.format(
                                strings.labelForUnit(action.requestedUnit),
                                action.product.name
                            )
                        )
                    }
                    is VoiceAction.NotFound -> {
                        onSearchQueryChange(action.searchQuery)
                        onShowMessage(strings.voiceNotFoundFormat.format(action.searchQuery))
                    }
                }
            }
        }
    }

    val groupedProducts = remember(filteredProducts) {
        filteredProducts.groupBy { product ->
            val firstChar = product.name.trim().firstOrNull()?.uppercaseChar()
            if (firstChar != null && firstChar.isLetter()) firstChar.toString() else "#"
        }.toSortedMap()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Sticky Header + Search Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.catalogHeader,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${filteredProducts.size} ${strings.productsUnit}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(strings.searchPlaceholder) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_search_button")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = strings.clearSearch)
                                }
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE,
                                            VoiceCommandParser.speechLocaleFor(language)
                                        )
                                        putExtra(
                                            RecognizerIntent.EXTRA_PROMPT,
                                            strings.voiceSearchPrompt
                                        )
                                    }
                                    try {
                                        voiceLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        onShowMessage(strings.voiceSearchUnavailable)
                                    }
                                },
                                modifier = Modifier.testTag("voice_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = strings.voiceSearchDesc,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("catalog_search_input")
                )

                if (allProducts.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.holdTipCatalog,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (allProducts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateIllustratedCard(
                        imageRes = R.drawable.img_empty_catalog,
                        imageContentDescription = strings.emptyCatalogTitle,
                        title = strings.emptyCatalogTitle,
                        description = strings.emptyCatalogDesc,
                        actionLabel = strings.btnGoCreate,
                        onActionClick = onNavigateToCreate,
                        actionTestTag = "empty_catalog_go_create"
                    )
                }
            } else if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateIllustratedCard(
                        imageRes = R.drawable.img_empty_catalog,
                        imageContentDescription = strings.noSearchResults,
                        title = strings.noSearchResults,
                        description = "\"$searchQuery\"",
                        actionLabel = strings.clearSearch,
                        onActionClick = { onSearchQueryChange("") },
                        actionTestTag = "no_results_clear_search"
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    groupedProducts.forEach { (letter, letterItems) ->
                        item(key = "header_$letter") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = letter,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }

                        items(letterItems, key = { it.id }) { product ->
                            val isExpanded = expandedProductId == product.id
                            val qtyText = draftQtyMap[product.id] ?: "1"
                            val qtyLong = qtyText.toLongOrNull() ?: 1L
                            val availableOptions = remember(product) { product.availablePriceOptions() }
                            val fallbackUnit = availableOptions.firstOrNull()?.first ?: PriceUnit.PCS
                            val currentUnit = selectedUnitMap[product.id]
                                ?.takeIf { saved -> availableOptions.any { it.first == saved } }
                                ?: fallbackUnit
                            val currentUnitPrice = availableOptions
                                .firstOrNull { it.first == currentUnit }
                                ?.second
                                ?: product.price

                            CatalogProductCard(
                                product = product,
                                priceOptions = availableOptions,
                                selectedUnit = currentUnit,
                                selectedUnitPrice = currentUnitPrice,
                                isExpanded = isExpanded,
                                quantityText = qtyText,
                                strings = strings,
                                onToggleExpand = {
                                    if (isExpanded) {
                                        expandedProductId = null
                                    } else {
                                        expandedProductId = product.id
                                        if (draftQtyMap[product.id].isNullOrBlank()) {
                                            draftQtyMap[product.id] = "1"
                                        }
                                        if (selectedUnitMap[product.id] == null ||
                                            availableOptions.none { it.first == selectedUnitMap[product.id] }
                                        ) {
                                            selectedUnitMap[product.id] = fallbackUnit
                                        }
                                    }
                                },
                                onSelectUnit = { unit -> selectedUnitMap[product.id] = unit },
                                onTwoSecondHold = { actionSheetProduct = product },
                                onQuantityTextChange = { draftQtyMap[product.id] = it },
                                onIncrement = {
                                    val next = (qtyLong + 1L).coerceAtMost(999_999L)
                                    draftQtyMap[product.id] = next.toString()
                                },
                                onDecrement = {
                                    val next = (qtyLong - 1L).coerceAtLeast(1L)
                                    draftQtyMap[product.id] = next.toString()
                                },
                                onAddToCart = {
                                    val safeQty = (qtyText.toLongOrNull() ?: 1L).coerceIn(1L, 999_999L)
                                    onAddToCart(product, currentUnit, currentUnitPrice, safeQty)
                                    draftQtyMap[product.id] = "1"
                                    expandedProductId = null
                                }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    // 2-Second Hold Options Sheet (Edit / Delete)
    val sheetProduct = actionSheetProduct
    if (sheetProduct != null) {
        val sheetPrices = remember(sheetProduct) { sheetProduct.availablePriceOptions() }
        ModalBottomSheet(
            onDismissRequest = { actionSheetProduct = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = sheetProduct.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sheetPrices.forEach { (unit, price) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "${strings.labelForUnit(unit)}: ${formatRupiah(price)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    onClick = {
                        editingProduct = sheetProduct
                        actionSheetProduct = null
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("catalog_action_edit")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.actionEdit,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    onClick = {
                        deletingProduct = sheetProduct
                        actionSheetProduct = null
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("catalog_action_delete")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = strings.actionDelete,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    // Edit Product Dialog
    val productToEdit = editingProduct
    if (productToEdit != null) {
        EditProductDialog(
            product = productToEdit,
            strings = strings,
            onDismiss = { editingProduct = null },
            onSave = { newName, newPrices ->
                onUpdateProduct(productToEdit.id, newName, newPrices) {
                    editingProduct = null
                }
            }
        )
    }

    // Delete Confirmation Dialog
    val productToDelete = deletingProduct
    if (productToDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text(strings.deleteProductTitle) },
            text = { Text("\"${productToDelete.name}\"\n${strings.deleteProductDesc}") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(productToDelete.id)
                        deletingProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_product")
                ) {
                    Text(strings.btnDelete)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) {
                    Text(strings.btnCancel)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogProductCard(
    product: Product,
    priceOptions: List<Pair<PriceUnit, Long>>,
    selectedUnit: PriceUnit,
    selectedUnitPrice: Long,
    isExpanded: Boolean,
    quantityText: String,
    strings: AppStrings,
    onToggleExpand: () -> Unit,
    onSelectUnit: (PriceUnit) -> Unit,
    onTwoSecondHold: () -> Unit,
    onQuantityTextChange: (String) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onAddToCart: () -> Unit
) {
    val qtyVal = (quantityText.toLongOrNull() ?: 1L).coerceAtLeast(1L)
    val groupedByCategory = remember(priceOptions) {
        priceOptions.groupBy { it.first.category }
    }
    val showCategoryHeaders = groupedByCategory.size > 1

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("catalog_item_${product.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (isExpanded) 2.dp else 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TwoSecondHoldContainer(
                key = product.id,
                clickLabel = strings.selectPriceUnitLabel,
                longClickLabel = "${strings.actionEdit} / ${strings.actionDelete}",
                onClick = onToggleExpand,
                onTwoSecondHold = onTwoSecondHold,
                modifier = Modifier.fillMaxWidth()
            ) { isHolding, _ ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isHolding) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isHolding) {
                            Text(
                                text = strings.holdingLabel,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                priceOptions.forEach { (unit, unitPrice) ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    ) {
                                        Text(
                                            text = "${strings.labelForUnit(unit)}: ${formatRupiah(unitPrice)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.selectPriceUnitLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        groupedByCategory.forEach { (category, categoryOptions) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (showCategoryHeaders) {
                                    Text(
                                        text = when (category) {
                                            PriceUnitCategory.UNIT -> strings.labelCategoryUnit
                                            PriceUnitCategory.LITER -> strings.labelPricePerLiter
                                            PriceUnitCategory.KG -> strings.labelPricePerKg
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    categoryOptions.forEach { (unit, unitPrice) ->
                                        val isSelected = unit == selectedUnit
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { onSelectUnit(unit) },
                                            leadingIcon = if (isSelected) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            label = {
                                                Text(
                                                    text = "${strings.labelForUnit(unit)} • ${formatRupiah(unitPrice)}",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMono,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("unit_chip_${product.id}_${unit.idKey}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "${strings.quantityLabel} (${strings.labelForUnit(selectedUnit)})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${strings.subtotalLabel}: ${formatRupiah(selectedUnitPrice * qtyVal)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        QuantityStepper(
                            quantityText = quantityText,
                            onQuantityTextChange = onQuantityTextChange,
                            onDecrement = onDecrement,
                            onIncrement = onIncrement,
                            decreaseContentDescription = strings.decreaseQty,
                            increaseContentDescription = strings.increaseQty,
                            decrementEnabled = qtyVal > 1L,
                            decrementTag = "catalog_qty_minus_${product.id}",
                            incrementTag = "catalog_qty_plus_${product.id}",
                            inputTag = "catalog_qty_input_${product.id}"
                        )
                    }

                    Button(
                        onClick = onAddToCart,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_to_cart_${product.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.btnAddToCart} (${strings.labelForUnit(selectedUnit)})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProductDialog(
    product: Product,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, ProductPrices) -> Unit
) {
    var name by remember(product.id) { mutableStateOf(product.name) }
    val priceState = remember(product.id) { PriceFormState(product.toPrices()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editProductTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 100) name = it
                        errorMsg = null
                    },
                    label = { Text(strings.labelProductName) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_product_name_input")
                )

                MultiUnitPriceFieldsSection(
                    state = priceState,
                    strings = strings,
                    hasError = errorMsg != null,
                    tagPrefix = "edit",
                    onAnyChange = { errorMsg = null }
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        errorMsg = strings.errProductName
                        return@Button
                    }
                    when (val result = priceState.parseAndValidate(strings)) {
                        is PriceFormState.ParseResult.Invalid -> errorMsg = result.errorMessage
                        is PriceFormState.ParseResult.Valid -> onSave(cleanName, result.prices)
                    }
                },
                modifier = Modifier.testTag("edit_product_save_button")
            ) {
                Text(strings.btnSave)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.btnCancel)
            }
        }
    )
}
