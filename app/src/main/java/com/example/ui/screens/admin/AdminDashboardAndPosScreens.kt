package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminModule
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.domain.BusinessLogic
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.DynamicWelcomeBanner
import com.example.ui.components.GradientBannerButton
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PaymentMethodIcon
import com.example.ui.components.ProductThumb
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmbarAlerta
import com.example.ui.theme.AmbarFondo
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.CarmesiError
import com.example.ui.theme.CarmesiFondo
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.EsmeraldaFondo
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.MagentaMarca
import com.example.ui.theme.MjGradients
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MoradoYape
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.MariaJoseViewModel

// =====================================================================
// MODULE 1: INICIO (DASHBOARD)
// =====================================================================
@Composable
fun AdminDashboardScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel, isWide: Boolean) {
    val today = BusinessLogic.todayLimaIso()
    val completedSales = state.sales.filter { it.estado == "Completada" }
    val todaySales = completedSales.filter {
        val ms = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        BusinessLogic.todayLimaIso(ms) == today
    }
    val todayRevenue = todaySales.sumOf { it.total }
    val lowStockProds = state.products.filter { it.stockActual <= it.stockMinimo }
    val missingPriceProds = state.products.filter { it.requiereCompletarPrecio || it.precioVenta <= 0.0 }
    val pendingOrders = state.orders.filter { it.estado in listOf("Pendiente", "En Proceso", "Listo") }
    val delayedOrders = pendingOrders.filter { it.fechaEntrega.isNotBlank() && it.fechaEntrega < today }
    val shift = state.openCashShift

    val isAdmin = state.effectiveRole == AppRole.ADMINISTRADOR
    val perms = state.workerPermissions
    val canSeeCash = isAdmin || perms.canManageCash
    val canSeeReceipts = isAdmin || perms.canRegisterGoodsReceipt
    val canSeePos = isAdmin || perms.canSellPos
    val canSeeOrders = isAdmin || perms.canManageOrders
    val canSeeInventory = isAdmin || BusinessLogic.canAccessAdminModule(state.effectiveRole, perms, AdminModule.INVENTARIO)

    val shiftStatusText = when {
        shift != null && canSeeCash -> "Caja Abierta · Esperado: ${BusinessLogic.formatMoney(shift.saldoEsperado)}"
        shift != null -> "Caja Abierta · Turno operativo listo para POS"
        else -> "Caja Cerrada · Solicita apertura para cobrar en POS"
    }
    val roleLabel = when (state.effectiveRole) {
        AppRole.ADMINISTRADOR -> "PANEL ADMINISTRADOR · MARÍA JOSÉ"
        AppRole.TRABAJADOR -> "PANEL OPERATIVO TRABAJADOR · MARÍA JOSÉ"
        AppRole.CLIENTE -> "LIBRERÍA Y BAZAR MARÍA JOSÉ"
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DynamicWelcomeBanner(
                state = state,
                useGradientHero = true,
                roleBadgeLabel = roleLabel,
                subtitleDetail = shiftStatusText,
                trailingContent = if (canSeePos) {
                    {
                        GradientBannerButton(
                            text = "Nueva Venta POS",
                            icon = Icons.Default.PointOfSale,
                            onClick = { viewModel.openAdminModule(AdminModule.VENTAS) },
                            testTag = "dashboard_pos_cta",
                        )
                    }
                } else null,
            )
        }

        // KPIs tailored strictly by role & permissions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = if (isAdmin) "Ventas Hoy (Lima)" else "Operación Hoy",
                        value = if (isAdmin) BusinessLogic.formatMoney(todayRevenue) else "${todaySales.size} tickets",
                        subtitle = if (isAdmin) "${todaySales.size} tickets emitidos" else "Atención en Punto de Venta",
                        icon = Icons.Default.PointOfSale,
                        accentColor = VioletaPrimario,
                        modifier = Modifier.weight(1f),
                        onClick = if (canSeePos) ({ viewModel.openAdminModule(AdminModule.VENTAS) }) else null,
                    )
                    KpiMetricCard(
                        title = "Pedidos Activos",
                        value = "${pendingOrders.size}",
                        subtitle = "${delayedOrders.size} con retraso",
                        icon = Icons.Default.ShoppingBag,
                        accentColor = if (delayedOrders.isNotEmpty()) CarmesiError else MagentaMarca,
                        modifier = Modifier.weight(1f),
                        onClick = if (canSeeOrders) ({ viewModel.openAdminModule(AdminModule.PEDIDOS) }) else null,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Stock Bajo / Crítico",
                        value = "${lowStockProds.size}",
                        subtitle = "${state.products.size} productos en tienda",
                        icon = Icons.Default.Inventory2,
                        accentColor = AmbarAlerta,
                        modifier = Modifier.weight(1f),
                        onClick = if (canSeeInventory) ({ viewModel.openAdminModule(AdminModule.INVENTARIO) }) else null,
                    )
                    KpiMetricCard(
                        title = if (canSeeCash) "Caja Efectivo" else "Estado de Turno",
                        value = when {
                            shift != null && canSeeCash -> BusinessLogic.formatMoney(shift.saldoEsperado)
                            shift != null -> "Abierta"
                            else -> "Cerrada"
                        },
                        subtitle = when {
                            shift != null && canSeeCash -> "Yape turno: ${BusinessLogic.formatMoney(shift.totalVentasYape)}"
                            shift != null -> "Turno activo"
                            canSeeCash -> "Abrir turno"
                            else -> "Requiere apertura"
                        },
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = if (shift != null) EsmeraldaExito else CarmesiError,
                        modifier = Modifier.weight(1f),
                        onClick = if (canSeeCash) ({ viewModel.openAdminModule(AdminModule.CAJA) }) else null,
                    )
                }
            }
        }

        // Operational Warnings
        if (shift == null || (isAdmin && missingPriceProds.isNotEmpty()) || delayedOrders.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = AmbarFondo,
                    border = BorderStroke(1.dp, AmbarAlerta),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AmbarAlerta)
                            Spacer(Modifier.width(8.dp))
                            Text("Alertas Operativas", style = MaterialTheme.typography.titleSmall)
                        }
                        if (shift == null && state.storeConfig.requiereCajaAbierta) {
                            Text("• Turno de caja cerrado: se requiere caja abierta para registrar cobros POS.", style = MaterialTheme.typography.bodySmall)
                        }
                        if (isAdmin && missingPriceProds.isNotEmpty()) {
                            Text("• ${missingPriceProds.size} productos importados requieren completar precioVenta.", style = MaterialTheme.typography.bodySmall)
                        }
                        if (delayedOrders.isNotEmpty()) {
                            Text("• ${delayedOrders.size} pedidos vencidos sin entregar.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // Quick Actions Row (strictly filtered by role & worker permissions)
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (canSeeInventory) {
                    OutlinedButton(onClick = { viewModel.openAdminModule(AdminModule.INVENTARIO) }) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Precios y Stock")
                    }
                }
                if (canSeeReceipts) {
                    OutlinedButton(onClick = { viewModel.openAdminModule(AdminModule.INGRESOS) }) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ingreso Mercadería")
                    }
                }
                if (canSeeCash) {
                    OutlinedButton(onClick = { viewModel.openAdminModule(AdminModule.CAJA) }) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Control Caja")
                    }
                }
                if (isAdmin) {
                    OutlinedButton(onClick = { viewModel.openAdminModule(AdminModule.REPORTES) }) {
                        Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("15 Reportes Excel")
                    }
                    OutlinedButton(onClick = { viewModel.switchShell(AppShellMode.CLIENT_STOREFRONT) }) {
                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tienda Virtual")
                    }
                }
            }
        }

        // Stock Bajo
        item {
            SectionHeaderRow("Reposición Urgente (${lowStockProds.size})", "Productos igual o debajo del stock mínimo", "Ver Stock") {
                viewModel.openAdminModule(AdminModule.INVENTARIO)
            }
        }
        items(lowStockProds.take(4), key = { it.id }) { prod ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.clickable { viewModel.openAdminModule(AdminModule.INVENTARIO) },
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProductThumb(
                        productName = prod.nombreProducto,
                        category = prod.categoria,
                        size = 46.dp,
                        imageUrl = prod.resolvedPrimaryImage,
                        pendienteImagen = prod.pendienteImagen && prod.resolvedPrimaryImage.isBlank(),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(prod.nombreProducto, style = MaterialTheme.typography.titleSmall)
                        Text("${prod.codigoProducto} · Mín: ${prod.stockMinimo}u", style = MonoCodeStyle)
                    }
                    AvailabilityBadge(prod.stockDisponible)
                }
            }
        }

        // Últimas Ventas
        item {
            SectionHeaderRow("Últimas Ventas", "Comprobantes recientes con ticket 58/80mm", "Ir al POS") {
                viewModel.openAdminModule(AdminModule.VENTAS)
            }
        }
        items(state.sales.take(5), key = { it.id }) { sale ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.clickable { viewModel.showTicketModal(sale) },
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    PaymentMethodIcon(sale.metodoPago, size = 34.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${sale.numeroVenta} · ${sale.clienteNombre}", style = MaterialTheme.typography.titleSmall)
                        Text("${sale.items.size} ítems · ${sale.origen}", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(BusinessLogic.formatMoney(sale.total), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle), color = VioletaPrimario)
                        if (sale.estado == "Anulada") StatusPill("Anulada", CarmesiFondo, CarmesiError)
                    }
                }
            }
        }
    }
}

// =====================================================================
// MODULE 2: VENTAS / POS
// =====================================================================
private data class PosCartEntry(
    val product: Product,
    val qty: Int,
    val colorSeleccionado: String = "",
)

@Composable
fun AdminPosSalesScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel, isWide: Boolean) {
    var activeTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    val posCart = remember { mutableStateListOf<PosCartEntry>() }
    var colorPickerProduct by remember { mutableStateOf<Product?>(null) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerNameInput by remember { mutableStateOf("Cliente Mostrador") }
    var redeemPointsInput by remember { mutableStateOf("0") }
    var metodoPago by remember { mutableStateOf("Efectivo") }
    var montoRecibidoInput by remember { mutableStateOf("") }
    var yapeRefInput by remember { mutableStateOf("") }
    var saleToVoid by remember { mutableStateOf<Sale?>(null) }

    fun addProductWithColorToPos(prod: Product, color: String) {
        val chosenColor = color.ifBlank { prod.effectiveColors.firstOrNull() ?: "" }
        if (!BusinessLogic.isSellableInPos(prod, chosenColor)) {
            val unitPrice = prod.variantPriceForColor(chosenColor)
            val label = "${prod.nombreProducto}${if (chosenColor.isNotBlank()) " ($chosenColor)" else ""}"
            val msg = when {
                prod.estado != "Activo" -> "$label está inactivo."
                unitPrice <= 0.0 -> "$label no tiene precio de venta configurado."
                else -> "$label está agotado."
            }
            viewModel.postMessage(msg)
            return
        }
        val avail = prod.variantStockForColor(chosenColor)
        val idx = posCart.indexOfFirst { it.product.id == prod.id && it.colorSeleccionado == chosenColor }
        if (idx >= 0) {
            val next = (posCart[idx].qty + 1).coerceAtMost(avail)
            posCart[idx] = posCart[idx].copy(qty = next)
        } else {
            posCart.add(PosCartEntry(prod, 1, chosenColor))
        }
    }

    fun addProductToPos(prod: Product) {
        if (prod.estado != "Activo" || !prod.isCommerciallySellable) {
            viewModel.postMessage("${prod.nombreProducto} requiere completar precio o estar activo.")
            return
        }
        if (prod.stockDisponible <= 0) {
            viewModel.postMessage("${prod.nombreProducto} está agotado.")
            return
        }
        if (prod.effectiveColors.size > 1) {
            colorPickerProduct = prod
        } else {
            addProductWithColorToPos(prod, prod.effectiveColors.firstOrNull() ?: "")
        }
    }

    if (colorPickerProduct != null) {
        val prod = colorPickerProduct!!
        AlertDialog(
            onDismissRequest = { colorPickerProduct = null },
            title = { Text("Elegir variante · ${prod.nombreProducto}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    prod.effectiveColors.forEach { color ->
                        val vStock = prod.variantStockForColor(color)
                        val vPrice = prod.variantPriceForColor(color)
                        val selectable = vStock > 0 && vPrice > 0.0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selectable) LavandaTarjeta else CarmesiFondo,
                            border = BorderStroke(1.dp, if (selectable) BordeFuerte else CarmesiError),
                            modifier = Modifier.fillMaxWidth().clickable(enabled = selectable) {
                                addProductWithColorToPos(prod, color)
                                colorPickerProduct = null
                            },
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(color, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (vPrice > 0.0) BusinessLogic.formatMoney(vPrice) else "Precio pendiente",
                                        style = MonoCodeStyle,
                                        color = if (vPrice > 0.0) VioletaPrimario else CarmesiError,
                                    )
                                }
                                AvailabilityBadge(vStock)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { colorPickerProduct = null }) { Text("Cancelar") }
            },
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            products = state.products.filter { it.isCommerciallySellable && it.stockDisponible > 0 },
            onDismiss = { showScanner = false },
            onProductMatched = { prod -> addProductToPos(prod) },
            scanContextLabel = "POS",
        )
    }

    if (saleToVoid != null) {
        var voidReason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saleToVoid = null },
            title = { Text("Anular ${saleToVoid!!.numeroVenta}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Se restaurará el stock en Kardex y se revertirá el movimiento de caja si fue en Efectivo.")
                    OutlinedTextField(
                        value = voidReason,
                        onValueChange = { voidReason = it },
                        label = { Text("Motivo de anulación") },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.voidSale(saleToVoid!!, voidReason)
                        saleToVoid = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CarmesiError),
                ) { Text("Confirmar Anulación") }
            },
            dismissButton = { TextButton(onClick = { saleToVoid = null }) { Text("Cancelar") } },
        )
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Registrar Venta POS") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Historial (${state.sales.size})") })
        }

        if (activeTab == 1) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.sales, key = { it.id }) { sale ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            PaymentMethodIcon(sale.metodoPago, size = 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(sale.numeroVenta, style = MaterialTheme.typography.titleSmall.merge(MonoCodeStyle), color = VioletaPrimario)
                                    StatusPill(
                                        label = sale.estado,
                                        containerColor = if (sale.estado == "Completada") EsmeraldaFondo else CarmesiFondo,
                                        textColor = if (sale.estado == "Completada") EsmeraldaExito else CarmesiError,
                                    )
                                }
                                Text("${sale.clienteNombre} · ${sale.items.size} ítems", style = MaterialTheme.typography.bodySmall)
                                Text(BusinessLogic.formatMoney(sale.total), style = MaterialTheme.typography.titleMedium.merge(TabularMoneyStyle))
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(onClick = { viewModel.showTicketModal(sale) }) {
                                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ticket")
                                }
                                if (sale.estado == "Completada" && state.effectiveRole == AppRole.ADMINISTRADOR) {
                                    TextButton(onClick = { saleToVoid = sale }) {
                                        Icon(Icons.Default.Block, contentDescription = null, tint = CarmesiError, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Anular", color = CarmesiError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        // POS Register Content
        val activeCatalog = remember(state.products, search) {
            val q = search.trim().lowercase()
            state.products.filter { p ->
                p.isCommerciallySellable && (
                    q.isEmpty() || p.nombreProducto.lowercase().contains(q) ||
                        p.codigoProducto.lowercase().contains(q) ||
                        p.codigoBarras.lowercase().contains(q) ||
                        p.codigoQr.lowercase().contains(q) ||
                        p.variantes.any { v ->
                            v.codigoBarras.lowercase().contains(q) ||
                                v.skuVariante.lowercase().contains(q) ||
                                v.nombre.lowercase().contains(q)
                        }
                    )
            }
        }
        val isFrequent = selectedCustomer?.esClienteFrecuente ?: false
        var netSum = 0.0
        var totalPromoDiscount = 0.0
        val lineItems = posCart.map { entry ->
            val effectiveBasePrice = entry.product.variantPriceForColor(entry.colorSeleccionado)
            val d = BusinessLogic.computeLineDiscount(
                unitPrice = effectiveBasePrice,
                quantity = entry.qty,
                category = entry.product.categoria,
                productId = entry.product.id,
                promotions = state.promotions,
                isFrequentCustomer = isFrequent,
            )
            netSum += d.netSubtotal
            totalPromoDiscount += d.discountAmount
            SaleLineItem(
                productoId = entry.product.id,
                codigoProducto = entry.product.codigoProducto,
                nombre = entry.product.nombreProducto,
                categoria = entry.product.categoria,
                colorSeleccionado = entry.colorSeleccionado,
                cantidad = entry.qty,
                precioOriginal = effectiveBasePrice,
                precioVenta = d.effectiveUnitPrice,
                descuentoLinea = d.discountAmount,
                promocionId = d.appliedPromoId,
                promocionNombre = d.appliedPromoName,
                subtotal = d.netSubtotal,
            )
        }
        val maxPtsAllowed = selectedCustomer?.puntosActuales ?: 0
        val ptsToRedeem = (redeemPointsInput.toIntOrNull() ?: 0).coerceIn(0, maxPtsAllowed)
        val ptsDiscount = BusinessLogic.computePointsRedeemValue(ptsToRedeem, state.storeConfig.solesPorPunto)
        val totals = BusinessLogic.computeTotalsWithIgv(netSum, ptsDiscount, state.storeConfig.tasaIgv, state.storeConfig.preciosIncluyenIgv)
        val earnedPts = BusinessLogic.computePointsEarned(totals.total, state.storeConfig.puntosPorSol)
        val recibido = montoRecibidoInput.toDoubleOrNull() ?: totals.total
        val vuelto = if (metodoPago == "Efectivo") BusinessLogic.round2((recibido - totals.total).coerceAtLeast(0.0)) else 0.0

        val catalogPane: @Composable (Modifier) -> Unit = { mod ->
            Column(mod.padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("SKU, barra o producto...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LavandaTarjeta,
                        border = BorderStroke(1.dp, BordeFuerte),
                        modifier = Modifier.size(52.dp).clickable { showScanner = true },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Escanear", tint = VioletaPrimario)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (isWide) 3 else 2),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(activeCatalog, key = { it.id }) { prod ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.clickable { addProductToPos(prod) },
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ProductThumb(
                                        productName = prod.nombreProducto,
                                        category = prod.categoria,
                                        size = 38.dp,
                                        imageUrl = prod.resolvedPrimaryImage,
                                        pendienteImagen = prod.pendienteImagen && prod.resolvedPrimaryImage.isBlank(),
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(prod.codigoProducto, style = MonoCodeStyle, color = VioletaPrimario)
                                        if (prod.effectiveColors.size > 1) {
                                            Text("${prod.effectiveColors.size} colores", style = MaterialTheme.typography.labelSmall, color = MagentaMarca)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(prod.nombreProducto, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                                Spacer(Modifier.height(4.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    val gridPrice = if (prod.precioVenta > 0.0) prod.precioVenta else prod.variantPriceForColor(prod.effectiveColors.firstOrNull())
                                    Text(BusinessLogic.formatMoney(gridPrice), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle))
                                    AvailabilityBadge(prod.stockDisponible)
                                }
                            }
                        }
                    }
                }
            }
        }

        val ticketPane: @Composable (Modifier) -> Unit = { mod ->
            Surface(
                modifier = mod.padding(10.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BordeFuerte),
            ) {
                Column(Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Ticket POS (${posCart.sumOf { it.qty }})", style = MaterialTheme.typography.titleMedium)
                        if (posCart.isNotEmpty()) {
                            TextButton(onClick = { posCart.clear() }) { Text("Limpiar") }
                        }
                    }
                    if (state.openCashShift == null && state.storeConfig.requiereCajaAbierta) {
                        StatusPill("Caja cerrada — Abre turno para cobrar", CarmesiFondo, CarmesiError)
                    }

                    // Cart Lines
                    posCart.forEachIndexed { idx, entry ->
                        val maxForVariant = entry.product.variantStockForColor(entry.colorSeleccionado)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val title = if (entry.colorSeleccionado.isNotBlank()) "${entry.product.nombreProducto} (${entry.colorSeleccionado})" else entry.product.nombreProducto
                                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(BusinessLogic.formatMoney(lineItems[idx].subtotal), style = MonoCodeStyle, color = VioletaPrimario)
                            }
                            IconButton(onClick = {
                                if (entry.qty <= 1) posCart.removeAt(idx) else posCart[idx] = entry.copy(qty = entry.qty - 1)
                            }) { Icon(Icons.Default.Remove, contentDescription = "Restar") }
                            Text("${entry.qty}", style = MonoCodeStyle)
                            IconButton(onClick = {
                                if (entry.qty < maxForVariant) posCart[idx] = entry.copy(qty = entry.qty + 1)
                            }) { Icon(Icons.Default.Add, contentDescription = "Sumar") }
                        }
                    }

                    HorizontalDivider()
                    // Customer + Points
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedCustomer == null,
                            onClick = { selectedCustomer = null; redeemPointsInput = "0" },
                            label = { Text("Mostrador") },
                        )
                        state.customers.take(5).forEach { cust ->
                            FilterChip(
                                selected = selectedCustomer?.id == cust.id,
                                onClick = { selectedCustomer = cust; customerNameInput = cust.nombreCliente },
                                label = { Text("${cust.nombreCliente.split(" ").first()} (${cust.puntosActuales}pts)") },
                            )
                        }
                    }
                    if (selectedCustomer == null) {
                        OutlinedTextField(
                            value = customerNameInput,
                            onValueChange = { customerNameInput = it },
                            label = { Text("Cliente") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else if (selectedCustomer!!.puntosActuales > 0) {
                        OutlinedTextField(
                            value = redeemPointsInput,
                            onValueChange = { redeemPointsInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Canjear puntos (máx ${selectedCustomer!!.puntosActuales})") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Payment Method
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Efectivo", "Yape").forEach { m ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (metodoPago == m) LavandaTarjeta else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (metodoPago == m) VioletaPrimario else MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f).clickable { metodoPago = m },
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PaymentMethodIcon(m, size = 24.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(m, style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                    if (metodoPago == "Efectivo") {
                        OutlinedTextField(
                            value = montoRecibidoInput,
                            onValueChange = { montoRecibidoInput = it },
                            label = { Text("Efectivo recibido (Vuelto: ${BusinessLogic.formatMoney(vuelto)})") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlinedTextField(
                            value = yapeRefInput,
                            onValueChange = { yapeRefInput = it },
                            label = { Text("N° Operación Yape") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("IGV (18%)", style = MaterialTheme.typography.bodySmall)
                        Text(BusinessLogic.formatMoney(totals.igv), style = MonoCodeStyle)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TOTAL", style = MaterialTheme.typography.titleLarge)
                        Text(BusinessLogic.formatMoney(totals.total), style = MaterialTheme.typography.headlineSmall.merge(TabularMoneyStyle), color = VioletaPrimario)
                    }

                    Button(
                        onClick = {
                            viewModel.recordPosSale(
                                items = lineItems,
                                customer = selectedCustomer,
                                customerName = customerNameInput,
                                metodoPago = metodoPago,
                                referenciaPago = yapeRefInput,
                                subtotal = totals.subtotal,
                                descuentoTotal = totalPromoDiscount,
                                descuentoPuntos = ptsDiscount,
                                puntosGanados = earnedPts,
                                puntosCanjeados = ptsToRedeem,
                                igv = totals.igv,
                                total = totals.total,
                                montoRecibido = if (metodoPago == "Efectivo") recibido else totals.total,
                                vuelto = vuelto,
                                onClearCart = {
                                    posCart.clear()
                                    montoRecibidoInput = ""
                                    yapeRefInput = ""
                                    redeemPointsInput = "0"
                                },
                            )
                        },
                        enabled = !state.isBusy && lineItems.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pos_confirm_sale_btn"),
                    ) {
                        Text("CONFIRMAR VENTA")
                    }
                }
            }
        }

        if (isWide) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                catalogPane(Modifier.weight(1.35f).fillMaxHeight())
                ticketPane(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth()) {
                catalogPane(Modifier.weight(1f).fillMaxWidth())
                ticketPane(Modifier.fillMaxWidth().height(320.dp))
            }
        }
    }
}
