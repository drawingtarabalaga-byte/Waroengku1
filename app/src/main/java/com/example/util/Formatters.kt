package com.example.util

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
