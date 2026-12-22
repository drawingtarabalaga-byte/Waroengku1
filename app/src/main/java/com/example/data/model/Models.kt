package com.example.data.model

enum class AppLanguage(val code: String, val nativeName: String, val flagLabel: String) {
    ID("id", "Bahasa Indonesia", "ID"),
    EN("en", "English", "EN"),
    JV("jv", "Bahasa Jawa", "JV"),
    SU("su", "Bahasa Sunda", "SU"),
    MS("ms", "Bahasa Melayu", "MS");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ID
    }
}

enum class PriceUnit(val code: String) {
    PCS("pcs"),
    RENCENG("renceng"),
    DUS("dus");

    companion object {
        fun fromCode(code: String?): PriceUnit =
            entries.firstOrNull { it.code == code } ?: PCS
    }
}

enum class AppTab {
    CREATE,
    CATALOG,
    CART,
    PROFILE
}

enum class SharePriceMode {
    WITH_PRICES,
    WITHOUT_PRICES
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class WarungProfile(
    val id: String = "local_owner",
    val username: String = "",
    val businessName: String = "",
    val phoneNumber: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class Product(
    val id: String = "",
    val name: String = "",
    val nameLower: String = "",
    val price: Long = 0L,
    val pricePcs: Long? = null,
    val priceRenceng: Long? = null,
    val priceDus: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun availablePriceOptions(): List<Pair<PriceUnit, Long>> = buildList {
        pricePcs?.let { add(PriceUnit.PCS to it) }
        priceRenceng?.let { add(PriceUnit.RENCENG to it) }
        priceDus?.let { add(PriceUnit.DUS to it) }
        // Fallback safety for legacy entries
        if (isEmpty()) {
            add(PriceUnit.PCS to price)
        }
    }

    fun priceFor(unit: PriceUnit): Long? = when (unit) {
        PriceUnit.PCS -> pricePcs
        PriceUnit.RENCENG -> priceRenceng
        PriceUnit.DUS -> priceDus
    }
}

data class CartItem(
    val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val unit: PriceUnit = PriceUnit.PCS,
    val unitPrice: Long = 0L,
    val quantity: Long = 1L,
    val checked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val subtotal: Long get() = unitPrice * quantity
}
