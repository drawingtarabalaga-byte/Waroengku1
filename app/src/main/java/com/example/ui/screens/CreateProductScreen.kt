package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.i18n.AppStrings
import com.example.data.i18n.labelForUnit
import com.example.data.model.Product
import com.example.ui.theme.JetBrainsMono
import com.example.util.formatRupiah
import com.example.util.sanitizeDigitsOnly

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateProductScreen(
    strings: AppStrings,
    products: List<Product>,
    isSaving: Boolean,
    onAddProduct: (
        name: String,
        pricePcs: Long?,
        priceRenceng: Long?,
        priceDus: Long?,
        onSuccess: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf("") }
    var pricePcsRaw by remember { mutableStateOf("") }
    var priceRencengRaw by remember { mutableStateOf("") }
    var priceDusRaw by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }
    val nameFocus = remember { FocusRequester() }

    val parsedPcs = pricePcsRaw.takeIf { it.isNotBlank() }?.toLongOrNull()
    val parsedRenceng = priceRencengRaw.takeIf { it.isNotBlank() }?.toLongOrNull()
    val parsedDus = priceDusRaw.takeIf { it.isNotBlank() }?.toLongOrNull()

    val recentProducts = remember(products) {
        products.sortedByDescending { it.createdAtMillis }.take(6)
    }

    fun submit() {
        val cleanName = name.trim()
        val pcsVal = if (pricePcsRaw.isBlank()) null else pricePcsRaw.toLongOrNull()
        val rencengVal = if (priceRencengRaw.isBlank()) null else priceRencengRaw.toLongOrNull()
        val dusVal = if (priceDusRaw.isBlank()) null else priceDusRaw.toLongOrNull()

        val validPcs = pcsVal != null && pcsVal in 0L..1_000_000_000L
        val validRenceng = rencengVal != null && rencengVal in 0L..1_000_000_000L
        val validDus = dusVal != null && dusVal in 0L..1_000_000_000L
        val invalidFilled = (pricePcsRaw.isNotBlank() && !validPcs) ||
            (priceRencengRaw.isNotBlank() && !validRenceng) ||
            (priceDusRaw.isNotBlank() && !validDus)

        nameError = if (cleanName.isEmpty() || cleanName.length > 100) strings.errProductName else null
        priceError = when {
            invalidFilled -> strings.errProductPrice
            !validPcs && !validRenceng && !validDus -> strings.errAtLeastOnePrice
            else -> null
        }

        if (nameError == null && priceError == null) {
            onAddProduct(
                cleanName,
                if (validPcs) pcsVal else null,
                if (validRenceng) rencengVal else null,
                if (validDus) dusVal else null
            ) {
                name = ""
                pricePcsRaw = ""
                priceRencengRaw = ""
                priceDusRaw = ""
                runCatching { nameFocus.requestFocus() }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.createHeader,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.createSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Summary Stat Banner
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SortByAlpha,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = strings.totalCatalogLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = strings.hintAutoSorted,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                                )
                            }
                        }
                        Text(
                            text = "${products.size}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Add Product Form Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                if (it.length <= 100) name = it
                                nameError = null
                            },
                            label = { Text(strings.labelProductName) },
                            placeholder = { Text(strings.placeholderProductName) },
                            leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                            isError = nameError != null,
                            supportingText = nameError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(nameFocus)
                                .testTag("create_product_name_input")
                        )

                        Text(
                            text = strings.pricesHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (priceError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )

                        UnitPriceInputField(
                            value = pricePcsRaw,
                            onValueChange = {
                                pricePcsRaw = sanitizeDigitsOnly(it).take(10)
                                priceError = null
                            },
                            label = strings.labelPricePcs,
                            optionalHint = strings.optionalHint,
                            parsedPrice = parsedPcs,
                            isError = priceError != null && parsedPcs == null && parsedRenceng == null && parsedDus == null,
                            imeAction = ImeAction.Next,
                            onDone = null,
                            testTag = "create_price_pcs_input"
                        )

                        UnitPriceInputField(
                            value = priceRencengRaw,
                            onValueChange = {
                                priceRencengRaw = sanitizeDigitsOnly(it).take(10)
                                priceError = null
                            },
                            label = strings.labelPriceRenceng,
                            optionalHint = strings.optionalHint,
                            parsedPrice = parsedRenceng,
                            isError = priceError != null && parsedPcs == null && parsedRenceng == null && parsedDus == null,
                            imeAction = ImeAction.Next,
                            onDone = null,
                            testTag = "create_price_renceng_input"
                        )

                        UnitPriceInputField(
                            value = priceDusRaw,
                            onValueChange = {
                                priceDusRaw = sanitizeDigitsOnly(it).take(10)
                                priceError = null
                            },
                            label = strings.labelPriceDus,
                            optionalHint = strings.optionalHint,
                            parsedPrice = parsedDus,
                            isError = priceError != null && parsedPcs == null && parsedRenceng == null && parsedDus == null,
                            imeAction = ImeAction.Done,
                            onDone = { submit() },
                            testTag = "create_price_dus_input"
                        )

                        if (priceError != null) {
                            Text(
                                text = priceError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        Button(
                            onClick = { submit() },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_product_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(strings.saving)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.btnSaveProduct,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Recent Products List
            if (recentProducts.isNotEmpty()) {
                item {
                    Text(
                        text = strings.recentProductsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(recentProducts, key = { it.id }) { product ->
                    val options = remember(product) { product.availablePriceOptions() }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                options.forEach { (unit, unitPrice) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    ) {
                                        Text(
                                            text = "${strings.labelForUnit(unit)}: ${formatRupiah(unitPrice)}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun UnitPriceInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    optionalHint: String,
    parsedPrice: Long?,
    isError: Boolean,
    imeAction: ImeAction,
    onDone: (() -> Unit)?,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(optionalHint) },
        leadingIcon = { Icon(Icons.Rounded.Payments, contentDescription = null) },
        prefix = { Text("Rp ") },
        isError = isError,
        supportingText = parsedPrice?.let { price ->
            {
                Text(
                    text = formatRupiah(price),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction
        ),
        keyboardActions = if (onDone != null) {
            KeyboardActions(onDone = { onDone() })
        } else {
            KeyboardActions.Default
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}
