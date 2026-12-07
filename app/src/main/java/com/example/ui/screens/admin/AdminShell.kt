package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminGroup
import com.example.data.model.AdminModule
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.domain.BusinessLogic
import com.example.ui.components.MjLogoBadge
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.CarmesiError
import com.example.ui.theme.CarmesiFondo
import com.example.ui.theme.LavandaActiva
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.MjGradients
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.MariaJoseViewModel

private fun iconForModule(module: AdminModule): ImageVector = when (module) {
    AdminModule.DASHBOARD -> Icons.Default.Dashboard
    AdminModule.VENTAS -> Icons.Default.PointOfSale
    AdminModule.INVENTARIO -> Icons.Default.Inventory2
    AdminModule.INGRESOS -> Icons.Default.ArrowDownward
    AdminModule.PEDIDOS -> Icons.AutoMirrored.Filled.Assignment
    AdminModule.CAJA -> Icons.Default.AccountBalanceWallet
    AdminModule.DEVOLUCIONES -> Icons.AutoMirrored.Filled.AssignmentReturn
    AdminModule.GASTOS -> Icons.Default.ReceiptLong
    AdminModule.REPORTES -> Icons.Default.Assessment
    AdminModule.PROVEEDORES -> Icons.Default.LocalShipping
    AdminModule.CLIENTES -> Icons.Default.People
    AdminModule.PROMOCIONES -> Icons.Default.LocalOffer
    AdminModule.BANNERS -> Icons.Default.ViewCarousel
    AdminModule.LISTAS_ESCOLARES -> Icons.Default.Checklist
    AdminModule.CATEGORIAS_MARCAS -> Icons.Default.Category
    AdminModule.AUDITORIA -> Icons.Default.Shield
    AdminModule.USUARIOS -> Icons.Default.Security
    AdminModule.CONFIGURACION -> Icons.Default.Settings
    AdminModule.BACKUPS -> Icons.Default.Storage
    AdminModule.ACERCA -> Icons.Default.Info
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    state: MariaJoseUiState,
    viewModel: MariaJoseViewModel,
    onSignOut: () -> Unit,
    onSwitchPortal: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showMoreSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = state.activeAdminModule != AdminModule.DASHBOARD) {
        viewModel.openAdminModule(AdminModule.DASHBOARD)
    }

    val permittedModules = remember(state.effectiveRole, state.workerPermissions) {
        AdminModule.entries.filter { mod ->
            BusinessLogic.canAccessAdminModule(state.effectiveRole, state.workerPermissions, mod)
        }
    }
    val activeModuleError = remember(state.effectiveRole, state.workerPermissions, state.activeAdminModule) {
        BusinessLogic.resolveModuleAccessError(state.effectiveRole, state.workerPermissions, state.activeAdminModule)
    }

    if (showMoreSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Módulos y Administración (${state.effectiveRole.label})", style = MaterialTheme.typography.titleMedium)

                if (state.baseAssignedRole == AppRole.ADMINISTRADOR) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppRole.entries.forEach { role ->
                            FilterChip(
                                selected = state.effectiveRole == role,
                                onClick = {
                                    viewModel.switchRolePreview(role)
                                    showMoreSheet = false
                                },
                                label = { Text(role.label.take(6)) },
                            )
                        }
                    }
                }

                if (state.effectiveRole == AppRole.ADMINISTRADOR) {
                    OutlinedButton(
                        onClick = {
                            showMoreSheet = false
                            viewModel.switchShell(AppShellMode.CLIENT_STOREFRONT)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Storefront, contentDescription = null, tint = VioletaPrimario)
                        Spacer(Modifier.width(8.dp))
                        Text("Abrir Tienda Virtual Cliente")
                    }
                }

                AdminGroup.entries.forEach { group ->
                    val groupMods = permittedModules.filter { it.group == group }
                    if (groupMods.isNotEmpty()) {
                        Text(group.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                        groupMods.forEach { mod ->
                            val selected = state.activeAdminModule == mod
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) LavandaActiva else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (selected) VioletaPrimario else MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    viewModel.openAdminModule(mod)
                                    showMoreSheet = false
                                },
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(iconForModule(mod), contentDescription = null, tint = VioletaPrimario)
                                    Spacer(Modifier.width(10.dp))
                                    Text(mod.title, style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }

                if (onSwitchPortal != null) {
                    OutlinedButton(
                        onClick = {
                            showMoreSheet = false
                            onSwitchPortal()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("admin_switch_portal_sheet_btn"),
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = VioletaPrimario)
                        Spacer(Modifier.width(8.dp))
                        Text("Cambiar Perfil (Admin / Trabajador / Cliente)", color = VioletaPrimario)
                    }
                }

                OutlinedButton(
                    onClick = {
                        showMoreSheet = false
                        onSignOut()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = CarmesiError)
                    Spacer(Modifier.width(8.dp))
                    Text("Cerrar Sesión", color = CarmesiError)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 900.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Desktop / Tablet 260dp Sidebar (Cap. 4.1)
            if (isWide) {
                Surface(
                    modifier = Modifier.width(260.dp).fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MjGradients.SplashAndHeader)
                                .padding(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MjLogoBadge(size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("MARÍA JOSÉ APP", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.ExtraBold)
                                    Text(state.effectiveRole.label, style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.85f))
                                }
                            }
                        }

                        if (state.effectiveRole == AppRole.ADMINISTRADOR) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = LavandaTarjeta,
                                border = BorderStroke(1.dp, BordeFuerte),
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.switchShell(AppShellMode.CLIENT_STOREFRONT) },
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Storefront, contentDescription = null, tint = VioletaPrimario, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Ir a Tienda Virtual", style = MaterialTheme.typography.labelLarge, color = VioletaPrimario)
                                }
                            }
                        }

                        AdminGroup.entries.forEach { group ->
                            val groupMods = permittedModules.filter { it.group == group }
                            if (groupMods.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    group.title.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                groupMods.forEach { mod ->
                                    val selected = state.activeAdminModule == mod
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) LavandaActiva else MaterialTheme.colorScheme.surface)
                                            .clickable { viewModel.openAdminModule(mod) }
                                            .padding(horizontal = 10.dp, vertical = 9.dp)
                                            .testTag("sidebar_${mod.route}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            iconForModule(mod),
                                            contentDescription = null,
                                            tint = if (selected) VioletaPrimario else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            mod.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) VioletaPrimario else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.baseAssignedRole == AppRole.ADMINISTRADOR) {
                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                AppRole.entries.forEach { r ->
                                    FilterChip(
                                        selected = state.effectiveRole == r,
                                        onClick = { viewModel.switchRolePreview(r) },
                                        label = { Text(r.label.take(5)) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        if (onSwitchPortal != null) {
                            OutlinedButton(
                                onClick = onSwitchPortal,
                                modifier = Modifier.fillMaxWidth().testTag("admin_switch_portal_sidebar_btn"),
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = VioletaPrimario)
                                Spacer(Modifier.width(6.dp))
                                Text("Cambiar Perfil", color = VioletaPrimario)
                            }
                        }
                        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = CarmesiError)
                            Spacer(Modifier.width(6.dp))
                            Text("Salir", color = CarmesiError)
                        }
                    }
                }
            }

            // Main Admin Content Scaffold
            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    if (!isWide) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                            navigationIcon = {
                                Box(Modifier.padding(start = 12.dp)) { MjLogoBadge(size = 34.dp) }
                            },
                            title = {
                                Column {
                                    Text(state.activeAdminModule.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("MARÍA JOSÉ · ${state.effectiveRole.label}", style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                                }
                            },
                            actions = {
                                if (state.effectiveRole == AppRole.ADMINISTRADOR) {
                                    IconButton(
                                        onClick = { viewModel.switchShell(AppShellMode.CLIENT_STOREFRONT) },
                                        modifier = Modifier.testTag("admin_to_store_btn"),
                                    ) {
                                        Icon(Icons.Default.Storefront, contentDescription = "Tienda Virtual", tint = VioletaPrimario)
                                    }
                                }
                                IconButton(onClick = { showMoreSheet = true }, modifier = Modifier.testTag("admin_more_btn")) {
                                    Icon(Icons.Default.Menu, contentDescription = "Todos los módulos")
                                }
                            },
                        )
                    }
                },
                bottomBar = {
                    if (!isWide) {
                        val mobileTabs = listOf(
                            AdminModule.DASHBOARD to "Inicio",
                            AdminModule.VENTAS to "POS",
                            AdminModule.INVENTARIO to "Stock",
                            AdminModule.PEDIDOS to "Pedidos",
                        ).filter { (mod, _) ->
                            BusinessLogic.canAccessAdminModule(state.effectiveRole, state.workerPermissions, mod)
                        }
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            mobileTabs.forEach { (mod, label) ->
                                NavigationBarItem(
                                    selected = state.activeAdminModule == mod,
                                    onClick = { viewModel.openAdminModule(mod) },
                                    icon = { Icon(iconForModule(mod), contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = VioletaPrimario,
                                        selectedTextColor = VioletaPrimario,
                                        indicatorColor = LavandaActiva,
                                    ),
                                    modifier = Modifier.testTag("admin_nav_${mod.route}"),
                                )
                            }
                            NavigationBarItem(
                                selected = showMoreSheet,
                                onClick = { showMoreSheet = true },
                                icon = { Icon(Icons.Default.Menu, contentDescription = "Más módulos") },
                                label = { Text("Más", maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VioletaPrimario,
                                    selectedTextColor = VioletaPrimario,
                                    indicatorColor = LavandaActiva,
                                ),
                                modifier = Modifier.testTag("admin_nav_more"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (activeModuleError != null) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp).testTag("admin_access_denied_card"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = CarmesiFondo,
                                border = BorderStroke(1.dp, CarmesiError),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = "Acceso denegado", tint = CarmesiError, modifier = Modifier.size(44.dp))
                                    Text("Acceso denegado", style = MaterialTheme.typography.titleLarge, color = CarmesiError, fontWeight = FontWeight.Bold)
                                    Text(activeModuleError, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                                    Button(
                                        onClick = { viewModel.openAdminModule(AdminModule.DASHBOARD) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                                    ) {
                                        Text("Volver al Inicio")
                                    }
                                }
                            }
                        }
                    } else {
                        when (state.activeAdminModule) {
                            AdminModule.DASHBOARD -> AdminDashboardScreen(state, viewModel, isWide)
                            AdminModule.VENTAS -> AdminPosSalesScreen(state, viewModel, isWide)
                            AdminModule.INVENTARIO -> AdminInventoryScreen(state, viewModel)
                            AdminModule.INGRESOS -> AdminGoodsReceiptScreen(state, viewModel)
                            AdminModule.PEDIDOS -> AdminOrdersScreen(state, viewModel)
                            AdminModule.CAJA -> AdminCashRegisterScreen(state, viewModel)
                            AdminModule.DEVOLUCIONES -> AdminReturnsScreen(state, viewModel)
                            AdminModule.GASTOS -> AdminExpensesScreen(state, viewModel)
                            AdminModule.REPORTES -> AdminReportsScreen(state, viewModel)
                            AdminModule.PROVEEDORES -> AdminSuppliersAndPoScreen(state, viewModel)
                            AdminModule.CLIENTES -> AdminCustomersScreen(state, viewModel)
                            AdminModule.PROMOCIONES -> AdminPromotionsScreen(state, viewModel)
                            AdminModule.BANNERS -> AdminBannersScreen(state, viewModel)
                            AdminModule.LISTAS_ESCOLARES -> AdminSchoolListsScreen(state, viewModel)
                            AdminModule.CATEGORIAS_MARCAS -> AdminTaxonomiesScreen(state, viewModel)
                            AdminModule.AUDITORIA -> AdminAuditScreen(state)
                            AdminModule.USUARIOS -> AdminUsersRbacScreen(state, viewModel)
                            AdminModule.CONFIGURACION -> AdminSettingsScreen(state, viewModel)
                            AdminModule.BACKUPS -> AdminBackupsScreen(state, viewModel)
                            AdminModule.ACERCA -> AdminAboutScreen(state, viewModel)
                        }
                    }
                }
            }
        }
    }
}
