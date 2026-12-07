package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.StoreConfig
import com.example.domain.BusinessLogic
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.BordeTarjeta
import com.example.ui.theme.CarmesiError
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.LavandaActiva
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.VioletaPrimario
import com.example.util.ExportAndTicketUtils
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import kotlin.math.abs

/**
 * BarcodeScannerDialog:
 * Supports live CameraX + MLKit BarcodeScanning with runtime CAMERA permission,
 * USB/Bluetooth HID keyboard wedge input, and manual SKU/barcode lookup (1500ms cooldown).
 */
@Composable
fun BarcodeScannerDialog(
    products: List<Product>,
    onDismiss: () -> Unit,
    onProductMatched: (Product) -> Unit,
    scanContextLabel: String = "Búsqueda",
    onRawCodeScanned: ((String) -> Unit)? = null,
    isClientReadOnly: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useCamera by remember { mutableStateOf(hasCameraPerm) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var lastScanMs by remember { mutableLongStateOf(0L) }
    var lastDetectedCode by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        useCamera = granted
        if (!granted) {
            errorMsg = "Permiso de cámara denegado. Puedes usar lector USB/Bluetooth o búsqueda manual."
        }
    }

    val barcodeScanner = remember {
        runCatching {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build()
            BarcodeScanning.getClient(options)
        }.getOrNull()
    }

    DisposableEffect(barcodeScanner) {
        onDispose {
            runCatching { barcodeScanner?.close() }
        }
    }

    val matching = remember(query, products) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) products.take(10)
        else products.filter { p ->
            p.codigoBarras.lowercase().contains(q) ||
                p.codigoProducto.lowercase().contains(q) ||
                p.codigoQr.lowercase().contains(q) ||
                p.nombreProducto.lowercase().contains(q) ||
                p.variantes.any { v ->
                    v.codigoBarras.lowercase().contains(q) ||
                        v.skuVariante.lowercase().contains(q)
                }
        }.take(12)
    }

    fun submitCode(raw: String, fromCamera: Boolean = false) {
        val now = System.currentTimeMillis()
        if (fromCamera && now - lastScanMs < 1500L) return
        val code = raw.trim()
        if (code.isBlank()) return
        lastScanMs = now
        lastDetectedCode = code

        val lookup = BusinessLogic.findProductAndVariantByCode(code, products)
        if (lookup != null) {
            onProductMatched(lookup.product)
            onDismiss()
        } else if (!isClientReadOnly && onRawCodeScanned != null && fromCamera) {
            onRawCodeScanned(code)
            onDismiss()
        } else {
            query = code
            errorMsg = if (isClientReadOnly) {
                "No encontramos este producto. Puedes buscarlo por su nombre o categoría"
            } else {
                "No se encontró '$code' en el catálogo."
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, BordeTarjeta),
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = VioletaPrimario)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Escáner · $scanContextLabel", style = MaterialTheme.typography.titleMedium)
                            Text("Cámara ML Kit + Lector USB HID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar escáner")
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useCamera && hasCameraPerm,
                        onClick = {
                            if (hasCameraPerm) {
                                useCamera = true
                                cameraError = null
                            } else {
                                permLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (hasCameraPerm) "Cámara en vivo" else "Permitir Cámara") },
                    )
                    FilterChip(
                        selected = !useCamera,
                        onClick = { useCamera = false },
                        label = { Text("USB / Manual") },
                    )
                }

                if (useCamera && hasCameraPerm && cameraError == null) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                runCatching {
                                    val scanner = checkNotNull(barcodeScanner) { "Escáner ML Kit no disponible en este dispositivo." }
                                    val controller = LifecycleCameraController(ctx).apply {
                                        setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
                                        setImageAnalysisAnalyzer(
                                            ContextCompat.getMainExecutor(ctx),
                                            MlKitAnalyzer(
                                                listOf(scanner),
                                                CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                                                ContextCompat.getMainExecutor(ctx),
                                            ) { result ->
                                                val barcodes = result?.getValue(scanner)
                                                val value = barcodes?.firstOrNull()?.rawValue
                                                if (!value.isNullOrBlank()) {
                                                    submitCode(value, fromCamera = true)
                                                }
                                            },
                                        )
                                        bindToLifecycle(lifecycleOwner)
                                    }
                                    previewView.controller = controller
                                }.onFailure { err ->
                                    cameraError = err.localizedMessage ?: "Cámara no disponible en este equipo."
                                }
                                previewView
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                        ) {
                            Text(
                                "Apunta al código de barras o QR (cooldown 1.5s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                } else if (cameraError != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(shape = RoundedCornerShape(12.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                        Text(
                            "Cámara no disponible ($cameraError). Usa lector USB/Bluetooth o escribe el código abajo.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        errorMsg = null
                    },
                    label = {
                        Text(
                            if (isClientReadOnly) "Código de barras o nombre del producto"
                            else "Código de barras, SKU o nombre"
                        )
                    },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { submitCode(query, fromCamera = false) },
                            modifier = Modifier.testTag("scanner_submit_btn"),
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Buscar producto")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitCode(query, fromCamera = false) }),
                    modifier = Modifier.fillMaxWidth().testTag("scanner_input"),
                )
                if (errorMsg != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = CarmesiError,
                        modifier = Modifier.testTag("scanner_error_msg"),
                    )
                    if (!isClientReadOnly && onRawCodeScanned != null && lastDetectedCode.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                onRawCodeScanned(lastDetectedCode)
                                onDismiss()
                            },
                        ) {
                            Text("Usar código '$lastDetectedCode'")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(matching, key = { it.id.ifEmpty { it.codigoProducto } }) { prod ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    onProductMatched(prod)
                                    onDismiss()
                                }
                                .testTag("scanner_match_${prod.id.ifEmpty { prod.codigoProducto }}"),
                            shape = RoundedCornerShape(14.dp),
                            color = LavandaTarjeta,
                            border = BorderStroke(1.dp, BordeFuerte),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isClientReadOnly) {
                                    ProductThumb(
                                        productName = prod.nombreProducto,
                                        category = prod.categoria,
                                        size = 40.dp,
                                        imageUrl = prod.resolvedPrimaryImage,
                                        pendienteImagen = prod.pendienteImagen && prod.resolvedPrimaryImage.isBlank(),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.nombreProducto, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    if (isClientReadOnly) {
                                        val availLabel = if (prod.stockDisponible > 0) "Disponible" else "Por encargo"
                                        Text(
                                            "${prod.marca.ifBlank { prod.categoria }} · $availLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Text(
                                            "${prod.codigoProducto} · Barra: ${prod.codigoBarras.ifBlank { "-" }}",
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    BusinessLogic.formatMoney(prod.precioVenta),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle),
                                    color = VioletaPrimario,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * LabelGeneratorModal (Cap. 4.4):
 * Renders deterministic CODE128 bar pattern and QR matrix using Jetpack Compose Canvas.
 */
@Composable
fun LabelGeneratorDialog(
    product: Product,
    onDismiss: () -> Unit,
) {
    val codeValue = product.codigoBarras.ifBlank { product.codigoProducto }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, BordeTarjeta),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Etiqueta CODE128 + QR", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar etiqueta")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, BordeFuerte),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "LIBRERÍA MARÍA JOSÉ",
                            style = MaterialTheme.typography.labelSmall,
                            color = VioletaPrimario,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            product.nombreProducto,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.Black,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            BusinessLogic.formatMoney(product.precioVenta),
                            style = MaterialTheme.typography.headlineMedium.merge(TabularMoneyStyle),
                            color = VioletaPrimario,
                        )
                        Spacer(Modifier.height(10.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .background(PureWhite)
                        ) {
                            val totalBars = 48
                            val unitW = size.width / (totalBars * 1.5f)
                            var x = 4f
                            for (i in 0 until totalBars) {
                                val ch = codeValue[i % codeValue.length].code
                                val thick = ((ch + i * 7) % 3 + 1) * unitW * 0.45f
                                if (i % 2 == 0 || (ch + i) % 3 == 0) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(x, 0f),
                                        size = Size(thick, size.height),
                                    )
                                }
                                x += thick + unitW * 0.45f
                                if (x > size.width - 8f) break
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(codeValue, style = MonoCodeStyle, color = Color.Black)
                        Spacer(Modifier.height(12.dp))
                        Canvas(modifier = Modifier.size(88.dp)) {
                            val grid = 15
                            val cell = size.width / grid
                            val seed = codeValue.hashCode()
                            for (r in 0 until grid) {
                                for (c in 0 until grid) {
                                    val isFinder = (r < 4 && c < 4) || (r < 4 && c >= grid - 4) || (r >= grid - 4 && c < 4)
                                    val bit = abs((seed * 31 + r * 17 + c * 13)) % 2 == 0
                                    if (isFinder || bit) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(c * cell, r * cell),
                                            size = Size(cell * 0.92f, cell * 0.92f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) {
                    Text("Listo")
                }
            }
        }
    }
}

/**
 * TicketModalDialog:
 * Thermal 58mm/80mm preview with store logo, Trujillo address, itemized columns,
 * PDF share, Android PrintManager print action, and WhatsApp dispatch.
 */
@Composable
fun TicketModalDialog(
    sale: Sale,
    store: StoreConfig,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    var widthMm by remember { mutableIntStateOf(80) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, BordeTarjeta),
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Comprobante ${sale.numeroVenta}", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar ticket")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = widthMm == 58,
                        onClick = { widthMm = 58 },
                        label = { Text("58 mm") },
                    )
                    FilterChip(
                        selected = widthMm == 80,
                        onClick = { widthMm = 80 },
                        label = { Text("80 mm") },
                    )
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, BordeFuerte),
                    modifier = Modifier.fillMaxWidth(if (widthMm == 58) 0.84f else 1f),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MjLogoBadge(size = 36.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            store.nombreComercial.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = VioletaPrimario,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "RUC ${store.rucTienda} · Tel. ${store.telefonoTienda}",
                            style = MonoCodeStyle.copy(fontSize = 10.sp),
                            color = Color.DarkGray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            store.direccionTienda,
                            style = MonoCodeStyle.copy(fontSize = 9.5.sp),
                            color = Color.DarkGray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "Control comercial interno (${widthMm}mm) · No CPE SUNAT",
                            style = MonoCodeStyle.copy(fontSize = 9.sp),
                            color = Color.Gray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                            Text("Ticket: ${sale.numeroVenta} (${sale.origen})", style = MonoCodeStyle, color = Color.Black)
                            Text("Cliente: ${sale.clienteNombre}", style = MonoCodeStyle, color = Color.Black)
                            Text("Pago: ${sale.metodoPago} ${sale.referenciaPago}", style = MonoCodeStyle, color = Color.Black)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cant / Producto", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp), color = Color.Black, modifier = Modifier.weight(1f))
                            Text("Subt.", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp), color = Color.Black)
                        }
                        Spacer(Modifier.height(4.dp))
                        sale.items.forEach { item ->
                            val colorSuffix = if (item.colorSeleccionado.isNotBlank()) " [${item.colorSeleccionado}]" else ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "${item.cantidad}x ${item.nombre}$colorSuffix",
                                    style = MonoCodeStyle,
                                    color = Color.Black,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    BusinessLogic.formatMoney(item.subtotal),
                                    style = MonoCodeStyle,
                                    color = Color.Black,
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal:", style = MonoCodeStyle, color = Color.DarkGray)
                            Text(BusinessLogic.formatMoney(sale.subtotal), style = MonoCodeStyle, color = Color.Black)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("IGV (18%):", style = MonoCodeStyle, color = Color.DarkGray)
                            Text(BusinessLogic.formatMoney(sale.igv), style = MonoCodeStyle, color = Color.Black)
                        }
                        if (sale.descuentoTotal > 0.0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Descuento Promos:", style = MonoCodeStyle, color = EsmeraldaExito)
                                Text("-${BusinessLogic.formatMoney(sale.descuentoTotal)}", style = MonoCodeStyle, color = EsmeraldaExito)
                            }
                        }
                        if (sale.descuentoPuntos > 0.0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Canje Puntos:", style = MonoCodeStyle, color = EsmeraldaExito)
                                Text("-${BusinessLogic.formatMoney(sale.descuentoPuntos)}", style = MonoCodeStyle, color = EsmeraldaExito)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("TOTAL:", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = Color.Black)
                            Text(BusinessLogic.formatMoney(sale.total), style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = VioletaPrimario)
                        }
                        if (sale.vuelto > 0.0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Vuelto:", style = MonoCodeStyle, color = Color.DarkGray)
                                Text(BusinessLogic.formatMoney(sale.vuelto), style = MonoCodeStyle, color = Color.Black)
                            }
                        }
                        if (sale.puntosGanados > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Puntos acumulados: +${sale.puntosGanados} pts",
                                style = MonoCodeStyle,
                                color = EsmeraldaExito,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            ExportAndTicketUtils.generateAndShareTicketPdf(context, sale, store, widthMm)
                                .onSuccess { onFeedback("PDF $it generado (${widthMm}mm).") }
                                .onFailure { onFeedback(it.message ?: "Error al generar PDF.") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                    Button(
                        onClick = {
                            ExportAndTicketUtils.printTicketPdf(context, sale, store, widthMm)
                                .onSuccess { onFeedback("Enviando ticket $it a impresión Android.") }
                                .onFailure { onFeedback(it.message ?: "Error al imprimir.") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EsmeraldaExito),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Imprimir")
                    }
                    OutlinedButton(
                        onClick = {
                            val summary = buildString {
                                append("Librería y Bazar María José\n")
                                append("Ticket: ${sale.numeroVenta}\n")
                                append("Cliente: ${sale.clienteNombre}\n")
                                append("Total: ${BusinessLogic.formatMoney(sale.total)}\n")
                                append("Pago: ${sale.metodoPago}\n")
                                append("¡Gracias por tu compra!")
                            }
                            ExportAndTicketUtils.openWhatsApp(context, store.whatsappTienda, summary)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp")
                    }
                }
            }
        }
    }
}
