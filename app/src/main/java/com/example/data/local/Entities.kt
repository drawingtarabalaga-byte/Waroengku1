package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CartItem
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
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = Product(
        id = id,
        name = name,
        nameLower = nameLower,
        price = price,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productName: String,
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
        unitPrice = unitPrice,
        quantity = quantity,
        checked = checked,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}
