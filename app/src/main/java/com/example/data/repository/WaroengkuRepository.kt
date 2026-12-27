package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.DefaultCatalogSeed
import com.example.data.local.WaroengkuDao
import com.example.data.local.WaroengkuDatabase
import com.example.data.model.CartItem
import com.example.data.model.PriceUnit
import com.example.data.model.Product
import com.example.data.model.ProductPrices
import com.example.data.model.WarungProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

sealed interface DeleteAccountResult {
    data object Deleted : DeleteAccountResult
    data object NeedsReauth : DeleteAccountResult
    data class Error(val message: String) : DeleteAccountResult
}

class WaroengkuRepository(
    private val db: FirebaseFirestore,
    private val localDao: WaroengkuDao? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao = WaroengkuDatabase.getInstance(context.applicationContext).dao()
    )

    private fun userDocRef(userId: String) =
        db.collection("users").document(userId)

    private fun productsColRef(userId: String) =
        userDocRef(userId).collection("products")

    private fun cartColRef(userId: String) =
        userDocRef(userId).collection("cartItems")

    private fun requireAuthorizedUser(expectedUserId: String) {
        val uid = auth.currentUser?.uid
            ?: error("User must be signed in with Google before writing.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user write." }
    }

    fun observeProfile(userId: String): Flow<WarungProfile?> =
        userDocRef(userId)
            .snapshots()
            .map { snapshot -> if (snapshot.exists()) snapshot.toWarungProfile() else null }

    fun observeProducts(userId: String): Flow<List<Product>> =
        productsColRef(userId)
            .orderBy("nameLower")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.toProduct() }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            }

    fun observeCart(userId: String): Flow<List<CartItem>> =
        cartColRef(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.toCartItem() }
                    .sortedWith(compareBy({ it.productName.lowercase(Locale.ROOT) }, { it.unit.ordinal }))
            }

    suspend fun ensureCloudCatalogInitialized(
        userId: String,
        fallbackLanguageCode: String,
        fallbackDarkTheme: Boolean
    ): Result<Boolean> = try {
        requireAuthorizedUser(userId)

        // Check if cloud catalog already has any items; never overwrite existing cloud data.
        val existingCloud = productsColRef(userId).limit(1).get().await()
        if (!existingCloud.isEmpty) {
            Result.success(false)
        } else {
            val localProducts = localDao?.getProductsOnce().orEmpty()
            val localCart = localDao?.getCartOnce().orEmpty()
            val localProfile = localDao?.getProfileOnce()

            if (localProducts.isNotEmpty() || localCart.isNotEmpty() || localProfile != null) {
                // Non-destructive one-time migration of existing local Room data to Google account
                if (localProfile != null) {
                    val cloudProfileSnap = userDocRef(userId).get().await()
                    if (!cloudProfileSnap.exists()) {
                        val profilePayload = mapOf(
                            "userId" to userId,
                            "username" to localProfile.username.trim().take(40).ifBlank { "user" },
                            "businessName" to localProfile.businessName.trim().take(80).ifBlank { "Waroengku" },
                            "phoneNumber" to localProfile.phoneNumber.trim().take(24).ifBlank { "000000" },
                            "languageCode" to fallbackLanguageCode,
                            "darkTheme" to fallbackDarkTheme,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        userDocRef(userId).set(profilePayload).await()
                    }
                }

                if (localProducts.isNotEmpty()) {
                    localProducts.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { entity ->
                            val cleanName = entity.name.trim().take(100)
                            if (cleanName.isNotEmpty()) {
                                val docId = sanitizeDocumentId(entity.id)
                                val prices = ProductPrices(
                                    pcs = entity.pricePcs,
                                    renceng = entity.priceRenceng,
                                    dus = entity.priceDus,
                                    slop = entity.priceSlop,
                                    pack = entity.pricePack,
                                    bks = entity.priceBks,
                                    het = entity.priceHet,
                                    gantung = entity.priceGantung,
                                    karung = entity.priceKarung,
                                    literQuarter = entity.priceLiterQuarter,
                                    literHalf = entity.priceLiterHalf,
                                    literThreeQuarter = entity.priceLiterThreeQuarter,
                                    literOne = entity.priceLiterOne,
                                    kgQuarter = entity.priceKgQuarter,
                                    kgHalf = entity.priceKgHalf,
                                    kgThreeQuarter = entity.priceKgThreeQuarter,
                                    kgOne = entity.priceKgOne
                                )
                                val safePrimary = (prices.primaryOrNull() ?: entity.price)
                                    .coerceIn(0L, ProductPrices.MAX_PRICE)
                                batch.set(
                                    productsColRef(userId).document(docId),
                                    buildProductCreateMap(userId, cleanName, safePrimary, prices)
                                )
                            }
                        }
                        batch.commit().await()
                    }
                }

                if (localCart.isNotEmpty()) {
                    localCart.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { item ->
                            val unit = PriceUnit.fromCode(item.unit)
                            val safeProductId = sanitizeDocumentId(item.productId)
                            val safeCartId = sanitizeDocumentId("${safeProductId}_${unit.idKey}")
                            val cartPayload = mapOf(
                                "userId" to userId,
                                "productId" to safeProductId,
                                "productName" to item.productName.trim().take(100).ifBlank { "Barang" },
                                "unit" to unit.code,
                                "unitPrice" to item.unitPrice.coerceIn(0L, ProductPrices.MAX_PRICE),
                                "quantity" to item.quantity.coerceIn(1L, 999_999L),
                                "checked" to item.checked,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            batch.set(cartColRef(userId).document(safeCartId), cartPayload)
                        }
                        batch.commit().await()
                    }
                }
                Result.success(true)
            } else {
                // Brand new Google user with no local data: seed default 174 catalog items once
                val seedEntities = DefaultCatalogSeed.buildEntities(System.currentTimeMillis())
                seedEntities.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { entity ->
                        val prices = ProductPrices(
                            pcs = entity.pricePcs,
                            literOne = entity.priceLiterOne
                        )
                        val primary = prices.primaryOrNull() ?: entity.price
                        batch.set(
                            productsColRef(userId).document(entity.id),
                            buildProductCreateMap(userId, entity.name, primary, prices)
                        )
                    }
                    batch.commit().await()
                }
                Result.success(false)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/products")
        Result.failure(e)
    }

    suspend fun saveProfile(
        userId: String,
        username: String,
        businessName: String,
        phoneNumber: String,
        languageCode: String? = null,
        darkTheme: Boolean? = null
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        val cleanUser = username.trim()
        val cleanBusiness = businessName.trim()
        val cleanPhone = phoneNumber.trim()
        require(cleanUser.length in 2..40) { "Username must be 2–40 characters" }
        require(cleanBusiness.length in 2..80) { "Business name must be 2–80 characters" }
        require(cleanPhone.length in 6..24) { "Phone number must be 6–24 characters" }

        val ref = userDocRef(userId)
        val snapshot = ref.get().await()
        if (snapshot.exists()) {
            val updates = mutableMapOf<String, Any>(
                "username" to cleanUser,
                "businessName" to cleanBusiness,
                "phoneNumber" to cleanPhone,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (languageCode != null && languageCode in VALID_LANG_CODES) {
                updates["languageCode"] = languageCode
            }
            if (darkTheme != null) {
                updates["darkTheme"] = darkTheme
            }
            ref.update(updates).await()
        } else {
            val createPayload = mutableMapOf<String, Any?>(
                "userId" to userId,
                "username" to cleanUser,
                "businessName" to cleanBusiness,
                "phoneNumber" to cleanPhone,
                "languageCode" to languageCode?.takeIf { it in VALID_LANG_CODES },
                "darkTheme" to darkTheme,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(createPayload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId")
        Result.failure(e)
    }

    suspend fun updatePreferences(
        userId: String,
        languageCode: String? = null,
        darkTheme: Boolean? = null
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        val ref = userDocRef(userId)
        val updates = mutableMapOf<String, Any>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (languageCode != null && languageCode in VALID_LANG_CODES) {
            updates["languageCode"] = languageCode
        }
        if (darkTheme != null) {
            updates["darkTheme"] = darkTheme
        }
        if (updates.size > 1) {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(updates).await()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun addProduct(
        userId: String,
        name: String,
        prices: ProductPrices
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        val cleanName = name.trim()
        require(cleanName.length in 1..100) { "Product name must be 1–100 chars" }
        require(prices.areAllValidOrNull()) { "Price out of valid range" }
        val primaryPrice = prices.primaryOrNull()
            ?: error("At least one price is required")

        val productId = UUID.randomUUID().toString()
        val payload = buildProductCreateMap(userId, cleanName, primaryPrice, prices)
        productsColRef(userId).document(productId).set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/products")
        Result.failure(e)
    }

    suspend fun updateProduct(
        userId: String,
        productId: String,
        name: String,
        prices: ProductPrices
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        val cleanName = name.trim()
        require(productId.isNotBlank()) { "Product ID must not be blank" }
        require(cleanName.length in 1..100) { "Product name must be 1–100 chars" }
        require(prices.areAllValidOrNull()) { "Price out of valid range" }
        val primaryPrice = prices.primaryOrNull()
            ?: error("At least one price is required")

        val updates = mutableMapOf<String, Any>(
            "name" to cleanName,
            "nameLower" to cleanName.lowercase(Locale.ROOT),
            "price" to primaryPrice,
            "pricePcs" to (prices.pcs ?: FieldValue.delete()),
            "priceRenceng" to (prices.renceng ?: FieldValue.delete()),
            "priceDus" to (prices.dus ?: FieldValue.delete()),
            "priceSlop" to (prices.slop ?: FieldValue.delete()),
            "pricePack" to (prices.pack ?: FieldValue.delete()),
            "priceBks" to (prices.bks ?: FieldValue.delete()),
            "priceHet" to (prices.het ?: FieldValue.delete()),
            "priceGantung" to (prices.gantung ?: FieldValue.delete()),
            "priceKarung" to (prices.karung ?: FieldValue.delete()),
            "priceLiterQuarter" to (prices.literQuarter ?: FieldValue.delete()),
            "priceLiterHalf" to (prices.literHalf ?: FieldValue.delete()),
            "priceLiterThreeQuarter" to (prices.literThreeQuarter ?: FieldValue.delete()),
            "priceLiterOne" to (prices.literOne ?: FieldValue.delete()),
            "priceKgQuarter" to (prices.kgQuarter ?: FieldValue.delete()),
            "priceKgHalf" to (prices.kgHalf ?: FieldValue.delete()),
            "priceKgThreeQuarter" to (prices.kgThreeQuarter ?: FieldValue.delete()),
            "priceKgOne" to (prices.kgOne ?: FieldValue.delete()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        productsColRef(userId).document(productId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/products/$productId")
        Result.failure(e)
    }

    suspend fun deleteProduct(
        userId: String,
        productId: String
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        require(productId.isNotBlank()) { "Product ID must not be blank" }
        productsColRef(userId).document(productId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/products/$productId")
        Result.failure(e)
    }

    suspend fun addOrIncrementCartItem(
        userId: String,
        product: Product,
        unit: PriceUnit,
        unitPrice: Long,
        addedQuantity: Long
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        require(product.id.isNotBlank()) { "Product ID must not be blank" }
        require(addedQuantity in 1L..999_999L) { "Quantity out of bounds" }
        val safePrice = unitPrice.coerceIn(0L, ProductPrices.MAX_PRICE)
        val cartKey = sanitizeDocumentId("${product.id}_${unit.idKey}")
        val docRef = cartColRef(userId).document(cartKey)

        db.runTransaction { tx ->
            val snap = tx.get(docRef)
            if (snap.exists()) {
                val currentQty = snap.getLong("quantity") ?: 0L
                val newQty = (currentQty + addedQuantity).coerceIn(1L, 999_999L)
                tx.update(
                    docRef,
                    mapOf(
                        "productName" to product.name.trim().take(100),
                        "unit" to unit.code,
                        "unitPrice" to safePrice,
                        "quantity" to newQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                tx.set(
                    docRef,
                    mapOf(
                        "userId" to userId,
                        "productId" to product.id,
                        "productName" to product.name.trim().take(100),
                        "unit" to unit.code,
                        "unitPrice" to safePrice,
                        "quantity" to addedQuantity,
                        "checked" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/cartItems/${product.id}_${unit.idKey}")
        Result.failure(e)
    }

    suspend fun updateCartItemQuantity(
        userId: String,
        cartItemId: String,
        newQuantity: Long
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        val docRef = cartColRef(userId).document(cartItemId)
        if (newQuantity <= 0L) {
            docRef.delete().await()
        } else {
            docRef.update(
                mapOf(
                    "quantity" to newQuantity.coerceAtMost(999_999L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/cartItems/$cartItemId")
        Result.failure(e)
    }

    suspend fun toggleCartItemChecked(
        userId: String,
        cartItemId: String,
        checked: Boolean
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        cartColRef(userId).document(cartItemId).update(
            mapOf(
                "checked" to checked,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/cartItems/$cartItemId")
        Result.failure(e)
    }

    suspend fun setAllCartItemsChecked(
        userId: String,
        checked: Boolean
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        val docs = cartColRef(userId).get().await().documents
        docs.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "checked" to checked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/cartItems")
        Result.failure(e)
    }

    suspend fun deleteCartItem(
        userId: String,
        cartItemId: String
    ): Result<Unit> = try {
        requireAuthorizedUser(userId)
        cartColRef(userId).document(cartItemId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/cartItems/$cartItemId")
        Result.failure(e)
    }

    suspend fun clearCart(userId: String): Result<Unit> = try {
        requireAuthorizedUser(userId)
        val docs = cartColRef(userId).get().await().documents
        docs.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/cartItems")
        Result.failure(e)
    }

    suspend fun deleteAllUserData(userId: String): DeleteAccountResult = try {
        requireAuthorizedUser(userId)

        val cartDocs = cartColRef(userId).get().await().documents
        cartDocs.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        val productDocs = productsColRef(userId).get().await().documents
        productDocs.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        userDocRef(userId).delete().await()
        localDao?.deleteAllData()

        try {
            auth.currentUser?.delete()?.await()
            DeleteAccountResult.Deleted
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            DeleteAccountResult.NeedsReauth
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId")
        DeleteAccountResult.Error(e.localizedMessage ?: "Gagal menghapus akun")
    }

    private fun buildProductCreateMap(
        userId: String,
        cleanName: String,
        primaryPrice: Long,
        prices: ProductPrices
    ): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "name" to cleanName,
            "nameLower" to cleanName.lowercase(Locale.ROOT),
            "price" to primaryPrice,
            "pricePcs" to prices.pcs,
            "priceRenceng" to prices.renceng,
            "priceDus" to prices.dus,
            "priceSlop" to prices.slop,
            "pricePack" to prices.pack,
            "priceBks" to prices.bks,
            "priceHet" to prices.het,
            "priceGantung" to prices.gantung,
            "priceKarung" to prices.karung,
            "priceLiterQuarter" to prices.literQuarter,
            "priceLiterHalf" to prices.literHalf,
            "priceLiterThreeQuarter" to prices.literThreeQuarter,
            "priceLiterOne" to prices.literOne,
            "priceKgQuarter" to prices.kgQuarter,
            "priceKgHalf" to prices.kgHalf,
            "priceKgThreeQuarter" to prices.kgThreeQuarter,
            "priceKgOne" to prices.kgOne,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun DocumentSnapshot.toWarungProfile(): WarungProfile {
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return WarungProfile(
            id = id,
            username = getString("username").orEmpty(),
            businessName = getString("businessName").orEmpty(),
            phoneNumber = getString("phoneNumber").orEmpty(),
            languageCode = getString("languageCode"),
            darkTheme = getBoolean("darkTheme"),
            createdAtMillis = getTimestamp("createdAt", est)?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMillis = getTimestamp("updatedAt", est)?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    private fun DocumentSnapshot.toProduct(): Product? {
        val name = getString("name") ?: return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return Product(
            id = id,
            name = name,
            nameLower = getString("nameLower") ?: name.lowercase(Locale.ROOT),
            price = getLong("price") ?: 0L,
            pricePcs = getLong("pricePcs"),
            priceRenceng = getLong("priceRenceng"),
            priceDus = getLong("priceDus"),
            priceSlop = getLong("priceSlop"),
            pricePack = getLong("pricePack"),
            priceBks = getLong("priceBks"),
            priceHet = getLong("priceHet"),
            priceGantung = getLong("priceGantung"),
            priceKarung = getLong("priceKarung"),
            priceLiterQuarter = getLong("priceLiterQuarter"),
            priceLiterHalf = getLong("priceLiterHalf"),
            priceLiterThreeQuarter = getLong("priceLiterThreeQuarter"),
            priceLiterOne = getLong("priceLiterOne"),
            priceKgQuarter = getLong("priceKgQuarter"),
            priceKgHalf = getLong("priceKgHalf"),
            priceKgThreeQuarter = getLong("priceKgThreeQuarter"),
            priceKgOne = getLong("priceKgOne"),
            createdAtMillis = getTimestamp("createdAt", est)?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMillis = getTimestamp("updatedAt", est)?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    private fun DocumentSnapshot.toCartItem(): CartItem? {
        val productId = getString("productId") ?: return null
        val productName = getString("productName") ?: return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return CartItem(
            id = id,
            productId = productId,
            productName = productName,
            unit = PriceUnit.fromCode(getString("unit")),
            unitPrice = getLong("unitPrice") ?: 0L,
            quantity = (getLong("quantity") ?: 1L).coerceIn(1L, 999_999L),
            checked = getBoolean("checked") ?: false,
            createdAtMillis = getTimestamp("createdAt", est)?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMillis = getTimestamp("updatedAt", est)?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    private fun sanitizeDocumentId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { UUID.randomUUID().toString() }
    }

    private companion object {
        const val BATCH_CHUNK_SIZE = 400
        val VALID_LANG_CODES = setOf("id", "en", "jv", "su", "ms")
    }
}
