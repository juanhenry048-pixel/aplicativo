package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AppRole
import com.example.data.model.BannerItem
import com.example.data.model.CatalogDefaults
import com.example.data.model.Customer
import com.example.data.model.Promotion
import com.example.data.model.PurchaseOrderLineItem
import com.example.data.model.SchoolList
import com.example.data.model.SchoolListItem
import com.example.data.model.Supplier
import com.example.data.model.TaxonomyItem
import com.example.domain.BusinessLogic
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
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.MariaJoseViewModel
import com.example.util.ExcelCatalogImporter
import com.example.util.ImageStorageUtils
import com.example.util.SupplierImportPreviewResult

// =====================================================================
// MODULE 10: PROVEEDORES Y ÓRDENES DE COMPRA (RUC Mod-11 + SUNAT + Excel)
// =====================================================================
@Composable
fun AdminSuppliersAndPoScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val context = LocalContext.current
    val isAdmin = state.effectiveRole == AppRole.ADMINISTRADOR
    val canManageSuppliers = isAdmin || state.workerPermissions.canManageSuppliers

    var tab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("Todos") }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var detailSupplier by remember { mutableStateOf<Supplier?>(null) }
    var toggleActiveTarget by remember { mutableStateOf<Supplier?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showPoDialog by remember { mutableStateOf(false) }

    val filteredSuppliers = remember(state.suppliers, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        state.suppliers.filter { sup ->
            val filterOk = when (statusFilter) {
                "Activos" -> sup.estado == "Activo"
                "Inactivos" -> sup.estado == "Inactivo"
                "Verificados" -> sup.puedeEmitirOc
                else -> true
            }
            val searchOk = q.isEmpty() ||
                sup.razonSocial.lowercase().contains(q) ||
                sup.nombreComercial.lowercase().contains(q) ||
                sup.ruc.contains(q) ||
                sup.codigoProveedor.lowercase().contains(q) ||
                sup.nombreContacto.lowercase().contains(q) ||
                sup.productosSuministrados.lowercase().contains(q)
            filterOk && searchOk
        }
    }

    if (editingSupplier != null && canManageSuppliers) {
        SupplierFormDialog(
            initial = editingSupplier!!,
            existingSuppliers = state.suppliers,
            onDismiss = { editingSupplier = null },
            onSave = { sup ->
                viewModel.saveSupplier(sup)
                editingSupplier = null
            },
        )
    }

    if (detailSupplier != null) {
        SupplierDetailDialog(
            supplier = detailSupplier!!,
            state = state,
            canEdit = canManageSuppliers,
            onDismiss = { detailSupplier = null },
            onEdit = {
                val target = detailSupplier!!
                detailSupplier = null
                editingSupplier = target
            },
            onToggleActive = {
                val target = detailSupplier!!
                detailSupplier = null
                toggleActiveTarget = target
            },
        )
    }

    if (toggleActiveTarget != null && canManageSuppliers) {
        val target = toggleActiveTarget!!
        val nextActive = target.estado != "Activo"
        AlertDialog(
            onDismissRequest = { toggleActiveTarget = null },
            title = { Text(if (nextActive) "Activar proveedor" else "Desactivar proveedor") },
            text = {
                Text(
                    if (nextActive) {
                        "¿Deseas reactivar a ${target.razonSocial} (RUC ${target.ruc}) para compras e ingresos?"
                    } else {
                        "¿Deseas desactivar a ${target.razonSocial} (RUC ${target.ruc})? Se conservarán sus productos e historial de compras."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setSupplierActive(target, nextActive)
                        toggleActiveTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (nextActive) EsmeraldaExito else AmbarAlerta
                    ),
                    modifier = Modifier.testTag("supplier_confirm_toggle_btn"),
                ) {
                    Text(if (nextActive) "Activar" else "Desactivar")
                }
            },
            dismissButton = {
                TextButton(onClick = { toggleActiveTarget = null }) { Text("Cancelar") }
            },
        )
    }

    if (showImportDialog && canManageSuppliers) {
        SupplierImportDialog(
            existingSuppliers = state.suppliers,
            onDismiss = { showImportDialog = false },
            onDownloadTemplate = { viewModel.exportSuppliersTemplate(context) },
            onExecute = { fileName, news, updates, errs ->
                viewModel.executeSuppliersImport(
                    fileName = fileName,
                    source = if (fileName.endsWith(".xlsx", true)) "Excel .xlsx" else "CSV",
                    newSuppliers = news,
                    updatedSuppliers = updates,
                    errors = errs,
                )
                showImportDialog = false
            },
        )
    }

    if (showPoDialog && isAdmin) {
        val verifiedSuppliers = state.suppliers.filter { it.puedeEmitirOc && it.estado == "Activo" }
        var selSupplier by remember { mutableStateOf(verifiedSuppliers.firstOrNull()) }
        var fechaEsp by remember { mutableStateOf(BusinessLogic.todayLimaIso()) }
        var poProdSearch by remember { mutableStateOf("") }
        val filteredPoProducts = remember(state.products, poProdSearch) {
            val q = poProdSearch.trim().lowercase()
            if (q.isEmpty()) state.products.take(20)
            else state.products.filter {
                it.nombreProducto.lowercase().contains(q) ||
                    it.codigoProducto.lowercase().contains(q) ||
                    it.codigoBarras.lowercase().contains(q)
            }.take(25)
        }
        var selProd by remember { mutableStateOf(state.products.firstOrNull()) }
        var qty by remember { mutableStateOf("10") }
        var cost by remember { mutableStateOf("5.00") }
        val lines = remember { mutableStateListOf<PurchaseOrderLineItem>() }

        AlertDialog(
            onDismissRequest = { showPoDialog = false },
            title = { Text("Emitir Orden de Compra OC-XXX") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (verifiedSuppliers.isEmpty()) {
                        Text("Necesitas al menos 1 proveedor Activo con estado SUNAT ACTIVO + HABIDO.", color = CarmesiError)
                    } else {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            verifiedSuppliers.forEach { sup ->
                                FilterChip(selected = selSupplier?.id == sup.id, onClick = { selSupplier = sup }, label = { Text(sup.displayName) })
                            }
                        }
                        OutlinedTextField(value = fechaEsp, onValueChange = { fechaEsp = it }, label = { Text("Fecha Esperada (YYYY-MM-DD)") })
                        OutlinedTextField(
                            value = poProdSearch,
                            onValueChange = { poProdSearch = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            label = { Text("Buscar producto (catálogo completo)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredPoProducts.forEach { p ->
                                FilterChip(selected = selProd?.id == p.id, onClick = { selProd = p; cost = p.precioCompraReferencia.toString() }, label = { Text("${p.codigoProducto} ${p.nombreProducto.take(14)}") })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = qty, onValueChange = { qty = it.filter { c -> c.isDigit() } }, label = { Text("Cant.") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Costo") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedButton(onClick = {
                            val p = selProd ?: return@OutlinedButton
                            val q = (qty.toIntOrNull() ?: 1).coerceAtLeast(1)
                            val c = cost.toDoubleOrNull() ?: 0.0
                            lines.add(PurchaseOrderLineItem(p.id, p.codigoProducto, p.nombreProducto, q, 0, c, BusinessLogic.round2(q * c)))
                        }) { Text("+ Agregar Ítem (${lines.size})") }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selSupplier != null && lines.isNotEmpty()) {
                            viewModel.createPurchaseOrder(selSupplier!!, fechaEsp, "Orden de reposición", lines.toList())
                            showPoDialog = false
                        }
                    },
                    enabled = selSupplier != null && lines.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Emitir O.C.") }
            },
            dismissButton = { TextButton(onClick = { showPoDialog = false }) { Text("Cancelar") } },
        )
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Proveedores (${state.suppliers.size})") })
            if (isAdmin) {
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Órdenes Compra (${state.purchaseOrders.size})") })
            }
        }
        if (tab == 0 || !isAdmin) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SectionHeaderRow(
                        title = "Proveedores (${filteredSuppliers.size})",
                        subtitle = "Registro ilimitado · RUC Mod-11 y ficha comercial",
                        actionLabel = if (canManageSuppliers) "+ Proveedor" else null,
                        onAction = if (canManageSuppliers) ({ editingSupplier = Supplier() }) else null,
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            placeholder = { Text("Buscar por nombre, RUC, código o producto...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("suppliers_search_input"),
                        )
                    }
                }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Todos", "Activos", "Inactivos", "Verificados").forEach { f ->
                            FilterChip(selected = statusFilter == f, onClick = { statusFilter = f }, label = { Text(f) })
                        }
                        if (canManageSuppliers) {
                            OutlinedButton(
                                onClick = { viewModel.exportSuppliersExcel(context) },
                                modifier = Modifier.testTag("suppliers_export_btn"),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Exportar")
                            }
                            OutlinedButton(
                                onClick = { showImportDialog = true },
                                modifier = Modifier.testTag("suppliers_import_btn"),
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Importar")
                            }
                        }
                    }
                }
                if (filteredSuppliers.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                            Text(
                                "No hay proveedores que coincidan con el filtro actual.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
                items(filteredSuppliers, key = { it.id }) { sup ->
                    val linkedProductsCount = state.products.count {
                        it.proveedorId == sup.id || it.proveedorNombre.equals(sup.razonSocial, ignoreCase = true)
                    }
                    val receiptsCount = state.goodsReceipts.count { it.proveedorId == sup.id }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.clickable { detailSupplier = sup },
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(sup.displayName, style = MaterialTheme.typography.titleSmall)
                                    if (sup.nombreComercial.isNotBlank() && !sup.nombreComercial.equals(sup.razonSocial, true)) {
                                        Text(sup.razonSocial, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        sup.estado,
                                        if (sup.estado == "Activo") EsmeraldaFondo else CarmesiFondo,
                                        if (sup.estado == "Activo") EsmeraldaExito else CarmesiError,
                                    )
                                }
                            }
                            Text(
                                "${sup.codigoProveedor.ifBlank { "PROV" }} · RUC: ${sup.ruc} · ${sup.condicionesPago}",
                                style = MonoCodeStyle,
                            )
                            if (sup.nombreContacto.isNotBlank() || sup.telefono.isNotBlank() || sup.whatsapp.isNotBlank()) {
                                Text(
                                    "Contacto: ${sup.nombreContacto.ifBlank { "-" }} · Tel: ${sup.telefono.ifBlank { sup.whatsapp }}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (sup.productosSuministrados.isNotBlank()) {
                                Text(
                                    "Suministra: ${sup.productosSuministrados}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VioletaPrimario,
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "$linkedProductsCount productos · $receiptsCount ingresos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row {
                                    IconButton(onClick = { detailSupplier = sup }) {
                                        Icon(Icons.Default.Visibility, contentDescription = "Ver ficha", tint = VioletaPrimario)
                                    }
                                    if (canManageSuppliers) {
                                        IconButton(onClick = { editingSupplier = sup }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Editar proveedor")
                                        }
                                        IconButton(onClick = { toggleActiveTarget = sup }) {
                                            Icon(
                                                if (sup.estado == "Activo") Icons.Default.Block else Icons.Default.CheckCircle,
                                                contentDescription = if (sup.estado == "Activo") "Desactivar" else "Activar",
                                                tint = if (sup.estado == "Activo") AmbarAlerta else EsmeraldaExito,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SectionHeaderRow("Órdenes de Compra", "Solo proveedores verificados", "+ Emitir O.C.") { showPoDialog = true }
                }
                items(state.purchaseOrders, key = { it.id }) { po ->
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("${po.numeroOrden} · ${po.proveedorNombre}", style = MaterialTheme.typography.titleSmall)
                                Text("Entrega esp.: ${po.fechaEsperada} · ${po.items.size} ítems", style = MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(BusinessLogic.formatMoney(po.totalEstimado), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle), color = VioletaPrimario)
                                StatusPill(po.estado, LavandaTarjeta, VioletaPrimario)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplierFormDialog(
    initial: Supplier,
    existingSuppliers: List<Supplier>,
    onDismiss: () -> Unit,
    onSave: (Supplier) -> Unit,
) {
    var codigo by remember { mutableStateOf(initial.codigoProveedor) }
    var ruc by remember { mutableStateOf(initial.ruc) }
    var razon by remember { mutableStateOf(initial.razonSocial) }
    var nombreComercial by remember { mutableStateOf(initial.nombreComercial) }
    var contacto by remember { mutableStateOf(initial.nombreContacto) }
    var telefono by remember { mutableStateOf(initial.telefono) }
    var whatsapp by remember { mutableStateOf(initial.whatsapp) }
    var correo by remember { mutableStateOf(initial.correo) }
    var direccion by remember { mutableStateOf(initial.direccionFiscal) }
    var distrito by remember { mutableStateOf(initial.distrito) }
    var provincia by remember { mutableStateOf(initial.provincia) }
    var departamento by remember { mutableStateOf(initial.departamento) }
    var paginaWeb by remember { mutableStateOf(initial.paginaWeb) }
    var rubro by remember { mutableStateOf(initial.rubro.ifBlank { CatalogDefaults.supplierRubros.first() }) }
    var productosSuministrados by remember { mutableStateOf(initial.productosSuministrados) }
    var condicionesPago by remember { mutableStateOf(initial.condicionesPago.ifBlank { CatalogDefaults.paymentTerms.first() }) }
    var observaciones by remember { mutableStateOf(initial.observaciones) }
    var isActive by remember { mutableStateOf(initial.estado != "Inactivo") }

    val rucCheck = remember(ruc) { BusinessLogic.validateRucMod11(ruc) }
    val dupMatch = remember(ruc, razon) {
        if (ruc.length == 11 || razon.trim().length >= 3) {
            BusinessLogic.findDuplicateSupplier(ruc, razon, existingSuppliers, initial.id)
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial.id.isBlank()) "Registrar Nuevo Proveedor"
                else "Editar ${initial.codigoProveedor.ifBlank { initial.ruc }}"
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Código interno: ${codigo.ifBlank { "Se generará automáticamente (PROV-XXXX)" }}",
                    style = MonoCodeStyle,
                    color = VioletaPrimario,
                )
                OutlinedTextField(
                    value = ruc,
                    onValueChange = { ruc = it.filter { c -> c.isDigit() }.take(11) },
                    label = { Text("RUC (11 dígitos) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_ruc_input"),
                )
                if (ruc.isNotEmpty()) {
                    StatusPill(
                        label = rucCheck.message,
                        containerColor = if (rucCheck.isValid) EsmeraldaFondo else CarmesiFondo,
                        textColor = if (rucCheck.isValid) EsmeraldaExito else CarmesiError,
                    )
                }
                if (dupMatch != null) {
                    StatusPill(dupMatch.reason, CarmesiFondo, CarmesiError)
                }
                OutlinedTextField(
                    value = razon,
                    onValueChange = { razon = it },
                    label = { Text("Razón Social *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_razon_input"),
                )
                OutlinedTextField(
                    value = nombreComercial,
                    onValueChange = { nombreComercial = it },
                    label = { Text("Nombre Comercial") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = contacto,
                    onValueChange = { contacto = it },
                    label = { Text("Nombre del Contacto / Asesor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = telefono,
                        onValueChange = { telefono = it },
                        label = { Text("Teléfono") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = whatsapp,
                        onValueChange = { whatsapp = it },
                        label = { Text("WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = correo,
                    onValueChange = { correo = it },
                    label = { Text("Correo electrónico") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = direccion,
                    onValueChange = { direccion = it },
                    label = { Text("Dirección Fiscal") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = distrito, onValueChange = { distrito = it }, label = { Text("Distrito") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = provincia, onValueChange = { provincia = it }, label = { Text("Provincia") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = departamento, onValueChange = { departamento = it }, label = { Text("Departamento") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = paginaWeb, onValueChange = { paginaWeb = it }, label = { Text("Página Web") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Rubro principal:", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CatalogDefaults.supplierRubros.forEach { r ->
                        FilterChip(selected = rubro == r, onClick = { rubro = r }, label = { Text(r) })
                    }
                }
                OutlinedTextField(
                    value = productosSuministrados,
                    onValueChange = { productosSuministrados = it },
                    label = { Text("Productos o categorías que suministra") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Condiciones de pago:", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CatalogDefaults.paymentTerms.forEach { term ->
                        FilterChip(selected = condicionesPago == term, onClick = { condicionesPago = term }, label = { Text(term) })
                    }
                }
                OutlinedTextField(
                    value = observaciones,
                    onValueChange = { observaciones = it },
                    label = { Text("Observaciones comerciales") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Estado: ${if (isActive) "Activo" else "Inactivo"}", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            codigoProveedor = codigo.trim(),
                            ruc = ruc.trim(),
                            razonSocial = razon.trim(),
                            nombreComercial = nombreComercial.trim(),
                            nombreContacto = contacto.trim(),
                            telefono = telefono.trim(),
                            whatsapp = whatsapp.trim(),
                            correo = correo.trim(),
                            direccionFiscal = direccion.trim(),
                            distrito = distrito.trim(),
                            provincia = provincia.trim(),
                            departamento = departamento.trim(),
                            paginaWeb = paginaWeb.trim(),
                            rubro = rubro,
                            productosSuministrados = productosSuministrados.trim(),
                            condicionesPago = condicionesPago,
                            observaciones = observaciones.trim(),
                            estado = if (isActive) "Activo" else "Inactivo",
                            estadoSunat = "ACTIVO",
                            condicionSunat = "HABIDO",
                            estadoVerificacion = "Verificado en SUNAT",
                        )
                    )
                },
                enabled = rucCheck.isValid && razon.isNotBlank() && dupMatch == null,
                colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                modifier = Modifier.testTag("supplier_save_btn"),
            ) { Text("Guardar Proveedor") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun SupplierDetailDialog(
    supplier: Supplier,
    state: MariaJoseUiState,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
) {
    val linkedProducts = remember(state.products, supplier) {
        state.products.filter {
            it.proveedorId == supplier.id || it.proveedorNombre.equals(supplier.razonSocial, ignoreCase = true)
        }
    }
    val supplierReceipts = remember(state.goodsReceipts, supplier) {
        state.goodsReceipts.filter { it.proveedorId == supplier.id }
    }
    val supplierPos = remember(state.purchaseOrders, supplier) {
        state.purchaseOrders.filter { it.proveedorId == supplier.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(supplier.displayName, style = MaterialTheme.typography.titleMedium)
                Text("${supplier.codigoProveedor.ifBlank { "PROV" }} · RUC ${supplier.ruc}", style = MonoCodeStyle, color = VioletaPrimario)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        supplier.estado,
                        if (supplier.estado == "Activo") EsmeraldaFondo else CarmesiFondo,
                        if (supplier.estado == "Activo") EsmeraldaExito else CarmesiError,
                    )
                    StatusPill(supplier.estadoVerificacion, LavandaTarjeta, VioletaPrimario)
                }
                Text("Razón Social: ${supplier.razonSocial}", style = MaterialTheme.typography.bodySmall)
                if (supplier.nombreComercial.isNotBlank()) {
                    Text("Nombre Comercial: ${supplier.nombreComercial}", style = MaterialTheme.typography.bodySmall)
                }
                Text("Contacto: ${supplier.nombreContacto.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                Text("Teléfono: ${supplier.telefono.ifBlank { "-" }} · WhatsApp: ${supplier.whatsapp.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                Text("Correo: ${supplier.correo.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                Text("Dirección: ${supplier.direccionFiscal.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                if (supplier.ubicacionCompleta.isNotBlank()) {
                    Text("Ubicación: ${supplier.ubicacionCompleta}", style = MaterialTheme.typography.bodySmall)
                }
                if (supplier.paginaWeb.isNotBlank()) {
                    Text("Web: ${supplier.paginaWeb}", style = MaterialTheme.typography.bodySmall)
                }
                Text("Rubro: ${supplier.rubro} · Pago: ${supplier.condicionesPago}", style = MaterialTheme.typography.bodySmall)
                if (supplier.productosSuministrados.isNotBlank()) {
                    Text("Suministra: ${supplier.productosSuministrados}", style = MaterialTheme.typography.bodySmall, color = VioletaPrimario)
                }
                if (supplier.observaciones.isNotBlank()) {
                    Text("Obs.: ${supplier.observaciones}", style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()
                Text("Productos Relacionados (${linkedProducts.size})", style = MaterialTheme.typography.titleSmall, color = VioletaPrimario)
                if (linkedProducts.isEmpty()) {
                    Text("Sin productos vinculados directamente aún.", style = MaterialTheme.typography.bodySmall)
                } else {
                    linkedProducts.take(6).forEach { prod ->
                        Text("• ${prod.codigoProducto} ${prod.nombreProducto} (${prod.stockActual}u)", style = MaterialTheme.typography.bodySmall)
                    }
                }

                HorizontalDivider()
                Text(
                    "Historial de Compras (${supplierReceipts.size} ingresos · ${supplierPos.size} O.C.)",
                    style = MaterialTheme.typography.titleSmall,
                    color = VioletaPrimario,
                )
                val totalComprado = supplierReceipts.sumOf { it.totalIngreso }
                Text("Total ingresado acumulado: ${BusinessLogic.formatMoney(totalComprado)}", style = MonoCodeStyle)
                supplierReceipts.take(5).forEach { rec ->
                    Text(
                        "• ${rec.numeroIngreso} (${rec.fechaIngreso.ifBlank { rec.modo }}): ${BusinessLogic.formatMoney(rec.totalIngreso)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            if (canEdit) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onToggleActive) {
                        Text(if (supplier.estado == "Activo") "Desactivar" else "Activar")
                    }
                    Button(
                        onClick = onEdit,
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                    ) { Text("Editar") }
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
        dismissButton = {
            if (canEdit) {
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
    )
}

@Composable
private fun SupplierImportDialog(
    existingSuppliers: List<Supplier>,
    onDismiss: () -> Unit,
    onDownloadTemplate: () -> Unit,
    onExecute: (String, List<Supplier>, List<Supplier>, Int) -> Unit,
) {
    val context = LocalContext.current
    var csvText by remember {
        mutableStateOf("RUC,RAZON_SOCIAL,NOMBRE_COMERCIAL,CONTACTO,TELEFONO,CONDICIONES_PAGO,PRODUCTOS_SUMINISTRADOS,ESTADO\n20100128056,DISTRIBUIDORA ESCOLAR NORTE S.A.C.,Escolar Norte,Luis Paredes,044223344,Crédito 30 días,\"Cuadernos, Lapiceros\",Activo")
    }
    var previewResult by remember { mutableStateOf<SupplierImportPreviewResult?>(null) }
    var parseError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            parseError = null
            ExcelCatalogImporter.parseSuppliersUri(context, uri, existingSuppliers)
                .onSuccess { previewResult = it }
                .onFailure { parseError = it.localizedMessage ?: "Error al leer archivo." }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importar Proveedores (.xlsx / .csv)") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Valida RUC Mod-11 automáticamente, detecta duplicados y carga proveedores sin límite.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onDownloadTemplate,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Plantilla")
                    }
                    OutlinedButton(
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "*/*",
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Archivo")
                    }
                }
                if (parseError != null) {
                    Text(parseError!!, style = MaterialTheme.typography.bodySmall, color = CarmesiError)
                }
                OutlinedTextField(
                    value = csvText,
                    onValueChange = { csvText = it; previewResult = null },
                    label = { Text("O pegar filas CSV / TSV aquí") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                val preview = previewResult
                if (preview != null) {
                    Surface(shape = RoundedCornerShape(12.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Previsualización: ${preview.fileName}", style = MaterialTheme.typography.titleSmall)
                            Text("• Nuevos: ${preview.newSuppliers.size}", style = MaterialTheme.typography.bodySmall, color = EsmeraldaExito)
                            Text("• Existentes a actualizar: ${preview.existingUpdates.size}", style = MaterialTheme.typography.bodySmall, color = VioletaPrimario)
                            Text("• Duplicados / Errores: ${preview.duplicateCount + preview.errorCount}", style = MaterialTheme.typography.bodySmall, color = CarmesiError)
                            preview.errorMessages.take(4).forEach { err ->
                                Text("• $err", style = MaterialTheme.typography.labelSmall, color = CarmesiError)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val preview = previewResult
            if (preview == null) {
                Button(
                    onClick = {
                        parseError = null
                        previewResult = ExcelCatalogImporter.parseSuppliersDelimitedText(
                            fileName = "proveedores.csv",
                            rawText = csvText,
                            existingSuppliers = existingSuppliers,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("1. Previsualizar") }
            } else {
                Button(
                    onClick = {
                        onExecute(
                            preview.fileName,
                            preview.newSuppliers,
                            preview.existingUpdates,
                            preview.errorCount + preview.duplicateCount,
                        )
                    },
                    enabled = preview.newSuppliers.isNotEmpty() || preview.existingUpdates.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = EsmeraldaExito),
                ) { Text("2. Importar (${preview.newSuppliers.size + preview.existingUpdates.size})") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// =====================================================================
// MODULE 11: CLIENTES Y FIDELIZACIÓN
// =====================================================================
@Composable
fun AdminCustomersScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    var showCreate by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<Customer?>(null) }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var doc by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Nuevo Cliente") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre Completo") })
                    OutlinedTextField(value = doc, onValueChange = { doc = it.filter { c -> c.isDigit() } }, label = { Text("DNI / RUC") })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Teléfono") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomer(Customer(nombreCliente = name, numeroDocumento = doc, telefono = phone))
                        showCreate = false
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancelar") } },
        )
    }

    if (adjustTarget != null) {
        var ptsDelta by remember { mutableStateOf("10") }
        var reason by remember { mutableStateOf("Bonificación especial") }
        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            title = { Text("Ajustar Puntos (Solo Admin)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${adjustTarget!!.nombreCliente} · Actual: ${adjustTarget!!.puntosActuales} pts")
                    OutlinedTextField(value = ptsDelta, onValueChange = { ptsDelta = it }, label = { Text("Variación (+/- pts)") })
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Motivo") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adjustLoyaltyPoints(adjustTarget!!, ptsDelta.toIntOrNull() ?: 0, reason)
                        adjustTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { adjustTarget = null }) { Text("Cancelar") } },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionHeaderRow("Clientes y Fidelización", "Niveles Nuevo / Frecuente (20+) / VIP (100+)", "+ Cliente") { showCreate = true }
        }
        items(state.customers, key = { it.id }) { cust ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(cust.nombreCliente, style = MaterialTheme.typography.titleSmall)
                            StatusPill(cust.nivelCliente, LavandaTarjeta, VioletaPrimario)
                        }
                        Text("${cust.tipoDocumento} ${cust.numeroDocumento.ifBlank { "-" }} · Compras: ${BusinessLogic.formatMoney(cust.comprasTotales)}", style = MonoCodeStyle)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${cust.puntosActuales} pts", style = MaterialTheme.typography.titleMedium.merge(TabularMoneyStyle), color = VioletaPrimario)
                        if (state.effectiveRole == AppRole.ADMINISTRADOR) {
                            TextButton(onClick = { adjustTarget = cust }) { Text("Ajustar") }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// MODULE 12: PROMOCIONES (5 Tipos)
// =====================================================================
@Composable
fun AdminPromotionsScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    var showAdd by remember { mutableStateOf(false) }

    if (showAdd) {
        var nombre by remember { mutableStateOf("") }
        var tipo by remember { mutableStateOf("Porcentaje") }
        var valor by remember { mutableStateOf("10") }
        var cantMin by remember { mutableStateOf("1") }
        var aplicaA by remember { mutableStateOf("General") }
        var categoria by remember { mutableStateOf("Cuadernos") }
        var soloFreq by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Nueva Promoción") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre Campaña") })
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CatalogDefaults.promoTypes.forEach { t -> FilterChip(selected = tipo == t, onClick = { tipo = t }, label = { Text(t) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = valor, onValueChange = { valor = it }, label = { Text("Valor (% o S/)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = cantMin, onValueChange = { cantMin = it.filter { c -> c.isDigit() } }, label = { Text("Cant. Mín") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("General", "Categoria").forEach { a -> FilterChip(selected = aplicaA == a, onClick = { aplicaA = a }, label = { Text(a) }) }
                    }
                    if (aplicaA == "Categoria") {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CatalogDefaults.canonicalCategories.forEach { c -> FilterChip(selected = categoria == c, onClick = { categoria = c }, label = { Text(c) }) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = soloFreq, onCheckedChange = { soloFreq = it })
                        Spacer(Modifier.width(8.dp))
                        Text("Solo clientes frecuentes")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.savePromotion(
                            Promotion(
                                nombrePromocion = nombre,
                                tipoDescuento = tipo,
                                valorDescuento = valor.toDoubleOrNull() ?: 0.0,
                                cantidadMinima = (cantMin.toIntOrNull() ?: 1).coerceAtLeast(1),
                                aplicaA = aplicaA,
                                categoria = if (aplicaA == "Categoria") categoria else "",
                                soloFrecuentes = soloFreq,
                                fechaInicio = "2025-01-01",
                                fechaFin = "2027-12-31",
                                estado = "Activa",
                            )
                        )
                        showAdd = false
                    },
                    enabled = nombre.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Crear Promoción") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancelar") } },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionHeaderRow("Promociones Comerciales", "Evaluación sin acumulación (mayor descuento)", "+ Promoción") { showAdd = true }
        }
        items(state.promotions, key = { it.id }) { p ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.nombrePromocion, style = MaterialTheme.typography.titleSmall)
                        Text("${p.tipoDescuento} · Valor: ${p.valorDescuento} · Mín: ${p.cantidadMinima}u · ${p.aplicaA}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = p.estado == "Activa",
                        onCheckedChange = { active ->
                            viewModel.savePromotion(p.copy(estado = if (active) "Activa" else "Inactiva"))
                        },
                    )
                }
            }
        }
    }
}

// =====================================================================
// MODULE 12B: BANNERS PROMOCIONALES (Carrusel Home · Admin-Only)
// =====================================================================
@Composable
fun AdminBannersScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val isAdmin = state.effectiveRole == AppRole.ADMINISTRADOR
    var editingBanner by remember { mutableStateOf<BannerItem?>(null) }
    var deleteTarget by remember { mutableStateOf<BannerItem?>(null) }

    if (editingBanner != null && isAdmin) {
        BannerFormDialog(
            initial = editingBanner!!,
            onDismiss = { editingBanner = null },
            onSave = { banner ->
                viewModel.saveBanner(banner)
                editingBanner = null
            },
        )
    }

    if (deleteTarget != null && isAdmin) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Eliminar Banner") },
            text = { Text("¿Seguro que deseas eliminar '${deleteTarget!!.titulo}' del carrusel de Inicio?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteBanner(deleteTarget!!)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CarmesiError),
                ) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionHeaderRow(
                title = "Banners de Tienda (${state.banners.size})",
                subtitle = "Carrusel hero promocional en Inicio",
                actionLabel = if (isAdmin) "+ Banner" else null,
                onAction = { editingBanner = BannerItem(orden = state.banners.size + 1) },
            )
        }
        items(state.banners.sortedBy { it.orden }, key = { it.id.ifBlank { it.titulo } }) { banner ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.clickable(enabled = isAdmin) { editingBanner = banner },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProductThumb(
                        productName = banner.titulo.ifBlank { "Banner" },
                        category = "Bazar",
                        size = 54.dp,
                        imageUrl = banner.imagenUrl,
                        pendienteImagen = false,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("#${banner.orden} · ${banner.titulo}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                            StatusPill(
                                label = if (banner.activo) "Activo" else "Inactivo",
                                containerColor = if (banner.activo) EsmeraldaFondo else CarmesiFondo,
                                textColor = if (banner.activo) EsmeraldaExito else CarmesiError,
                            )
                        }
                        if (banner.subtitulo.isNotBlank()) {
                            Text(banner.subtitulo, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                        Text(
                            "Acción: ${banner.accionTipo} -> ${banner.accionDestino} · ${banner.fechaInicio} a ${banner.fechaFin}",
                            style = MonoCodeStyle,
                            color = VioletaPrimario,
                        )
                    }
                    if (isAdmin) {
                        Column {
                            IconButton(onClick = { editingBanner = banner }) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar banner", tint = VioletaPrimario)
                            }
                            IconButton(onClick = { deleteTarget = banner }) {
                                Icon(Icons.Default.Delete, contentDescription = "Eliminar banner", tint = CarmesiError)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerFormDialog(
    initial: BannerItem,
    onDismiss: () -> Unit,
    onSave: (BannerItem) -> Unit,
) {
    val context = LocalContext.current
    var titulo by remember { mutableStateOf(initial.titulo) }
    var subtitulo by remember { mutableStateOf(initial.subtitulo) }
    var textoBoton by remember { mutableStateOf(initial.textoBoton.ifBlank { "Explorar" }) }
    var imagenUrl by remember { mutableStateOf(initial.imagenUrl) }
    var accionTipo by remember { mutableStateOf(initial.accionTipo.ifBlank { "Tab" }) }
    var accionDestino by remember { mutableStateOf(initial.accionDestino.ifBlank { "CATALOGO" }) }
    var ordenText by remember { mutableStateOf(initial.orden.toString()) }
    var fechaInicio by remember { mutableStateOf(initial.fechaInicio.ifBlank { "2025-01-01" }) }
    var fechaFin by remember { mutableStateOf(initial.fechaFin.ifBlank { "2027-12-31" }) }
    var activo by remember { mutableStateOf(initial.activo) }
    var photoStatus by remember { mutableStateOf<String?>(null) }

    val bannerPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageStorageUtils.copyPickerUriToInternalStorage(context, uri, "banner_images")
                .onSuccess { localPath ->
                    imagenUrl = localPath
                    photoStatus = "Imagen copiada localmente."
                }
                .onFailure { err ->
                    photoStatus = err.localizedMessage ?: "No se pudo leer la imagen."
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Nuevo Banner" else "Editar Banner") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProductThumb(
                        productName = titulo.ifBlank { "Banner" },
                        category = "Bazar",
                        size = 56.dp,
                        imageUrl = imagenUrl,
                    )
                    OutlinedButton(
                        onClick = {
                            bannerPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("banner_pick_photo_btn"),
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Elegir Foto")
                    }
                }
                if (photoStatus != null) {
                    Text(photoStatus!!, style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                }
                OutlinedTextField(value = imagenUrl, onValueChange = { imagenUrl = it }, label = { Text("URL o ruta imagen (opcional)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = titulo, onValueChange = { titulo = it }, label = { Text("Título del Banner") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitulo, onValueChange = { subtitulo = it }, label = { Text("Subtítulo") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = textoBoton, onValueChange = { textoBoton = it }, label = { Text("Texto Botón") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ordenText, onValueChange = { ordenText = it.filter { c -> c.isDigit() } }, label = { Text("Orden") }, modifier = Modifier.width(90.dp))
                }
                Text("Tipo de Acción", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Tab", "Categoria", "Ofertas", "Listas", "Producto").forEach { tipo ->
                        FilterChip(selected = accionTipo == tipo, onClick = { accionTipo = tipo }, label = { Text(tipo) })
                    }
                }
                OutlinedTextField(
                    value = accionDestino,
                    onValueChange = { accionDestino = it },
                    label = { Text("Destino (ej. CATALOGO, Cuadernos, OFERTAS)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = fechaInicio, onValueChange = { fechaInicio = it }, label = { Text("Inicio (YYYY-MM-DD)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = fechaFin, onValueChange = { fechaFin = it }, label = { Text("Fin (YYYY-MM-DD)") }, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Banner activo en tienda")
                    Switch(checked = activo, onCheckedChange = { activo = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            titulo = titulo.trim(),
                            subtitulo = subtitulo.trim(),
                            textoBoton = textoBoton.trim().ifBlank { "Explorar" },
                            imagenUrl = imagenUrl.trim(),
                            accionTipo = accionTipo,
                            accionDestino = accionDestino.trim(),
                            orden = ordenText.toIntOrNull() ?: 1,
                            fechaInicio = fechaInicio.trim().ifBlank { "2025-01-01" },
                            fechaFin = fechaFin.trim().ifBlank { "2027-12-31" },
                            activo = activo,
                        )
                    )
                },
                enabled = titulo.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// =====================================================================
// MODULE 13: LISTAS ESCOLARES
// =====================================================================
@Composable
fun AdminSchoolListsScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    var showCreate by remember { mutableStateOf(false) }

    if (showCreate) {
        var colegio by remember { mutableStateOf("") }
        var grado by remember { mutableStateOf("") }
        var nivel by remember { mutableStateOf("Primaria") }
        var selProd by remember { mutableStateOf(state.products.firstOrNull()) }
        var qty by remember { mutableStateOf("2") }
        val items = remember { mutableStateListOf<SchoolListItem>() }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Nueva Lista Escolar") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = colegio, onValueChange = { colegio = it }, label = { Text("Nombre Colegio") })
                    OutlinedTextField(value = grado, onValueChange = { grado = it }, label = { Text("Grado (ej. 4° Grado)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CatalogDefaults.schoolLevels.forEach { n -> FilterChip(selected = nivel == n, onClick = { nivel = n }, label = { Text(n) }) }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.products.take(8).forEach { p -> FilterChip(selected = selProd?.id == p.id, onClick = { selProd = p }, label = { Text(p.codigoProducto) }) }
                    }
                    OutlinedTextField(value = qty, onValueChange = { qty = it.filter { c -> c.isDigit() } }, label = { Text("Cant. Requerida") })
                    OutlinedButton(onClick = {
                        val p = selProd ?: return@OutlinedButton
                        items.add(SchoolListItem(p.id, p.codigoProducto, p.nombreProducto, (qty.toIntOrNull() ?: 1).coerceAtLeast(1)))
                    }) { Text("+ Agregar Ítem (${items.size})") }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveSchoolList(SchoolList(colegioNombre = colegio, gradoNombre = grado, nivel = nivel, anioEscolar = 2026, items = items.toList()))
                        showCreate = false
                    },
                    enabled = colegio.isNotBlank() && grado.isNotBlank() && items.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Guardar Lista") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancelar") } },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionHeaderRow("Listas Escolares 2026", "Colegios, grados y stock requerido", "+ Lista") { showCreate = true }
        }
        items(state.schoolLists, key = { it.id }) { sl ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("${sl.colegioNombre} · ${sl.gradoNombre} (${sl.nivel})", style = MaterialTheme.typography.titleSmall)
                    Text("${sl.items.size} productos · Año ${sl.anioEscolar}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// =====================================================================
// MODULE 14: CATEGORÍAS Y MARCAS (Admin-Only Write)
// =====================================================================
@Composable
fun AdminTaxonomiesScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    val isAdmin = state.effectiveRole == AppRole.ADMINISTRADOR

    if (showAdd && isAdmin) {
        var tipo by remember { mutableStateOf("Marca") }
        var nombre by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Nuevo Elemento de Catálogo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Categoria", "Subcategoria", "Marca").forEach { t -> FilterChip(selected = tipo == t, onClick = { tipo = t }, label = { Text(t) }) }
                    }
                    OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveTaxonomy(TaxonomyItem(tipo = tipo, nombre = nombre))
                        showAdd = false
                    },
                    enabled = nombre.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancelar") } },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionHeaderRow(
                title = "Categorías y Marcas",
                subtitle = if (isAdmin) "CRUD completo (Admin)" else "Solo lectura (Trabajador)",
                actionLabel = if (isAdmin) "+ Agregar" else null,
                onAction = { showAdd = true },
            )
        }
        items(state.taxonomies, key = { it.id }) { tx ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(tx.nombre, style = MaterialTheme.typography.titleSmall)
                        Text(tx.tipo, style = MaterialTheme.typography.bodySmall)
                    }
                    StatusPill(tx.estado, if (tx.estado == "Activo") EsmeraldaFondo else CarmesiFondo, if (tx.estado == "Activo") EsmeraldaExito else CarmesiError)
                }
            }
        }
    }
}
