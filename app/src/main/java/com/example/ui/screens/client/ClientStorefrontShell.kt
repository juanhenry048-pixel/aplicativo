package com.example.ui.screens.client

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.data.model.ClientTab
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.MjLogoBadge
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.LavandaActiva
import com.example.ui.theme.MagentaMarca
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.StorefrontActions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientStorefrontShell(
    state: MariaJoseUiState,
    actions: StorefrontActions,
    onSignOut: () -> Unit,
    onSwitchPortal: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showScanner by remember { mutableStateOf(false) }
    val cartCount = state.cart.sumOf { it.cantidad }

    BackHandler(enabled = state.activeClientTab != ClientTab.INICIO) {
        actions.openClientTab(ClientTab.INICIO)
    }

    if (showScanner) {
        BarcodeScannerDialog(
            products = state.publicCatalogProducts,
            onDismiss = { showScanner = false },
            onProductMatched = { prod -> actions.openProductDetail(prod.id) },
            scanContextLabel = "Catálogo",
            isClientReadOnly = (state.effectiveRole == AppRole.CLIENTE),
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    navigationIcon = {
                        if (state.activeClientTab != ClientTab.INICIO && !isWide) {
                            IconButton(onClick = { actions.openClientTab(ClientTab.INICIO) }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver a Inicio")
                            }
                        } else {
                            Box(modifier = Modifier.padding(start = 12.dp)) {
                                MjLogoBadge(size = 36.dp)
                            }
                        }
                    },
                    title = {
                        if (isWide) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "LIBRERÍA MARÍA JOSÉ",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = VioletaPrimario,
                                )
                                Spacer(Modifier.width(12.dp))
                                listOf(
                                    ClientTab.INICIO,
                                    ClientTab.CATALOGO,
                                    ClientTab.OFERTAS,
                                    ClientTab.LISTAS,
                                    ClientTab.PEDIDOS,
                                    ClientTab.MAS_OPCIONES,
                                ).forEach { tab ->
                                    val selected = state.activeClientTab == tab
                                    TextButton(onClick = { actions.openClientTab(tab) }) {
                                        Text(
                                            tab.label,
                                            color = if (selected) VioletaPrimario else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        } else {
                            Column {
                                Text(
                                    "MARÍA JOSÉ",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = VioletaPrimario,
                                )
                                Text(
                                    state.activeClientTab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        if (state.isGuest) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = LavandaActiva,
                                border = BorderStroke(1.dp, BordeFuerte),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clickable { actions.requestSignIn() }
                                    .testTag("guest_sign_in_btn"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, tint = VioletaPrimario, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Iniciar sesión", style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                                }
                            }
                        } else if (state.effectiveRole != AppRole.CLIENTE) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = LavandaActiva,
                                border = BorderStroke(1.dp, BordeFuerte),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clickable { actions.switchShell(AppShellMode.ADMIN_PANEL) }
                                    .testTag("switch_to_admin_btn"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = VioletaPrimario, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Panel", style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                                }
                            }
                        }
                        if (onSwitchPortal != null) {
                            IconButton(
                                onClick = onSwitchPortal,
                                modifier = Modifier.testTag("client_switch_portal_btn"),
                            ) {
                                Icon(
                                    Icons.Default.SwapHoriz,
                                    contentDescription = "Cambiar perfil de acceso",
                                    tint = VioletaPrimario,
                                )
                            }
                        }
                        IconButton(onClick = { showScanner = true }, modifier = Modifier.testTag("client_qr_btn")) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Escanear producto")
                        }
                        IconButton(onClick = { actions.openClientTab(ClientTab.NOTIFICACIONES) }) {
                            BadgedBox(
                                badge = {
                                    if (state.unreadNotificationsCount > 0) {
                                        Badge(containerColor = MagentaMarca) {
                                            Text(state.unreadNotificationsCount.toString(), color = PureWhite)
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notificaciones")
                            }
                        }
                        if (isWide) {
                            IconButton(onClick = { actions.openClientTab(ClientTab.CARRITO) }) {
                                BadgedBox(
                                    badge = {
                                        if (cartCount > 0) {
                                            Badge(containerColor = VioletaPrimario) {
                                                Text(cartCount.toString(), color = PureWhite)
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ShoppingBag, contentDescription = "Carrito")
                                }
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (!isWide) {
                    val bottomTabs = listOf(
                        ClientTab.INICIO to Icons.Default.Home,
                        ClientTab.CATALOGO to Icons.Default.Storefront,
                        ClientTab.LISTAS to Icons.Default.Checklist,
                        ClientTab.CARRITO to Icons.Default.ShoppingBag,
                        ClientTab.MAS_OPCIONES to Icons.Default.Menu,
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                    ) {
                        bottomTabs.forEach { (tab, icon) ->
                            val selected = state.activeClientTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { actions.openClientTab(tab) },
                                icon = {
                                    if (tab == ClientTab.CARRITO && cartCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = MagentaMarca) {
                                                    Text(cartCount.toString(), color = PureWhite)
                                                }
                                            }
                                        ) {
                                            Icon(icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VioletaPrimario,
                                    selectedTextColor = VioletaPrimario,
                                    indicatorColor = LavandaActiva,
                                ),
                                modifier = Modifier.testTag("client_nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (state.activeClientTab) {
                    ClientTab.INICIO -> ClientHomeView(state, actions, isWide) { showScanner = true }
                    ClientTab.CATALOGO -> ClientCatalogView(state, actions, isWide) { showScanner = true }
                    ClientTab.CATEGORIAS -> ClientCategoriesView(state, actions, isWide)
                    ClientTab.OFERTAS -> ClientOffersView(state, actions, isWide)
                    ClientTab.LISTAS -> ClientSchoolListsView(state, actions)
                    ClientTab.DETALLE -> ClientProductDetailView(state, actions)
                    ClientTab.CARRITO -> ClientCartView(state, actions)
                    ClientTab.PAGO -> ClientCheckoutView(state, actions)
                    ClientTab.CONFIRMACION -> ClientOrderConfirmationView(state, actions)
                    ClientTab.PEDIDOS -> ClientOrdersView(state, actions)
                    ClientTab.FAVORITOS -> ClientFavoritesView(state, actions, isWide)
                    ClientTab.DIRECCIONES -> ClientAddressesView(state, actions)
                    ClientTab.PUNTOS -> ClientLoyaltyPointsView(state, actions)
                    ClientTab.NOTIFICACIONES -> ClientNotificationsView(state, actions)
                    ClientTab.PERFIL -> ClientProfileView(state, actions)
                    ClientTab.MAS_OPCIONES -> ClientMoreOptionsView(state, actions, onSignOut, onSwitchPortal)
                }
            }
        }
    }
}
