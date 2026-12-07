package com.example.ui.screens.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogDefaults
import com.example.data.model.ClientAddress
import com.example.data.model.ClientTab
import com.example.data.model.OrderLineItem
import com.example.data.model.OrderRecord
import com.example.domain.BusinessLogic
import com.example.ui.components.PaymentMethodIcon
import com.example.ui.components.ProductStoreCard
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
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MoradoYape
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.StorefrontActions
import com.example.util.ExportAndTicketUtils
import java.util.UUID

@Composable
internal fun GuestSignInPromptCard(
    title: String,
    subtitle: String,
    onSignIn: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = LavandaTarjeta,
            border = BorderStroke(1.dp, BordeFuerte),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = VioletaPrimario)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onSignIn,
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Iniciar sesión con Google")
                }
            }
        }
    }
}

// 7. CARRITO
@Composable
fun ClientCartView(state: MariaJoseUiState, actions: StorefrontActions) {
    val isFrequent = state.currentCustomerLoyalty?.esClienteFrecuente ?: false
    var netSum = 0.0
    var promoSaved = 0.0
    val pricedLines = state.cart.map { item ->
        val disc = BusinessLogic.computeLineDiscount(item.precioVenta, item.cantidad, item.categoria, item.productoId, state.promotions, isFrequent)
        netSum += disc.netSubtotal
        promoSaved += disc.discountAmount
        item to disc
    }
    val totals = BusinessLogic.computeTotalsWithIgv(netSum, 0.0, state.storeConfig.tasaIgv, state.storeConfig.preciosIncluyenIgv)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        SectionHeaderRow(
            title = "Tu Carrito (${state.cart.sumOf { it.cantidad }})",
            subtitle = if (state.isGuest) "Sesión de visitante · Inicia sesión al confirmar" else "Sincronizado con tu cuenta",
            actionLabel = if (state.cart.isNotEmpty()) "Vaciar" else null,
            onAction = { actions.clearCart() },
        )
        Spacer(Modifier.height(12.dp))
        if (state.cart.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LavandaTarjeta,
                border = BorderStroke(1.dp, BordeFuerte),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Tu carrito está vacío", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { actions.openClientTab(ClientTab.CATALOGO) },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                    ) {
                        Text("Explorar Catálogo")
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(pricedLines, key = { "${it.first.productoId}_${it.first.colorSeleccionado}" }) { (item, disc) ->
                    val prod = state.productsById[item.productoId]
                    val imgUrl = prod?.imageForColor(item.colorSeleccionado).orEmpty()
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            ProductThumb(
                                productName = item.nombreProducto,
                                category = item.categoria,
                                size = 56.dp,
                                imageUrl = imgUrl,
                                pendienteImagen = prod?.pendienteImagen == true && imgUrl.isBlank(),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.nombreProducto, style = MaterialTheme.typography.titleSmall)
                                if (item.colorSeleccionado.isNotBlank()) {
                                    Text("Color: ${item.colorSeleccionado}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(BusinessLogic.formatMoney(disc.netSubtotal), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle), color = VioletaPrimario)
                                if (disc.discountAmount > 0.0) {
                                    Text("Promo: -${BusinessLogic.formatMoney(disc.discountAmount)}", style = MaterialTheme.typography.labelSmall, color = EsmeraldaExito)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { actions.updateCartQty(item, -1) }) { Icon(Icons.Default.Remove, contentDescription = "Restar") }
                                Text("${item.cantidad}", style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle))
                                IconButton(onClick = { actions.updateCartQty(item, 1) }) { Icon(Icons.Default.Add, contentDescription = "Sumar") }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LavandaTarjeta,
                border = BorderStroke(1.dp, BordeFuerte),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal (sin IGV)", style = MaterialTheme.typography.bodySmall)
                        Text(BusinessLogic.formatMoney(totals.subtotal), style = MonoCodeStyle)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("IGV (18%)", style = MaterialTheme.typography.bodySmall)
                        Text(BusinessLogic.formatMoney(totals.igv), style = MonoCodeStyle)
                    }
                    if (promoSaved > 0.0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ahorro Promociones", style = MaterialTheme.typography.bodySmall, color = EsmeraldaExito)
                            Text("-${BusinessLogic.formatMoney(promoSaved)}", style = MonoCodeStyle, color = EsmeraldaExito)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TOTAL ESTIMADO", style = MaterialTheme.typography.titleMedium)
                        Text(BusinessLogic.formatMoney(totals.total), style = MaterialTheme.typography.titleLarge.merge(TabularMoneyStyle), color = VioletaPrimario)
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (state.isGuest) actions.requestSignIn()
                            else actions.openClientTab(ClientTab.PAGO)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("proceed_checkout_btn"),
                    ) {
                        Text(if (state.isGuest) "Iniciar sesión para Pagar" else "Ir a Pagar (4 Pasos)")
                    }
                }
            }
        }
    }
}

// 8. CHECKOUT 4 PASOS
@Composable
fun ClientCheckoutView(state: MariaJoseUiState, actions: StorefrontActions) {
    if (state.isGuest) {
        GuestSignInPromptCard(
            title = "Inicia sesión para finalizar tu compra",
            subtitle = "Tu carrito se conservará mientras confirmas tu cuenta de Google para emitir tu pedido y puntos.",
            onSignIn = { actions.requestSignIn() },
        )
        return
    }

    var step by remember { mutableIntStateOf(1) }
    var nombre by remember { mutableStateOf(state.profile.nombreCliente) }
    var telefono by remember { mutableStateOf(state.profile.telefono) }
    var modalidad by remember { mutableStateOf(if (state.storeConfig.recojoActivo) "Recojo" else "Delivery") }
    val defaultAddr = state.addresses.firstOrNull { it.esPrincipal } ?: state.addresses.firstOrNull()
    var direccionTexto by remember { mutableStateOf(defaultAddr?.let { "${it.direccion} (${it.ciudad})" } ?: "") }
    var metodoPago by remember { mutableStateOf("Efectivo") }
    var yapeOperacion by remember { mutableStateOf("") }
    val operacionUuid = remember { UUID.randomUUID().toString() }

    val isFrequent = state.currentCustomerLoyalty?.esClienteFrecuente ?: false
    var netSum = 0.0
    var promoSaved = 0.0
    val orderLines = state.cart.map { item ->
        val d = BusinessLogic.computeLineDiscount(item.precioVenta, item.cantidad, item.categoria, item.productoId, state.promotions, isFrequent)
        netSum += d.netSubtotal
        promoSaved += d.discountAmount
        OrderLineItem(
            productoId = item.productoId,
            codigoProducto = item.codigoProducto,
            nombre = item.nombreProducto,
            colorSeleccionado = item.colorSeleccionado,
            cantidad = item.cantidad,
            precioReferencia = d.effectiveUnitPrice,
            subtotal = d.netSubtotal,
        )
    }
    val costoEnvio = if (modalidad == "Delivery") state.storeConfig.costoDelivery else 0.0
    val totals = BusinessLogic.computeTotalsWithIgv(netSum + costoEnvio, 0.0, state.storeConfig.tasaIgv, state.storeConfig.preciosIncluyenIgv)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Checkout Seguro — Paso $step de 4", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("1.Datos", "2.Entrega", "3.Pago", "4.Confirm").forEachIndexed { idx, label ->
                FilterChip(
                    selected = step == idx + 1,
                    onClick = { if (idx + 1 <= step) step = idx + 1 },
                    label = { Text(label) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when (step) {
            1 -> {
                OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre Completo") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = telefono, onValueChange = { telefono = it }, label = { Text("Teléfono / WhatsApp") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { if (nombre.isNotBlank()) step = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Continuar a Entrega") }
            }
            2 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.storeConfig.recojoActivo) {
                        FilterChip(selected = modalidad == "Recojo", onClick = { modalidad = "Recojo" }, label = { Text("Recojo en Tienda (Gratis)") })
                    }
                    if (state.storeConfig.deliveryActivo) {
                        FilterChip(
                            selected = modalidad == "Delivery",
                            onClick = { modalidad = "Delivery" },
                            label = { Text("Delivery (+${BusinessLogic.formatMoney(state.storeConfig.costoDelivery)})") },
                        )
                    }
                }
                if (modalidad == "Recojo") {
                    Surface(shape = RoundedCornerShape(14.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Punto de Recojo Oficial", style = MaterialTheme.typography.labelLarge, color = VioletaPrimario)
                            Text(state.storeConfig.direccionTienda, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = direccionTexto,
                        onValueChange = { direccionTexto = it },
                        label = { Text("Dirección de Entrega (${CatalogDefaults.DEFAULT_CITY})") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { step = 1 }, modifier = Modifier.weight(1f)) { Text("Atrás") }
                    Button(
                        onClick = { step = 3 },
                        enabled = modalidad == "Recojo" || direccionTexto.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.weight(1f),
                    ) { Text("Continuar a Pago") }
                }
            }
            3 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Efectivo", "Yape").forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (metodoPago == m) LavandaTarjeta else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, if (metodoPago == m) VioletaPrimario else MaterialTheme.colorScheme.outline),
                            modifier = Modifier.weight(1f),
                            onClick = { metodoPago = m },
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                PaymentMethodIcon(m)
                                Spacer(Modifier.width(8.dp))
                                Text(m, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
                if (metodoPago == "Yape") {
                    Surface(shape = RoundedCornerShape(14.dp), color = MoradoYape.copy(alpha = 0.08f), border = BorderStroke(1.dp, MoradoYape)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Yape a: ${state.storeConfig.yapeNumero} (${state.storeConfig.yapeTitular})", style = MaterialTheme.typography.titleSmall, color = MoradoYape)
                            Text("Monto: ${BusinessLogic.formatMoney(totals.total)}", style = MonoCodeStyle)
                        }
                    }
                    OutlinedTextField(
                        value = yapeOperacion,
                        onValueChange = { yapeOperacion = it },
                        label = { Text("N° de Operación Yape (Obligatorio)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { step = 2 }, modifier = Modifier.weight(1f)) { Text("Atrás") }
                    Button(
                        onClick = { step = 4 },
                        enabled = metodoPago == "Efectivo" || yapeOperacion.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.weight(1f),
                    ) { Text("Revisar y Confirmar") }
                }
            }
            4 -> {
                Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Cliente: $nombre ($telefono)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (modalidad == "Delivery") "Entrega: Delivery · $direccionTexto"
                            else "Entrega: Recojo en tienda · ${state.storeConfig.direccionTienda}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("Pago: $metodoPago ${if (metodoPago == "Yape") "(Op: $yapeOperacion)" else ""}", style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Text("Total Final: ${BusinessLogic.formatMoney(totals.total)}", style = MaterialTheme.typography.headlineSmall.merge(TabularMoneyStyle), color = VioletaPrimario)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { step = 3 }, modifier = Modifier.weight(1f)) { Text("Atrás") }
                    Button(
                        onClick = {
                            actions.submitClientOrder(
                                OrderRecord(
                                    clienteNombre = nombre,
                                    telefonoContacto = telefono,
                                    subtotal = totals.subtotal,
                                    descuento = promoSaved,
                                    igv = totals.igv,
                                    costoEnvio = costoEnvio,
                                    totalEstimado = totals.total,
                                    adelantoRecibido = if (metodoPago == "Yape") totals.total else 0.0,
                                    metodoPago = metodoPago,
                                    pagoValidado = false,
                                    referenciaPago = yapeOperacion,
                                    tipoPedido = "Web",
                                    modalidadEntrega = modalidad,
                                    direccionEntregaTexto = if (modalidad == "Delivery") direccionTexto else state.storeConfig.direccionTienda,
                                    operacionUuid = operacionUuid,
                                    items = orderLines,
                                ),
                                clearCartAfter = true,
                            )
                        },
                        enabled = !state.isBusy && orderLines.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = EsmeraldaExito),
                        modifier = Modifier.weight(1f).testTag("confirm_order_btn"),
                    ) { Text("Confirmar Pedido") }
                }
            }
        }
    }
}

// 9. CONFIRMACIÓN
@Composable
fun ClientOrderConfirmationView(state: MariaJoseUiState, actions: StorefrontActions) {
    val context = LocalContext.current
    val order = state.lastCreatedOrder ?: state.orders.firstOrNull()
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EsmeraldaExito, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(12.dp))
        Text("¡Pedido Confirmado!", style = MaterialTheme.typography.headlineMedium)
        if (order != null) {
            Spacer(Modifier.height(6.dp))
            Text(order.codigoPedido, style = MaterialTheme.typography.headlineSmall.merge(MonoCodeStyle), color = VioletaPrimario)
            Spacer(Modifier.height(8.dp))
            Text("${order.modalidadEntrega} · ${BusinessLogic.formatMoney(order.totalEstimado)}", style = MaterialTheme.typography.titleMedium)
            if (order.metodoPago == "Yape" && !order.pagoValidado) {
                Spacer(Modifier.height(8.dp))
                StatusPill("Validación Yape pendiente en tienda", AmbarFondo, AmbarAlerta)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    ExportAndTicketUtils.openWhatsApp(
                        context,
                        state.storeConfig.whatsappTienda,
                        "Hola María José App, confirmo mi pedido ${order.codigoPedido} por ${BusinessLogic.formatMoney(order.totalEstimado)}.",
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = EsmeraldaExito),
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Enviar por WhatsApp")
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { actions.openClientTab(ClientTab.PEDIDOS) }) {
            Text("Ver Mis Pedidos")
        }
    }
}

// 10. MIS PEDIDOS
@Composable
fun ClientOrdersView(state: MariaJoseUiState, actions: StorefrontActions) {
    if (state.isGuest) {
        GuestSignInPromptCard(
            title = "Tus pedidos y encargos",
            subtitle = "Inicia sesión con Google para consultar el estado de tus compras web y pedidos por encargo.",
            onSignIn = { actions.requestSignIn() },
        )
        return
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow("Mis Pedidos y Compras (${state.orders.size})", "Historial de compras web, tickets y encargos")
        }
        if (state.orders.isEmpty()) {
            item { Text("Aún no tienes pedidos registrados.", style = MaterialTheme.typography.bodyMedium) }
        } else {
            items(state.orders, key = { it.id }) { order ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${order.codigoPedido} (${order.tipoPedido})", style = MaterialTheme.typography.titleMedium.merge(MonoCodeStyle), color = VioletaPrimario)
                            val (bg, fg) = when (order.estado) {
                                "Entregado" -> EsmeraldaFondo to EsmeraldaExito
                                "Cancelado" -> CarmesiFondo to CarmesiError
                                else -> AmbarFondo to AmbarAlerta
                            }
                            StatusPill(order.estado, bg, fg)
                        }
                        Text("${order.items.size} productos · ${order.modalidadEntrega} · ${BusinessLogic.formatMoney(order.totalEstimado)}", style = MaterialTheme.typography.bodyMedium)
                        if (order.numeroVenta.isNotBlank()) {
                            Text("Ticket Venta: ${order.numeroVenta}", style = MonoCodeStyle, color = EsmeraldaExito)
                        }
                        if (order.motivoCancelacion.isNotBlank()) {
                            Text("Motivo cancelación: ${order.motivoCancelacion}", style = MaterialTheme.typography.bodySmall, color = CarmesiError)
                        }
                        order.historial.forEach { h ->
                            Text("• ${h.fechaCambio}: ${h.estadoNuevo} — ${h.comentario}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// 11. FAVORITOS
@Composable
fun ClientFavoritesView(state: MariaJoseUiState, actions: StorefrontActions, isWide: Boolean) {
    val favProducts = state.publicCatalogProducts.filter { state.favorites.contains(it.id) }
    val isFrequent = state.currentCustomerLoyalty?.esClienteFrecuente ?: false
    if (favProducts.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Aún no guardas productos favoritos", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { actions.openClientTab(ClientTab.CATALOGO) }, colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario)) {
                Text("Ir al Catálogo")
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isWide) 4 else 2),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(favProducts, key = { it.id }) { prod ->
                val promo = BusinessLogic.computeLineDiscount(prod.precioVenta, 1, prod.categoria, prod.id, state.promotions, isFrequent)
                ProductStoreCard(
                    product = prod,
                    isFavorite = true,
                    promoDiscount = promo,
                    onOpenDetail = { actions.openProductDetail(prod.id) },
                    onToggleFavorite = { actions.toggleFavorite(prod.id) },
                    onAddToCartOrEncargo = { actions.addToCart(prod) },
                )
            }
        }
    }
}

// 12. DIRECCIONES
@Composable
fun ClientAddressesView(state: MariaJoseUiState, actions: StorefrontActions) {
    if (state.isGuest) {
        GuestSignInPromptCard(
            title = "Mis Direcciones de Entrega",
            subtitle = "Inicia sesión para guardar tus direcciones frecuentes en Trujillo y recibir delivery rápido.",
            onSignIn = { actions.requestSignIn() },
        )
        return
    }

    var showAdd by remember { mutableStateOf(false) }
    if (showAdd) {
        var alias by remember { mutableStateOf("") }
        var dir by remember { mutableStateOf("") }
        var ref by remember { mutableStateOf("") }
        var ciudad by remember { mutableStateOf(CatalogDefaults.DEFAULT_CITY) }
        var principal by remember { mutableStateOf(state.addresses.isEmpty()) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Nueva Dirección") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = alias, onValueChange = { alias = it }, label = { Text("Alias (Casa, Trabajo)") })
                    OutlinedTextField(value = dir, onValueChange = { dir = it }, label = { Text("Dirección Exacta") })
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Referencia") })
                    OutlinedTextField(value = ciudad, onValueChange = { ciudad = it }, label = { Text("Ciudad / Distrito") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = principal, onCheckedChange = { principal = it })
                        Spacer(Modifier.width(8.dp))
                        Text("Marcar como principal")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        actions.saveAddress(
                            ClientAddress(
                                alias = alias.ifBlank { "Casa" },
                                direccion = dir,
                                referencia = ref,
                                ciudad = ciudad.ifBlank { CatalogDefaults.DEFAULT_CITY },
                                esPrincipal = principal,
                            )
                        )
                        showAdd = false
                    },
                    enabled = dir.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancelar") } },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow("Mis Direcciones", "Entregas y delivery", actionLabel = "+ Agregar") { showAdd = true }
        }
        items(state.addresses, key = { it.id }) { addr ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (addr.esPrincipal) VioletaPrimario else MaterialTheme.colorScheme.outline),
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = VioletaPrimario)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(addr.alias, style = MaterialTheme.typography.titleSmall)
                            if (addr.esPrincipal) StatusPill("Principal", EsmeraldaFondo, EsmeraldaExito)
                        }
                        Text("${addr.direccion} · ${addr.ciudad}", style = MaterialTheme.typography.bodySmall)
                        if (addr.referencia.isNotBlank()) Text(addr.referencia, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { actions.deleteAddress(addr.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar dirección", tint = CarmesiError)
                    }
                }
            }
        }
    }
}
