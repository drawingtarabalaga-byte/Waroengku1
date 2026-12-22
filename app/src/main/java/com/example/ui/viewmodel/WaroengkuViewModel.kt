package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppLanguage
import com.example.data.model.CartItem
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.model.WarungProfile
import com.example.data.repository.WaroengkuRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WaroengkuViewModel(
    private val repository: WaroengkuRepository,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<WarungProfile?>> = repository.observeProfile(currentUserId)
        .map<WarungProfile?, UiState<WarungProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts(currentUserId)
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing products", rootError)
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
            Log.w(TAG, "Error observing cart", rootError)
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

    fun registerProfile(
        username: String,
        businessName: String,
        phoneNumber: String,
        language: AppLanguage,
        darkTheme: Boolean,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createProfile(
                username = username,
                businessName = businessName,
                phoneNumber = phoneNumber,
                languageCode = language.code,
                darkTheme = darkTheme
            )
            _isSaving.value = false
            result.onFailure { onError(it.localizedMessage ?: "Gagal menyimpan profil") }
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
            val result = repository.updateProfileDetails(username, businessName, phoneNumber)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
                onSuccess()
            }.onFailure {
                onError(it.localizedMessage ?: "Failed to update profile")
            }
        }
    }

    fun syncLanguagePreference(language: AppLanguage) {
        if ((profileState.value as? UiState.Success)?.data != null) {
            viewModelScope.launch {
                repository.updatePreferences(languageCode = language.code)
            }
        }
    }

    fun syncThemePreference(darkTheme: Boolean) {
        if ((profileState.value as? UiState.Success)?.data != null) {
            viewModelScope.launch {
                repository.updatePreferences(darkTheme = darkTheme)
            }
        }
    }

    fun addProduct(name: String, price: Long, successMsg: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addProduct(name, price)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
                onSuccess()
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal menambahkan barang"))
            }
        }
    }

    fun updateProduct(productId: String, name: String, price: Long, successMsg: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateProduct(productId, name, price)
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
            val result = repository.deleteProduct(productId)
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal menghapus barang"))
            }
        }
    }

    fun addToCart(product: Product, quantity: Long, addedMsgSuffix: String) {
        viewModelScope.launch {
            val result = repository.addOrIncrementCartItem(product, quantity)
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("${product.name} ($quantity) $addedMsgSuffix"))
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal memasukkan ke keranjang"))
            }
        }
    }

    fun updateCartQuantity(cartItemId: String, newQuantity: Long) {
        viewModelScope.launch {
            val result = repository.updateCartItemQuantity(cartItemId, newQuantity)
            result.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal mengubah jumlah"))
            }
        }
    }

    fun toggleCartChecked(item: CartItem) {
        viewModelScope.launch {
            val result = repository.toggleCartItemChecked(item.id, !item.checked)
            result.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal menandai barang"))
            }
        }
    }

    fun setAllCartChecked(items: List<CartItem>, checked: Boolean, successMsg: String) {
        viewModelScope.launch {
            val result = repository.setAllCartItemsChecked(items, checked)
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal memperbarui tanda"))
            }
        }
    }

    fun removeFromCart(cartItemId: String, successMsg: String) {
        viewModelScope.launch {
            val result = repository.deleteCartItem(cartItemId)
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal menghapus barang"))
            }
        }
    }

    fun clearCart(items: List<CartItem>, successMsg: String) {
        viewModelScope.launch {
            val result = repository.clearCart(items)
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
            }.onFailure {
                _events.tryEmit(UiEvent.Message(it.localizedMessage ?: "Gagal mengosongkan keranjang"))
            }
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> = repository.deleteAllUserData()

    sealed interface UiEvent {
        data class Message(val text: String) : UiEvent
    }

    companion object {
        private const val TAG = "WaroengkuVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
