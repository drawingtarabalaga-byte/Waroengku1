package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppLanguage
import com.example.data.model.CartItem
import com.example.data.model.Product
import com.example.data.model.WarungProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class WaroengkuRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun productsCol(uid: String) = userDocRef(uid).collection("products")
    private fun cartCol(uid: String) = userDocRef(uid).collection("cartItems")

    fun observeProfile(userId: String): Flow<WarungProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDocRef(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WarungProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val path = "users/$userId/products"
        emitAll(
            productsCol(userId)
                .orderBy("nameLower", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val path = "users/$userId/cartItems"
        emitAll(
            cartCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CartItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.productName })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProfile(
        username: String,
        businessName: String,
        phoneNumber: String,
        languageCode: String,
        darkTheme: Boolean
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanUser = username.trim()
            val cleanBusiness = businessName.trim()
            val cleanPhone = phoneNumber.trim()
            require(cleanUser.length in 2..40) { "Username length invalid" }
            require(cleanBusiness.length in 2..80) { "Business name length invalid" }
            require(cleanPhone.length in 6..24) { "Phone number length invalid" }
            val safeLang = AppLanguage.fromCode(languageCode).code
            val payload = mapOf(
                "userId" to uid,
                "username" to cleanUser,
                "businessName" to cleanBusiness,
                "phoneNumber" to cleanPhone,
                "languageCode" to safeLang,
                "darkTheme" to darkTheme,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDocRef(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        username: String,
        businessName: String,
        phoneNumber: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanUser = username.trim()
            val cleanBusiness = businessName.trim()
            val cleanPhone = phoneNumber.trim()
            require(cleanUser.length in 2..40) { "Username length invalid" }
            require(cleanBusiness.length in 2..80) { "Business name length invalid" }
            require(cleanPhone.length in 6..24) { "Phone number length invalid" }
            userDocRef(uid).update(
                mapOf(
                    "username" to cleanUser,
                    "businessName" to cleanBusiness,
                    "phoneNumber" to cleanPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(languageCode: String? = null, darkTheme: Boolean? = null): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (languageCode != null) updates["languageCode"] = AppLanguage.fromCode(languageCode).code
            if (darkTheme != null) updates["darkTheme"] = darkTheme
            userDocRef(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addProduct(name: String, price: Long): Result<Unit> {
        var docPath = "users/unauthenticated/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 1..100) { "Product name must be 1..100 chars" }
            require(price in 0L..1_000_000_000L) { "Price out of bounds" }
            val docRef = productsCol(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "nameLower" to cleanName.lowercase(Locale.ROOT),
                "price" to price,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(productId: String, name: String, price: Long): Result<Unit> {
        var docPath = "users/unauthenticated/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Product ID must not be blank" }
            val cleanName = name.trim()
            require(cleanName.length in 1..100) { "Product name must be 1..100 chars" }
            require(price in 0L..1_000_000_000L) { "Price out of bounds" }
            val docRef = productsCol(uid).document(productId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "nameLower" to cleanName.lowercase(Locale.ROOT),
                    "price" to price,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var docPath = "users/unauthenticated/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Product ID must not be blank" }
            val docRef = productsCol(uid).document(productId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addOrIncrementCartItem(product: Product, addedQuantity: Long): Result<Unit> {
        var docPath = "users/unauthenticated/cartItems/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "Product ID must not be blank" }
            require(addedQuantity in 1L..999_999L) { "Quantity out of bounds" }
            val docRef = cartCol(uid).document(product.id)
            docPath = docRef.path
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists()) {
                    val currentQty = snapshot.getLong("quantity") ?: 0L
                    val newQty = (currentQty + addedQuantity).coerceIn(1L, 999_999L)
                    transaction.update(
                        docRef,
                        mapOf(
                            "productName" to product.name.trim().take(100),
                            "unitPrice" to product.price.coerceIn(0L, 1_000_000_000L),
                            "quantity" to newQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to product.id,
                            "productName" to product.name.trim().take(100),
                            "unitPrice" to product.price.coerceIn(0L, 1_000_000_000L),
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
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCartItemQuantity(cartItemId: String, newQuantity: Long): Result<Unit> {
        var docPath = "users/unauthenticated/cartItems/$cartItemId"
        return try {
            val uid = requireUserId()
            require(cartItemId.isNotBlank()) { "Cart item ID must not be blank" }
            val docRef = cartCol(uid).document(cartItemId)
            docPath = docRef.path
            if (newQuantity <= 0L) {
                docRef.delete().await()
            } else {
                val safeQty = newQuantity.coerceAtMost(999_999L)
                docRef.update(
                    mapOf(
                        "quantity" to safeQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCartItemChecked(cartItemId: String, checked: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/cartItems/$cartItemId"
        return try {
            val uid = requireUserId()
            require(cartItemId.isNotBlank()) { "Cart item ID must not be blank" }
            val docRef = cartCol(uid).document(cartItemId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "checked" to checked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setAllCartItemsChecked(items: List<CartItem>, checked: Boolean): Result<Unit> {
        var path = "users/unauthenticated/cartItems"
        return try {
            val uid = requireUserId()
            path = "users/$uid/cartItems"
            val chunks = items.chunked(400)
            for (chunk in chunks) {
                val batch = db.batch()
                for (item in chunk) {
                    if (item.id.isNotBlank()) {
                        batch.update(
                            cartCol(uid).document(item.id),
                            mapOf(
                                "checked" to checked,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCartItem(cartItemId: String): Result<Unit> {
        var docPath = "users/unauthenticated/cartItems/$cartItemId"
        return try {
            val uid = requireUserId()
            require(cartItemId.isNotBlank()) { "Cart item ID must not be blank" }
            val docRef = cartCol(uid).document(cartItemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCart(items: List<CartItem>): Result<Unit> {
        var path = "users/unauthenticated/cartItems"
        return try {
            val uid = requireUserId()
            path = "users/$uid/cartItems"
            val chunks = items.chunked(400)
            for (chunk in chunks) {
                val batch = db.batch()
                for (item in chunk) {
                    if (item.id.isNotBlank()) {
                        batch.delete(cartCol(uid).document(item.id))
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            // Delete products
            val productsSnap = productsCol(uid).get().await()
            for (chunk in productsSnap.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            // Delete cartItems
            val cartSnap = cartCol(uid).get().await()
            for (chunk in cartSnap.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            // Delete profile document
            userDocRef(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
