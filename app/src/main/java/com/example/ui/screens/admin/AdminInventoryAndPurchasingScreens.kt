package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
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
import com.example.data.model.CatalogDefaults
import com.example.data.model.GoodsReceiptLineItem
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.PurchaseOrder
import com.example.data.model.Supplier
import com.example.domain.BusinessLogic
import com.example.ui.components.BarcodeScannerDialog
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
import com.example.util.ImportPreviewResult

// =====================================================================
// MODULE 3: INVENTARIO + JACCARD + KARDEX + IMPORT TAI LOY
// =====================================================================
@Composable
fun AdminInventoryScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val isAdmin = state.effectiveRole == AppRole.ADMINISTRADOR
    val perms = state.workerPermissions
    val canCreate = isAdmin || perms.canCreateProducts
    val canEdit = isAdmin || perms.canEditProducts
    val canAdjust = isAdmin || perms.canAdjustStock
    val canScan = isAdmin || perms.canScanProducts

    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("Todos") }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var lookupProduct by remember { mutableStateOf<Product?>(null) }
    var deleteOrDeactivateTarget by remember { mutableStateOf<Product?>(null) }
    var adjustTarget by remember { mutableStateOf<Product?>(null) }
    var kardexTarget by remember { mutableStateOf<Product?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showInventoryScanner by remember { mutableStateOf(false) }

    val filtered = remember(state.products, search, filterMode) {
        val q = search.trim().lowercase()
        state.products.filter { p ->
            val modeOk = when (filterMode) {
                "Stock Bajo" -> p.stockActual <= p.stockMinimo && p.stockActual > 0
                "Agotado" -> p.stockDisponible <= 0
                "Sin Precio" -> p.requiereCompletarPrecio || p.precioVenta <= 0.0
                "Sin Imagen" -> p.resolvedPrimaryImage.isBlank() || p.pendienteImagen
                "Inactivos" -> p.estado == "Inactivo"
                else -> true
            }
            val searchOk = q.isEmpty() || p.nombreProducto.lowercase().contains(q) ||
                p.codigoProducto.lowercase().contains(q) || p.codigoBarras.lowercase().contains(q) ||
                p.codigoQr.lowercase().contains(q) || p.marca.lowercase().contains(q) ||
                p.proveedorNombre.lowercase().contains(q) ||
                p.variantes.any { v ->
                    v.codigoBarras.lowercase().contains(q) || v.skuVariante.lowercase().contains(q)
                }
            modeOk && searchOk
        }
    }

    if (showInventoryScanner && canScan) {
        BarcodeScannerDialog(
            products = state.products,
            onDismiss = { showInventoryScanner = false },
            onProductMatched = { prod ->
                if (canEdit) editingProduct = prod else lookupProduct = prod
            },
            scanContextLabel = "Inventario",
            onRawCodeScanned = { code -> search = code },
        )
    }

    if (editingProduct != null && (canCreate || canEdit)) {
        ProductFormDialog(
            initial = editingProduct!!,
            existingProducts = state.products,
            suppliers = state.suppliers,
            onDismiss = { editingProduct = null },
            onSave = { prod ->
                viewModel.saveProduct(prod)
                editingProduct = null
            },
        )
    }

    if (lookupProduct != null) {
        val prod = lookupProduct!!
        AlertDialog(
            onDismissRequest = { lookupProduct = null },
            title = { Text(prod.nombreProducto) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProductThumb(
                            productName = prod.nombreProducto,
                            category = prod.categoria,
                            size = 56.dp,
                            imageUrl = prod.resolvedPrimaryImage,
                            pendienteImagen = prod.pendienteImagen && prod.resolvedPrimaryImage.isBlank(),
                        )
                        Column {
                            Text("SKU: ${prod.codigoProducto}", style = MonoCodeStyle)
                            if (prod.codigoBarras.isNotBlank()) {
                                Text("Barra: ${prod.codigoBarras}", style = MonoCodeStyle)
                            }
                            Text(
                                "Precio Venta: ${BusinessLogic.formatMoney(prod.precioVenta)}",
                                style = MaterialTheme.typography.titleMedium.merge(TabularMoneyStyle),
                                color = VioletaPrimario,
                            )
                        }
                    }
                    Text("Stock total: ${prod.stockActual} · Disponible: ${prod.stockDisponible}", style = MaterialTheme.typography.bodyMedium)
                    Text("Ubicación: ${prod.ubicacionTexto}", style = MaterialTheme.typography.bodySmall)
                    if (prod.effectiveColors.isNotEmpty()) {
                        Text("Colores / Variantes: ${prod.effectiveColors.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { lookupProduct = null }) { Text("Cerrar") }
            },
        )
    }

    if (deleteOrDeactivateTarget != null && isAdmin) {
        val prod = deleteOrDeactivateTarget!!
        val isCurrentlyActive = prod.estado == "Activo"
        AlertDialog(
            onDismissRequest = { deleteOrDeactivateTarget = null },
            title = { Text("Confirmar acción en producto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Producto: ${prod.nombreProducto} (${prod.codigoProducto})",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Puedes desactivarlo para ocultarlo de la Tienda Virtual sin perder su historial en Kardex y ventas, o eliminarlo definitivamente.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setProductActive(prod, active = !isCurrentlyActive)
                        deleteOrDeactivateTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCurrentlyActive) AmbarAlerta else EsmeraldaExito
                    ),
                    modifier = Modifier.testTag("confirm_deactivate_product_btn"),
                ) {
                    Text(if (isCurrentlyActive) "Desactivar" else "Reactivar")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.deleteProduct(prod)
                            deleteOrDeactivateTarget = null
                        },
                        modifier = Modifier.testTag("confirm_delete_product_btn"),
                    ) {
                        Text("Eliminar", color = CarmesiError)
                    }
                    TextButton(onClick = { deleteOrDeactivateTarget = null }) {
                        Text("Cancelar")
                    }
                }
            },
        )
    }

    if (adjustTarget != null && canAdjust) {
        var deltaText by remember { mutableStateOf("0") }
        var motivo by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            title = { Text("Ajustar Stock: ${adjustTarget!!.codigoProducto}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stock actual: ${adjustTarget!!.stockActual}u")
                    OutlinedTextField(value = deltaText, onValueChange = { deltaText = it }, label = { Text("Variación (+/- cantidad)") })
                    OutlinedTextField(value = motivo, onValueChange = { motivo = it }, label = { Text("Motivo Kardex") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delta = deltaText.toIntOrNull() ?: 0
                        if (delta != 0) viewModel.adjustStock(adjustTarget!!, delta, motivo)
                        adjustTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { adjustTarget = null }) { Text("Cancelar") } },
        )
    }

    if (kardexTarget != null) {
        val movs = state.kardex.filter { it.productoId == kardexTarget!!.id }
        AlertDialog(
            onDismissRequest = { kardexTarget = null },
            title = { Text("Kardex: ${kardexTarget!!.nombreProducto}") },
            text = {
                LazyColumn(Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (movs.isEmpty()) item { Text("Sin movimientos registrados.") }
                    items(movs, key = { it.id }) { m ->
                        Surface(shape = RoundedCornerShape(10.dp), color = LavandaTarjeta) {
                            Column(Modifier.fillMaxWidth().padding(8.dp)) {
                                Text("${m.tipoMovimiento} (${if (m.cantidad > 0) "+${m.cantidad}" else m.cantidad}) · ${m.referenciaCodigo}", style = MaterialTheme.typography.titleSmall)
                                Text("Stock: ${m.stockAnterior} -> ${m.stockNuevo} · ${m.motivo}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { kardexTarget = null }) { Text("Cerrar") } },
        )
    }

    val context = LocalContext.current
    if (showImportDialog && canCreate) {
        TaiLoyImportDialog(
            existingProducts = state.products,
            onDismiss = { showImportDialog = false },
            onDownloadTemplate = { viewModel.exportProductsTemplate(context) },
            onExecute = { fileName, news, updates, errs, overwritePrices, overwriteStock ->
                viewModel.executeCatalogImport(
                    fileName = fileName,
                    source = if (fileName.endsWith(".xlsx", true)) "Excel .xlsx" else "Tai Loy / CSV",
                    newProds = news,
                    updatedProds = updates,
                    errors = errs,
                    overwritePrices = overwritePrices,
                    overwriteStock = overwriteStock,
                )
                showImportDialog = false
            },
        )
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(
            title = if (isAdmin) "Inventario (${state.products.size})" else "Consulta de Productos (${state.products.size})",
            subtitle = if (isAdmin) {
                "Valorizado: ${BusinessLogic.formatMoney(state.products.sumOf { it.stockActual * it.precioCompraReferencia })}"
            } else {
                "Precios, disponibilidad y códigos de barras"
            },
            actionLabel = if (canCreate) "+ Producto" else null,
            onAction = if (canCreate) ({ editingProduct = Product() }) else null,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Buscar SKU, barra, QR o nombre...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (canScan) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LavandaTarjeta,
                    border = BorderStroke(1.dp, BordeFuerte),
                    modifier = Modifier.size(50.dp).clickable { showInventoryScanner = true }.testTag("inventory_scan_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Escanear código", tint = VioletaPrimario)
                    }
                }
            }
            if (canCreate) {
                OutlinedButton(onClick = { showImportDialog = true }) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Importar")
                }
            }
            if (isAdmin || perms.canViewCatalogPricesStock) {
                OutlinedButton(onClick = { viewModel.exportProductsExcel(context) }) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel")
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = if (isAdmin) {
                listOf("Todos", "Stock Bajo", "Agotado", "Sin Precio", "Sin Imagen", "Inactivos")
            } else {
                listOf("Todos", "Stock Bajo", "Agotado")
            }
            filters.forEach { mode ->
                FilterChip(selected = filterMode == mode, onClick = { filterMode = mode }, label = { Text(mode) })
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.id }) { prod ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.clickable {
                        if (canEdit) editingProduct = prod else lookupProduct = prod
                    },
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProductThumb(
                            productName = prod.nombreProducto,
                            category = prod.categoria,
                            size = 50.dp,
                            imageUrl = prod.resolvedPrimaryImage,
                            pendienteImagen = prod.pendienteImagen && prod.resolvedPrimaryImage.isBlank(),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(prod.nombreProducto, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                                if (prod.estado == "Inactivo") {
                                    StatusPill("Inactivo", CarmesiFondo, CarmesiError)
                                }
                            }
                            Text("${prod.codigoProducto} · ${prod.ubicacionTexto}", style = MonoCodeStyle)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(BusinessLogic.formatMoney(prod.precioVenta), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle), color = VioletaPrimario)
                                Text("Stock: ${prod.stockActual} (Disp: ${prod.stockDisponible})", style = MaterialTheme.typography.bodySmall)
                            }
                            if (isAdmin && prod.requiereCompletarPrecio) {
                                StatusPill("Completar Precio Excel", AmbarFondo, AmbarAlerta)
                            }
                        }
                        Row {
                            IconButton(onClick = { viewModel.showLabelModal(prod) }) {
                                Icon(Icons.Default.QrCode2, contentDescription = "Etiqueta CODE128/QR", tint = VioletaPrimario)
                            }
                            if (isAdmin || canAdjust) {
                                IconButton(onClick = { kardexTarget = prod }) {
                                    Icon(Icons.Default.History, contentDescription = "Kardex")
                                }
                            }
                            if (canAdjust) {
                                IconButton(onClick = { adjustTarget = prod }) {
                                    Icon(Icons.Default.Add, contentDescription = "Ajustar stock")
                                }
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { deleteOrDeactivateTarget = prod },
                                    modifier = Modifier.testTag("delete_or_deactivate_${prod.id}"),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Desactivar o eliminar", tint = CarmesiError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductFormDialog(
    initial: Product,
    existingProducts: List<Product>,
    suppliers: List<Supplier> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit,
) {
    val context = LocalContext.current
    var nombre by remember { mutableStateOf(initial.nombreProducto) }
    var sku by remember { mutableStateOf(initial.codigoProducto) }
    var barcode by remember { mutableStateOf(initial.codigoBarras) }
    var codigoQr by remember { mutableStateOf(initial.codigoQr) }
    var descripcion by remember { mutableStateOf(initial.descripcion) }
    var caracteristicas by remember { mutableStateOf(initial.caracteristicas) }
    var categoria by remember { mutableStateOf(initial.categoria.ifBlank { "Útiles" }) }
    var subcategoria by remember { mutableStateOf(initial.subcategoria) }
    var marca by remember { mutableStateOf(initial.marca) }
    var proveedorId by remember { mutableStateOf(initial.proveedorId) }
    var proveedorNombre by remember { mutableStateOf(initial.proveedorNombre) }
    var presentacion by remember { mutableStateOf(initial.presentacion.ifBlank { "Unidad" }) }
    var unidadMedida by remember { mutableStateOf(initial.unidadMedida.ifBlank { "Unidad" }) }
    var tallaModelo by remember { mutableStateOf(initial.tallaModelo) }
    var pv by remember { mutableStateOf(if (initial.precioVenta > 0) initial.precioVenta.toString() else "") }
    var precioAntText by remember { mutableStateOf(if (initial.precioAnterior > 0) initial.precioAnterior.toString() else "") }
    var pc by remember { mutableStateOf(if (initial.precioCompraReferencia > 0) initial.precioCompraReferencia.toString() else "") }
    var igvAplicable by remember { mutableStateOf(initial.igvAplicable) }
    var stock by remember { mutableStateOf(initial.stockActual.toString()) }
    var minStock by remember { mutableStateOf(initial.stockMinimo.toString()) }
    var estante by remember { mutableStateOf(initial.estante) }
    var nivel by remember { mutableStateOf(initial.nivel) }
    var posicion by remember { mutableStateOf(initial.posicion) }
    var imagenUrl by remember { mutableStateOf(initial.imagenUrl) }
    val galeriaUrls = remember { mutableStateListOf<String>().apply { addAll(initial.galeriaUrls) } }
    var isActive by remember { mutableStateOf(initial.estado != "Inactivo") }
    var pendienteImagen by remember { mutableStateOf(initial.pendienteImagen) }
    var photoStatus by remember { mutableStateOf<String?>(null) }
    var showBarcodeScanner by remember { mutableStateOf(false) }

    val variants = remember {
        mutableStateListOf<ProductVariant>().apply {
            if (initial.variantes.isNotEmpty()) {
                addAll(initial.variantes)
            } else {
                addAll(initial.coloresDisponibles.map { ProductVariant(nombre = it, stockActual = 0) })
            }
        }
    }
    var newVariantName by remember { mutableStateOf("") }
    var newVariantStock by remember { mutableStateOf("0") }
    var newVariantPrice by remember { mutableStateOf("") }
    var pendingVariantPhotoIdx by remember { mutableIntStateOf(-1) }

    val mainPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageStorageUtils.copyPickerUriToInternalStorage(context, uri, "product_images")
                .onSuccess { path ->
                    imagenUrl = path
                    pendienteImagen = false
                    photoStatus = "Foto principal cargada."
                }
                .onFailure { err ->
                    photoStatus = err.localizedMessage ?: "Error al copiar imagen."
                }
        }
    }

    val galleryPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageStorageUtils.copyPickerUriToInternalStorage(context, uri, "product_gallery")
                .onSuccess { path ->
                    if (!galeriaUrls.contains(path)) galeriaUrls.add(path)
                    pendienteImagen = false
                    photoStatus = "Imagen agregada a la galería (${galeriaUrls.size})."
                }
                .onFailure { err ->
                    photoStatus = err.localizedMessage ?: "Error al copiar imagen de galería."
                }
        }
    }

    val variantPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val idx = pendingVariantPhotoIdx
        pendingVariantPhotoIdx = -1
        if (uri != null && idx in variants.indices) {
            ImageStorageUtils.copyPickerUriToInternalStorage(context, uri, "product_variants")
                .onSuccess { path ->
                    variants[idx] = variants[idx].copy(imagenUrl = path)
                    pendienteImagen = false
                    photoStatus = "Foto de variante '${variants[idx].nombre}' actualizada."
                }
                .onFailure { err ->
                    photoStatus = err.localizedMessage ?: "Error al copiar foto de variante."
                }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            products = existingProducts,
            onDismiss = { showBarcodeScanner = false },
            onProductMatched = { matched ->
                barcode = matched.codigoBarras.ifBlank { matched.codigoProducto }
            },
            scanContextLabel = "Producto",
            onRawCodeScanned = { code -> barcode = code },
        )
    }

    val dupMatch = remember(nombre, sku, barcode) {
        if (nombre.trim().length >= 3) {
            BusinessLogic.findDuplicateProduct(nombre, sku, barcode, existingProducts, initial.id)
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Nuevo Producto" else "Editar ${initial.codigoProducto}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dupMatch != null) {
                    StatusPill("Posible duplicado (${dupMatch.reason}): ${dupMatch.product.nombreProducto}", AmbarFondo, AmbarAlerta)
                }

                // Foto principal + Galería (Photo Picker)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProductThumb(
                        productName = nombre.ifBlank { "Producto" },
                        category = categoria,
                        size = 58.dp,
                        imageUrl = imagenUrl.ifBlank { variants.firstOrNull { it.imagenUrl.isNotBlank() }?.imagenUrl.orEmpty() },
                        pendienteImagen = pendienteImagen && imagenUrl.isBlank(),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                mainPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("product_pick_photo_btn"),
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Foto Principal")
                        }
                        OutlinedButton(
                            onClick = {
                                galleryPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Agregar a Galería (${galeriaUrls.size})")
                        }
                        if (photoStatus != null) {
                            Text(photoStatus!!, style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                        }
                    }
                }
                if (galeriaUrls.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        galeriaUrls.forEachIndexed { idx, gUrl ->
                            Surface(shape = RoundedCornerShape(10.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ProductThumb(productName = nombre, category = categoria, size = 34.dp, imageUrl = gUrl)
                                    IconButton(onClick = { galeriaUrls.removeAt(idx) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Quitar imagen", tint = CarmesiError, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = imagenUrl,
                    onValueChange = {
                        imagenUrl = it
                        if (it.isNotBlank()) pendienteImagen = false
                    },
                    label = { Text("URL o ruta foto principal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Marcar como pendiente de foto", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = pendienteImagen, onCheckedChange = { pendienteImagen = it })
                }

                OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre Comercial *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("Código / SKU (auto)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Cód. Barras") }, modifier = Modifier.weight(1.2f))
                    IconButton(onClick = { showBarcodeScanner = true }, modifier = Modifier.testTag("product_scan_barcode_btn")) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Escanear código de barras", tint = VioletaPrimario)
                    }
                }
                OutlinedTextField(value = codigoQr, onValueChange = { codigoQr = it }, label = { Text("Código QR (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("Categoría:", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CatalogDefaults.canonicalCategories.forEach { c ->
                        FilterChip(selected = categoria == c, onClick = { categoria = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = subcategoria, onValueChange = { subcategoria = it }, label = { Text("Subcategoría") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = marca, onValueChange = { marca = it }, label = { Text("Marca") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                if (suppliers.isNotEmpty()) {
                    Text("Proveedor:", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = proveedorId.isBlank() && proveedorNombre.isBlank(),
                            onClick = { proveedorId = ""; proveedorNombre = "" },
                            label = { Text("Sin asignar") },
                        )
                        suppliers.filter { it.estado == "Activo" }.forEach { sup ->
                            FilterChip(
                                selected = proveedorId == sup.id || proveedorNombre.equals(sup.razonSocial, true),
                                onClick = { proveedorId = sup.id; proveedorNombre = sup.razonSocial },
                                label = { Text(sup.displayName) },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = presentacion, onValueChange = { presentacion = it }, label = { Text("Presentación") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = tallaModelo, onValueChange = { tallaModelo = it }, label = { Text("Talla / Modelo") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Unidad de medida:", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CatalogDefaults.unitMeasures.forEach { u ->
                        FilterChip(selected = unidadMedida == u, onClick = { unidadMedida = u }, label = { Text(u) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = pv, onValueChange = { pv = it }, label = { Text("P. Venta S/") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = precioAntText, onValueChange = { precioAntText = it }, label = { Text("P. Anterior") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pc, onValueChange = { pc = it }, label = { Text("P. Compra Ref.") }, modifier = Modifier.weight(1f))
                }
                if ((pv.toDoubleOrNull() ?: 0.0) <= 0.0) {
                    StatusPill("Sin precio de venta: se guardará pero no se podrá vender hasta completarlo.", AmbarFondo, AmbarAlerta)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Aplica IGV (18%)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = igvAplicable, onCheckedChange = { igvAplicable = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = stock, onValueChange = { stock = it.filter { c -> c.isDigit() } }, label = { Text("Stock Inicial") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStock, onValueChange = { minStock = it.filter { c -> c.isDigit() } }, label = { Text("Stock Mínimo") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = estante, onValueChange = { estante = it }, label = { Text("Estante") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = nivel, onValueChange = { nivel = it }, label = { Text("Nivel") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = posicion, onValueChange = { posicion = it }, label = { Text("Posición") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = descripcion, onValueChange = { descripcion = it }, label = { Text("Descripción de catálogo") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = caracteristicas, onValueChange = { caracteristicas = it }, label = { Text("Características / Especificaciones") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Estado del producto: ${if (isActive) "Activo" else "Inactivo"}", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }

                // Editor de Variantes / Colores con fotos, código, precio y stock
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Colores / Modelos / Variantes (${variants.size})", style = MaterialTheme.typography.titleSmall, color = VioletaPrimario)
                variants.forEachIndexed { idx, variant ->
                    Surface(shape = RoundedCornerShape(12.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ProductThumb(
                                    productName = variant.nombre.ifBlank { "Var" },
                                    category = categoria,
                                    size = 34.dp,
                                    imageUrl = variant.imagenUrl,
                                )
                                OutlinedTextField(
                                    value = variant.nombre,
                                    onValueChange = { variants[idx] = variant.copy(nombre = it) },
                                    label = { Text("Color / Modelo") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f),
                                )
                                OutlinedTextField(
                                    value = variant.stockActual.toString(),
                                    onValueChange = {
                                        variants[idx] = variant.copy(stockActual = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0)
                                    },
                                    label = { Text("Stock") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.7f),
                                )
                                IconButton(onClick = {
                                    pendingVariantPhotoIdx = idx
                                    variantPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Foto variante", tint = VioletaPrimario)
                                }
                                IconButton(onClick = { variants.removeAt(idx) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Quitar variante", tint = CarmesiError)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = variant.codigoBarras,
                                    onValueChange = { variants[idx] = variant.copy(codigoBarras = it) },
                                    label = { Text("Barra var.") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.1f),
                                )
                                OutlinedTextField(
                                    value = if (variant.precioVenta > 0.0) variant.precioVenta.toString() else "",
                                    onValueChange = { variants[idx] = variant.copy(precioVenta = it.toDoubleOrNull() ?: 0.0) },
                                    label = { Text("P. Var S/") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f),
                                )
                                OutlinedTextField(
                                    value = variant.tallaModelo,
                                    onValueChange = { variants[idx] = variant.copy(tallaModelo = it) },
                                    label = { Text("Talla/Mod") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.9f),
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("SKU var.: ${variant.skuVariante.ifBlank { "Auto" }}", style = MonoCodeStyle)
                                FilterChip(
                                    selected = variant.estado != "Inactivo",
                                    onClick = {
                                        val next = if (variant.estado == "Inactivo") "Activo" else "Inactivo"
                                        variants[idx] = variant.copy(estado = next)
                                    },
                                    label = { Text(variant.estado.ifBlank { "Activo" }) },
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newVariantName, onValueChange = { newVariantName = it }, label = { Text("Nuevo color/mod.") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = newVariantStock, onValueChange = { newVariantStock = it.filter { c -> c.isDigit() } }, label = { Text("Stock") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    OutlinedTextField(value = newVariantPrice, onValueChange = { newVariantPrice = it }, label = { Text("P. S/") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    OutlinedButton(
                        onClick = {
                            if (newVariantName.isNotBlank()) {
                                val nextIdx = variants.size + 1
                                val autoSkuVar = if (sku.isNotBlank()) "${sku.trim()}-$nextIdx" else ""
                                variants.add(
                                    ProductVariant(
                                        nombre = newVariantName.trim(),
                                        stockActual = newVariantStock.toIntOrNull() ?: 0,
                                        skuVariante = autoSkuVar,
                                        precioVenta = newVariantPrice.toDoubleOrNull() ?: 0.0,
                                    )
                                )
                                newVariantName = ""
                                newVariantStock = "0"
                                newVariantPrice = ""
                            }
                        },
                    ) { Text("+ Var") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ventaPrice = pv.toDoubleOrNull() ?: 0.0
                    val cleanVariants = variants.map { it.copy(nombre = it.nombre.trim()) }.filter { it.nombre.isNotBlank() }
                    val cleanColors = cleanVariants.filter { it.estado != "Inactivo" }.map { it.nombre }.distinct()
                    val cleanImg = imagenUrl.trim()
                    val stillMissingImg = pendienteImagen && cleanImg.isBlank() && cleanVariants.none { it.imagenUrl.isNotBlank() } && galeriaUrls.isEmpty()
                    onSave(
                        initial.copy(
                            nombreProducto = nombre.trim(),
                            codigoProducto = sku.trim(),
                            codigoBarras = barcode.trim(),
                            codigoQr = codigoQr.trim(),
                            descripcion = descripcion.trim(),
                            caracteristicas = caracteristicas.trim(),
                            categoria = categoria,
                            subcategoria = subcategoria.trim(),
                            marca = marca.trim(),
                            proveedorId = proveedorId.trim(),
                            proveedorNombre = proveedorNombre.trim(),
                            presentacion = presentacion.trim().ifBlank { "Unidad" },
                            unidadMedida = unidadMedida.trim().ifBlank { "Unidad" },
                            tallaModelo = tallaModelo.trim(),
                            coloresDisponibles = cleanColors,
                            variantes = cleanVariants,
                            galeriaUrls = galeriaUrls.toList(),
                            precioVenta = ventaPrice,
                            precioAnterior = precioAntText.toDoubleOrNull() ?: 0.0,
                            precioCompraReferencia = pc.toDoubleOrNull() ?: 0.0,
                            igvAplicable = igvAplicable,
                            stockActual = stock.toIntOrNull() ?: 0,
                            stockMinimo = minStock.toIntOrNull() ?: 5,
                            estante = estante.trim(),
                            nivel = nivel.trim(),
                            posicion = posicion.trim(),
                            imagenUrl = cleanImg,
                            pendienteImagen = stillMissingImg,
                            requiereCompletarPrecio = ventaPrice <= 0.0 && cleanVariants.none { it.precioVenta > 0.0 },
                            estado = if (isActive) "Activo" else "Inactivo",
                        )
                    )
                },
                enabled = nombre.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                modifier = Modifier.testTag("product_save_btn"),
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun TaiLoyImportDialog(
    existingProducts: List<Product>,
    onDismiss: () -> Unit,
    onDownloadTemplate: () -> Unit,
    onExecute: (String, List<Product>, List<Product>, Int, Boolean, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var csvText by remember {
        mutableStateOf("CODIGO,DESCRIPCION,CATEGORIA,CANTIDAD,COSTO,PRECIO_VENTA\nTL-901,Borrador Blanco Artesco x20,Útiles,12,18.00,0.00\nTL-902,Plumón Indeleble Pilot Negro,Oficina,8,22.50,0.00")
    }
    var previewResult by remember { mutableStateOf<ImportPreviewResult?>(null) }
    var parseError by remember { mutableStateOf<String?>(null) }
    var overwritePrices by remember { mutableStateOf(false) }
    var overwriteStock by remember { mutableStateOf(true) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            parseError = null
            ExcelCatalogImporter.parseUri(context, uri, existingProducts)
                .onSuccess { preview ->
                    previewResult = preview
                }
                .onFailure { err ->
                    parseError = err.localizedMessage ?: "No se pudo leer el archivo .xlsx o .csv."
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importación Excel .xlsx / CSV (Sin Límite)") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Lee libros Excel .xlsx nativos (multi-hoja) o CSV/TSV. Productos sin precio quedan marcados para revisión.",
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
                            filePickerLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "*/*",
                                )
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("import_xlsx_file_btn"),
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

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sumar stock a existentes", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = overwriteStock, onCheckedChange = { overwriteStock = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Actualizar precios existentes (> 0)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = overwritePrices, onCheckedChange = { overwritePrices = it })
                }

                val preview = previewResult
                if (preview != null) {
                    Surface(shape = RoundedCornerShape(12.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Previsualización: ${preview.fileName}", style = MaterialTheme.typography.titleSmall)
                            if (preview.detectedSheets.isNotEmpty()) {
                                Text("Hojas: ${preview.detectedSheets.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                            }
                            Text("• Nuevos a crear: ${preview.newProducts.size}", style = MaterialTheme.typography.bodySmall, color = EsmeraldaExito)
                            Text("• Existentes detectados: ${preview.matchedExistingProducts.size}", style = MaterialTheme.typography.bodySmall, color = VioletaPrimario)
                            Text("• Posibles duplicados (revisar): ${preview.duplicateCandidateCount}", style = MaterialTheme.typography.bodySmall, color = AmbarAlerta)
                            Text("• Pendientes de precio: ${preview.pendingPriceCount} · Sin foto: ${preview.pendingImageCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Filas incompletas/omitidas: ${preview.incompleteCount}", style = MaterialTheme.typography.bodySmall, color = CarmesiError)
                            preview.errorMessages.take(4).forEach { err ->
                                Text("• $err", style = MaterialTheme.typography.labelSmall, color = CarmesiError)
                            }
                            preview.sheetNotes.forEach { note ->
                                Text("• $note", style = MaterialTheme.typography.labelSmall)
                            }
                            if (preview.rows.isNotEmpty()) {
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                preview.rows.take(5).forEach { r ->
                                    Text(
                                        "F${r.rowNumber} [${r.status.label}] ${r.product.nombreProducto.take(28)} (${r.product.stockActual}u)",
                                        style = MonoCodeStyle,
                                    )
                                }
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
                        previewResult = ExcelCatalogImporter.parseDelimitedText(
                            fileName = "import_tailoy.csv",
                            rawText = csvText,
                            existingProducts = existingProducts,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("1. Previsualizar") }
            } else {
                Button(
                    onClick = {
                        onExecute(
                            preview.fileName,
                            preview.newProducts,
                            preview.matchedExistingProducts,
                            preview.incompleteCount,
                            overwritePrices,
                            overwriteStock,
                        )
                    },
                    enabled = preview.newProducts.isNotEmpty() || preview.matchedExistingProducts.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = EsmeraldaExito),
                ) { Text("2. Ejecutar Carga (${preview.newProducts.size + preview.matchedExistingProducts.size})") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// =====================================================================
// MODULE 4: INGRESO DE MERCADERÍA (Directo vs O.C.)
// =====================================================================
@Composable
fun AdminGoodsReceiptScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val isAdmin = state.effectiveRole == AppRole.ADMINISTRADOR
    val canCreateInlineProduct = isAdmin || state.workerPermissions.canCreateProducts

    var modo by remember { mutableStateOf("Directo") }
    var selectedSupplier by remember { mutableStateOf<Supplier?>(state.suppliers.firstOrNull { it.estado == "Activo" } ?: state.suppliers.firstOrNull()) }
    var selectedPo by remember { mutableStateOf<PurchaseOrder?>(null) }
    var prodSearch by remember { mutableStateOf("") }
    var selectedProd by remember { mutableStateOf<Product?>(state.products.firstOrNull()) }
    var selectedVariantName by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("10") }
    var costText by remember { mutableStateOf("5.00") }
    var fechaIngreso by remember { mutableStateOf(BusinessLogic.todayLimaIso()) }
    var estante by remember { mutableStateOf("") }
    var obs by remember { mutableStateOf("") }
    var showReceiptScanner by remember { mutableStateOf(false) }
    var creatingInlineProduct by remember { mutableStateOf<Product?>(null) }
    val lines = remember { mutableStateListOf<GoodsReceiptLineItem>() }

    val matchingProducts = remember(state.products, prodSearch) {
        val q = prodSearch.trim().lowercase()
        if (q.isEmpty()) state.products.take(20)
        else state.products.filter { p ->
            p.nombreProducto.lowercase().contains(q) ||
                p.codigoProducto.lowercase().contains(q) ||
                p.codigoBarras.lowercase().contains(q) ||
                p.codigoQr.lowercase().contains(q) ||
                p.variantes.any { v ->
                    v.codigoBarras.lowercase().contains(q) || v.skuVariante.lowercase().contains(q)
                }
        }.take(25)
    }

    if (showReceiptScanner) {
        BarcodeScannerDialog(
            products = state.products,
            onDismiss = { showReceiptScanner = false },
            onProductMatched = { prod ->
                selectedProd = prod
                selectedVariantName = ""
                costText = prod.precioCompraReferencia.toString()
            },
            scanContextLabel = "Ingreso",
        )
    }

    if (creatingInlineProduct != null && canCreateInlineProduct) {
        ProductFormDialog(
            initial = creatingInlineProduct!!,
            existingProducts = state.products,
            suppliers = state.suppliers,
            onDismiss = { creatingInlineProduct = null },
            onSave = { newProd ->
                viewModel.saveProduct(newProd)
                creatingInlineProduct = null
            },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow("Ingreso de Mercadería", "Busca en todo el catálogo, registra variantes, stock y Kardex")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = modo == "Directo", onClick = { modo = "Directo"; selectedPo = null }, label = { Text("Ingreso Directo") })
                FilterChip(selected = modo == "OC", onClick = { modo = "OC" }, label = { Text("Recepción desde O.C.") })
            }
        }
        if (modo == "OC") {
            item {
                val pendingOcs = state.purchaseOrders.filter { it.estado in listOf("Pendiente", "Parcial") }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingOcs.forEach { po ->
                        FilterChip(
                            selected = selectedPo?.id == po.id,
                            onClick = {
                                selectedPo = po
                                lines.clear()
                                po.items.forEach { item ->
                                    val rem = (item.cantidadSolicitada - item.cantidadRecibida).coerceAtLeast(0)
                                    if (rem > 0) {
                                        lines.add(
                                            GoodsReceiptLineItem(
                                                productoId = item.productoId,
                                                codigoProducto = item.codigoProducto,
                                                nombreProducto = item.nombreProducto,
                                                cantidad = rem,
                                                precioCompra = item.precioCompraEstimado,
                                                subtotal = BusinessLogic.round2(rem * item.precioCompraEstimado),
                                            )
                                        )
                                    }
                                }
                            },
                            label = { Text("${po.numeroOrden} (${po.proveedorNombre})") },
                        )
                    }
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Proveedor:", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.suppliers.filter { it.estado == "Activo" }.forEach { sup ->
                            FilterChip(selected = selectedSupplier?.id == sup.id, onClick = { selectedSupplier = sup }, label = { Text(sup.displayName) })
                        }
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Agregar Producto al Ingreso", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (canCreateInlineProduct) {
                                OutlinedButton(
                                    onClick = {
                                        creatingInlineProduct = Product(
                                            proveedorId = selectedSupplier?.id.orEmpty(),
                                            proveedorNombre = selectedSupplier?.razonSocial.orEmpty(),
                                        )
                                    },
                                    modifier = Modifier.testTag("receipt_new_product_btn"),
                                ) {
                                    Text("+ Producto")
                                }
                            }
                            OutlinedButton(
                                onClick = { showReceiptScanner = true },
                                modifier = Modifier.testTag("receipt_scan_btn"),
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Escanear")
                            }
                        }
                    }
                    OutlinedTextField(
                        value = prodSearch,
                        onValueChange = { prodSearch = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text("Buscar producto (nombre, SKU, barras o QR)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("receipt_product_search"),
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        matchingProducts.forEach { prod ->
                            FilterChip(
                                selected = selectedProd?.id == prod.id,
                                onClick = {
                                    selectedProd = prod
                                    selectedVariantName = ""
                                    costText = prod.precioCompraReferencia.toString()
                                },
                                label = { Text("${prod.codigoProducto} ${prod.nombreProducto.take(18)}") },
                            )
                        }
                    }
                    val activeVariants = selectedProd?.effectiveActiveVariants.orEmpty()
                    if (activeVariants.isNotEmpty()) {
                        Text("Variante (opcional):", style = MaterialTheme.typography.labelSmall, color = VioletaPrimario)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = selectedVariantName.isBlank(),
                                onClick = { selectedVariantName = "" },
                                label = { Text("General") },
                            )
                            activeVariants.forEach { v ->
                                FilterChip(
                                    selected = selectedVariantName == v.nombre,
                                    onClick = { selectedVariantName = v.nombre },
                                    label = { Text("${v.nombre} (${v.stockActual}u)") },
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyText, onValueChange = { qtyText = it.filter { c -> c.isDigit() } }, label = { Text("Cantidad") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("Costo Unit. S/") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = estante, onValueChange = { estante = it }, label = { Text("Estante") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = fechaIngreso, onValueChange = { fechaIngreso = it }, label = { Text("Fecha (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = obs, onValueChange = { obs = it }, label = { Text("Observación / Guía") }, singleLine = true, modifier = Modifier.weight(1.4f))
                    }
                    OutlinedButton(
                        onClick = {
                            val p = selectedProd ?: return@OutlinedButton
                            val q = (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1)
                            val c = costText.toDoubleOrNull() ?: p.precioCompraReferencia
                            lines.add(
                                GoodsReceiptLineItem(
                                    productoId = p.id,
                                    codigoProducto = p.codigoProducto,
                                    nombreProducto = p.nombreProducto,
                                    cantidad = q,
                                    precioCompra = c,
                                    subtotal = BusinessLogic.round2(q * c),
                                    varianteNombre = selectedVariantName,
                                )
                            )
                        },
                    ) { Text("+ Agregar Línea") }
                }
            }
        }

        if (lines.isNotEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        lines.forEach { l ->
                            val varSuffix = if (l.varianteNombre.isNotBlank()) " (${l.varianteNombre})" else ""
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${l.cantidad}x ${l.nombreProducto}$varSuffix", style = MaterialTheme.typography.bodySmall)
                                Text(BusinessLogic.formatMoney(l.subtotal), style = MonoCodeStyle)
                            }
                        }
                        HorizontalDivider()
                        Button(
                            onClick = {
                                viewModel.recordGoodsReceipt(
                                    modo = modo,
                                    supplier = selectedSupplier,
                                    po = selectedPo,
                                    obs = obs,
                                    items = lines.toList(),
                                    estante = estante,
                                    nivel = "",
                                    posicion = "",
                                    fechaIngreso = fechaIngreso,
                                )
                                lines.clear()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Registrar Ingreso ING-XXX (${BusinessLogic.formatMoney(lines.sumOf { it.subtotal })})") }
                    }
                }
            }
        }

        item { Text("Historial de Ingresos (${state.goodsReceipts.size})", style = MaterialTheme.typography.titleMedium) }
        items(state.goodsReceipts.take(12), key = { it.id }) { rec ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("${rec.numeroIngreso} (${rec.modo}) · ${rec.fechaIngreso.ifBlank { "-" }}", style = MonoCodeStyle, color = VioletaPrimario)
                        Text(rec.proveedorNombre, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(BusinessLogic.formatMoney(rec.totalIngreso), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle))
                }
            }
        }
    }
}

// =====================================================================
// MODULE 5: PEDIDOS POR ENCARGO (3+1 Tabs, Abonos, Entregar -> Venta)
// =====================================================================
@Composable
fun AdminOrdersScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val tabs = listOf("Pendiente", "En Proceso", "Listo", "Historial")
    var selectedTab by remember { mutableIntStateOf(0) }
    var paymentTarget by remember { mutableStateOf<OrderRecord?>(null) }
    var deliverTarget by remember { mutableStateOf<OrderRecord?>(null) }

    val filteredOrders = remember(state.orders, selectedTab) {
        when (selectedTab) {
            0 -> state.orders.filter { it.estado == "Pendiente" }
            1 -> state.orders.filter { it.estado == "En Proceso" }
            2 -> state.orders.filter { it.estado == "Listo" }
            else -> state.orders.filter { it.estado in listOf("Entregado", "Cancelado") }
        }
    }

    if (paymentTarget != null) {
        var monto by remember { mutableStateOf(paymentTarget!!.saldoPendiente.toString()) }
        var metodo by remember { mutableStateOf("Efectivo") }
        var ref by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Registrar Abono ${paymentTarget!!.codigoPedido}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Saldo pendiente: ${BusinessLogic.formatMoney(paymentTarget!!.saldoPendiente)}")
                    OutlinedTextField(value = monto, onValueChange = { monto = it }, label = { Text("Monto Abono S/") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = metodo == "Efectivo", onClick = { metodo = "Efectivo" }, label = { Text("Efectivo") })
                        FilterChip(selected = metodo == "Yape", onClick = { metodo = "Yape" }, label = { Text("Yape") })
                    }
                    if (metodo == "Yape") {
                        OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("N° Operación Yape") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addOrderPayment(paymentTarget!!, monto.toDoubleOrNull() ?: 0.0, metodo, ref, metodo == "Yape")
                        paymentTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Registrar Abono") }
            },
            dismissButton = { TextButton(onClick = { paymentTarget = null }) { Text("Cancelar") } },
        )
    }

    if (deliverTarget != null) {
        var metodo by remember { mutableStateOf(deliverTarget!!.metodoPago.ifBlank { "Efectivo" }) }
        AlertDialog(
            onDismissRequest = { deliverTarget = null },
            title = { Text("Entregar ${deliverTarget!!.codigoPedido} -> Venta") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Generará comprobante V-XXXXXX, consumirá reserva/stock y sumará puntos al cliente.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = metodo == "Efectivo", onClick = { metodo = "Efectivo" }, label = { Text("Efectivo") })
                        FilterChip(selected = metodo == "Yape", onClick = { metodo = "Yape" }, label = { Text("Yape") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deliverOrderAsSale(deliverTarget!!, metodo)
                        deliverTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EsmeraldaExito),
                ) { Text("Entregar y Facturar") }
            },
            dismissButton = { TextButton(onClick = { deliverTarget = null }) { Text("Cancelar") } },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEachIndexed { idx, t ->
                FilterChip(selected = selectedTab == idx, onClick = { selectedTab = idx }, label = { Text(t) })
            }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filteredOrders, key = { it.id }) { order ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${order.codigoPedido} · ${order.clienteNombre}", style = MaterialTheme.typography.titleSmall)
                            StatusPill(order.estadoPago, if (order.saldoPendiente <= 0) EsmeraldaFondo else AmbarFondo, if (order.saldoPendiente <= 0) EsmeraldaExito else AmbarAlerta)
                        }
                        Text("${order.tipoPedido} · Entrega: ${order.fechaEntrega} ${order.horaEntrega} (${order.modalidadEntrega})", style = MaterialTheme.typography.bodySmall)
                        Text("Total: ${BusinessLogic.formatMoney(order.totalEstimado)} | Saldo: ${BusinessLogic.formatMoney(order.saldoPendiente)}", style = MonoCodeStyle)
                        if (order.numeroVenta.isNotBlank()) {
                            Text("Facturado como: ${order.numeroVenta}", style = MonoCodeStyle, color = EsmeraldaExito)
                        }
                        if (order.estado !in listOf("Entregado", "Cancelado")) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { paymentTarget = order }) { Text("Abono / Yape") }
                                if (order.estado == "Pendiente") {
                                    OutlinedButton(onClick = { viewModel.updateOrderStatus(order, "En Proceso", "En preparación") }) { Text("En Proceso") }
                                }
                                if (order.estado in listOf("Pendiente", "En Proceso")) {
                                    OutlinedButton(onClick = { viewModel.updateOrderStatus(order, "Listo", "Listo para entregar") }) { Text("Marcar Listo") }
                                }
                                Button(
                                    onClick = { deliverTarget = order },
                                    colors = ButtonDefaults.buttonColors(containerColor = EsmeraldaExito),
                                ) { Text("Entregar -> Venta") }
                                TextButton(onClick = { viewModel.updateOrderStatus(order, "Cancelado", "Cancelado por tienda") }) {
                                    Text("Cancelar", color = CarmesiError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
