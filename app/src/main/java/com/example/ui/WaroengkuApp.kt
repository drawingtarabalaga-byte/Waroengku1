package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.performSignOut
import com.example.data.i18n.AppStrings
import com.example.data.i18n.stringsFor
import com.example.data.model.AppLanguage
import com.example.data.model.AppTab
import com.example.data.model.CartItem
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.model.WarungProfile
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.WaroengkuRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CreateProductScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RegistrationScreen
import com.example.ui.theme.WaroengkuTheme
import com.example.ui.viewmodel.WaroengkuViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Composable
fun WaroengkuApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
    val currentLanguage by prefsStore.language.collectAsStateWithLifecycle(initialValue = AppLanguage.ID)
    val isDarkTheme by prefsStore.darkTheme.collectAsStateWithLifecycle(initialValue = false)
    val strings = remember(currentLanguage) { stringsFor(currentLanguage) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    WaroengkuTheme(darkTheme = isDarkTheme) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                strings = strings,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedWaroengkuContent(
                    currentUserId = uid,
                    userEmail = user.email,
                    strings = strings,
                    currentLanguage = currentLanguage,
                    isDarkTheme = isDarkTheme,
                    onLanguageChange = { lang ->
                        scope.launch { prefsStore.setLanguage(lang) }
                    },
                    onThemeChange = { dark ->
                        scope.launch { prefsStore.setDarkTheme(dark) }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedWaroengkuContent(
    currentUserId: String,
    userEmail: String?,
    strings: AppStrings,
    currentLanguage: AppLanguage,
    isDarkTheme: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: WaroengkuViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                WaroengkuViewModel(WaroengkuRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is WaroengkuViewModel.UiEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${strings.errLoading}: ${pState.message}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = { scope.launch { performSignOut(credentialManager) } },
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Text(strings.btnSignOut)
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                RegistrationScreen(
                    strings = strings,
                    isSaving = isSaving,
                    defaultEmail = userEmail,
                    onRegister = { username, businessName, phoneNumber, onError ->
                        viewModel.registerProfile(
                            username = username,
                            businessName = businessName,
                            phoneNumber = phoneNumber,
                            language = currentLanguage,
                            darkTheme = isDarkTheme,
                            onError = onError
                        )
                    },
                    onSwitchAccount = {
                        scope.launch { performSignOut(credentialManager) }
                    }
                )
            } else {
                val allProducts = (productsState as? UiState.Success<List<Product>>)?.data ?: emptyList()
                val cartItems = (cartState as? UiState.Success<List<CartItem>>)?.data ?: emptyList()

                MainWaroengkuScaffold(
                    strings = strings,
                    currentLanguage = currentLanguage,
                    isDarkTheme = isDarkTheme,
                    profile = profile,
                    userEmail = userEmail,
                    allProducts = allProducts,
                    filteredProducts = filteredProducts,
                    cartItems = cartItems,
                    searchQuery = searchQuery,
                    isSaving = isSaving,
                    snackbarHostState = snackbarHostState,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onAddProduct = { name, price, onSuccess ->
                        viewModel.addProduct(name, price, strings.msgProductAdded, onSuccess)
                    },
                    onUpdateProduct = { id, name, price, onSuccess ->
                        viewModel.updateProduct(id, name, price, strings.msgProductUpdated, onSuccess)
                    },
                    onDeleteProduct = { id ->
                        viewModel.deleteProduct(id, strings.msgProductDeleted)
                    },
                    onAddToCart = { product, qty ->
                        viewModel.addToCart(product, qty, strings.msgAddedToCart)
                    },
                    onUpdateCartQty = viewModel::updateCartQuantity,
                    onToggleCartChecked = viewModel::toggleCartChecked,
                    onMarkAllCart = { checked ->
                        viewModel.setAllCartChecked(
                            cartItems,
                            checked,
                            if (checked) strings.msgMarkedAll else strings.msgUnmarkedAll
                        )
                    },
                    onRemoveCartItem = { id ->
                        viewModel.removeFromCart(id, strings.msgRemovedFromCart)
                    },
                    onClearCart = {
                        viewModel.clearCart(cartItems, strings.msgRemovedFromCart)
                    },
                    onLanguageSelected = { lang ->
                        onLanguageChange(lang)
                        viewModel.syncLanguagePreference(lang)
                    },
                    onThemeChanged = { dark ->
                        onThemeChange(dark)
                        viewModel.syncThemePreference(dark)
                    },
                    onUpdateProfile = { username, businessName, phone, onSuccess, onError ->
                        viewModel.updateProfile(
                            username = username,
                            businessName = businessName,
                            phoneNumber = phone,
                            successMsg = strings.profileUpdatedMsg,
                            onSuccess = onSuccess,
                            onError = onError
                        )
                    },
                    onSignOut = {
                        scope.launch { performSignOut(credentialManager) }
                    },
                    onDeleteAccount = {
                        scope.launch {
                            withContext(NonCancellable) {
                                val dataResult = viewModel.deleteAllUserData()
                                if (dataResult.isSuccess) {
                                    val user = Firebase.auth.currentUser
                                    val authDeleteOk = try {
                                        user?.delete()?.await()
                                        true
                                    } catch (_: Exception) {
                                        false
                                    }
                                    performSignOut(credentialManager)
                                    if (!authDeleteOk) {
                                        snackbarHostState.showSnackbar(strings.msgDeleteAccountReauth)
                                    }
                                } else {
                                    snackbarHostState.showSnackbar(strings.errLoading)
                                }
                            }
                        }
                    },
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }
        }
    }
}

private data class NavDestinationItem(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun MainWaroengkuScaffold(
    strings: AppStrings,
    currentLanguage: AppLanguage,
    isDarkTheme: Boolean,
    profile: WarungProfile,
    userEmail: String?,
    allProducts: List<Product>,
    filteredProducts: List<Product>,
    cartItems: List<CartItem>,
    searchQuery: String,
    isSaving: Boolean,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String) -> Unit,
    onAddProduct: (String, Long, () -> Unit) -> Unit,
    onUpdateProduct: (String, String, Long, () -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onAddToCart: (Product, Long) -> Unit,
    onUpdateCartQty: (String, Long) -> Unit,
    onToggleCartChecked: (CartItem) -> Unit,
    onMarkAllCart: (Boolean) -> Unit,
    onRemoveCartItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeChanged: (Boolean) -> Unit,
    onUpdateProfile: (String, String, String, () -> Unit, (String) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var currentTab by rememberSaveable { mutableStateOf(AppTab.CREATE) }

    BackHandler(enabled = currentTab != AppTab.CREATE) {
        currentTab = AppTab.CREATE
    }

    val destinations = remember(strings) {
        listOf(
            NavDestinationItem(AppTab.CREATE, strings.tabCreate, Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_create"),
            NavDestinationItem(AppTab.CATALOG, strings.tabCatalog, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_catalog"),
            NavDestinationItem(AppTab.CART, strings.tabCart, Icons.Rounded.ShoppingCart, Icons.Outlined.ShoppingCart, "nav_cart"),
            NavDestinationItem(AppTab.PROFILE, strings.tabProfile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    if (dest.tab == AppTab.CART && cartItems.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(cartItems.size.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    if (dest.tab == AppTab.CART && cartItems.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(cartItems.size.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        AppTab.CREATE -> CreateProductScreen(
                            strings = strings,
                            products = allProducts,
                            isSaving = isSaving,
                            onAddProduct = onAddProduct
                        )

                        AppTab.CATALOG -> CatalogScreen(
                            strings = strings,
                            allProducts = allProducts,
                            filteredProducts = filteredProducts,
                            searchQuery = searchQuery,
                            onSearchQueryChange = onSearchQueryChange,
                            onAddToCart = onAddToCart,
                            onUpdateProduct = onUpdateProduct,
                            onDeleteProduct = onDeleteProduct,
                            onNavigateToCreate = { currentTab = AppTab.CREATE }
                        )

                        AppTab.CART -> CartScreen(
                            strings = strings,
                            language = currentLanguage,
                            profile = profile,
                            cartItems = cartItems,
                            onUpdateQuantity = onUpdateCartQty,
                            onToggleChecked = onToggleCartChecked,
                            onMarkAll = onMarkAllCart,
                            onRemoveItem = onRemoveCartItem,
                            onClearCart = onClearCart,
                            onNavigateToCatalog = { currentTab = AppTab.CATALOG },
                            onShowMessage = onShowMessage
                        )

                        AppTab.PROFILE -> ProfileScreen(
                            strings = strings,
                            profile = profile,
                            userEmail = userEmail,
                            currentLanguage = currentLanguage,
                            isDarkTheme = isDarkTheme,
                            isSaving = isSaving,
                            onLanguageSelected = onLanguageSelected,
                            onThemeChanged = onThemeChanged,
                            onUpdateProfile = onUpdateProfile,
                            onSignOut = onSignOut,
                            onDeleteAccount = onDeleteAccount
                        )
                    }
                }
            }
        }
    }
}
