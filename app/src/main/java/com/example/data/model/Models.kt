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
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class CartItem(
    val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val unitPrice: Long = 0L,
    val quantity: Long = 1L,
    val checked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val subtotal: Long get() = unitPrice * quantity
}
