package com.example.ui.navigation

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.signOutUser
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.data.model.CartItem
import com.example.data.model.ClientAddress
import com.example.data.model.ClientPreferences
import com.example.data.model.ClientProfile
import com.example.data.model.ClientTab
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.StoreConfig
import com.example.data.model.WorkerPermissions
import com.example.domain.BusinessLogic
import com.example.ui.components.LabelGeneratorDialog
import com.example.ui.components.MjLogoBadge
import com.example.ui.components.TicketModalDialog
import com.example.ui.screens.admin.AdminShell
import com.example.ui.screens.client.ClientStorefrontShell
import com.example.ui.theme.MariaJoseAppTheme
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.MariaJoseViewModel
import com.example.ui.viewmodel.StorefrontActions

@Composable
fun BoutiqueAppScaffold(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    requestedEntryRole: AppRole = AppRole.CLIENTE,
    verifiedStaffGate: Boolean = false,
    verifiedStaffUsername: String? = null,
    verifiedStaffDisplayName: String? = null,
    verifiedWorkerPermissions: WorkerPermissions = WorkerPermissions.defaultWorker(),
    onSwitchPortal: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application

    val viewModel: MariaJoseViewModel = viewModel(
        key = "${currentUserId}_${requestedEntryRole.name}_${verifiedStaffGate}_${verifiedStaffUsername.orEmpty()}",
        factory = MariaJoseViewModel.Factory(
            application = app,
            userId = currentUserId,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            entryRole = requestedEntryRole,
            verifiedStaffGate = verifiedStaffGate,
            staffUsername = verifiedStaffUsername,
            staffDisplayName = verifiedStaffDisplayName,
            workerPermissions = verifiedWorkerPermissions,
        ),
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val performSignOut: () -> Unit = {
        signOutUser(credentialManager, scope)
        onSwitchPortal?.invoke()
    }

    MariaJoseAppTheme(
        appearance = state.preferences.apariencia,
        textSize = state.preferences.tamanoTexto,
        highReadability = state.preferences.mejorarLegibilidad,
        compactMode = state.preferences.vistaCompacta,
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                if (state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            MjLogoBadge(size = 64.dp)
                            Spacer(Modifier.height(14.dp))
                            CircularProgressIndicator(color = VioletaPrimario)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Sincronizando MARÍA JOSÉ APP...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    when (state.shellMode) {
                        AppShellMode.ADMIN_PANEL -> {
                            if (state.effectiveRole == AppRole.CLIENTE) {
                                ClientStorefrontShell(
                                    state = state,
                                    actions = viewModel,
                                    onSignOut = performSignOut,
                                    onSwitchPortal = onSwitchPortal,
                                )
                            } else {
                                AdminShell(
                                    state = state,
                                    viewModel = viewModel,
                                    onSignOut = performSignOut,
                                    onSwitchPortal = onSwitchPortal,
                                )
                            }
                        }

                        AppShellMode.CLIENT_STOREFRONT -> ClientStorefrontShell(
                            state = state,
                            actions = viewModel,
                            onSignOut = performSignOut,
                            onSwitchPortal = onSwitchPortal,
                        )
                    }
                }

                state.ticketModalSale?.let { sale ->
                    TicketModalDialog(
                        sale = sale,
                        store = state.storeConfig,
                        onDismiss = { viewModel.showTicketModal(null) },
                        onFeedback = { viewModel.postMessage(it) },
                    )
                }

                state.labelModalProduct?.let { prod ->
                    LabelGeneratorDialog(
                        product = prod,
                        onDismiss = { viewModel.showLabelModal(null) },
                    )
                }
            }
        }
    }
}

@Composable
fun PublicGuestStorefrontHost(
    onRequestSignIn: () -> Unit,
    onSwitchPortal: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val guestProducts = remember { BusinessLogic.buildPublicGuestProducts() }
    val guestBanners = remember { BusinessLogic.buildPublicGuestBanners() }
    val guestSchoolLists = remember(guestProducts) { BusinessLogic.buildPublicGuestSchoolLists(guestProducts) }

    var activeTab by remember { mutableStateOf(ClientTab.INICIO) }
    var selectedProductId by remember { mutableStateOf<String?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf("Todas") }
    var guestCart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var guestFavorites by remember { mutableStateOf<Set<String>>(emptySet()) }
    var guestPreferences by remember { mutableStateOf(ClientPreferences()) }
    var snackbarMessage by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            snackbarMessage = null
        }
    }

    val guestState = remember(
        activeTab,
        selectedProductId,
        selectedCategoryFilter,
        guestCart,
        guestFavorites,
        guestPreferences,
        guestProducts,
        guestBanners,
        guestSchoolLists,
    ) {
        MariaJoseUiState(
            isLoading = false,
            isGuest = true,
            shellMode = AppShellMode.CLIENT_STOREFRONT,
            activeClientTab = activeTab,
            selectedProductId = selectedProductId,
            selectedCategoryFilter = selectedCategoryFilter,
            effectiveRole = AppRole.CLIENTE,
            baseAssignedRole = AppRole.CLIENTE,
            storeConfig = StoreConfig(),
            preferences = guestPreferences,
            profile = ClientProfile(nombreCliente = "Visitante"),
            products = guestProducts,
            banners = guestBanners,
            schoolLists = guestSchoolLists,
            cart = guestCart,
            favorites = guestFavorites,
        )
    }

    val guestActions = remember(guestProducts) {
        object : StorefrontActions {
            override fun openClientTab(tab: ClientTab, categoryFilter: String?) {
                activeTab = tab
                if (categoryFilter != null) {
                    selectedCategoryFilter = categoryFilter
                }
            }

            override fun openProductDetail(productId: String) {
                selectedProductId = productId
                activeTab = ClientTab.DETALLE
            }

            override fun setCategoryFilter(cat: String) {
                selectedCategoryFilter = cat
            }

            override fun switchShell(mode: AppShellMode) {
                if (mode == AppShellMode.ADMIN_PANEL) {
                    onRequestSignIn()
                }
            }

            override fun addToCart(product: Product, qty: Int, color: String) {
                if (product.estado != "Activo") {
                    snackbarMessage = "${product.nombreProducto} no está disponible."
                    return
                }
                val chosenColor = color.ifBlank { product.effectiveColors.firstOrNull() ?: "" }
                val unitPrice = product.variantPriceForColor(chosenColor)
                if (unitPrice <= 0.0) {
                    snackbarMessage = "${product.nombreProducto} requiere precio comercial."
                    return
                }
                val avail = product.variantStockForColor(chosenColor)
                if (avail <= 0) {
                    snackbarMessage = "Sin stock disponible para ${product.nombreProducto}."
                    return
                }
                val mutable = guestCart.toMutableList()
                val idx = mutable.indexOfFirst { it.productoId == product.id && it.colorSeleccionado == chosenColor }
                if (idx >= 0) {
                    mutable[idx] = mutable[idx].copy(cantidad = (mutable[idx].cantidad + qty).coerceAtMost(avail), precioVenta = unitPrice)
                } else {
                    mutable.add(
                        CartItem(
                            productoId = product.id,
                            codigoProducto = product.codigoProducto,
                            nombreProducto = product.nombreProducto,
                            categoria = product.categoria,
                            colorSeleccionado = chosenColor,
                            precioVenta = unitPrice,
                            cantidad = qty.coerceIn(1, avail),
                        )
                    )
                }
                guestCart = mutable
                snackbarMessage = "${product.nombreProducto} agregado al carrito."
            }

            override fun updateCartQty(item: CartItem, delta: Int) {
                val prod = guestProducts.firstOrNull { it.id == item.productoId }
                val maxQty = prod?.variantStockForColor(item.colorSeleccionado) ?: 99
                guestCart = guestCart.mapNotNull { c ->
                    if (c.productoId == item.productoId && c.colorSeleccionado == item.colorSeleccionado) {
                        val nq = c.cantidad + delta
                        if (nq <= 0) null else c.copy(cantidad = nq.coerceAtMost(maxQty.coerceAtLeast(1)))
                    } else c
                }
            }

            override fun clearCart() {
                guestCart = emptyList()
            }

            override fun toggleFavorite(productId: String) {
                val next = guestFavorites.toMutableSet()
                val added = if (next.contains(productId)) {
                    next.remove(productId); false
                } else {
                    next.add(productId); true
                }
                guestFavorites = next
                snackbarMessage = if (added) "Guardado en favoritos de esta sesión." else "Quitado de favoritos."
            }

            override fun submitClientOrder(order: OrderRecord, clearCartAfter: Boolean) {
                snackbarMessage = "Inicia sesión con Google para confirmar tu pedido."
                onRequestSignIn()
            }

            override fun saveAddress(address: ClientAddress) {
                onRequestSignIn()
            }

            override fun deleteAddress(id: String) {
                onRequestSignIn()
            }

            override fun saveProfile(profile: ClientProfile) {
                onRequestSignIn()
            }

            override fun savePreferences(prefs: ClientPreferences) {
                guestPreferences = prefs
                snackbarMessage = "Preferencias visuales aplicadas."
            }

            override fun createSupportTicket(motivo: String, detalle: String, telefono: String, correo: String) {
                onRequestSignIn()
            }

            override fun markNotificationRead(id: String) {
                onRequestSignIn()
            }

            override fun requestSignIn() {
                onRequestSignIn()
            }
        }
    }

    MariaJoseAppTheme(
        appearance = guestPreferences.apariencia,
        textSize = guestPreferences.tamanoTexto,
        highReadability = guestPreferences.mejorarLegibilidad,
        compactMode = guestPreferences.vistaCompacta,
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                ClientStorefrontShell(
                    state = guestState,
                    actions = guestActions,
                    onSignOut = onRequestSignIn,
                    onSwitchPortal = onSwitchPortal,
                )
            }
        }
    }
}
