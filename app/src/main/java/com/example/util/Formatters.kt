package com.example.util

import com.example.data.model.PriceUnit
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val rupiahLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(rupiahLocale)
    formatter.maximumFractionDigits = 0
    return "Rp ${formatter.format(amount)}"
}

fun formatNumberDots(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(rupiahLocale)
    formatter.maximumFractionDigits = 0
    return formatter.format(amount)
}

fun sanitizeDigitsOnly(input: String): String = input.filter { it.isDigit() }

fun formatReceiptDate(date: Date = Date(), languageCode: String = "id"): String {
    val locale = if (languageCode == "en") Locale.ENGLISH else rupiahLocale
    return SimpleDateFormat("dd MMM yyyy, HH:mm", locale).format(date)
}

fun formatPhoneDisplay(raw: String): String = raw.trim()

fun formatQuantityWithUnit(quantity: Long, unit: PriceUnit): String = when (unit) {
    PriceUnit.PCS,
    PriceUnit.RENCENG,
    PriceUnit.DUS,
    PriceUnit.SLOP,
    PriceUnit.PACK,
    PriceUnit.BKS,
    PriceUnit.HET,
    PriceUnit.GANTUNG,
    PriceUnit.KARUNG -> "$quantity ${unit.code}"
    PriceUnit.LITER_1 -> "$quantity liter"
    PriceUnit.KG_1 -> "$quantity kg"
    PriceUnit.LITER_1_4,
    PriceUnit.LITER_1_2,
    PriceUnit.LITER_3_4,
    PriceUnit.KG_1_4,
    PriceUnit.KG_1_2,
    PriceUnit.KG_3_4 -> if (quantity == 1L) unit.code else "$quantity × ${unit.code}"
}

fun formatReceiptMultiplier(quantity: Long, unit: PriceUnit): String {
    val label = formatQuantityWithUnit(quantity, unit)
    val isMultiFraction = quantity > 1L && when (unit) {
        PriceUnit.LITER_1_4,
        PriceUnit.LITER_1_2,
        PriceUnit.LITER_3_4,
        PriceUnit.KG_1_4,
        PriceUnit.KG_1_2,
        PriceUnit.KG_3_4 -> true
        else -> false
    }
    return if (isMultiFraction) "($label)" else label
}
