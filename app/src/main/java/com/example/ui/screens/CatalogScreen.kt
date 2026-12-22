package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.model.Product
import com.example.ui.components.EmptyStateIllustratedCard
import com.example.ui.components.QuantityStepper
import com.example.ui.components.TwoSecondHoldContainer
import com.example.ui.theme.JetBrainsMono
import com.example.util.formatRupiah
import com.example.util.sanitizeDigitsOnly

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    strings: AppStrings,
    allProducts: List<Product>,
    filteredProducts: List<Product>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAddToCart: (Product, Long) -> Unit,
    onUpdateProduct: (productId: String, name: String, price: Long, onSuccess: () -> Unit) -> Unit,
    onDeleteProduct: (productId: String) -> Unit,
    onNavigateToCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedProductId by remember { mutableStateOf<String?>(null) }
    val draftQtyMap = remember { mutableStateMapOf<String, String>() }

    var actionSheetProduct by remember { mutableStateOf<Product?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }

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
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.clearSearch)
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

                            CatalogProductCard(
                                product = product,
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
                                    }
                                },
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
                                    onAddToCart(product, safeQty)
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
                Text(
                    text = formatRupiah(sheetProduct.price),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary
                )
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
            onSave = { newName, newPrice ->
                onUpdateProduct(productToEdit.id, newName, newPrice) {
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

@Composable
private fun CatalogProductCard(
    product: Product,
    isExpanded: Boolean,
    quantityText: String,
    strings: AppStrings,
    onToggleExpand: () -> Unit,
    onTwoSecondHold: () -> Unit,
    onQuantityTextChange: (String) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onAddToCart: () -> Unit
) {
    val qtyVal = (quantityText.toLongOrNull() ?: 1L).coerceAtLeast(1L)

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
                clickLabel = strings.quantityLabel,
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isHolding) strings.holdingLabel else formatRupiah(product.price),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isHolding) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        )
                    }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = strings.quantityLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${strings.subtotalLabel}: ${formatRupiah(product.price * qtyVal)}",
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
                            text = strings.btnAddToCart,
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
    onSave: (String, Long) -> Unit
) {
    var name by remember(product.id) { mutableStateOf(product.name) }
    var priceRaw by remember(product.id) { mutableStateOf(product.price.toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editProductTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                OutlinedTextField(
                    value = priceRaw,
                    onValueChange = {
                        priceRaw = sanitizeDigitsOnly(it).take(10)
                        errorMsg = null
                    },
                    label = { Text(strings.labelProductPrice) },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_product_price_input")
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
                    val priceVal = priceRaw.toLongOrNull()
                    when {
                        cleanName.isEmpty() -> errorMsg = strings.errProductName
                        priceVal == null || priceVal !in 0L..1_000_000_000L -> errorMsg = strings.errProductPrice
                        else -> onSave(cleanName, priceVal)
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
