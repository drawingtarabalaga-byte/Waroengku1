package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutFromGoogle
import com.example.data.i18n.AppStrings
import com.example.data.i18n.stringsFor
import com.example.data.model.AppLanguage
import com.example.data.model.AppTab
import com.example.data.model.CartItem
import com.example.data.model.CartSortOrder
import com.example.data.model.PriceUnit
import com.example.data.model.Product
import com.example.data.model.ProductPrices
import com.example.data.model.UiState
import com.example.data.model.WarungProfile
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.DeleteAccountResult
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
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun WaroengkuApp() {
    val context = LocalContext.current
    val prefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
    val currentLanguage by prefsStore.language.collectAsStateWithLifecycle(initialValue = AppLanguage.ID)
    val isDarkTheme by prefsStore.darkTheme.collectAsStateWithLifecycle(initialValue = false)
    val cartSortOrder by prefsStore.cartSortOrder.collectAsStateWithLifecycle(initialValue = CartSortOrder.INPUT_ORDER)
    val strings = remember(currentLanguage) { stringsFor(currentLanguage) }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    WaroengkuTheme(darkTheme = isDarkTheme) {
        val user = currentUser
        if (user == null) {
            AuthScreen(strings = strings)
        } else {
            key(user.uid) {
                AuthenticatedWaroengku(
                    user = user,
                    prefsStore = prefsStore,
                    currentLanguage = currentLanguage,
                    isDarkTheme = isDarkTheme,
                    cartSortOrder = cartSortOrder,
                    strings = strings
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedWaroengku(
    user: FirebaseUser,
    prefsStore: UserPreferencesStore,
    currentLanguage: AppLanguage,
    isDarkTheme: Boolean,
    cartSortOrder: CartSortOrder,
    strings: AppStrings
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: WaroengkuViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                WaroengkuViewModel(
                    repository = WaroengkuRepository(app.applicationContext),
                    currentUserId = user.uid
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    LaunchedEffect(user.uid) {
        if (!prefsStore.isCloudInitialized(user.uid)) {
            val result = viewModel.ensureCloudCatalogInitialized(
                fallbackLanguageCode = currentLanguage.code,
                fallbackDarkTheme = isDarkTheme
            )
            if (result.isSuccess) {
                prefsStore.markCloudInitialized(user.uid)
            }
        }
    }

    // Apply cloud-synced preferences when profile arrives
    val loadedProfile = (profileState as? UiState.Success)?.data
    LaunchedEffect(loadedProfile?.languageCode, loadedProfile?.darkTheme) {
        val cloudLang = loadedProfile?.languageCode
        if (!cloudLang.isNullOrBlank()) {
            val lang = AppLanguage.fromCode(cloudLang)
            if (lang != currentLanguage) {
                prefsStore.setLanguage(lang)
            }
        }
        val cloudDark = loadedProfile?.darkTheme
        if (cloudDark != null && cloudDark != isDarkTheme) {
            prefsStore.setDarkTheme(cloudDark)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is WaroengkuViewModel.UiEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    var showSlowLoadingActions by remember { mutableStateOf(false) }
    LaunchedEffect(profileState) {
        if (profileState is UiState.Loading) {
            showSlowLoadingActions = false
            delay(6_000L)
            showSlowLoadingActions = true
        } else {
            showSlowLoadingActions = false
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 360.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = strings.signingIn,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (!user.email.isNullOrBlank()) {
                        Text(
                            text = user.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (showSlowLoadingActions) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { viewModel.retryProfileLoad() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("retry_profile_loading_button")
                        ) {
                            Text(strings.btnRetry)
                        }
                        OutlinedButton(
                            onClick = { scope.launch { signOutFromGoogle(context) } },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_loading_button")
                        ) {
                            Text(strings.btnSignOut)
                        }
                    }
                }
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
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.widthIn(max = 420.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.errLoading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = pState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(
                            onClick = { viewModel.retryProfileLoad() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("retry_profile_error_button")
                        ) {
                            Text(strings.btnRetry)
                        }
                        OutlinedButton(
                            onClick = { scope.launch { signOutFromGoogle(context) } },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_error_button")
                        ) {
                            Text(strings.btnSignOut)
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                val suggestedUsername = remember(user.displayName, user.email) {
                    user.displayName
                        ?.trim()
                        ?.takeIf { it.length >= 2 }
                        ?.take(40)
                        ?: user.email?.substringBefore("@")?.take(40).orEmpty()
                }
                RegistrationScreen(
                    strings = strings,
                    existingProfile = if (suggestedUsername.isNotBlank()) {
                        WarungProfile(username = suggestedUsername)
                    } else null,
                    isSaving = isSaving,
                    onRegister = { username, businessName, phoneNumber, onError ->
                        viewModel.registerProfile(
                            username = username,
                            businessName = businessName,
                            phoneNumber = phoneNumber,
                            languageCode = currentLanguage.code,
                            darkTheme = isDarkTheme,
                            onSuccess = {},
                            onError = onError
                        )
                    },
                    onResumeExisting = {}
                )
            } else {
                val allProducts = (productsState as? UiState.Success<List<Product>>)?.data ?: emptyList()
                val cartItems = (cartState as? UiState.Success<List<CartItem>>)?.data ?: emptyList()

                MainWaroengkuScaffold(
                    strings = strings,
                    currentLanguage = currentLanguage,
                    isDarkTheme = isDarkTheme,
                    profile = profile,
                    userEmail = user.email,
                    allProducts = allProducts,
                    filteredProducts = filteredProducts,
                    cartItems = cartItems,
                    cartSortOrder = cartSortOrder,
                    searchQuery = searchQuery,
                    isSaving = isSaving,
                    snackbarHostState = snackbarHostState,
                    onCartSortOrderChange = { order ->
                        scope.launch { prefsStore.setCartSortOrder(order) }
                    },
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onAddProduct = { name, prices, onSuccess ->
                        viewModel.addProduct(name, prices, strings.msgProductAdded, onSuccess)
                    },
                    onUpdateProduct = { id, name, prices, onSuccess ->
                        viewModel.updateProduct(id, name, prices, strings.msgProductUpdated, onSuccess)
                    },
                    onDeleteProduct = { id ->
                        viewModel.deleteProduct(id, strings.msgProductDeleted)
                    },
                    onAddToCart = { product, unit, unitPrice, qty ->
                        viewModel.addToCart(product, unit, unitPrice, qty, strings.msgAddedToCart)
                    },
                    onUpdateCartQty = viewModel::updateCartQuantity,
                    onToggleCartChecked = viewModel::toggleCartChecked,
                    onMarkAllCart = { checked ->
                        viewModel.setAllCartChecked(
                            checked,
                            if (checked) strings.msgMarkedAll else strings.msgUnmarkedAll
                        )
                    },
                    onRemoveCartItem = { id ->
                        viewModel.removeFromCart(id, strings.msgRemovedFromCart)
                    },
                    onClearCart = {
                        viewModel.clearCart(strings.msgRemovedFromCart)
                    },
                    onLanguageSelected = { lang ->
                        scope.launch { prefsStore.setLanguage(lang) }
                        viewModel.syncPreferences(languageCode = lang.code)
                    },
                    onThemeChanged = { dark ->
                        scope.launch { prefsStore.setDarkTheme(dark) }
                        viewModel.syncPreferences(darkTheme = dark)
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
                        scope.launch { signOutFromGoogle(context) }
                    },
                    onDeleteAccount = {
                        scope.launch {
                            when (val result = viewModel.deleteAllUserData()) {
                                is DeleteAccountResult.Deleted -> {
                                    signOutFromGoogle(context)
                                }
                                is DeleteAccountResult.NeedsReauth -> {
                                    snackbarHostState.showSnackbar(strings.msgDeleteAccountReauth)
                                    signOutFromGoogle(context)
                                }
                                is DeleteAccountResult.Error -> {
                                    snackbarHostState.showSnackbar(result.message)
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
    cartSortOrder: CartSortOrder,
    searchQuery: String,
    isSaving: Boolean,
    snackbarHostState: SnackbarHostState,
    onCartSortOrderChange: (CartSortOrder) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddProduct: (String, ProductPrices, () -> Unit) -> Unit,
    onUpdateProduct: (String, String, ProductPrices, () -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onAddToCart: (Product, PriceUnit, Long, Long) -> Unit,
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
    var currentTab by rememberSaveable { mutableStateOf(AppTab.CATALOG) }

    BackHandler(enabled = currentTab != AppTab.CATALOG) {
        currentTab = AppTab.CATALOG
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
                            language = currentLanguage,
                            allProducts = allProducts,
                            filteredProducts = filteredProducts,
                            searchQuery = searchQuery,
                            onSearchQueryChange = onSearchQueryChange,
                            onAddToCart = onAddToCart,
                            onUpdateProduct = onUpdateProduct,
                            onDeleteProduct = onDeleteProduct,
                            onNavigateToCreate = { currentTab = AppTab.CREATE },
                            onShowMessage = onShowMessage
                        )

                        AppTab.CART -> CartScreen(
                            strings = strings,
                            language = currentLanguage,
                            profile = profile,
                            cartItems = cartItems,
                            sortOrder = cartSortOrder,
                            onSortOrderChange = onCartSortOrderChange,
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
