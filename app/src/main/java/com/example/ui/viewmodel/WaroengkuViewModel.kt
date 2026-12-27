package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CartItem
import com.example.data.model.PriceUnit
import com.example.data.model.Product
import com.example.data.model.ProductPrices
import com.example.data.model.UiState
import com.example.data.model.WarungProfile
import com.example.data.repository.DeleteAccountResult
import com.example.data.repository.WaroengkuRepository
import com.example.util.formatQuantityWithUnit
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WaroengkuViewModel(
    private val repository: WaroengkuRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _profileRetry = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val profileState: StateFlow<UiState<WarungProfile?>> = _profileRetry
        .flatMapLatest {
            repository.observeProfile(currentUserId)
                .map<WarungProfile?, UiState<WarungProfile?>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    handleFirestoreError(rootError, OperationType.GET, "users/$currentUserId")
                    emit(UiState.Error(rootError.message ?: "Failed to load profile"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun retryProfileLoad() {
        _profileRetry.value += 1
    }

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts(currentUserId)
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            handleFirestoreError(rootError, OperationType.LIST, "users/$currentUserId/products")
            emit(UiState.Error(rootError.message ?: "Failed to load products"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val cartState: StateFlow<UiState<List<CartItem>>> = repository.observeCart(currentUserId)
        .map<List<CartItem>, UiState<List<CartItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            handleFirestoreError(rootError, OperationType.LIST, "users/$currentUserId/cartItems")
            emit(UiState.Error(rootError.message ?: "Failed to load cart"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredProducts: StateFlow<List<Product>> = combine(productsState, _searchQuery) { state, query ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) items
        else items.filter { it.name.contains(trimmed, ignoreCase = true) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    suspend fun ensureCloudCatalogInitialized(
        fallbackLanguageCode: String,
        fallbackDarkTheme: Boolean
    ): Result<Boolean> = repository.ensureCloudCatalogInitialized(
        userId = currentUserId,
        fallbackLanguageCode = fallbackLanguageCode,
        fallbackDarkTheme = fallbackDarkTheme
    )

    fun registerProfile(
        username: String,
        businessName: String,
        phoneNumber: String,
        languageCode: String,
        darkTheme: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProfile(
                userId = currentUserId,
                username = username,
                businessName = businessName,
                phoneNumber = phoneNumber,
                languageCode = languageCode,
                darkTheme = darkTheme
            )
            _isSaving.value = false
            result.onSuccess { onSuccess() }
                .onFailure { onError(it.localizedMessage ?: "Gagal menyimpan profil") }
        }
    }

    fun updateProfile(
        username: String,
        businessName: String,
        phoneNumber: String,
        successMsg: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProfile(
                userId = currentUserId,
                username = username,
                businessName = businessName,
                phoneNumber = phoneNumber
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
                onSuccess()
            }.onFailure {
                onError(it.localizedMessage ?: "Failed to update profile")
            }
        }
    }

    fun syncPreferences(languageCode: String? = null, darkTheme: Boolean? = null) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, languageCode, darkTheme)
        }
    }

    fun addProduct(
        name: String,
        prices: ProductPrices,
        successMsg: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addProduct(currentUserId, name, prices)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
                onSuccess()
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal menambahkan barang"))
            }
        }
    }

    fun updateProduct(
        productId: String,
        name: String,
        prices: ProductPrices,
        successMsg: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateProduct(currentUserId, productId, name, prices)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
                onSuccess()
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal memperbarui barang"))
            }
        }
    }

    fun deleteProduct(productId: String, successMsg: String) {
        viewModelScope.launch {
            val result = repository.deleteProduct(currentUserId, productId)
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal menghapus barang"))
            }
        }
    }

    fun addToCart(
        product: Product,
        unit: PriceUnit,
        unitPrice: Long,
        quantity: Long,
        addedMsgSuffix: String
    ) {
        viewModelScope.launch {
            val result = repository.addOrIncrementCartItem(currentUserId, product, unit, unitPrice, quantity)
            result.onSuccess {
                val qtyLabel = formatQuantityWithUnit(quantity, unit)
                _events.tryEmit(UiEvent.Message("${product.name} ($qtyLabel) $addedMsgSuffix"))
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal memasukkan ke keranjang"))
            }
        }
    }

    fun updateCartQuantity(cartItemId: String, newQuantity: Long) {
        viewModelScope.launch {
            repository.updateCartItemQuantity(currentUserId, cartItemId, newQuantity)
        }
    }

    fun toggleCartChecked(item: CartItem) {
        viewModelScope.launch {
            repository.toggleCartItemChecked(currentUserId, item.id, !item.checked)
        }
    }

    fun setAllCartChecked(checked: Boolean, successMsg: String) {
        viewModelScope.launch {
            repository.setAllCartItemsChecked(currentUserId, checked)
                .onSuccess { _events.tryEmit(UiEvent.Message(successMsg)) }
        }
    }

    fun removeFromCart(cartItemId: String, successMsg: String) {
        viewModelScope.launch {
            repository.deleteCartItem(currentUserId, cartItemId)
                .onSuccess { _events.tryEmit(UiEvent.Message(successMsg)) }
        }
    }

    fun clearCart(successMsg: String) {
        viewModelScope.launch {
            repository.clearCart(currentUserId)
                .onSuccess { _events.tryEmit(UiEvent.Message(successMsg)) }
        }
    }

    suspend fun deleteAllUserData(): DeleteAccountResult =
        repository.deleteAllUserData(currentUserId)

    sealed interface UiEvent {
        data class Message(val text: String) : UiEvent
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
