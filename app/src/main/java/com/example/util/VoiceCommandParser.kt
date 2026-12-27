package com.example.util

import com.example.data.model.AppLanguage
import com.example.data.model.PriceUnit
import com.example.data.model.Product

sealed interface VoiceAction {
    data class SearchOnly(val query: String) : VoiceAction
    data class AddToCart(
        val product: Product,
        val unit: PriceUnit,
        val unitPrice: Long,
        val quantity: Long
    ) : VoiceAction
    data class Ambiguous(val searchQuery: String, val matchCount: Int) : VoiceAction
    data class UnitNotAvailable(val product: Product, val requestedUnit: PriceUnit) : VoiceAction
    data class NotFound(val searchQuery: String) : VoiceAction
}

object VoiceCommandParser {

    private val commandWords = setOf(
        "masukan", "masukkan", "masuk", "dimasukan", "dimasukkan",
        "tambah", "tambahkan", "tmbah", "tmbh",
        "beli", "taruh", "simpan", "order", "pesan",
        "keranjang", "kranjang", "karanjang",
        "lebokake", "lebokno", "asupkeun", "add", "insert"
    )

    private val fillerWords = setOf("ke", "di", "per", "tolong", "dong", "ya", "aja", "saja")

    private val numberWords = mapOf(
        "satu" to 1L, "sebiji" to 1L, "sebuah" to 1L, "sebungkus" to 1L, "seliter" to 1L, "sekilo" to 1L,
        "dua" to 2L, "tiga" to 3L, "empat" to 4L, "lima" to 5L,
        "enam" to 6L, "tujuh" to 7L, "delapan" to 8L, "sembilan" to 9L, "sepuluh" to 10L
    )

    fun speechLocaleFor(language: AppLanguage): String = when (language) {
        AppLanguage.ID -> "id-ID"
        AppLanguage.EN -> "en-US"
        AppLanguage.JV -> "jv-ID"
        AppLanguage.SU -> "su-ID"
        AppLanguage.MS -> "ms-MY"
    }

    fun parse(rawSpeech: String, products: List<Product>): VoiceAction {
        val cleaned = rawSpeech
            .trim()
            .lowercase()
            .replace(",", " ")
            .replace(".", " ")
            .replace("!", " ")
            .replace("?", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isEmpty()) return VoiceAction.SearchOnly("")

        // Detect whether user gave an add-to-cart command
        val rawTokens = cleaned.split(" ").filter { it.isNotBlank() }
        val hasAddCommand = rawTokens.any { it in commandWords }
        if (!hasAddCommand) {
            return VoiceAction.SearchOnly(cleaned)
        }

        // Remove command keywords and filler phrases ("ke keranjang", "masukan", etc.)
        var working = rawTokens
            .filter { it !in commandWords && it !in fillerWords }
            .joinToString(" ")
            .trim()

        if (working.isEmpty()) {
            return VoiceAction.SearchOnly("")
        }

        // Extract spoken fraction + unit (liter / kg) first, normalizing natural phrasing
        working = normalizeSpokenFractions(working)

        val unitExtraction = extractUnitAndOptionalMultiplier(working)
        val requestedUnit = unitExtraction.unit
        var quantity = unitExtraction.multiplierFromUnit
        working = unitExtraction.remainingText

        // If quantity not already extracted before the unit, look for a leading/trailing integer or number word
        if (quantity == null) {
            val qtyExtraction = extractQuantity(working)
            quantity = qtyExtraction.quantity
            working = qtyExtraction.remainingText
        }

        val finalQty = (quantity ?: 1L).coerceIn(1L, 999_999L)
        val productQuery = working.replace(Regex("\\s+"), " ").trim()

        if (productQuery.isEmpty()) {
            return VoiceAction.SearchOnly(cleaned)
        }

        // Score products against productQuery (preferring ones that match requestedUnit if specified)
        val matches = findBestMatches(productQuery, products, requestedUnit)
        if (matches.isEmpty()) {
            return VoiceAction.NotFound(productQuery)
        }

        val winner = if (matches.size == 1) {
            matches.first()
        } else {
            // Check if top match is strictly stronger than second match
            val topScore = scoreProduct(productQuery, matches[0], requestedUnit)
            val secondScore = scoreProduct(productQuery, matches[1], requestedUnit)
            if (topScore >= secondScore + 20) matches[0] else null
        }

        if (winner == null) {
            return VoiceAction.Ambiguous(productQuery, matches.size)
        }

        val options = winner.availablePriceOptions()
        return if (requestedUnit != null) {
            val unitPrice = options.firstOrNull { it.first == requestedUnit }?.second
            if (unitPrice != null) {
                VoiceAction.AddToCart(
                    product = winner,
                    unit = requestedUnit,
                    unitPrice = unitPrice,
                    quantity = finalQty
                )
            } else {
                VoiceAction.UnitNotAvailable(winner, requestedUnit)
            }
        } else {
            val defaultOption = options.firstOrNull()
            if (defaultOption != null) {
                VoiceAction.AddToCart(
                    product = winner,
                    unit = defaultOption.first,
                    unitPrice = defaultOption.second,
                    quantity = finalQty
                )
            } else {
                VoiceAction.NotFound(productQuery)
            }
        }
    }

    private fun normalizeSpokenFractions(input: String): String = input
        .replace(Regex("\\btiga\\s+per\\s*empat\\b"), "3/4")
        .replace(Regex("\\bseper\\s*empat\\b"), "1/4")
        .replace(Regex("\\bseperempat\\b"), "1/4")
        .replace(Regex("\\b1\\s*per\\s*4\\b"), "1/4")
        .replace(Regex("\\bsetengah\\b"), "1/2")
        .replace(Regex("\\bstengah\\b"), "1/2")
        .replace(Regex("\\b1\\s*per\\s*2\\b"), "1/2")
        .replace(Regex("\\b3\\s*per\\s*4\\b"), "3/4")
        .replace(Regex("\\b0\\s+25\\b"), "1/4")
        .replace(Regex("\\b0\\s+5\\b"), "1/2")
        .replace(Regex("\\b0\\s+75\\b"), "3/4")
        .replace(Regex("\\bkilogram\\b"), "kg")
        .replace(Regex("\\bkilo\\b"), "kg")
        .replace(Regex("\\bliters\\b"), "liter")
        .replace(Regex("\\bltr\\b"), "liter")
        .replace(Regex("\\bseliter\\b"), "1 liter")
        .replace(Regex("\\bsekilo\\b"), "1 kg")
        .replace(Regex("\\bbungkus\\b"), "bks")
        .replace(Regex("\\bpiece\\b"), "pcs")
        .replace(Regex("\\bpieces\\b"), "pcs")
        .replace(Regex("\\bpak\\b"), "pack")
        .replace(Regex("\\bkrg\\b"), "karung")
        .replace(Regex("\\bgnt\\b"), "gantung")

    private data class UnitExtraction(
        val unit: PriceUnit?,
        val multiplierFromUnit: Long?,
        val remainingText: String
    )

    private fun extractUnitAndOptionalMultiplier(text: String): UnitExtraction {
        // 1. Fractions with liter or kg (optional multiplier before fraction: e.g. "2 1/2 kg")
        val fractionPatterns = listOf(
            Regex("\\b(\\d+)?\\s*1/4\\s*liter\\b") to PriceUnit.LITER_1_4,
            Regex("\\b(\\d+)?\\s*1/2\\s*liter\\b") to PriceUnit.LITER_1_2,
            Regex("\\b(\\d+)?\\s*3/4\\s*liter\\b") to PriceUnit.LITER_3_4,
            Regex("\\b(\\d+)?\\s*1/4\\s*kg\\b") to PriceUnit.KG_1_4,
            Regex("\\b(\\d+)?\\s*1/2\\s*kg\\b") to PriceUnit.KG_1_2,
            Regex("\\b(\\d+)?\\s*3/4\\s*kg\\b") to PriceUnit.KG_3_4,
        )
        for ((regex, unit) in fractionPatterns) {
            val match = regex.find(text)
            if (match != null) {
                val mult = match.groupValues.getOrNull(1)?.toLongOrNull()
                val remaining = text.removeRange(match.range).replace(Regex("\\s+"), " ").trim()
                return UnitExtraction(unit, mult, remaining)
            }
        }

        // 2. Whole liter / kg (e.g. "1 liter", "2 liter", "liter", "2 kg")
        val literMatch = Regex("\\b(\\d+|satu|dua|tiga|empat|lima|enam|tujuh|delapan|sembilan|sepuluh)?\\s*liter\\b").find(text)
        if (literMatch != null) {
            val mult = parseNumberToken(literMatch.groupValues.getOrNull(1))
            val remaining = text.removeRange(literMatch.range).replace(Regex("\\s+"), " ").trim()
            return UnitExtraction(PriceUnit.LITER_1, mult, remaining)
        }

        val kgMatch = Regex("\\b(\\d+|satu|dua|tiga|empat|lima|enam|tujuh|delapan|sembilan|sepuluh)?\\s*kg\\b").find(text)
        if (kgMatch != null) {
            val mult = parseNumberToken(kgMatch.groupValues.getOrNull(1))
            val remaining = text.removeRange(kgMatch.range).replace(Regex("\\s+"), " ").trim()
            return UnitExtraction(PriceUnit.KG_1, mult, remaining)
        }

        // 3. Unit-based options (pcs, renceng, dus, slop, pack, bks, het, gantung, karung)
        val unitKeywords = listOf(
            "renceng" to PriceUnit.RENCENG,
            "karung" to PriceUnit.KARUNG,
            "gantung" to PriceUnit.GANTUNG,
            "slop" to PriceUnit.SLOP,
            "pack" to PriceUnit.PACK,
            "dus" to PriceUnit.DUS,
            "bks" to PriceUnit.BKS,
            "het" to PriceUnit.HET,
            "pcs" to PriceUnit.PCS
        )
        for ((keyword, unit) in unitKeywords) {
            val regex = Regex("\\b(\\d+|satu|dua|tiga|empat|lima|enam|tujuh|delapan|sembilan|sepuluh)?\\s*$keyword\\b")
            val match = regex.find(text)
            if (match != null) {
                val mult = parseNumberToken(match.groupValues.getOrNull(1))
                val remaining = text.removeRange(match.range).replace(Regex("\\s+"), " ").trim()
                // Avoid stripping a word that's literally the only query word (e.g. "het")
                if (remaining.isNotBlank()) {
                    return UnitExtraction(unit, mult, remaining)
                }
            }
        }

        return UnitExtraction(null, null, text)
    }

    private data class QtyExtraction(
        val quantity: Long?,
        val remainingText: String
    )

    private fun extractQuantity(text: String): QtyExtraction {
        val tokens = text.split(" ").filter { it.isNotBlank() }
        if (tokens.size <= 1) return QtyExtraction(null, text)

        val firstNum = parseNumberToken(tokens.first())
        if (firstNum != null) {
            return QtyExtraction(firstNum, tokens.drop(1).joinToString(" "))
        }
        val lastNum = parseNumberToken(tokens.last())
        if (lastNum != null) {
            return QtyExtraction(lastNum, tokens.dropLast(1).joinToString(" "))
        }
        return QtyExtraction(null, text)
    }

    private fun parseNumberToken(token: String?): Long? {
        if (token.isNullOrBlank()) return null
        return token.toLongOrNull() ?: numberWords[token]
    }

    private fun findBestMatches(
        query: String,
        products: List<Product>,
        requestedUnit: PriceUnit?
    ): List<Product> {
        val normalizedQuery = normalizeName(query)
        val queryTokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
        if (queryTokens.isEmpty()) return emptyList()

        val scored = products.mapNotNull { product ->
            val score = scoreProduct(query, product, requestedUnit)
            if (score > 0) product to score else null
        }.sortedByDescending { it.second }

        if (scored.isEmpty()) return emptyList()
        val maxScore = scored.first().second
        return scored.filter { it.second >= (maxScore - 20).coerceAtLeast(1) }.map { it.first }
    }

    private fun scoreProduct(
        query: String,
        product: Product,
        requestedUnit: PriceUnit?
    ): Int {
        val qNorm = normalizeName(query)
        val pNorm = normalizeName(product.nameLower)
        if (qNorm.isEmpty() || pNorm.isEmpty()) return 0

        val qTokens = qNorm.split(" ").filter { it.isNotBlank() }
        val pTokens = pNorm.split(" ").filter { it.isNotBlank() }
        val overlap = qTokens.count { qt -> pTokens.any { pt -> pt == qt || pt.startsWith(qt) || qt.startsWith(pt) } }

        var score = 0
        when {
            pNorm == qNorm -> score += 120
            pNorm.startsWith(qNorm) -> score += 90
            pNorm.contains(qNorm) -> score += 75
            overlap == qTokens.size -> score += 65 + (overlap * 5)
            overlap > 0 && overlap >= (qTokens.size + 1) / 2 -> score += overlap * 20
            else -> return 0
        }

        // Small penalty for very different lengths (helps prefer "Minyak goreng" over "Minyak goreng sachet kecil")
        val extraTokens = (pTokens.size - qTokens.size).coerceAtLeast(0)
        score -= (extraTokens * 3).coerceAtMost(15)

        // Slight bonus when this product actually has a price for the requested unit
        if (requestedUnit != null && product.priceFor(requestedUnit) != null) {
            score += 18
        }

        return score.coerceAtLeast(1)
    }

    private fun normalizeName(raw: String): String = raw
        .lowercase()
        .replace(Regex("[^a-z0-9\\s/]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
