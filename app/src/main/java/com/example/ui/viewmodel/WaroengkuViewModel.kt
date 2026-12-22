package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CartItem
import com.example.data.model.PriceUnit
import com.example.data.model.Product
import com.example.data.model.ProductPrices
import com.example.data.model.UiState
import com.example.data.model.WarungProfile
import com.example.data.repository.WaroengkuRepository
import com.example.util.formatQuantityWithUnit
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
    private val repository: WaroengkuRepository
) : ViewModel() {

    val profileState: StateFlow<UiState<WarungProfile?>> = repository.observeProfile()
        .map<WarungProfile?, UiState<WarungProfile?>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(error.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(error.message ?: "Failed to load products"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val cartState: StateFlow<UiState<List<CartItem>>> = repository.observeCart()
        .map<List<CartItem>, UiState<List<CartItem>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(error.message ?: "Failed to load cart"))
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
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProfile(username, businessName, phoneNumber)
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
            val result = repository.saveProfile(username, businessName, phoneNumber)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message(successMsg))
                onSuccess()
            }.onFailure {
                onError(it.localizedMessage ?: "Failed to update profile")
            }
        }
    }

    suspend fun seedDefaultCatalogOnce(): Result<Unit> = repository.seedDefaultCatalogOnce()

    fun addProduct(
        name: String,
        prices: ProductPrices,
        successMsg: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addProduct(name, prices)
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
            val result = repository.updateProduct(productId, name, prices)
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

    fun addToCart(
        product: Product,
        unit: PriceUnit,
        unitPrice: Long,
        quantity: Long,
        addedMsgSuffix: String
    ) {
        viewModelScope.launch {
            val result = repository.addOrIncrementCartItem(product, unit, unitPrice, quantity)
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
            repository.updateCartItemQuantity(cartItemId, newQuantity)
        }
    }

    fun toggleCartChecked(item: CartItem) {
        viewModelScope.launch {
            repository.toggleCartItemChecked(item.id, !item.checked)
        }
    }

    fun setAllCartChecked(checked: Boolean, successMsg: String) {
        viewModelScope.launch {
            repository.setAllCartItemsChecked(checked)
                .onSuccess { _events.tryEmit(UiEvent.Message(successMsg)) }
        }
    }

    fun removeFromCart(cartItemId: String, successMsg: String) {
        viewModelScope.launch {
            repository.deleteCartItem(cartItemId)
                .onSuccess { _events.tryEmit(UiEvent.Message(successMsg)) }
        }
    }

    fun clearCart(successMsg: String) {
        viewModelScope.launch {
            repository.clearCart()
                .onSuccess { _events.tryEmit(UiEvent.Message(successMsg)) }
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> = repository.deleteAllUserData()

    sealed interface UiEvent {
        data class Message(val text: String) : UiEvent
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
