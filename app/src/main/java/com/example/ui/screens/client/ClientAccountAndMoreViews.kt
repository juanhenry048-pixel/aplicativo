package com.example.ui.screens.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogDefaults
import com.example.data.model.ClientTab
import com.example.domain.BusinessLogic
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmbarAlerta
import com.example.ui.theme.AmbarFondo
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.CarmesiError
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.EsmeraldaFondo
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.MjGradients
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.StorefrontActions
import com.example.util.ExportAndTicketUtils

// 13. PUNTOS VIP
@Composable
fun ClientLoyaltyPointsView(state: MariaJoseUiState, actions: StorefrontActions) {
    if (state.isGuest) {
        GuestSignInPromptCard(
            title = "Programa de Puntos VIP",
            subtitle = "Inicia sesión con Google para acumular puntos en cada compra y canjear descuentos.",
            onSignIn = { actions.requestSignIn() },
        )
        return
    }

    val cust = state.currentCustomerLoyalty
    val pts = cust?.puntosActuales ?: 0
    val histPts = cust?.puntosAcumuladosHistorico ?: 0
    val level = BusinessLogic.computeLoyaltyLevel(histPts)
    val valueSoles = BusinessLogic.computePointsRedeemValue(pts, state.storeConfig.solesPorPunto)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MjGradients.LoyaltyVip)
                    .padding(20.dp),
            ) {
                Column {
                    Text("PROGRAMA FIDELIZACIÓN MARÍA JOSÉ", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.85f))
                    Spacer(Modifier.height(6.dp))
                    Text("Nivel $level", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    Spacer(Modifier.height(10.dp))
                    Text("$pts puntos disponibles", style = MaterialTheme.typography.displaySmall.merge(TabularMoneyStyle), color = PureWhite)
                    Text("Equivalente a ${BusinessLogic.formatMoney(valueSoles)} de descuento (S/ 0.20 c/u)", style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.9f))
                    Spacer(Modifier.height(10.dp))
                    val target = if (histPts >= 100) 100 else if (histPts >= 20) 100 else 20
                    LinearProgressIndicator(
                        progress = { (histPts.toFloat() / target.toFloat()).coerceIn(0f, 1f) },
                        color = PureWhite,
                        trackColor = PureWhite.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Histórico: $histPts pts (Frecuente: 20 pts · VIP: 100 pts)", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.85f))
                }
            }
        }
        item {
            SectionHeaderRow("Reglas del Programa", "Ganas 10% en puntos por cada sol de compra")
        }
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• Acumulación: floor(total × ${state.storeConfig.puntosPorSol}) puntos", style = MaterialTheme.typography.bodyMedium)
                    Text("• Canje: S/ ${String.format("%.2f", state.storeConfig.solesPorPunto)} por punto en compras POS", style = MaterialTheme.typography.bodyMedium)
                    Text("• Compras acumuladas: ${BusinessLogic.formatMoney(cust?.comprasTotales ?: 0.0)} (${cust?.cantidadCompras ?: 0} compras)", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// 14. NOTIFICACIONES
@Composable
fun ClientNotificationsView(state: MariaJoseUiState, actions: StorefrontActions) {
    if (state.isGuest) {
        GuestSignInPromptCard(
            title = "Notificaciones de tu Cuenta",
            subtitle = "Inicia sesión para recibir avisos sobre pedidos, promociones y puntos VIP.",
            onSignIn = { actions.requestSignIn() },
        )
        return
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionHeaderRow("Notificaciones", "${state.unreadNotificationsCount} sin leer")
        }
        if (state.notifications.isEmpty()) {
            item { Text("No tienes notificaciones recientes.", style = MaterialTheme.typography.bodyMedium) }
        } else {
            items(state.notifications, key = { it.id }) { notif ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (notif.leida) MaterialTheme.colorScheme.surface else LavandaTarjeta,
                    border = BorderStroke(1.dp, if (notif.leida) MaterialTheme.colorScheme.outline else VioletaPrimario),
                    modifier = Modifier.clickable { if (!notif.leida) actions.markNotificationRead(notif.id) },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(notif.titulo, style = MaterialTheme.typography.titleSmall)
                            StatusPill(
                                label = if (notif.leida) "Leída" else "Nueva",
                                containerColor = if (notif.leida) EsmeraldaFondo else AmbarFondo,
                                textColor = if (notif.leida) EsmeraldaExito else AmbarAlerta,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(notif.mensaje, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// 15. PERFIL (Edición DNI único)
@Composable
fun ClientProfileView(state: MariaJoseUiState, actions: StorefrontActions) {
    if (state.isGuest) {
        GuestSignInPromptCard(
            title = "Mi Perfil de Cliente",
            subtitle = "Inicia sesión con Google para configurar tus datos, DNI y ciudad en Trujillo.",
            onSignIn = { actions.requestSignIn() },
        )
        return
    }

    var nombre by remember(state.profile) { mutableStateOf(state.profile.nombreCliente) }
    var dni by remember(state.profile) { mutableStateOf(state.profile.numeroDocumento) }
    var telefono by remember(state.profile) { mutableStateOf(state.profile.telefono) }
    var ciudad by remember(state.profile) { mutableStateOf(state.profile.ciudad.ifBlank { CatalogDefaults.DEFAULT_CITY }) }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeaderRow("Mi Perfil", state.profile.correo)
        OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre Completo") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = dni, onValueChange = { dni = it.filter { ch -> ch.isDigit() }.take(11) }, label = { Text("DNI / Documento (único)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = telefono, onValueChange = { telefono = it }, label = { Text("Teléfono") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = ciudad, onValueChange = { ciudad = it }, label = { Text("Ciudad") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                actions.saveProfile(
                    state.profile.copy(
                        nombreCliente = nombre,
                        numeroDocumento = dni,
                        telefono = telefono,
                        ciudad = ciudad.ifBlank { CatalogDefaults.DEFAULT_CITY },
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Guardar Cambios")
        }
    }
}

// 16. MÁS OPCIONES (10 Sub-vistas / controles completos)
@Composable
fun ClientMoreOptionsView(
    state: MariaJoseUiState,
    actions: StorefrontActions,
    onSignOut: () -> Unit,
    onSwitchPortal: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val prefs = state.preferences
    var supportMotive by remember { mutableStateOf(CatalogDefaults.supportMotives.first()) }
    var supportDetail by remember { mutableStateOf("") }
    var deleteReason by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeaderRow("Más Opciones y Preferencias", "Cuenta, Apariencia, Privacidad y Soporte")

        if (state.isGuest) {
            Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cuenta de Visitante", style = MaterialTheme.typography.titleSmall, color = VioletaPrimario)
                    Text("Inicia sesión con Google para sincronizar pedidos, puntos VIP, direcciones y favoritos.", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { actions.requestSignIn() },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Iniciar sesión con Google")
                    }
                }
            }
        }

        // Quick links to Account Sub-Views
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(8.dp)) {
                MoreNavRow("Mi Perfil y DNI", Icons.Default.Person) { actions.openClientTab(ClientTab.PERFIL) }
                MoreNavRow("Mis Pedidos", Icons.Default.ShoppingBag) { actions.openClientTab(ClientTab.PEDIDOS) }
                MoreNavRow("Favoritos (${state.favorites.size})", Icons.Default.Favorite) { actions.openClientTab(ClientTab.FAVORITOS) }
                MoreNavRow("Direcciones (${state.addresses.size})", Icons.Default.LocationOn) { actions.openClientTab(ClientTab.DIRECCIONES) }
                MoreNavRow("Mis Puntos VIP", Icons.Default.Stars) { actions.openClientTab(ClientTab.PUNTOS) }
                MoreNavRow("Notificaciones (${state.unreadNotificationsCount})", Icons.Default.Notifications) { actions.openClientTab(ClientTab.NOTIFICACIONES) }
            }
        }

        // Sub-vistas 1..4: Apariencia, Tamaño texto, Legibilidad, Vista compacta, Dispositivo
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1. Apariencia Visual (Claro / Oscuro #0F172A / Sistema)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Claro", "Oscuro", "Sistema").forEach { mode ->
                        FilterChip(
                            selected = prefs.apariencia == mode,
                            onClick = { actions.savePreferences(prefs.copy(apariencia = mode)) },
                            label = { Text(mode) },
                        )
                    }
                }
                Text("2. Tamaño de Texto", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Normal", "Grande", "Extra Grande").forEach { sz ->
                        FilterChip(
                            selected = prefs.tamanoTexto == sz,
                            onClick = { actions.savePreferences(prefs.copy(tamanoTexto = sz)) },
                            label = { Text(sz) },
                        )
                    }
                }
                PrefSwitchRow("3. Mejorar Legibilidad (contraste/peso)", prefs.mejorarLegibilidad) {
                    actions.savePreferences(prefs.copy(mejorarLegibilidad = it))
                }
                PrefSwitchRow("4. Vista Compacta en Catálogo", prefs.vistaCompacta) {
                    actions.savePreferences(prefs.copy(vistaCompacta = it))
                }
                PrefSwitchRow("5. Respetar preferencias del dispositivo", prefs.respetarPreferenciasDispositivo) {
                    actions.savePreferences(prefs.copy(respetarPreferenciasDispositivo = it))
                }
            }
        }

        if (!state.isGuest) {
            // Sub-vistas 6..10: 5 Notification switches
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("6. Preferencias de Notificaciones (5 Canales)", style = MaterialTheme.typography.titleSmall)
                    PrefSwitchRow("Estado de Pedidos", prefs.notifPedidos) { actions.savePreferences(prefs.copy(notifPedidos = it)) }
                    PrefSwitchRow("Ofertas y Campañas", prefs.notifOfertas) { actions.savePreferences(prefs.copy(notifOfertas = it)) }
                    PrefSwitchRow("Reposición de Stock", prefs.notifStock) { actions.savePreferences(prefs.copy(notifStock = it)) }
                    PrefSwitchRow("Puntos y Nivel VIP", prefs.notifPuntos) { actions.savePreferences(prefs.copy(notifPuntos = it)) }
                    PrefSwitchRow("Respuestas de Soporte", prefs.notifSoporte) { actions.savePreferences(prefs.copy(notifSoporte = it)) }
                }
            }

            // Privacidad y Solicitud de Baja
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("7. Privacidad y Retención Tributaria", style = MaterialTheme.typography.titleSmall)
                    PrefSwitchRow("Acepto comunicaciones comerciales", prefs.aceptaComunicaciones) {
                        actions.savePreferences(prefs.copy(aceptaComunicaciones = it))
                    }
                    if (prefs.solicitudEliminacionPendiente) {
                        StatusPill("Solicitud de baja en revisión (conservando registros tributarios)", AmbarFondo, AmbarAlerta)
                    } else {
                        OutlinedTextField(
                            value = deleteReason,
                            onValueChange = { deleteReason = it },
                            label = { Text("Motivo de solicitud de baja de cuenta") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            onClick = {
                                actions.savePreferences(
                                    prefs.copy(
                                        solicitudEliminacionPendiente = true,
                                        solicitudEliminacionMotivo = deleteReason.ifBlank { "Solicitud del titular" },
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Solicitar Baja de Cuenta", color = CarmesiError)
                        }
                    }
                }
            }
        }

        // Soporte SOP-XXX + WhatsApp
        Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = VioletaPrimario)
                    Spacer(Modifier.width(8.dp))
                    Text("8. Soporte al Cliente y Dirección Tienda", style = MaterialTheme.typography.titleSmall)
                }
                Text(state.storeConfig.direccionTienda, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CatalogDefaults.supportMotives.take(3).forEach { m ->
                        FilterChip(selected = supportMotive == m, onClick = { supportMotive = m }, label = { Text(m.take(18)) })
                    }
                }
                OutlinedTextField(
                    value = supportDetail,
                    onValueChange = { supportDetail = it },
                    label = { Text("Describe tu consulta o incidente") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (state.isGuest) {
                                actions.requestSignIn()
                            } else {
                                actions.createSupportTicket(supportMotive, supportDetail, state.profile.telefono, state.profile.correo)
                                supportDetail = ""
                            }
                        },
                        enabled = state.isGuest || supportDetail.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.weight(1f),
                    ) { Text(if (state.isGuest) "Iniciar sesión" else "Enviar Ticket") }
                    OutlinedButton(
                        onClick = {
                            ExportAndTicketUtils.openWhatsApp(context, state.storeConfig.whatsappTienda, "Hola María José App, necesito soporte sobre: $supportMotive")
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("WhatsApp") }
                }
                if (state.supportTickets.isNotEmpty()) {
                    HorizontalDivider()
                    state.supportTickets.take(3).forEach { tk ->
                        Text("${tk.codigoTicket} (${tk.estado}): ${tk.motivo}", style = MonoCodeStyle)
                    }
                }
            }
        }

        if (onSwitchPortal != null) {
            OutlinedButton(
                onClick = onSwitchPortal,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("client_more_switch_portal_btn"),
            ) {
                Text("Cambiar Perfil (Administrador / Trabajador / Cliente)", color = VioletaPrimario)
            }
        }

        if (!state.isGuest) {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("client_sign_out_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = CarmesiError)
                Spacer(Modifier.width(8.dp))
                Text("Cerrar Sesión", color = CarmesiError)
            }
        }
    }
}

@Composable
private fun MoreNavRow(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = VioletaPrimario)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PrefSwitchRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
