package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.auth.AuthGateResult
import com.example.auth.StaffCredentialStore
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.data.model.CatalogDefaults
import com.example.data.model.StaffUserEntry
import com.example.data.model.WorkerPermissions
import com.example.domain.BusinessLogic
import com.example.ui.components.MjLogoBadge
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.CarmesiError
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.EsmeraldaFondo
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.MagentaMarca
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.RosaPastel
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.MariaJoseViewModel

// =====================================================================
// MODULE 15: AUDITORÍA INMUTABLE
// =====================================================================
@Composable
fun AdminAuditScreen(state: MariaJoseUiState) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(state.auditLogs, filter) {
        val q = filter.trim().lowercase()
        if (q.isEmpty()) state.auditLogs
        else state.auditLogs.filter {
            it.accion.lowercase().contains(q) || it.detalle.lowercase().contains(q) || it.usuarioNombre.lowercase().contains(q)
        }
    }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow("Bitácora de Auditoría Inmutable", "${state.auditLogs.size} eventos registrados")
        OutlinedTextField(value = filter, onValueChange = { filter = it }, label = { Text("Filtrar por acción, usuario o detalle") }, modifier = Modifier.fillMaxWidth())
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.id }) { log ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.accion, style = MonoCodeStyle, color = VioletaPrimario)
                            Text(BusinessLogic.formatLimaDateTime(log.createdAt?.toDate()?.time ?: System.currentTimeMillis()), style = MaterialTheme.typography.labelSmall)
                        }
                        Text("${log.usuarioNombre} · ${log.entidadAfectada}", style = MaterialTheme.typography.bodySmall)
                        Text(log.detalle, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

// =====================================================================
// MODULE 16: USUARIOS Y ROLES (Admin-Only)
// =====================================================================
@Composable
fun AdminUsersRbacScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val context = LocalContext.current
    val credentialStore = remember(context) { StaffCredentialStore(context) }

    var adminUsernameSaved by remember { mutableStateOf(credentialStore.getAdminUsername().orEmpty()) }
    var currentAdminUser by remember { mutableStateOf(adminUsernameSaved) }
    var currentAdminPass by remember { mutableStateOf("") }
    var newAdminUser by remember { mutableStateOf(adminUsernameSaved) }
    var newAdminPass by remember { mutableStateOf("") }
    var confirmAdminPass by remember { mutableStateOf("") }
    var showAdminPass by remember { mutableStateOf(false) }

    var workerUsername by remember { mutableStateOf("") }
    var workerFullName by remember { mutableStateOf("") }
    var workerPassword by remember { mutableStateOf("") }
    var newWorkerPermissions by remember { mutableStateOf(WorkerPermissions.defaultWorker()) }
    var showWorkerPass by remember { mutableStateOf(false) }
    var workerList by remember { mutableStateOf(credentialStore.listWorkers()) }

    var correo by remember { mutableStateOf("") }
    var nombre by remember { mutableStateOf("") }
    var rol by remember { mutableStateOf("TRABAJADOR") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow("Usuarios, Seguridad y Permisos", "Accesos por Usuario/Contraseña + RBAC en nube")
        }

        // 1. Admin credentials update / setup card
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, BordeFuerte)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Clave de Acceso · ADMINISTRADOR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = VioletaPrimario)
                        StatusPill(
                            if (adminUsernameSaved.isNotBlank()) "@$adminUsernameSaved" else "Sin configurar",
                            LavandaTarjeta,
                            VioletaPrimario,
                        )
                    }
                    if (adminUsernameSaved.isNotBlank()) {
                        OutlinedTextField(
                            value = currentAdminUser,
                            onValueChange = { currentAdminUser = it },
                            label = { Text("Usuario actual") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("rbac_admin_current_user"),
                        )
                        OutlinedTextField(
                            value = currentAdminPass,
                            onValueChange = { currentAdminPass = it },
                            label = { Text("Contraseña actual") },
                            singleLine = true,
                            visualTransformation = if (showAdminPass) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth().testTag("rbac_admin_current_pass"),
                        )
                        HorizontalDivider()
                    }
                    OutlinedTextField(
                        value = newAdminUser,
                        onValueChange = { newAdminUser = it },
                        label = { Text("Nuevo usuario Administrador") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rbac_admin_new_user"),
                    )
                    OutlinedTextField(
                        value = newAdminPass,
                        onValueChange = { newAdminPass = it },
                        label = { Text("Nueva contraseña (mín. 6 caracteres)") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showAdminPass = !showAdminPass }) {
                                Icon(
                                    imageVector = if (showAdminPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showAdminPass) "Ocultar" else "Mostrar",
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (showAdminPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("rbac_admin_new_pass"),
                    )
                    OutlinedTextField(
                        value = confirmAdminPass,
                        onValueChange = { confirmAdminPass = it },
                        label = { Text("Confirmar nueva contraseña") },
                        singleLine = true,
                        visualTransformation = if (showAdminPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("rbac_admin_confirm_pass"),
                    )
                    Button(
                        onClick = {
                            if (newAdminPass != confirmAdminPass) {
                                viewModel.postMessage("Las contraseñas nuevas de Administrador no coinciden.")
                                return@Button
                            }
                            val res = if (adminUsernameSaved.isBlank()) {
                                credentialStore.setupFirstAdmin(newAdminUser, newAdminPass)
                            } else {
                                credentialStore.updateAdminCredential(currentAdminUser, currentAdminPass, newAdminUser, newAdminPass)
                            }
                            when (res) {
                                is AuthGateResult.Success -> {
                                    adminUsernameSaved = res.username
                                    currentAdminUser = res.username
                                    currentAdminPass = ""
                                    newAdminPass = ""
                                    confirmAdminPass = ""
                                    viewModel.postMessage("Credenciales de Administrador actualizadas (@${res.username}).")
                                }
                                is AuthGateResult.Failure -> viewModel.postMessage(res.message)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("rbac_save_admin_cred_btn"),
                    ) {
                        Text(if (adminUsernameSaved.isBlank()) "Crear Acceso Administrador" else "Actualizar Acceso Administrador")
                    }
                }
            }
        }

        // 2. Worker credentials creation & list card
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = RosaPastel.copy(alpha = 0.45f), border = BorderStroke(1.dp, BordeFuerte)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Accesos de TRABAJADOR (Usuario y Contraseña)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MagentaMarca)
                    Text("Cada trabajador ingresa con su propio usuario y contraseña en la pantalla inicial.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = workerFullName,
                        onValueChange = { workerFullName = it },
                        label = { Text("Nombre del Trabajador") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rbac_worker_name_input"),
                    )
                    OutlinedTextField(
                        value = workerUsername,
                        onValueChange = { workerUsername = it },
                        label = { Text("Usuario (sin espacios, mín. 3)") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rbac_worker_user_input"),
                    )
                    OutlinedTextField(
                        value = workerPassword,
                        onValueChange = { workerPassword = it },
                        label = { Text("Contraseña Trabajador (mín. 6 caracteres)") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showWorkerPass = !showWorkerPass }) {
                                Icon(
                                    imageVector = if (showWorkerPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showWorkerPass) "Ocultar" else "Mostrar",
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (showWorkerPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("rbac_worker_pass_input"),
                    )
                    Text("Permisos operativos autorizados para este trabajador:", style = MaterialTheme.typography.labelLarge, color = MagentaMarca)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = newWorkerPermissions.canRegisterGoodsReceipt,
                            onClick = { newWorkerPermissions = newWorkerPermissions.copy(canRegisterGoodsReceipt = !newWorkerPermissions.canRegisterGoodsReceipt) },
                            label = { Text("Ingreso mercadería") },
                        )
                        FilterChip(
                            selected = newWorkerPermissions.canCreateProducts,
                            onClick = { newWorkerPermissions = newWorkerPermissions.copy(canCreateProducts = !newWorkerPermissions.canCreateProducts) },
                            label = { Text("Agregar productos") },
                        )
                        FilterChip(
                            selected = newWorkerPermissions.canEditProducts,
                            onClick = { newWorkerPermissions = newWorkerPermissions.copy(canEditProducts = !newWorkerPermissions.canEditProducts) },
                            label = { Text("Editar productos") },
                        )
                        FilterChip(
                            selected = newWorkerPermissions.canAdjustStock,
                            onClick = { newWorkerPermissions = newWorkerPermissions.copy(canAdjustStock = !newWorkerPermissions.canAdjustStock) },
                            label = { Text("Ajustar stock") },
                        )
                        FilterChip(
                            selected = newWorkerPermissions.canManageCash,
                            onClick = { newWorkerPermissions = newWorkerPermissions.copy(canManageCash = !newWorkerPermissions.canManageCash) },
                            label = { Text("Control de caja") },
                        )
                        FilterChip(
                            selected = newWorkerPermissions.canProcessReturns,
                            onClick = { newWorkerPermissions = newWorkerPermissions.copy(canProcessReturns = !newWorkerPermissions.canProcessReturns) },
                            label = { Text("Devoluciones") },
                        )
                        FilterChip(
                            selected = newWorkerPermissions.canManageSuppliers,
                            onClick = { newWorkerPermissions = newWorkerPermissions.copy(canManageSuppliers = !newWorkerPermissions.canManageSuppliers) },
                            label = { Text("Proveedores") },
                        )
                    }
                    Button(
                        onClick = {
                            when (
                                val res = credentialStore.upsertWorkerCredential(
                                    username = workerUsername,
                                    displayName = workerFullName,
                                    password = workerPassword,
                                    active = true,
                                    permissions = newWorkerPermissions,
                                )
                            ) {
                                is AuthGateResult.Success -> {
                                    workerList = credentialStore.listWorkers()
                                    workerUsername = ""
                                    workerFullName = ""
                                    workerPassword = ""
                                    newWorkerPermissions = WorkerPermissions.defaultWorker()
                                    viewModel.postMessage("Acceso de Trabajador guardado (@${res.username}).")
                                }
                                is AuthGateResult.Failure -> viewModel.postMessage(res.message)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MagentaMarca),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("rbac_save_worker_cred_btn"),
                    ) {
                        Text("Crear / Actualizar Acceso Trabajador")
                    }
                }
            }
        }

        items(workerList, key = { it.id }) { worker ->
            val p = worker.permissions
            fun togglePerm(updated: WorkerPermissions) {
                credentialStore.updateWorkerPermissions(worker.id, updated)
                workerList = credentialStore.listWorkers()
                viewModel.postMessage("Permisos de @${worker.username} actualizados.")
            }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(worker.displayName, style = MaterialTheme.typography.titleSmall)
                            Text("@${worker.username} · POS y Pedidos base activos", style = MonoCodeStyle, color = MagentaMarca)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Switch(
                                checked = worker.active,
                                onCheckedChange = { checked ->
                                    credentialStore.setWorkerActive(worker.id, checked)
                                    workerList = credentialStore.listWorkers()
                                },
                            )
                            IconButton(
                                onClick = {
                                    credentialStore.deleteWorker(worker.id)
                                    workerList = credentialStore.listWorkers()
                                    viewModel.postMessage("Acceso @${worker.username} eliminado.")
                                },
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Eliminar acceso", tint = CarmesiError)
                            }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = p.canRegisterGoodsReceipt,
                            onClick = { togglePerm(p.copy(canRegisterGoodsReceipt = !p.canRegisterGoodsReceipt)) },
                            label = { Text("Ingreso mercadería") },
                        )
                        FilterChip(
                            selected = p.canCreateProducts,
                            onClick = { togglePerm(p.copy(canCreateProducts = !p.canCreateProducts)) },
                            label = { Text("Agregar productos") },
                        )
                        FilterChip(
                            selected = p.canEditProducts,
                            onClick = { togglePerm(p.copy(canEditProducts = !p.canEditProducts)) },
                            label = { Text("Editar productos") },
                        )
                        FilterChip(
                            selected = p.canAdjustStock,
                            onClick = { togglePerm(p.copy(canAdjustStock = !p.canAdjustStock)) },
                            label = { Text("Ajustar stock") },
                        )
                        FilterChip(
                            selected = p.canManageCash,
                            onClick = { togglePerm(p.copy(canManageCash = !p.canManageCash)) },
                            label = { Text("Caja") },
                        )
                        FilterChip(
                            selected = p.canProcessReturns,
                            onClick = { togglePerm(p.copy(canProcessReturns = !p.canProcessReturns)) },
                            label = { Text("Devoluciones") },
                        )
                        FilterChip(
                            selected = p.canManageSuppliers,
                            onClick = { togglePerm(p.copy(canManageSuppliers = !p.canManageSuppliers)) },
                            label = { Text("Proveedores") },
                        )
                    }
                }
            }
        }

        // 3. Google Email RBAC list (cloud profile)
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Correos Google Autorizados (Nube · ${CatalogDefaults.OWNER_ADMIN_EMAIL})", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = correo, onValueChange = { correo = it }, label = { Text("Correo Google") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre Completo") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppRole.entries.forEach { r ->
                            FilterChip(selected = rol == r.name, onClick = { rol = r.name }, label = { Text(r.label) })
                        }
                    }
                    Button(
                        onClick = {
                            if (correo.contains("@")) {
                                val next = state.staffUsers.filterNot { it.correo.equals(correo.trim(), true) } +
                                    StaffUserEntry(correo.trim(), nombre.ifBlank { correo.substringBefore("@") }, rol, "Activo")
                                viewModel.saveStaffUsers(next)
                                correo = ""; nombre = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Guardar Usuario RBAC") }
                }
            }
        }
        items(state.staffUsers) { u ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(u.nombre, style = MaterialTheme.typography.titleSmall)
                        Text(u.correo, style = MonoCodeStyle)
                    }
                    StatusPill(u.rol, LavandaTarjeta, VioletaPrimario)
                }
            }
        }
    }
}

// =====================================================================
// MODULE 17: CONFIGURACIÓN GLOBAL (Admin-Only)
// =====================================================================
@Composable
fun AdminSettingsScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val cfg = state.storeConfig
    var nombreComercial by remember(cfg) { mutableStateOf(cfg.nombreComercial) }
    var ruc by remember(cfg) { mutableStateOf(cfg.rucTienda) }
    var direccion by remember(cfg) { mutableStateOf(cfg.direccionTienda) }
    var yapeNum by remember(cfg) { mutableStateOf(cfg.yapeNumero) }
    var yapeTit by remember(cfg) { mutableStateOf(cfg.yapeTitular) }
    var deliveryCost by remember(cfg) { mutableStateOf(cfg.costoDelivery.toString()) }
    var bannerActivo by remember(cfg) { mutableStateOf(cfg.bannerActivo) }
    var bannerTitulo by remember(cfg) { mutableStateOf(cfg.bannerTitulo) }
    var bannerSub by remember(cfg) { mutableStateOf(cfg.bannerSubtitulo) }
    var bannerIni by remember(cfg) { mutableStateOf(cfg.bannerFechaInicio) }
    var bannerFin by remember(cfg) { mutableStateOf(cfg.bannerFechaFin) }
    var incIgv by remember(cfg) { mutableStateOf(cfg.preciosIncluyenIgv) }
    var reqCaja by remember(cfg) { mutableStateOf(cfg.requiereCajaAbierta) }
    var delivActivo by remember(cfg) { mutableStateOf(cfg.deliveryActivo) }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeaderRow("Configuración Global de Tienda", "Parámetros IGV 18%, Yape, Banner y Delivery")
        OutlinedTextField(value = nombreComercial, onValueChange = { nombreComercial = it }, label = { Text("Razón Comercial") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = ruc, onValueChange = { ruc = it }, label = { Text("RUC") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = deliveryCost, onValueChange = { deliveryCost = it }, label = { Text("Costo Delivery S/") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = direccion, onValueChange = { direccion = it }, label = { Text("Dirección Tienda") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = yapeNum, onValueChange = { yapeNum = it }, label = { Text("Número Yape") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = yapeTit, onValueChange = { yapeTit = it }, label = { Text("Titular Yape") }, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Precios ya incluyen IGV (18%)")
            Switch(checked = incIgv, onCheckedChange = { incIgv = it })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Exigir caja abierta para cobrar en POS")
            Switch(checked = reqCaja, onCheckedChange = { reqCaja = it })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Delivery habilitado en Tienda Virtual")
            Switch(checked = delivActivo, onCheckedChange = { delivActivo = it })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Banner Promocional Programable Activo")
            Switch(checked = bannerActivo, onCheckedChange = { bannerActivo = it })
        }
        OutlinedTextField(value = bannerTitulo, onValueChange = { bannerTitulo = it }, label = { Text("Título Banner") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = bannerSub, onValueChange = { bannerSub = it }, label = { Text("Subtítulo Banner") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = bannerIni, onValueChange = { bannerIni = it }, label = { Text("Inicio (YYYY-MM-DD)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = bannerFin, onValueChange = { bannerFin = it }, label = { Text("Fin (YYYY-MM-DD)") }, modifier = Modifier.weight(1f))
        }

        Button(
            onClick = {
                viewModel.saveStoreConfig(
                    cfg.copy(
                        nombreComercial = nombreComercial,
                        rucTienda = ruc,
                        direccionTienda = direccion,
                        yapeNumero = yapeNum,
                        yapeTitular = yapeTit,
                        costoDelivery = deliveryCost.toDoubleOrNull() ?: cfg.costoDelivery,
                        preciosIncluyenIgv = incIgv,
                        requiereCajaAbierta = reqCaja,
                        deliveryActivo = delivActivo,
                        bannerActivo = bannerActivo,
                        bannerTitulo = bannerTitulo,
                        bannerSubtitulo = bannerSub,
                        bannerFechaInicio = bannerIni,
                        bannerFechaFin = bannerFin,
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Guardar Configuración") }
    }
}

// =====================================================================
// MODULE 18: BACKUPS JSON SHA-256 (Admin-Only)
// =====================================================================
@Composable
fun AdminBackupsScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val context = LocalContext.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow("Copias de Seguridad SHA-256", "Respaldo íntegro de catálogo, ventas, clientes y caja")
        }
        item {
            Button(
                onClick = { viewModel.exportBackupJson(context) },
                colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Generar y Compartir Backup JSON SHA-256") }
        }
        items(state.backupsHistory) { b ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(b.nombreArchivo, style = MaterialTheme.typography.titleSmall)
                        StatusPill(b.estado, EsmeraldaFondo, EsmeraldaExito)
                    }
                    Text("${b.fechaGeneracion} · ${b.tamanoBytes} bytes", style = MaterialTheme.typography.bodySmall)
                    Text("SHA-256: ${b.hashSha256}", style = MonoCodeStyle)
                }
            }
        }
    }
}

// =====================================================================
// MODULE 19: ACERCA DE
// =====================================================================
@Composable
fun AdminAboutScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MjLogoBadge(size = 84.dp)
        Text("MARÍA JOSÉ APP", style = MaterialTheme.typography.headlineMedium, color = VioletaPrimario)
        Text("Librería y Bazar María José · Versión ${CatalogDefaults.APP_VERSION}", style = MaterialTheme.typography.titleSmall)
        Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("• Dirección Oficial: ${state.storeConfig.direccionTienda}", style = MaterialTheme.typography.bodyMedium)
                Text("• Zona Horaria Oficial: America/Lima (UTC-5)", style = MaterialTheme.typography.bodyMedium)
                Text("• Moneda: Soles Peruanos PEN (S/) · IGV 18%", style = MaterialTheme.typography.bodyMedium)
                Text("• Alcance: Control comercial interno (tickets 58mm/80mm)", style = MaterialTheme.typography.bodyMedium)
                Text("• Módulos Admin: 19+ · Vistas Tienda: 16 · Reportes Excel: 15", style = MaterialTheme.typography.bodyMedium)
                Text("• Rol Activo: ${state.effectiveRole.label}", style = MonoCodeStyle, color = VioletaPrimario)
            }
        }
        if (state.effectiveRole == AppRole.ADMINISTRADOR) {
            OutlinedButton(onClick = { viewModel.switchShell(AppShellMode.CLIENT_STOREFRONT) }) {
                Text("Ir a Tienda Virtual")
            }
        }
    }
}
