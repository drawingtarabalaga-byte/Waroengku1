package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WaroengkuDao {

    // Profile
    @Query("SELECT * FROM warung_profile WHERE id = 'local_owner' LIMIT 1")
    fun observeProfile(): Flow<WarungProfileEntity?>

    @Query("SELECT * FROM warung_profile WHERE id = 'local_owner' LIMIT 1")
    suspend fun getProfileOnce(): WarungProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: WarungProfileEntity)

    @Query("DELETE FROM warung_profile")
    suspend fun deleteProfile()

    // Products (sorted A-Z case-insensitive)
    @Query("SELECT * FROM products ORDER BY nameLower ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY nameLower ASC")
    suspend fun getProductsOnce(): List<ProductEntity>

    @Query("SELECT nameLower FROM products")
    suspend fun getAllProductNamesLower(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProductsIgnore(products: List<ProductEntity>)

    @Query(
        "UPDATE products SET name = :name, nameLower = :nameLower, price = :price, " +
            "pricePcs = :pricePcs, priceRenceng = :priceRenceng, priceDus = :priceDus, " +
            "priceSlop = :priceSlop, pricePack = :pricePack, priceBks = :priceBks, " +
            "priceHet = :priceHet, priceGantung = :priceGantung, priceKarung = :priceKarung, " +
            "priceLiterQuarter = :priceLiterQuarter, priceLiterHalf = :priceLiterHalf, " +
            "priceLiterThreeQuarter = :priceLiterThreeQuarter, priceLiterOne = :priceLiterOne, " +
            "priceKgQuarter = :priceKgQuarter, priceKgHalf = :priceKgHalf, " +
            "priceKgThreeQuarter = :priceKgThreeQuarter, priceKgOne = :priceKgOne, " +
            "updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun updateProduct(
        id: String,
        name: String,
        nameLower: String,
        price: Long,
        pricePcs: Long?,
        priceRenceng: Long?,
        priceDus: Long?,
        priceSlop: Long?,
        pricePack: Long?,
        priceBks: Long?,
        priceHet: Long?,
        priceGantung: Long?,
        priceKarung: Long?,
        priceLiterQuarter: Long?,
        priceLiterHalf: Long?,
        priceLiterThreeQuarter: Long?,
        priceLiterOne: Long?,
        priceKgQuarter: Long?,
        priceKgHalf: Long?,
        priceKgThreeQuarter: Long?,
        priceKgOne: Long?,
        updatedAt: Long
    )

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProduct(id: String)

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    // Cart Items
    @Query("SELECT * FROM cart_items ORDER BY LOWER(productName) ASC, unit ASC")
    fun observeCart(): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items ORDER BY LOWER(productName) ASC, unit ASC")
    suspend fun getCartOnce(): List<CartItemEntity>

    @Query("SELECT * FROM cart_items WHERE id = :id LIMIT 1")
    suspend fun getCartItemById(id: String): CartItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCartItem(item: CartItemEntity)

    @Query("UPDATE cart_items SET quantity = :quantity, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateCartQuantity(id: String, quantity: Long, updatedAt: Long)

    @Query("UPDATE cart_items SET checked = :checked, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateCartChecked(id: String, checked: Boolean, updatedAt: Long)

    @Query("UPDATE cart_items SET checked = :checked, updatedAtMillis = :updatedAt")
    suspend fun setAllCartChecked(checked: Boolean, updatedAt: Long)

    @Query("DELETE FROM cart_items WHERE id = :id")
    suspend fun deleteCartItem(id: String)

    @Query("DELETE FROM cart_items")
    suspend fun clearCart()

    @Transaction
    suspend fun deleteAllData() {
        clearCart()
        deleteAllProducts()
        deleteProfile()
    }
}
