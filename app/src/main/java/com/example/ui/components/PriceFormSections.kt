package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.i18n.AppStrings
import com.example.data.model.ProductPrices
import com.example.ui.theme.JetBrainsMono
import com.example.util.formatRupiah
import com.example.util.sanitizeDigitsOnly

class PriceFormState(initial: ProductPrices = ProductPrices()) {
    var pcsRaw by mutableStateOf(initial.pcs?.toString() ?: "")
    var rencengRaw by mutableStateOf(initial.renceng?.toString() ?: "")
    var dusRaw by mutableStateOf(initial.dus?.toString() ?: "")
    var slopRaw by mutableStateOf(initial.slop?.toString() ?: "")
    var packRaw by mutableStateOf(initial.pack?.toString() ?: "")
    var bksRaw by mutableStateOf(initial.bks?.toString() ?: "")
    var hetRaw by mutableStateOf(initial.het?.toString() ?: "")
    var gantungRaw by mutableStateOf(initial.gantung?.toString() ?: "")
    var karungRaw by mutableStateOf(initial.karung?.toString() ?: "")

    var literQuarterRaw by mutableStateOf(initial.literQuarter?.toString() ?: "")
    var literHalfRaw by mutableStateOf(initial.literHalf?.toString() ?: "")
    var literThreeQuarterRaw by mutableStateOf(initial.literThreeQuarter?.toString() ?: "")
    var literOneRaw by mutableStateOf(initial.literOne?.toString() ?: "")

    var kgQuarterRaw by mutableStateOf(initial.kgQuarter?.toString() ?: "")
    var kgHalfRaw by mutableStateOf(initial.kgHalf?.toString() ?: "")
    var kgThreeQuarterRaw by mutableStateOf(initial.kgThreeQuarter?.toString() ?: "")
    var kgOneRaw by mutableStateOf(initial.kgOne?.toString() ?: "")

    var literExpanded by mutableStateOf(initial.hasAnyLiter())
    var kgExpanded by mutableStateOf(initial.hasAnyKg())

    val filledLiterCount: Int
        get() = listOf(literQuarterRaw, literHalfRaw, literThreeQuarterRaw, literOneRaw)
            .count { it.isNotBlank() }

    val filledKgCount: Int
        get() = listOf(kgQuarterRaw, kgHalfRaw, kgThreeQuarterRaw, kgOneRaw)
            .count { it.isNotBlank() }

    fun clear() {
        pcsRaw = ""
        rencengRaw = ""
        dusRaw = ""
        slopRaw = ""
        packRaw = ""
        bksRaw = ""
        hetRaw = ""
        gantungRaw = ""
        karungRaw = ""
        literQuarterRaw = ""
        literHalfRaw = ""
        literThreeQuarterRaw = ""
        literOneRaw = ""
        kgQuarterRaw = ""
        kgHalfRaw = ""
        kgThreeQuarterRaw = ""
        kgOneRaw = ""
        literExpanded = false
        kgExpanded = false
    }

    sealed interface ParseResult {
        data class Valid(val prices: ProductPrices) : ParseResult
        data class Invalid(val errorMessage: String) : ParseResult
    }

    fun parseAndValidate(strings: AppStrings): ParseResult {
        val rawFields = listOf(
            pcsRaw, rencengRaw, dusRaw, slopRaw, packRaw, bksRaw, hetRaw, gantungRaw, karungRaw,
            literQuarterRaw, literHalfRaw, literThreeQuarterRaw, literOneRaw,
            kgQuarterRaw, kgHalfRaw, kgThreeQuarterRaw, kgOneRaw
        )
        val parsed = rawFields.map { raw ->
            if (raw.isBlank()) null to true
            else {
                val value = raw.toLongOrNull()
                if (value != null && value in 0L..ProductPrices.MAX_PRICE) value to true
                else null to false
            }
        }
        if (parsed.any { !it.second }) {
            return ParseResult.Invalid(strings.errProductPrice)
        }
        val values = parsed.map { it.first }
        val prices = ProductPrices(
            pcs = values[0],
            renceng = values[1],
            dus = values[2],
            slop = values[3],
            pack = values[4],
            bks = values[5],
            het = values[6],
            gantung = values[7],
            karung = values[8],
            literQuarter = values[9],
            literHalf = values[10],
            literThreeQuarter = values[11],
            literOne = values[12],
            kgQuarter = values[13],
            kgHalf = values[14],
            kgThreeQuarter = values[15],
            kgOne = values[16]
        )
        return if (!prices.hasAnyPrice()) {
            ParseResult.Invalid(strings.errAtLeastOnePrice)
        } else {
            ParseResult.Valid(prices)
        }
    }
}

@Composable
fun MultiUnitPriceFieldsSection(
    state: PriceFormState,
    strings: AppStrings,
    hasError: Boolean,
    tagPrefix: String,
    onAnyChange: () -> Unit,
    onDone: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = strings.pricesHint,
            style = MaterialTheme.typography.bodySmall,
            color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        UnitPriceTextField(
            value = state.pcsRaw,
            onValueChange = {
                state.pcsRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPricePcs,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_pcs_input"
        )

        UnitPriceTextField(
            value = state.rencengRaw,
            onValueChange = {
                state.rencengRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPriceRenceng,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_renceng_input"
        )

        UnitPriceTextField(
            value = state.dusRaw,
            onValueChange = {
                state.dusRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPriceDus,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_dus_input"
        )

        UnitPriceTextField(
            value = state.slopRaw,
            onValueChange = {
                state.slopRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPriceSlop,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_slop_input"
        )

        UnitPriceTextField(
            value = state.packRaw,
            onValueChange = {
                state.packRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPricePack,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_pack_input"
        )

        UnitPriceTextField(
            value = state.bksRaw,
            onValueChange = {
                state.bksRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPriceBks,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_bks_input"
        )

        UnitPriceTextField(
            value = state.hetRaw,
            onValueChange = {
                state.hetRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPriceHet,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_het_input"
        )

        UnitPriceTextField(
            value = state.gantungRaw,
            onValueChange = {
                state.gantungRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPriceGantung,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_gantung_input"
        )

        UnitPriceTextField(
            value = state.karungRaw,
            onValueChange = {
                state.karungRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            label = strings.labelPriceKarung,
            placeholder = strings.optionalHint,
            isError = hasError,
            imeAction = ImeAction.Next,
            onDone = null,
            testTag = "${tagPrefix}_price_karung_input"
        )

        // Expandable Per Liter section (1/4, 1/2, 3/4, 1 liter)
        ExpandableFractionPriceGroup(
            title = strings.labelPricePerLiter,
            icon = Icons.Rounded.LocalDrink,
            filledCount = state.filledLiterCount,
            expanded = state.literExpanded,
            onToggle = { state.literExpanded = !state.literExpanded },
            strings = strings,
            headerTag = "${tagPrefix}_toggle_liter",
            quarterValue = state.literQuarterRaw,
            onQuarterChange = {
                state.literQuarterRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            halfValue = state.literHalfRaw,
            onHalfChange = {
                state.literHalfRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            threeQuarterValue = state.literThreeQuarterRaw,
            onThreeQuarterChange = {
                state.literThreeQuarterRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            oneValue = state.literOneRaw,
            onOneChange = {
                state.literOneRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            fieldTagPrefix = "${tagPrefix}_price_liter",
            onDone = null
        )

        // Expandable Per Kg section (1/4, 1/2, 3/4, 1 kg)
        ExpandableFractionPriceGroup(
            title = strings.labelPricePerKg,
            icon = Icons.Rounded.Scale,
            filledCount = state.filledKgCount,
            expanded = state.kgExpanded,
            onToggle = { state.kgExpanded = !state.kgExpanded },
            strings = strings,
            headerTag = "${tagPrefix}_toggle_kg",
            quarterValue = state.kgQuarterRaw,
            onQuarterChange = {
                state.kgQuarterRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            halfValue = state.kgHalfRaw,
            onHalfChange = {
                state.kgHalfRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            threeQuarterValue = state.kgThreeQuarterRaw,
            onThreeQuarterChange = {
                state.kgThreeQuarterRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            oneValue = state.kgOneRaw,
            onOneChange = {
                state.kgOneRaw = sanitizeDigitsOnly(it).take(10)
                onAnyChange()
            },
            fieldTagPrefix = "${tagPrefix}_price_kg",
            onDone = onDone
        )
    }
}

@Composable
private fun ExpandableFractionPriceGroup(
    title: String,
    icon: ImageVector,
    filledCount: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    strings: AppStrings,
    headerTag: String,
    quarterValue: String,
    onQuarterChange: (String) -> Unit,
    halfValue: String,
    onHalfChange: (String) -> Unit,
    threeQuarterValue: String,
    onThreeQuarterChange: (String) -> Unit,
    oneValue: String,
    onOneChange: (String) -> Unit,
    fieldTagPrefix: String,
    onDone: (() -> Unit)?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (expanded || filledCount > 0) 1.dp else 1.dp,
            color = if (filledCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag(headerTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (filledCount > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filledCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$filledCount/4",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = strings.optionalHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactFractionPriceField(
                            value = quarterValue,
                            onValueChange = onQuarterChange,
                            label = strings.labelFractionQuarter,
                            imeAction = ImeAction.Next,
                            onDone = null,
                            testTag = "${fieldTagPrefix}_1_4",
                            modifier = Modifier.weight(1f)
                        )
                        CompactFractionPriceField(
                            value = halfValue,
                            onValueChange = onHalfChange,
                            label = strings.labelFractionHalf,
                            imeAction = ImeAction.Next,
                            onDone = null,
                            testTag = "${fieldTagPrefix}_1_2",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactFractionPriceField(
                            value = threeQuarterValue,
                            onValueChange = onThreeQuarterChange,
                            label = strings.labelFractionThreeQuarter,
                            imeAction = ImeAction.Next,
                            onDone = null,
                            testTag = "${fieldTagPrefix}_3_4",
                            modifier = Modifier.weight(1f)
                        )
                        CompactFractionPriceField(
                            value = oneValue,
                            onValueChange = onOneChange,
                            label = strings.labelFractionOne,
                            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next,
                            onDone = onDone,
                            testTag = "${fieldTagPrefix}_1",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitPriceTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isError: Boolean,
    imeAction: ImeAction,
    onDone: (() -> Unit)?,
    testTag: String
) {
    val parsed = value.takeIf { it.isNotBlank() }?.toLongOrNull()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Rounded.Payments, contentDescription = null) },
        prefix = { Text("Rp ") },
        isError = isError,
        supportingText = parsed?.let { price ->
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

@Composable
private fun CompactFractionPriceField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    imeAction: ImeAction,
    onDone: (() -> Unit)?,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val parsed = value.takeIf { it.isNotBlank() }?.toLongOrNull()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        prefix = { Text("Rp ") },
        supportingText = parsed?.let { price ->
            {
                Text(
                    text = formatRupiah(price),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction
        ),
        keyboardActions = if (onDone != null) {
            KeyboardActions(onDone = { onDone() })
        } else {
            KeyboardActions.Default
        },
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.testTag(testTag)
    )
}
