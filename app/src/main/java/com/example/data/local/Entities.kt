package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CartItem
import com.example.data.model.PriceUnit
import com.example.data.model.Product
import com.example.data.model.WarungProfile

@Entity(tableName = "warung_profile")
data class WarungProfileEntity(
    @PrimaryKey val id: String = "local_owner",
    val username: String,
    val businessName: String,
    val phoneNumber: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = WarungProfile(
        id = id,
        username = username,
        businessName = businessName,
        phoneNumber = phoneNumber,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nameLower: String,
    val price: Long,
    val pricePcs: Long? = null,
    val priceRenceng: Long? = null,
    val priceDus: Long? = null,
    val priceSlop: Long? = null,
    val pricePack: Long? = null,
    val priceBks: Long? = null,
    val priceHet: Long? = null,
    val priceGantung: Long? = null,
    val priceKarung: Long? = null,
    val priceLiterQuarter: Long? = null,
    val priceLiterHalf: Long? = null,
    val priceLiterThreeQuarter: Long? = null,
    val priceLiterOne: Long? = null,
    val priceKgQuarter: Long? = null,
    val priceKgHalf: Long? = null,
    val priceKgThreeQuarter: Long? = null,
    val priceKgOne: Long? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = Product(
        id = id,
        name = name,
        nameLower = nameLower,
        price = price,
        pricePcs = pricePcs,
        priceRenceng = priceRenceng,
        priceDus = priceDus,
        priceSlop = priceSlop,
        pricePack = pricePack,
        priceBks = priceBks,
        priceHet = priceHet,
        priceGantung = priceGantung,
        priceKarung = priceKarung,
        priceLiterQuarter = priceLiterQuarter,
        priceLiterHalf = priceLiterHalf,
        priceLiterThreeQuarter = priceLiterThreeQuarter,
        priceLiterOne = priceLiterOne,
        priceKgQuarter = priceKgQuarter,
        priceKgHalf = priceKgHalf,
        priceKgThreeQuarter = priceKgThreeQuarter,
        priceKgOne = priceKgOne,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productName: String,
    val unit: String = PriceUnit.PCS.code,
    val unitPrice: Long,
    val quantity: Long,
    val checked: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = CartItem(
        id = id,
        productId = productId,
        productName = productName,
        unit = PriceUnit.fromCode(unit),
        unitPrice = unitPrice,
        quantity = quantity,
        checked = checked,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}
