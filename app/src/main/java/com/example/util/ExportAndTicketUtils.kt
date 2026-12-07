package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.CashMovement
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.GoodsReceipt
import com.example.data.model.KardexMovement
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.ReturnRecord
import com.example.data.model.Sale
import com.example.data.model.SchoolList
import com.example.data.model.StoreConfig
import com.example.data.model.Supplier
import com.example.domain.BusinessLogic
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

enum class OfficialReportType(val number: Int, val title: String, val fileSlug: String) {
    INVENTARIO_GENERAL(1, "1. Inventario General", "01_inventario_general"),
    REGISTRO_PRODUCTOS(2, "2. Registro Productos", "02_registro_productos"),
    INGRESOS_MERCADERIA(3, "3. Ingresos de Mercadería", "03_ingresos_mercaderia"),
    VENTAS(4, "4. Ventas", "04_ventas"),
    DETALLE_VENTAS(5, "5. Detalle de Ventas", "05_detalle_ventas"),
    MOVIMIENTOS_INV(6, "6. Movimientos Inventario", "06_movimientos_inventario"),
    KARDEX_PRODUCTO(7, "7. Kardex por Producto", "07_kardex_producto"),
    PROVEEDORES_COMPRAS(8, "8. Proveedores y Compras", "08_proveedores_compras"),
    CLIENTES_PUNTOS(9, "9. Clientes y Puntos", "09_clientes_puntos"),
    PEDIDOS_ENCARGO(10, "10. Pedidos Encargo", "10_pedidos_encargo"),
    LISTAS_ESCOLARES(11, "11. Listas Escolares", "11_listas_escolares"),
    GASTOS(12, "12. Gastos", "12_gastos"),
    CAJA_MOVIMIENTOS(13, "13. Caja y Movimientos", "13_caja_movimientos"),
    DEVOLUCIONES(14, "14. Devoluciones y Cambios", "14_devoluciones"),
    TOP_PRODUCTOS(15, "15. Top Productos Netos", "15_top_productos"),
}

data class FullExportDataSet(
    val storeConfig: StoreConfig,
    val products: List<Product>,
    val sales: List<Sale>,
    val kardex: List<KardexMovement>,
    val suppliers: List<Supplier>,
    val purchaseOrders: List<PurchaseOrder>,
    val receipts: List<GoodsReceipt>,
    val orders: List<OrderRecord>,
    val cashMovements: List<CashMovement>,
    val returns: List<ReturnRecord>,
    val expenses: List<Expense>,
    val customers: List<Customer>,
    val schoolLists: List<SchoolList>,
)

object ExportAndTicketUtils {

    fun buildReportSpreadsheetXml(
        reportType: OfficialReportType,
        data: FullExportDataSet,
    ): String {
        val headers: List<String>
        val rows: List<List<String>>
        val moneyFmt = { v: Double -> "S/ ${String.format(Locale.US, "%,.2f", BusinessLogic.round2(v))}" }

        when (reportType) {
            OfficialReportType.INVENTARIO_GENERAL, OfficialReportType.REGISTRO_PRODUCTOS -> {
                headers = listOf(
                    "Código", "Producto", "Categoría", "Subcategoría", "Marca", "Proveedor",
                    "Unidad Medida", "Presentación", "Talla/Modelo",
                    "Stock Actual", "Reservado", "Disponible", "Mínimo",
                    "Costo Ref.", "Precio Venta", "IGV", "Valorización", "Ubicación",
                    "Estado", "Cód. Barras", "Código QR", "Colores / Variantes"
                )
                rows = data.products.map { p ->
                    val variantSummary = if (p.variantes.isNotEmpty()) {
                        p.variantes.joinToString("; ") { v ->
                            val pricePart = if (v.precioVenta > 0.0) " ${moneyFmt(v.precioVenta)}" else ""
                            "${v.nombre}(${v.stockActual}u$pricePart)"
                        }
                    } else p.coloresDisponibles.joinToString(", ")
                    listOf(
                        p.codigoProducto, p.nombreProducto, p.categoria, p.subcategoria, p.marca, p.proveedorNombre,
                        p.unidadMedida, p.presentacion, p.tallaModelo,
                        p.stockActual.toString(), p.cantidadReservada.toString(), p.stockDisponible.toString(), p.stockMinimo.toString(),
                        moneyFmt(p.precioCompraReferencia), moneyFmt(p.precioVenta),
                        if (p.igvAplicable) "Sí (18%)" else "Exonerado",
                        moneyFmt(p.stockActual * p.precioCompraReferencia), p.ubicacionTexto, p.estado,
                        p.codigoBarras, p.codigoQr, variantSummary
                    )
                }
            }
            OfficialReportType.INGRESOS_MERCADERIA -> {
                headers = listOf("N° Ingreso", "Fecha Lima", "Modo", "Proveedor", "O.C.", "Items", "Total Ingreso")
                rows = data.receipts.map { r ->
                    listOf(
                        r.numeroIngreso,
                        BusinessLogic.formatLimaDateTime(r.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                        r.modo, r.proveedorNombre, r.numeroOrden.ifBlank { "-" },
                        r.items.sumOf { it.cantidad }.toString(), moneyFmt(r.totalIngreso)
                    )
                }
            }
            OfficialReportType.VENTAS -> {
                headers = listOf("N° Venta", "Fecha Lima", "Cliente", "Método", "Subtotal", "Desc.", "Desc. Puntos", "IGV (18%)", "Total", "Origen", "Estado")
                rows = data.sales.map { s ->
                    listOf(
                        s.numeroVenta,
                        BusinessLogic.formatLimaDateTime(s.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                        s.clienteNombre, s.metodoPago,
                        moneyFmt(s.subtotal), moneyFmt(s.descuentoTotal), moneyFmt(s.descuentoPuntos),
                        moneyFmt(s.igv), moneyFmt(s.total), s.origen, s.estado
                    )
                }
            }
            OfficialReportType.DETALLE_VENTAS -> {
                headers = listOf("N° Venta", "Fecha Lima", "SKU", "Producto", "Cantidad", "P. Original", "P. Venta", "Desc. Línea", "Subtotal")
                rows = data.sales.flatMap { s ->
                    val fecha = BusinessLogic.formatLimaDateTime(s.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    s.items.map { item ->
                        listOf(
                            s.numeroVenta, fecha, item.codigoProducto, item.nombre,
                            item.cantidad.toString(), moneyFmt(item.precioOriginal), moneyFmt(item.precioVenta),
                            moneyFmt(item.descuentoLinea), moneyFmt(item.subtotal)
                        )
                    }
                }
            }
            OfficialReportType.MOVIMIENTOS_INV, OfficialReportType.KARDEX_PRODUCTO -> {
                headers = listOf("Fecha Lima", "SKU", "Producto", "Tipo", "Cantidad", "Stock Ant.", "Stock Nuevo", "Referencia", "Motivo", "Usuario")
                rows = data.kardex.map { k ->
                    listOf(
                        BusinessLogic.formatLimaDateTime(k.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                        k.codigoProducto, k.nombreProducto, k.tipoMovimiento,
                        k.cantidad.toString(), k.stockAnterior.toString(), k.stockNuevo.toString(),
                        k.referenciaCodigo, k.motivo, k.usuarioNombre
                    )
                }
            }
            OfficialReportType.PROVEEDORES_COMPRAS -> {
                headers = listOf(
                    "Código", "RUC", "Razón Social", "Nombre Comercial", "Contacto", "Teléfono", "WhatsApp",
                    "Correo", "Ubicación", "Productos Suministrados", "Condiciones Pago",
                    "Estado", "SUNAT", "Verificación", "Recepciones", "Total Comprado", "O.C. Pendientes"
                )
                rows = data.suppliers.map { sup ->
                    val recs = data.receipts.filter { it.proveedorId == sup.id }
                    val pendingOcs = data.purchaseOrders.count { it.proveedorId == sup.id && (it.estado == "Pendiente" || it.estado == "Parcial") }
                    listOf(
                        sup.codigoProveedor, sup.ruc, sup.razonSocial, sup.nombreComercial,
                        sup.nombreContacto, sup.telefono, sup.whatsapp, sup.correo,
                        sup.ubicacionCompleta, sup.productosSuministrados.ifBlank { sup.rubro },
                        sup.condicionesPago, sup.estado,
                        "${sup.estadoSunat}/${sup.condicionSunat}", sup.estadoVerificacion,
                        recs.size.toString(), moneyFmt(recs.sumOf { it.totalIngreso }), pendingOcs.toString()
                    )
                }
            }
            OfficialReportType.CLIENTES_PUNTOS -> {
                headers = listOf("Documento", "Cliente", "Teléfono", "Ciudad", "Nivel", "Puntos Actuales", "Histórico", "Compras Totales")
                rows = data.customers.map { c ->
                    listOf(
                        "${c.tipoDocumento} ${c.numeroDocumento}".trim(), c.nombreCliente, c.telefono, c.ciudad,
                        c.nivelCliente, c.puntosActuales.toString(), c.puntosAcumuladosHistorico.toString(),
                        moneyFmt(c.comprasTotales)
                    )
                }
            }
            OfficialReportType.PEDIDOS_ENCARGO -> {
                headers = listOf("Código", "Cliente", "Entrega", "Estado", "Total", "Adelanto", "Saldo", "Estado Pago", "Venta Ref.")
                rows = data.orders.map { o ->
                    listOf(
                        o.codigoPedido, o.clienteNombre, "${o.fechaEntrega} ${o.horaEntrega}", o.estado,
                        moneyFmt(o.totalEstimado), moneyFmt(o.adelantoRecibido), moneyFmt(o.saldoPendiente),
                        o.estadoPago, o.numeroVenta.ifBlank { "-" }
                    )
                }
            }
            OfficialReportType.LISTAS_ESCOLARES -> {
                val prodMap = data.products.associateBy { it.id }
                headers = listOf("Colegio", "Grado", "Nivel", "Año", "Producto", "Requerido", "Disponible", "Faltante")
                rows = data.schoolLists.flatMap { sl ->
                    sl.items.map { item ->
                        val avail = prodMap[item.productoId]?.stockDisponible ?: 0
                        val falt = (item.cantidadRequerida - avail).coerceAtLeast(0)
                        listOf(
                            sl.colegioNombre, sl.gradoNombre, sl.nivel, sl.anioEscolar.toString(),
                            item.nombreProducto, item.cantidadRequerida.toString(), avail.toString(), falt.toString()
                        )
                    }
                }
            }
            OfficialReportType.GASTOS -> {
                headers = listOf("Fecha Lima", "Categoría", "Descripción", "Método", "Pagado Desde Caja", "Comprobante", "Importe")
                rows = data.expenses.map { g ->
                    listOf(
                        BusinessLogic.formatLimaDateTime(g.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                        g.categoriaGasto, g.descripcion, g.metodoPago,
                        if (g.pagadoDesdeCaja) "Sí" else "No", g.numeroComprobante, moneyFmt(g.importe)
                    )
                }
            }
            OfficialReportType.CAJA_MOVIMIENTOS -> {
                headers = listOf("Fecha Lima", "ID Caja", "Tipo Movimiento", "Método", "Descripción", "Monto")
                rows = data.cashMovements.map { m ->
                    listOf(
                        BusinessLogic.formatLimaDateTime(m.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                        m.cajaId.take(8), m.tipo, m.metodoPago, m.descripcion, moneyFmt(m.monto)
                    )
                }
            }
            OfficialReportType.DEVOLUCIONES -> {
                headers = listOf("N° Devolución", "N° Venta", "Tipo", "Motivo", "Condición", "Reembolso Caja", "Total Devuelto")
                rows = data.returns.map { r ->
                    listOf(
                        r.numeroDevolucion, r.numeroVenta, r.tipoOperacion, r.motivo,
                        r.items.joinToString(", ") { "${it.nombreProducto} (${it.condicionProducto})" },
                        if (r.reembolsoCaja) "Sí" else "No", moneyFmt(r.totalDevuelto)
                    )
                }
            }
            OfficialReportType.TOP_PRODUCTOS -> {
                val returnedQtyByProd = mutableMapOf<String, Int>()
                val returnedAmtByProd = mutableMapOf<String, Double>()
                data.returns.forEach { ret ->
                    ret.items.forEach { ri ->
                        returnedQtyByProd[ri.productoId] = (returnedQtyByProd[ri.productoId] ?: 0) + ri.cantidad
                        returnedAmtByProd[ri.productoId] = (returnedAmtByProd[ri.productoId] ?: 0.0) + ri.subtotal
                    }
                }
                val soldQty = mutableMapOf<String, Int>()
                val soldAmt = mutableMapOf<String, Double>()
                val prodNames = mutableMapOf<String, String>()
                data.sales.filter { it.estado == "Completada" }.forEach { s ->
                    s.items.forEach { item ->
                        prodNames[item.productoId] = item.nombre
                        soldQty[item.productoId] = (soldQty[item.productoId] ?: 0) + item.cantidad
                        soldAmt[item.productoId] = (soldAmt[item.productoId] ?: 0.0) + item.subtotal
                    }
                }
                headers = listOf("Ranking", "Producto", "Cant. Vendida", "Cant. Devuelta", "Cant. Neta", "Venta Neta")
                rows = soldQty.keys
                    .map { pid ->
                        val netQty = ((soldQty[pid] ?: 0) - (returnedQtyByProd[pid] ?: 0)).coerceAtLeast(0)
                        val netAmt = ((soldAmt[pid] ?: 0.0) - (returnedAmtByProd[pid] ?: 0.0)).coerceAtLeast(0.0)
                        listOf(pid, prodNames[pid] ?: "", (soldQty[pid] ?: 0).toString(), (returnedQtyByProd[pid] ?: 0).toString(), netQty.toString(), netAmt)
                    }
                    .sortedByDescending { it[5] as Double }
                    .mapIndexed { idx, row ->
                        listOf("#${idx + 1}", row[1] as String, row[2] as String, row[3] as String, row[4] as String, moneyFmt(row[5] as Double))
                    }
            }
        }

        val escapeXml = { s: String ->
            s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
        }

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<?mso-application progid="Excel.Sheet"?>""")
            append("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
            append("""<Styles><Style ss:ID="hdr"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#6D28D9" ss:Pattern="Solid"/></Style><Style ss:ID="cell"><Alignment ss:Vertical="Center"/></Style></Styles>""")
            append("""<Worksheet ss:Name="${escapeXml(reportType.title.take(30))}"><Table>""")
            append("<Row>")
            headers.forEach { h ->
                append("""<Cell ss:StyleID="hdr"><Data ss:Type="String">${escapeXml(h)}</Data></Cell>""")
            }
            append("</Row>")
            rows.forEach { r ->
                append("<Row>")
                r.forEach { c ->
                    append("""<Cell ss:StyleID="cell"><Data ss:Type="String">${escapeXml(c)}</Data></Cell>""")
                }
                append("</Row>")
            }
            append("</Table></Worksheet></Workbook>")
        }
    }

    fun shareSpreadsheetReport(context: Context, reportType: OfficialReportType, data: FullExportDataSet): Result<String> {
        return try {
            val xml = buildReportSpreadsheetXml(reportType, data)
            val file = File(context.cacheDir, "${reportType.fileSlug}.xls")
            file.writeText(xml, Charsets.UTF_8)
            launchShareIntent(context, file, "application/vnd.ms-excel", "Exportar ${reportType.title}")
            Result.success(file.name)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildSuppliersSpreadsheetXml(
        suppliers: List<Supplier>,
        receipts: List<GoodsReceipt>,
        purchaseOrders: List<PurchaseOrder>,
    ): String {
        val dummy = FullExportDataSet(
            storeConfig = StoreConfig(),
            products = emptyList(),
            sales = emptyList(),
            kardex = emptyList(),
            suppliers = suppliers,
            purchaseOrders = purchaseOrders,
            receipts = receipts,
            orders = emptyList(),
            cashMovements = emptyList(),
            returns = emptyList(),
            expenses = emptyList(),
            customers = emptyList(),
            schoolLists = emptyList(),
        )
        return buildReportSpreadsheetXml(OfficialReportType.PROVEEDORES_COMPRAS, dummy)
    }

    fun shareSuppliersExcel(
        context: Context,
        suppliers: List<Supplier>,
        receipts: List<GoodsReceipt>,
        purchaseOrders: List<PurchaseOrder>,
    ): Result<String> {
        return try {
            val xml = buildSuppliersSpreadsheetXml(suppliers, receipts, purchaseOrders)
            val file = File(context.cacheDir, "proveedores_maria_jose_${BusinessLogic.todayLimaIso()}.xls")
            file.writeText(xml, Charsets.UTF_8)
            launchShareIntent(context, file, "application/vnd.ms-excel", "Exportar Proveedores María José")
            Result.success(file.name)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildProductsTemplateCsv(): String = buildString {
        appendLine("CODIGO_PRODUCTO,NOMBRE_PRODUCTO,DESCRIPCION,MARCA,CATEGORIA,SUBCATEGORIA,PROVEEDOR,CODIGO_BARRAS,CODIGO_QR,PRESENTACION,UNIDAD_MEDIDA,PRECIO_COMPRA,PRECIO_VENTA,IGV,STOCK,STOCK_MINIMO,ESTANTE,COLORES,TALLA_MODELO,ESTADO")
        appendLine("UTIL-0101,Cuaderno A4 Cuadriculado 100h,Tapa dura plastificada,Standford,Cuadernos,Empastados,Distribuidora Escolar Trujillo,7750001010101,QR-UTIL-0101,Unidad,Unidad,7.50,12.50,SI,25,5,A-01,\"Morado, Rosa, Celeste\",A4,Activo")
        appendLine("LAPI-0102,Lapicero Gel 0.5mm,Tinta gel secado rápido,Pilot,Lapiceros,Gel,,7750002020202,,Caja x12,Caja,18.00,26.00,SI,10,3,B-02,\"Negro, Azul, Rojo\",0.5mm,Activo")
    }

    fun buildSuppliersTemplateCsv(): String = buildString {
        appendLine("CODIGO,RUC,RAZON_SOCIAL,NOMBRE_COMERCIAL,CONTACTO,TELEFONO,WHATSAPP,CORREO,DIRECCION,DISTRITO,PROVINCIA,DEPARTAMENTO,PAGINA_WEB,RUBRO,PRODUCTOS_SUMINISTRADOS,CONDICIONES_PAGO,OBSERVACIONES,ESTADO")
        appendLine("PROV-0001,20100128056,DISTRIBUIDORA PAPELERA NORTE S.A.C.,Papelera Norte,Carlos Mendoza,044251234,949112233,ventas@papeleranorte.pe,Av. España 1240,Trujillo,Trujillo,La Libertad,https://papeleranorte.pe,Mayorista Utiles,\"Cuadernos, Lapiceros, Papel Bond\",Crédito 30 días,Entrega los martes y viernes,Activo")
    }

    fun shareCsvTemplate(context: Context, fileName: String, csvContent: String): Result<String> {
        return try {
            val file = File(context.cacheDir, fileName)
            file.writeText(csvContent, Charsets.UTF_8)
            launchShareIntent(context, file, "text/csv", "Plantilla $fileName")
            Result.success(file.name)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateTicketPdfFile(
        context: Context,
        sale: Sale,
        store: StoreConfig,
        widthMm: Int,
    ): Result<File> {
        return try {
            val is58 = widthMm == 58
            val pageWidth = if (is58) 210 else 290
            val margin = 10f
            val contentWidth = pageWidth - margin * 2

            fun wrapText(text: String, maxChars: Int): List<String> {
                val words = text.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                if (words.isEmpty()) return emptyList()
                val lines = mutableListOf<String>()
                var current = StringBuilder()
                words.forEach { w ->
                    if (current.isEmpty()) {
                        current.append(w.take(maxChars))
                    } else if (current.length + 1 + w.length <= maxChars) {
                        current.append(' ').append(w)
                    } else {
                        lines += current.toString()
                        current = StringBuilder(w.take(maxChars))
                    }
                }
                if (current.isNotEmpty()) lines += current.toString()
                return lines
            }

            val addressLines = wrapText(store.direccionTienda, if (is58) 32 else 46)
            val estimatedRows = 22 + addressLines.size + sale.items.size * 2
            val pageHeight = (estimatedRows * 15 + 110).coerceAtLeast(430)

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val brandPaint = Paint().apply {
                color = Color.parseColor("#701880")
                textSize = if (is58) 10.5f else 12.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val subCenterPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = if (is58) 7.5f else 8.5f
                typeface = Typeface.DEFAULT
                textAlign = Paint.Align.CENTER
            }
            val monoPaint = Paint().apply {
                color = Color.BLACK
                textSize = if (is58) 7.5f else 8.8f
                typeface = Typeface.MONOSPACE
            }
            val mutedMono = Paint(monoPaint).apply { color = Color.DKGRAY }
            val rightPaint = Paint(monoPaint).apply { textAlign = Paint.Align.RIGHT }
            val boldPaint = Paint(monoPaint).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val rightBoldPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
            val linePaint = Paint().apply {
                color = Color.GRAY
                strokeWidth = 0.8f
            }

            var y = 16f
            val cx = pageWidth / 2f

            // Store Logo Bitmap (from bundled app drawable)
            val rawBitmap = android.graphics.BitmapFactory.decodeResource(
                context.resources,
                com.example.R.drawable.img_mj_logo_icon,
            )
            if (rawBitmap != null) {
                val logoSize = if (is58) 34 else 42
                val scaled = android.graphics.Bitmap.createScaledBitmap(rawBitmap, logoSize, logoSize, true)
                canvas.drawBitmap(scaled, cx - logoSize / 2f, y, null)
                y += logoSize + 8f
            }

            canvas.drawText(store.nombreComercial.uppercase(Locale.US), cx, y, brandPaint)
            y += 12f
            canvas.drawText("RUC: ${store.rucTienda} · Tel: ${store.telefonoTienda}", cx, y, subCenterPaint)
            y += 10f
            addressLines.forEach { addrLine ->
                canvas.drawText(addrLine, cx, y, subCenterPaint)
                y += 10f
            }
            canvas.drawText("Ticket Comercial Interno (${widthMm}mm) · No CPE SUNAT", cx, y, subCenterPaint)
            y += 10f
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 12f

            canvas.drawText("Ticket: ${sale.numeroVenta}", margin, y, boldPaint)
            canvas.drawText("Pago: ${sale.metodoPago}", pageWidth - margin, y, rightBoldPaint)
            y += 11f
            canvas.drawText("Cliente: ${sale.clienteNombre.take(if (is58) 24 else 36)}", margin, y, monoPaint)
            y += 11f
            val fecha = BusinessLogic.formatLimaDateTime(sale.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            canvas.drawText("Fecha: $fecha (Lima)", margin, y, monoPaint)
            y += 10f
            if (sale.referenciaPago.isNotBlank()) {
                canvas.drawText("Ref. Pago: ${sale.referenciaPago.take(26)}", margin, y, mutedMono)
                y += 11f
            }
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 11f

            // Table Header
            val colQtyX = margin
            val colDescX = margin + (if (is58) 24f else 28f)
            val colUnitX = pageWidth - margin - (if (is58) 54f else 66f)
            val colSubX = pageWidth - margin
            canvas.drawText("Cant", colQtyX, y, boldPaint)
            canvas.drawText("Producto", colDescX, y, boldPaint)
            canvas.drawText("P.U.", colUnitX, y, rightBoldPaint)
            canvas.drawText("Subt.", colSubX, y, rightBoldPaint)
            y += 8f
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 11f

            sale.items.forEach { item ->
                val maxProdChars = if (is58) 17 else 24
                val colorSuffix = if (item.colorSeleccionado.isNotBlank()) " [${item.colorSeleccionado}]" else ""
                val title = (item.nombre + colorSuffix).take(maxProdChars)
                canvas.drawText("${item.cantidad}", colQtyX, y, monoPaint)
                canvas.drawText(title, colDescX, y, monoPaint)
                canvas.drawText(String.format(Locale.US, "%.2f", item.precioVenta), colUnitX, y, rightPaint)
                canvas.drawText(String.format(Locale.US, "%.2f", item.subtotal), colSubX, y, rightPaint)
                y += 12f
                if (item.descuentoLinea > 0.0) {
                    canvas.drawText("  Desc: -${BusinessLogic.formatMoney(item.descuentoLinea)}", colDescX, y, mutedMono)
                    y += 10f
                }
            }

            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 12f
            if (sale.descuentoTotal > 0.0) {
                canvas.drawText("Descuento promos:", margin, y, monoPaint)
                canvas.drawText("-${BusinessLogic.formatMoney(sale.descuentoTotal)}", colSubX, y, rightPaint)
                y += 11f
            }
            if (sale.descuentoPuntos > 0.0) {
                canvas.drawText("Canje puntos:", margin, y, monoPaint)
                canvas.drawText("-${BusinessLogic.formatMoney(sale.descuentoPuntos)}", colSubX, y, rightPaint)
                y += 11f
            }
            canvas.drawText("Op. Gravada (Subtotal):", margin, y, monoPaint)
            canvas.drawText(BusinessLogic.formatMoney(sale.subtotal), colSubX, y, rightPaint)
            y += 11f
            canvas.drawText("IGV (18%):", margin, y, monoPaint)
            canvas.drawText(BusinessLogic.formatMoney(sale.igv), colSubX, y, rightPaint)
            y += 13f
            canvas.drawText("TOTAL PAGADO:", margin, y, boldPaint)
            canvas.drawText(BusinessLogic.formatMoney(sale.total), colSubX, y, rightBoldPaint)
            y += 13f
            if (sale.metodoPago == "Efectivo" && sale.montoRecibido > 0.0) {
                canvas.drawText("Recibido / Vuelto:", margin, y, mutedMono)
                canvas.drawText(
                    "${BusinessLogic.formatMoney(sale.montoRecibido)} / ${BusinessLogic.formatMoney(sale.vuelto)}",
                    colSubX,
                    y,
                    rightPaint
                )
                y += 11f
            }
            if (sale.puntosGanados > 0) {
                canvas.drawText("Puntos María José ganados: +${sale.puntosGanados} pts", margin, y, boldPaint)
                y += 13f
            }
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 13f
            canvas.drawText("¡Gracias por su preferencia en Trujillo!", cx, y, brandPaint)

            doc.finishPage(page)
            val file = File(context.cacheDir, "${sale.numeroVenta}_${widthMm}mm.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateAndShareTicketPdf(
        context: Context,
        sale: Sale,
        store: StoreConfig,
        widthMm: Int,
    ): Result<String> {
        return generateTicketPdfFile(context, sale, store, widthMm).map { file ->
            launchShareIntent(context, file, "application/pdf", "Ticket ${sale.numeroVenta} (${widthMm}mm)")
            file.name
        }
    }

    fun printTicketPdf(
        context: Context,
        sale: Sale,
        store: StoreConfig,
        widthMm: Int,
    ): Result<String> {
        return generateTicketPdfFile(context, sale, store, widthMm).map { file ->
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager
                ?: throw IllegalStateException("Servicio de impresión Android no disponible en este dispositivo.")
            val jobName = "Ticket ${sale.numeroVenta} (${widthMm}mm)"
            val adapter = object : android.print.PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: android.print.PrintAttributes?,
                    newAttributes: android.print.PrintAttributes,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: android.os.Bundle?,
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = android.print.PrintDocumentInfo.Builder(file.name)
                        .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out android.print.PageRange>,
                    destination: android.os.ParcelFileDescriptor,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: WriteResultCallback,
                ) {
                    try {
                        file.inputStream().use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    }
                }
            }
            printManager.print(jobName, adapter, android.print.PrintAttributes.Builder().build())
            file.name
        }
    }

    fun openWhatsApp(context: Context, phoneDigits: String, message: String) {
        val cleanPhone = phoneDigits.filter { it.isDigit() }.ifEmpty { "51987654321" }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$cleanPhone?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun generateBackupJsonWithSha256(
        context: Context,
        data: FullExportDataSet,
    ): Triple<String, String, Long> {
        val root = JSONObject().apply {
            put("app", "MARIA JOSE APP")
            put("generatedAtLima", BusinessLogic.formatLimaDateTime(System.currentTimeMillis()))
            put("productsCount", data.products.size)
            put("salesCount", data.sales.size)
            put("ordersCount", data.orders.size)
            put("customersCount", data.customers.size)
            put("products", JSONArray(data.products.map { p ->
                JSONObject().apply {
                    put("codigoProducto", p.codigoProducto)
                    put("nombreProducto", p.nombreProducto)
                    put("categoria", p.categoria)
                    put("precioVenta", p.precioVenta)
                    put("stockActual", p.stockActual)
                }
            }))
            put("sales", JSONArray(data.sales.map { s ->
                JSONObject().apply {
                    put("numeroVenta", s.numeroVenta)
                    put("clienteNombre", s.clienteNombre)
                    put("metodoPago", s.metodoPago)
                    put("total", s.total)
                    put("estado", s.estado)
                }
            }))
        }
        val jsonStr = root.toString(2)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(jsonStr.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val fileName = "mj_backup_${BusinessLogic.todayLimaIso()}.json"
        val file = File(context.cacheDir, fileName)
        file.writeText(jsonStr, Charsets.UTF_8)
        launchShareIntent(context, file, "application/json", "Respaldo JSON SHA-256")
        return Triple(fileName, digest, file.length())
    }

    private fun launchShareIntent(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
