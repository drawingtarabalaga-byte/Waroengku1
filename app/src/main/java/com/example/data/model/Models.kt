package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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

@Keep
@IgnoreExtraProperties
data class WarungProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val businessName: String = "",
    val phoneNumber: String = "",
    val languageCode: String = AppLanguage.ID.code,
    val darkTheme: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val nameLower: String = "",
    val price: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val unitPrice: Long = 0L,
    val quantity: Long = 1L,
    val checked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val subtotal: Long get() = unitPrice * quantity
}
