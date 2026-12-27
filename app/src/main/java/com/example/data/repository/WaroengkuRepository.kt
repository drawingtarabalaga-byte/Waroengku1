package com.example.data.repository

import com.example.data.local.CartItemEntity
import com.example.data.local.DefaultCatalogSeed
import com.example.data.local.ProductEntity
import com.example.data.local.WaroengkuDao
import com.example.data.local.WarungProfileEntity
import com.example.data.model.CartItem
import com.example.data.model.PriceUnit
import com.example.data.model.Product
import com.example.data.model.ProductPrices
import com.example.data.model.WarungProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

class WaroengkuRepository(private val dao: WaroengkuDao) {

    fun observeProfile(): Flow<WarungProfile?> =
        dao.observeProfile().map { it?.toDomain() }

    fun observeProducts(): Flow<List<Product>> =
        dao.observeProducts().map { list ->
            list.map { it.toDomain() }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        }

    fun observeCart(): Flow<List<CartItem>> =
        dao.observeCart().map { list ->
            list.map { it.toDomain() }
                .sortedWith(compareBy({ it.productName.lowercase(Locale.ROOT) }, { it.unit.ordinal }))
        }

    suspend fun seedDefaultCatalogOnce(): Result<Unit> = runCatching {
        val existingNames = dao.getAllProductNamesLower().toSet()
        val seedEntities = DefaultCatalogSeed.buildEntities(System.currentTimeMillis())
            .filter { it.nameLower !in existingNames }
        if (seedEntities.isNotEmpty()) {
            dao.insertProductsIgnore(seedEntities)
        }
    }

    suspend fun saveProfile(
        username: String,
        businessName: String,
        phoneNumber: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val cleanUser = username.trim()
        val cleanBusiness = businessName.trim()
        val cleanPhone = phoneNumber.trim()
        require(cleanUser.length in 2..40) { "Username must be 2–40 characters" }
        require(cleanBusiness.length in 2..80) { "Business name must be 2–80 characters" }
        require(cleanPhone.length in 6..24) { "Phone number must be 6–24 characters" }
        dao.upsertProfile(
            WarungProfileEntity(
                id = "local_owner",
                username = cleanUser,
                businessName = cleanBusiness,
                phoneNumber = cleanPhone,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun addProduct(
        name: String,
        prices: ProductPrices
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val cleanName = name.trim()
        require(cleanName.length in 1..100) { "Product name must be 1–100 chars" }
        require(prices.areAllValidOrNull()) { "Price out of valid range" }
        val primaryPrice = prices.primaryOrNull()
            ?: error("At least one price is required")

        dao.upsertProduct(
            ProductEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                nameLower = cleanName.lowercase(Locale.ROOT),
                price = primaryPrice,
                pricePcs = prices.pcs,
                priceRenceng = prices.renceng,
                priceDus = prices.dus,
                priceSlop = prices.slop,
                pricePack = prices.pack,
                priceBks = prices.bks,
                priceLiterQuarter = prices.literQuarter,
                priceLiterHalf = prices.literHalf,
                priceLiterThreeQuarter = prices.literThreeQuarter,
                priceLiterOne = prices.literOne,
                priceKgQuarter = prices.kgQuarter,
                priceKgHalf = prices.kgHalf,
                priceKgThreeQuarter = prices.kgThreeQuarter,
                priceKgOne = prices.kgOne,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun updateProduct(
        productId: String,
        name: String,
        prices: ProductPrices
    ): Result<Unit> = runCatching {
        val cleanName = name.trim()
        require(productId.isNotBlank()) { "Product ID must not be blank" }
        require(cleanName.length in 1..100) { "Product name must be 1–100 chars" }
        require(prices.areAllValidOrNull()) { "Price out of valid range" }
        val primaryPrice = prices.primaryOrNull()
            ?: error("At least one price is required")

        dao.updateProduct(
            id = productId,
            name = cleanName,
            nameLower = cleanName.lowercase(Locale.ROOT),
            price = primaryPrice,
            pricePcs = prices.pcs,
            priceRenceng = prices.renceng,
            priceDus = prices.dus,
            priceSlop = prices.slop,
            pricePack = prices.pack,
            priceBks = prices.bks,
            priceLiterQuarter = prices.literQuarter,
            priceLiterHalf = prices.literHalf,
            priceLiterThreeQuarter = prices.literThreeQuarter,
            priceLiterOne = prices.literOne,
            priceKgQuarter = prices.kgQuarter,
            priceKgHalf = prices.kgHalf,
            priceKgThreeQuarter = prices.kgThreeQuarter,
            priceKgOne = prices.kgOne,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteProduct(productId: String): Result<Unit> = runCatching {
        dao.deleteProduct(productId)
    }

    suspend fun addOrIncrementCartItem(
        product: Product,
        unit: PriceUnit,
        unitPrice: Long,
        addedQuantity: Long
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        require(product.id.isNotBlank()) { "Product ID must not be blank" }
        require(addedQuantity in 1L..999_999L) { "Quantity out of bounds" }
        val safePrice = unitPrice.coerceIn(0L, ProductPrices.MAX_PRICE)
        val cartKey = "${product.id}_${unit.idKey}"
        val existing = dao.getCartItemById(cartKey)
        if (existing != null) {
            val newQty = (existing.quantity + addedQuantity).coerceIn(1L, 999_999L)
            dao.upsertCartItem(
                existing.copy(
                    productName = product.name.trim().take(100),
                    unit = unit.code,
                    unitPrice = safePrice,
                    quantity = newQty,
                    updatedAtMillis = now
                )
            )
        } else {
            dao.upsertCartItem(
                CartItemEntity(
                    id = cartKey,
                    productId = product.id,
                    productName = product.name.trim().take(100),
                    unit = unit.code,
                    unitPrice = safePrice,
                    quantity = addedQuantity,
                    checked = false,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        }
    }

    suspend fun updateCartItemQuantity(cartItemId: String, newQuantity: Long): Result<Unit> = runCatching {
        if (newQuantity <= 0L) {
            dao.deleteCartItem(cartItemId)
        } else {
            dao.updateCartQuantity(cartItemId, newQuantity.coerceAtMost(999_999L), System.currentTimeMillis())
        }
    }

    suspend fun toggleCartItemChecked(cartItemId: String, checked: Boolean): Result<Unit> = runCatching {
        dao.updateCartChecked(cartItemId, checked, System.currentTimeMillis())
    }

    suspend fun setAllCartItemsChecked(checked: Boolean): Result<Unit> = runCatching {
        dao.setAllCartChecked(checked, System.currentTimeMillis())
    }

    suspend fun deleteCartItem(cartItemId: String): Result<Unit> = runCatching {
        dao.deleteCartItem(cartItemId)
    }

    suspend fun clearCart(): Result<Unit> = runCatching {
        dao.clearCart()
    }

    suspend fun deleteAllUserData(): Result<Unit> = runCatching {
        dao.deleteAllData()
    }
}
