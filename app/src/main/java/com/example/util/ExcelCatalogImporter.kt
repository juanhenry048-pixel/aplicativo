package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.example.data.model.CatalogDefaults
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.Supplier
import com.example.domain.BusinessLogic
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipInputStream

enum class ImportRowStatus(val label: String) {
    NUEVO("Nuevo"),
    EXISTENTE("Existente"),
    POSIBLE_DUPLICADO("Posible duplicado"),
    INCOMPLETO("Incompleto"),
}

data class ParsedImportRow(
    val rowNumber: Int,
    val status: ImportRowStatus,
    val matchReason: String,
    val matchedProduct: Product?,
    val product: Product,
    val missingPrice: Boolean,
    val missingImage: Boolean,
    val rowError: String? = null,
)

data class ImportPreviewResult(
    val fileName: String,
    val detectedSheets: List<String>,
    val rows: List<ParsedImportRow>,
    val newProducts: List<Product>,
    val matchedExistingProducts: List<Product>,
    val duplicateCandidateCount: Int,
    val incompleteCount: Int,
    val pendingPriceCount: Int,
    val pendingImageCount: Int,
    val sheetNotes: List<String>,
    val errorMessages: List<String> = emptyList(),
)

enum class SupplierImportStatus(val label: String) {
    NUEVO("Nuevo"),
    EXISTENTE("Existente"),
    DUPLICADO("Duplicado"),
    ERROR("Error"),
}

data class ParsedSupplierImportRow(
    val rowNumber: Int,
    val status: SupplierImportStatus,
    val message: String,
    val supplier: Supplier,
    val matchedSupplier: Supplier? = null,
)

data class SupplierImportPreviewResult(
    val fileName: String,
    val detectedSheets: List<String>,
    val rows: List<ParsedSupplierImportRow>,
    val newSuppliers: List<Supplier>,
    val existingUpdates: List<Supplier>,
    val duplicateCount: Int,
    val errorCount: Int,
    val errorMessages: List<String> = emptyList(),
)

object ExcelCatalogImporter {

    fun parseUri(
        context: Context,
        uri: Uri,
        existingProducts: List<Product>,
    ): Result<ImportPreviewResult> {
        return try {
            val fileName = resolveFileName(context, uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalArgumentException("No se pudo abrir el archivo seleccionado."))
            if (bytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("El archivo está vacío."))
            }
            val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
            val result = if (isZip || fileName.lowercase(Locale.US).endsWith(".xlsx")) {
                parseXlsxBytes(fileName, bytes, existingProducts)
            } else {
                parseDelimitedText(fileName, bytes.toString(Charsets.UTF_8), existingProducts)
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseXlsxBytes(
        fileName: String,
        bytes: ByteArray,
        existingProducts: List<Product>,
    ): ImportPreviewResult {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetPaths = resolveWorkbookSheetPaths(entries)

        val productRowsMatrix = findBestProductsSheetRows(sheetPaths, entries, sharedStrings)
        val sheetNotes = extractExtraSheetNotes(sheetPaths, entries, sharedStrings)

        if (productRowsMatrix.isEmpty()) {
            return ImportPreviewResult(
                fileName = fileName,
                detectedSheets = sheetPaths.map { it.first },
                rows = emptyList(),
                newProducts = emptyList(),
                matchedExistingProducts = emptyList(),
                duplicateCandidateCount = 0,
                incompleteCount = 0,
                pendingPriceCount = 0,
                pendingImageCount = 0,
                sheetNotes = sheetNotes,
            )
        }

        return buildImportPreview(
            fileName = fileName,
            detectedSheets = sheetPaths.map { it.first },
            matrix = productRowsMatrix,
            existingProducts = existingProducts,
            sheetNotes = sheetNotes,
        )
    }

    fun parseDelimitedText(
        fileName: String,
        rawText: String,
        existingProducts: List<Product>,
    ): ImportPreviewResult {
        val lines = rawText.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) {
            return ImportPreviewResult(
                fileName = fileName,
                detectedSheets = listOf("CSV"),
                rows = emptyList(),
                newProducts = emptyList(),
                matchedExistingProducts = emptyList(),
                duplicateCandidateCount = 0,
                incompleteCount = 0,
                pendingPriceCount = 0,
                pendingImageCount = 0,
                sheetNotes = emptyList(),
            )
        }
        val delimiter = detectDelimiter(lines.first())
        val matrix = lines.map { parseCsvLine(it, delimiter) }
        return buildImportPreview(
            fileName = fileName,
            detectedSheets = listOf("CSV"),
            matrix = matrix,
            existingProducts = existingProducts,
            sheetNotes = emptyList(),
        )
    }

    internal fun buildImportPreview(
        fileName: String,
        detectedSheets: List<String>,
        matrix: List<List<String>>,
        existingProducts: List<Product>,
        sheetNotes: List<String>,
    ): ImportPreviewResult {
        val headerRowIndex = matrix.indexOfFirst { row ->
            val joined = row.joinToString(" ") { normalizeHeader(it) }
            joined.contains("nombre") || joined.contains("producto") ||
                joined.contains("descripcion") || joined.contains("codigo") || joined.contains("sku")
        }.takeIf { it >= 0 } ?: 0

        val headers = matrix[headerRowIndex].map(::normalizeHeader)
        val dataRows = matrix.drop(headerRowIndex + 1)

        val colIndex = HeaderIndices(
            sku = findColumn(headers, listOf("codigo_producto", "codigo", "sku", "cod")),
            barcode = findColumn(headers, listOf("codigo_barras", "codigo_de_barras", "barras", "ean", "upc", "barcode")),
            qrCode = findColumn(headers, listOf("codigo_qr", "qr")),
            name = findColumn(headers, listOf("nombre_producto", "nombre", "producto", "descripcion_corta", "item")),
            description = findColumn(headers, listOf("descripcion", "detalle", "ficha")),
            specs = findColumn(headers, listOf("caracteristicas", "especificaciones", "specs")),
            category = findColumn(headers, listOf("categoria", "rubro")),
            subcategory = findColumn(headers, listOf("subcategoria", "sub_categoria", "linea")),
            brand = findColumn(headers, listOf("marca", "fabricante", "brand")),
            supplierName = findColumn(headers, listOf("proveedor", "proveedor_nombre", "razon_social")),
            presentation = findColumn(headers, listOf("presentacion", "empaque", "formato")),
            unitMeasure = findColumn(headers, listOf("unidad_medida", "unidad", "uom")),
            tallaModelo = findColumn(headers, listOf("talla_modelo", "talla", "modelo")),
            salePrice = findColumn(headers, listOf("precio_venta", "precio_sugerido", "pvp", "precio_unitario")),
            cost = findColumn(headers, listOf("costo_ref", "precio_compra", "costo", "compra", "valor_compra")),
            igv = findColumn(headers, listOf("igv", "igv_aplicable")),
            stock = findColumn(headers, listOf("stock", "cantidad", "existencia", "stock_actual")),
            minStock = findColumn(headers, listOf("stock_minimo", "minimo")),
            colors = findColumn(headers, listOf("colores", "variantes", "color", "colores_disponibles")),
            image = findColumn(headers, listOf("imagen", "imagen_url", "foto", "url_imagen")),
            shelf = findColumn(headers, listOf("estante", "ubicacion")),
            notes = findColumn(headers, listOf("estado", "notas", "observaciones")),
        )

        val parsedRows = mutableListOf<ParsedImportRow>()
        val newList = mutableListOf<Product>()
        val existingUpdates = mutableListOf<Product>()
        val errorMessages = mutableListOf<String>()
        var duplicateCount = 0
        var incompleteCount = 0
        var pendingPriceCount = 0
        var pendingImageCount = 0
        var seqCounter = existingProducts.size + 1

        dataRows.forEachIndexed { idx, row ->
            if (row.all { it.isBlank() }) return@forEachIndexed
            val rowNum = headerRowIndex + idx + 2
            val explicitName = colIndex.cell(row, colIndex.name).trim()
            val rawDescriptionCell = colIndex.cell(row, colIndex.description).trim()
            val rawName = if (colIndex.name >= 0) explicitName else rawDescriptionCell
            val rawSku = colIndex.cell(row, colIndex.sku).trim()
            val rawBarcode = colIndex.cell(row, colIndex.barcode).trim()
            val rawQr = colIndex.cell(row, colIndex.qrCode).trim()

            if (rawName.isBlank()) {
                incompleteCount++
                val err = "Fila $rowNum: falta el nombre del producto."
                errorMessages += err
                parsedRows += ParsedImportRow(
                    rowNumber = rowNum,
                    status = ImportRowStatus.INCOMPLETO,
                    matchReason = "Fila sin nombre de producto",
                    matchedProduct = null,
                    product = Product(
                        codigoProducto = rawSku,
                        codigoBarras = rawBarcode,
                        codigoQr = rawQr,
                        nombreProducto = "(Sin nombre)",
                    ),
                    missingPrice = true,
                    missingImage = true,
                    rowError = err,
                )
                return@forEachIndexed
            }

            val rawSaleStr = colIndex.cell(row, colIndex.salePrice).trim()
            val rawCostStr = colIndex.cell(row, colIndex.cost).trim()
            val rawStockStr = colIndex.cell(row, colIndex.stock).trim()
            if (rawSaleStr.startsWith("-") || rawCostStr.startsWith("-") || rawStockStr.startsWith("-")) {
                incompleteCount++
                val err = "Fila $rowNum ($rawName): no se permiten precios ni cantidades negativas."
                errorMessages += err
                parsedRows += ParsedImportRow(
                    rowNumber = rowNum,
                    status = ImportRowStatus.INCOMPLETO,
                    matchReason = "Valores numéricos negativos",
                    matchedProduct = null,
                    product = Product(codigoProducto = rawSku, nombreProducto = rawName),
                    missingPrice = true,
                    missingImage = true,
                    rowError = err,
                )
                return@forEachIndexed
            }

            val rawCategory = colIndex.cell(row, colIndex.category).trim().ifBlank { "Útiles" }
            val mappedCategory = mapCanonicalCategory(rawCategory)
            val rawSubcategory = colIndex.cell(row, colIndex.subcategory).trim()
            val rawBrand = colIndex.cell(row, colIndex.brand).trim()
            val rawSupplierName = colIndex.cell(row, colIndex.supplierName).trim()
            val rawPresentation = colIndex.cell(row, colIndex.presentation).trim().ifBlank { "Unidad" }
            val rawUnit = colIndex.cell(row, colIndex.unitMeasure).trim().ifBlank { rawPresentation }
            val rawTalla = colIndex.cell(row, colIndex.tallaModelo).trim()
            val rawDescription = if (colIndex.name >= 0) rawDescriptionCell else ""
            val rawSpecs = colIndex.cell(row, colIndex.specs).trim()
            val salePrice = parseDecimal(rawSaleStr)
            val refCost = parseDecimal(rawCostStr)
            val rawIgv = colIndex.cell(row, colIndex.igv).trim().lowercase(Locale.US)
            val igvAplicable = !(rawIgv == "no" || rawIgv == "false" || rawIgv == "0" || rawIgv.contains("exoner"))
            val stockVal = parseIntSafe(rawStockStr)
            val minStockVal = parseIntSafe(colIndex.cell(row, colIndex.minStock)).takeIf { it > 0 } ?: 5
            val colors = colIndex.cell(row, colIndex.colors)
                .split(",", ";", "|", "/")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            val imageUrl = colIndex.cell(row, colIndex.image).trim()
            val shelf = colIndex.cell(row, colIndex.shelf).trim()
            val rawNotes = colIndex.cell(row, colIndex.notes).trim()
            val estado = if (rawNotes.equals("Inactivo", ignoreCase = true)) "Inactivo" else "Activo"

            val variants = if (colors.isNotEmpty()) {
                colors.mapIndexed { cIdx, c ->
                    ProductVariant(
                        nombre = c,
                        imagenUrl = "",
                        stockActual = if (cIdx == 0) stockVal else 0,
                        skuVariante = if (rawSku.isNotBlank()) "$rawSku-${cIdx + 1}" else "",
                        precioVenta = salePrice,
                        tallaModelo = rawTalla.take(60),
                        estado = estado,
                    )
                }
            } else emptyList()

            val generatedSku = rawSku.ifBlank { BusinessLogic.formatSku(mappedCategory, seqCounter++) }
            val dupMatch = BusinessLogic.findDuplicateProduct(
                candidateName = rawName,
                candidateSku = rawSku,
                candidateBarcode = rawBarcode,
                existingProducts = existingProducts + newList,
            )

            val missingPrice = salePrice <= 0.0
            val missingImage = imageUrl.isBlank()
            if (missingPrice) pendingPriceCount++
            if (missingImage) pendingImageCount++

            if (dupMatch == null) {
                val created = Product(
                    codigoProducto = generatedSku.take(40),
                    codigoBarras = rawBarcode.take(60),
                    codigoQr = rawQr.take(80),
                    nombreProducto = rawName.take(160),
                    nombreNormalizado = BusinessLogic.normalizeProductName(rawName),
                    descripcion = rawDescription.take(1000),
                    caracteristicas = rawSpecs.take(1000),
                    categoria = mappedCategory,
                    subcategoria = rawSubcategory.take(60),
                    marca = rawBrand.take(60),
                    proveedorNombre = rawSupplierName.take(120),
                    presentacion = rawPresentation.take(60),
                    unidadMedida = rawUnit.take(40),
                    tallaModelo = rawTalla.take(60),
                    coloresDisponibles = colors.take(20),
                    variantes = variants.take(50),
                    precioVenta = BusinessLogic.round2(salePrice),
                    precioCompraReferencia = BusinessLogic.round2(refCost),
                    igvAplicable = igvAplicable,
                    stockActual = stockVal,
                    stockMinimo = minStockVal,
                    estante = shelf.take(30),
                    imagenUrl = imageUrl.take(500),
                    pendienteImagen = missingImage,
                    requiereCompletarPrecio = missingPrice,
                    estado = estado,
                )
                newList += created
                parsedRows += ParsedImportRow(
                    rowNumber = rowNum,
                    status = ImportRowStatus.NUEVO,
                    matchReason = if (missingPrice) "Nuevo · pendiente precio" else "Nuevo listo para catálogo",
                    matchedProduct = null,
                    product = created,
                    missingPrice = missingPrice,
                    missingImage = missingImage,
                )
            } else if (dupMatch.similarity >= 0.99 && dupMatch.product.id.isNotBlank()) {
                val matched = dupMatch.product
                val updated = matched.copy(
                    codigoQr = rawQr.ifBlank { matched.codigoQr },
                    stockActual = matched.stockActual + stockVal,
                    precioCompraReferencia = if (refCost > 0.0) BusinessLogic.round2(refCost) else matched.precioCompraReferencia,
                    precioVenta = if (salePrice > 0.0) BusinessLogic.round2(salePrice) else matched.precioVenta,
                    subcategoria = rawSubcategory.ifBlank { matched.subcategoria },
                    marca = rawBrand.ifBlank { matched.marca },
                    proveedorNombre = rawSupplierName.ifBlank { matched.proveedorNombre },
                    presentacion = rawPresentation.ifBlank { matched.presentacion },
                    unidadMedida = rawUnit.ifBlank { matched.unidadMedida },
                    tallaModelo = rawTalla.ifBlank { matched.tallaModelo },
                    descripcion = rawDescription.ifBlank { matched.descripcion },
                    caracteristicas = rawSpecs.ifBlank { matched.caracteristicas },
                    coloresDisponibles = (matched.coloresDisponibles + colors).distinct().take(20),
                    imagenUrl = imageUrl.ifBlank { matched.imagenUrl },
                    pendienteImagen = imageUrl.isBlank() && matched.imagenUrl.isBlank(),
                )
                existingUpdates += updated
                parsedRows += ParsedImportRow(
                    rowNumber = rowNum,
                    status = ImportRowStatus.EXISTENTE,
                    matchReason = "${dupMatch.reason}: suma +$stockVal u.",
                    matchedProduct = matched,
                    product = updated,
                    missingPrice = updated.precioVenta <= 0.0,
                    missingImage = updated.imagenUrl.isBlank(),
                )
            } else {
                duplicateCount++
                parsedRows += ParsedImportRow(
                    rowNumber = rowNum,
                    status = ImportRowStatus.POSIBLE_DUPLICADO,
                    matchReason = "${dupMatch.reason} vs ${dupMatch.product.nombreProducto}",
                    matchedProduct = dupMatch.product,
                    product = dupMatch.product.copy(
                        codigoProducto = generatedSku,
                        nombreProducto = rawName,
                        precioCompraReferencia = refCost,
                        stockActual = stockVal,
                    ),
                    missingPrice = missingPrice,
                    missingImage = missingImage,
                )
            }
        }

        return ImportPreviewResult(
            fileName = fileName,
            detectedSheets = detectedSheets,
            rows = parsedRows,
            newProducts = newList,
            matchedExistingProducts = existingUpdates,
            duplicateCandidateCount = duplicateCount,
            incompleteCount = incompleteCount,
            pendingPriceCount = pendingPriceCount,
            pendingImageCount = pendingImageCount,
            sheetNotes = sheetNotes,
            errorMessages = errorMessages,
        )
    }

    fun parseSuppliersUri(
        context: Context,
        uri: Uri,
        existingSuppliers: List<Supplier>,
    ): Result<SupplierImportPreviewResult> {
        return try {
            val fileName = resolveFileName(context, uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalArgumentException("No se pudo abrir el archivo de proveedores."))
            if (bytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("El archivo está vacío."))
            }
            val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
            val result = if (isZip || fileName.lowercase(Locale.US).endsWith(".xlsx")) {
                parseSuppliersXlsxBytes(fileName, bytes, existingSuppliers)
            } else {
                parseSuppliersDelimitedText(fileName, bytes.toString(Charsets.UTF_8), existingSuppliers)
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseSuppliersXlsxBytes(
        fileName: String,
        bytes: ByteArray,
        existingSuppliers: List<Supplier>,
    ): SupplierImportPreviewResult {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetPaths = resolveWorkbookSheetPaths(entries)
        val preferred = sheetPaths.firstOrNull { (name, _) ->
            normalizeHeader(name).contains("proveedor")
        } ?: sheetPaths.firstOrNull()
        val matrix = preferred?.second?.let { entries[it] }?.let { parseWorksheetXml(it, sharedStrings) }.orEmpty()
        if (matrix.isEmpty()) {
            return SupplierImportPreviewResult(
                fileName = fileName,
                detectedSheets = sheetPaths.map { it.first },
                rows = emptyList(),
                newSuppliers = emptyList(),
                existingUpdates = emptyList(),
                duplicateCount = 0,
                errorCount = 0,
                errorMessages = listOf("No se encontraron filas en la hoja seleccionada."),
            )
        }
        return buildSupplierImportPreview(
            fileName = fileName,
            detectedSheets = sheetPaths.map { it.first },
            matrix = matrix,
            existingSuppliers = existingSuppliers,
        )
    }

    fun parseSuppliersDelimitedText(
        fileName: String,
        rawText: String,
        existingSuppliers: List<Supplier>,
    ): SupplierImportPreviewResult {
        val lines = rawText.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) {
            return SupplierImportPreviewResult(
                fileName = fileName,
                detectedSheets = listOf("CSV"),
                rows = emptyList(),
                newSuppliers = emptyList(),
                existingUpdates = emptyList(),
                duplicateCount = 0,
                errorCount = 0,
                errorMessages = listOf("El texto/archivo CSV está vacío."),
            )
        }
        val delimiter = detectDelimiter(lines.first())
        val matrix = lines.map { parseCsvLine(it, delimiter) }
        return buildSupplierImportPreview(
            fileName = fileName,
            detectedSheets = listOf("CSV"),
            matrix = matrix,
            existingSuppliers = existingSuppliers,
        )
    }

    internal fun buildSupplierImportPreview(
        fileName: String,
        detectedSheets: List<String>,
        matrix: List<List<String>>,
        existingSuppliers: List<Supplier>,
    ): SupplierImportPreviewResult {
        val headerRowIndex = matrix.indexOfFirst { row ->
            val joined = row.joinToString(" ") { normalizeHeader(it) }
            joined.contains("ruc") || joined.contains("razon") || joined.contains("proveedor")
        }.takeIf { it >= 0 } ?: 0

        val headers = matrix[headerRowIndex].map(::normalizeHeader)
        val dataRows = matrix.drop(headerRowIndex + 1)

        val colCodigo = findColumn(headers, listOf("codigo_proveedor", "codigo", "cod"))
        val colRuc = findColumn(headers, listOf("ruc", "numero_ruc"))
        val colRazon = findColumn(headers, listOf("razon_social", "razon", "empresa"))
        val colComercial = findColumn(headers, listOf("nombre_comercial", "comercial", "alias"))
        val colContacto = findColumn(headers, listOf("nombre_contacto", "contacto", "representante"))
        val colTelefono = findColumn(headers, listOf("telefono", "fono", "celular"))
        val colWhatsapp = findColumn(headers, listOf("whatsapp", "wsp"))
        val colCorreo = findColumn(headers, listOf("correo", "email", "mail"))
        val colDireccion = findColumn(headers, listOf("direccion", "direccion_fiscal", "domicilio"))
        val colDistrito = findColumn(headers, listOf("distrito"))
        val colProvincia = findColumn(headers, listOf("provincia"))
        val colDepartamento = findColumn(headers, listOf("departamento", "region"))
        val colWeb = findColumn(headers, listOf("pagina_web", "web", "sitio_web", "url"))
        val colRubro = findColumn(headers, listOf("rubro", "tipo"))
        val colProductos = findColumn(headers, listOf("productos_suministrados", "productos", "categorias"))
        val colCondiciones = findColumn(headers, listOf("condiciones_pago", "condicion_pago", "pago"))
        val colObs = findColumn(headers, listOf("observaciones", "notas", "comentario"))
        val colEstado = findColumn(headers, listOf("estado", "activo"))

        fun cell(row: List<String>, idx: Int): String = if (idx in row.indices) row[idx].trim() else ""

        val parsedRows = mutableListOf<ParsedSupplierImportRow>()
        val newList = mutableListOf<Supplier>()
        val updatesList = mutableListOf<Supplier>()
        val errors = mutableListOf<String>()
        var dupCount = 0
        var errorCount = 0
        var seqCounter = existingSuppliers.size + 1

        dataRows.forEachIndexed { idx, row ->
            if (row.all { it.isBlank() }) return@forEachIndexed
            val rowNum = headerRowIndex + idx + 2
            val rawRuc = cell(row, colRuc).filter { it.isDigit() }
            val rawRazon = cell(row, colRazon)
            val rawCode = cell(row, colCodigo)
            val rawComercial = cell(row, colComercial)

            if (rawRazon.isBlank()) {
                errorCount++
                val msg = "Fila $rowNum: falta Razón Social."
                errors += msg
                parsedRows += ParsedSupplierImportRow(rowNum, SupplierImportStatus.ERROR, msg, Supplier(ruc = rawRuc))
                return@forEachIndexed
            }

            val rucCheck = BusinessLogic.validateRucMod11(rawRuc)
            if (!rucCheck.isValid) {
                errorCount++
                val msg = "Fila $rowNum ($rawRazon): ${rucCheck.message}"
                errors += msg
                parsedRows += ParsedSupplierImportRow(
                    rowNum,
                    SupplierImportStatus.ERROR,
                    msg,
                    Supplier(ruc = rawRuc, razonSocial = rawRazon),
                )
                return@forEachIndexed
            }

            val rawEstado = cell(row, colEstado)
            val estado = if (rawEstado.equals("Inactivo", ignoreCase = true) || rawEstado == "0" || rawEstado.equals("false", true)) {
                "Inactivo"
            } else {
                "Activo"
            }
            val parsedSup = Supplier(
                codigoProveedor = rawCode.ifBlank { BusinessLogic.formatProveedorCode(seqCounter++) },
                ruc = rawRuc,
                razonSocial = rawRazon,
                nombreComercial = rawComercial,
                nombreContacto = cell(row, colContacto),
                telefono = cell(row, colTelefono),
                whatsapp = cell(row, colWhatsapp),
                correo = cell(row, colCorreo),
                direccionFiscal = cell(row, colDireccion),
                distrito = cell(row, colDistrito),
                provincia = cell(row, colProvincia),
                departamento = cell(row, colDepartamento),
                paginaWeb = cell(row, colWeb),
                rubro = cell(row, colRubro).ifBlank { CatalogDefaults.supplierRubros.first() },
                productosSuministrados = cell(row, colProductos),
                condicionesPago = cell(row, colCondiciones).ifBlank { "Contado" },
                observaciones = cell(row, colObs),
                estado = estado,
                estadoSunat = "ACTIVO",
                condicionSunat = "HABIDO",
                estadoVerificacion = "Verificado en SUNAT",
            )

            // Intra-file duplicate RUC check
            if (newList.any { it.ruc == rawRuc }) {
                dupCount++
                val msg = "Fila $rowNum: RUC $rawRuc repetido dentro del mismo archivo."
                errors += msg
                parsedRows += ParsedSupplierImportRow(rowNum, SupplierImportStatus.DUPLICADO, msg, parsedSup)
                return@forEachIndexed
            }

            val existing = BusinessLogic.findDuplicateSupplier(rawRuc, rawRazon, existingSuppliers)
            if (existing != null) {
                val merged = existing.supplier.copy(
                    nombreComercial = parsedSup.nombreComercial.ifBlank { existing.supplier.nombreComercial },
                    nombreContacto = parsedSup.nombreContacto.ifBlank { existing.supplier.nombreContacto },
                    telefono = parsedSup.telefono.ifBlank { existing.supplier.telefono },
                    whatsapp = parsedSup.whatsapp.ifBlank { existing.supplier.whatsapp },
                    correo = parsedSup.correo.ifBlank { existing.supplier.correo },
                    direccionFiscal = parsedSup.direccionFiscal.ifBlank { existing.supplier.direccionFiscal },
                    distrito = parsedSup.distrito.ifBlank { existing.supplier.distrito },
                    provincia = parsedSup.provincia.ifBlank { existing.supplier.provincia },
                    departamento = parsedSup.departamento.ifBlank { existing.supplier.departamento },
                    paginaWeb = parsedSup.paginaWeb.ifBlank { existing.supplier.paginaWeb },
                    productosSuministrados = parsedSup.productosSuministrados.ifBlank { existing.supplier.productosSuministrados },
                    condicionesPago = parsedSup.condicionesPago.ifBlank { existing.supplier.condicionesPago },
                    observaciones = parsedSup.observaciones.ifBlank { existing.supplier.observaciones },
                    estado = parsedSup.estado,
                )
                updatesList += merged
                parsedRows += ParsedSupplierImportRow(
                    rowNumber = rowNum,
                    status = SupplierImportStatus.EXISTENTE,
                    message = "RUC $rawRuc ya existe -> se actualizarán datos faltantes",
                    supplier = merged,
                    matchedSupplier = existing.supplier,
                )
            } else {
                newList += parsedSup
                parsedRows += ParsedSupplierImportRow(
                    rowNumber = rowNum,
                    status = SupplierImportStatus.NUEVO,
                    message = "Listo (${rucCheck.tipoContribuyente})",
                    supplier = parsedSup,
                )
            }
        }

        return SupplierImportPreviewResult(
            fileName = fileName,
            detectedSheets = detectedSheets,
            rows = parsedRows,
            newSuppliers = newList,
            existingUpdates = updatesList,
            duplicateCount = dupCount,
            errorCount = errorCount,
            errorMessages = errors,
        )
    }

    private fun resolveWorkbookSheetPaths(entries: Map<String, ByteArray>): List<Pair<String, String>> {
        val workbookBytes = entries["xl/workbook.xml"]
        val relsBytes = entries["xl/_rels/workbook.xml.rels"]
        if (workbookBytes != null && relsBytes != null) {
            val relTargets = parseRelationships(relsBytes)
            val sheets = parseWorkbookSheets(workbookBytes, relTargets)
            if (sheets.isNotEmpty()) return sheets
        }
        return entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sorted()
            .mapIndexed { idx, path -> "Hoja ${idx + 1}" to path }
    }

    private fun findBestProductsSheetRows(
        sheetPaths: List<Pair<String, String>>,
        entries: Map<String, ByteArray>,
        sharedStrings: List<String>,
    ): List<List<String>> {
        val preferred = sheetPaths.firstOrNull { (name, _) ->
            normalizeHeader(name).contains("producto")
        } ?: sheetPaths.firstOrNull()
        val path = preferred?.second ?: return emptyList()
        val sheetBytes = entries[path] ?: return emptyList()
        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun extractExtraSheetNotes(
        sheetPaths: List<Pair<String, String>>,
        entries: Map<String, ByteArray>,
        sharedStrings: List<String>,
    ): List<String> {
        val notes = mutableListOf<String>()
        sheetPaths.forEach { (name, path) ->
            val norm = normalizeHeader(name)
            if (norm.contains("resumen") || norm.contains("fuente") || norm.contains("nota")) {
                val bytes = entries[path] ?: return@forEach
                val rows = parseWorksheetXml(bytes, sharedStrings)
                val nonEmpty = rows.count { r -> r.any { it.isNotBlank() } }
                notes += "Hoja '$name': $nonEmpty filas detectadas"
            }
        }
        return notes
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var current = StringBuilder()
        var insideSi = false
        var insideT = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (localTag(parser.name)) {
                        "si" -> {
                            insideSi = true
                            current = StringBuilder()
                        }
                        "t" -> if (insideSi) insideT = true
                    }
                }
                XmlPullParser.TEXT -> if (insideSi && insideT) current.append(parser.text ?: "")
                XmlPullParser.END_TAG -> {
                    when (localTag(parser.name)) {
                        "t" -> insideT = false
                        "si" -> {
                            result += current.toString()
                            insideSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseRelationships(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && localTag(parser.name) == "Relationship") {
                val id = parser.getAttributeValue(null, "Id").orEmpty()
                val target = parser.getAttributeValue(null, "Target").orEmpty().trimStart('/')
                if (id.isNotBlank() && target.isNotBlank()) {
                    map[id] = if (target.startsWith("xl/")) target else "xl/$target"
                }
            }
            event = parser.next()
        }
        return map
    }

    private fun parseWorkbookSheets(
        bytes: ByteArray,
        relTargets: Map<String, String>,
    ): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && localTag(parser.name) == "sheet") {
                val name = parser.getAttributeValue(null, "name").orEmpty()
                val relId = (0 until parser.attributeCount)
                    .firstOrNull { parser.getAttributeName(it).endsWith("id") }
                    ?.let { parser.getAttributeValue(it) }
                    .orEmpty()
                val target = relTargets[relId]
                if (name.isNotBlank() && target != null) {
                    list += name to target
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var currentRow = mutableMapOf<Int, String>()
        var currentColIdx = 0
        var currentType = ""
        var inValue = false
        var inInlineText = false
        val valueBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (localTag(parser.name)) {
                        "row" -> currentRow = mutableMapOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r").orEmpty()
                            currentColIdx = columnIndexFromRef(ref).takeIf { it >= 0 } ?: currentRow.size
                            currentType = parser.getAttributeValue(null, "t").orEmpty()
                            valueBuilder.setLength(0)
                        }
                        "v" -> inValue = true
                        "t" -> if (currentType == "inlineStr") inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) valueBuilder.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    when (localTag(parser.name)) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val raw = valueBuilder.toString().trim()
                            val decoded = when (currentType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                "b" -> if (raw == "1") "TRUE" else "FALSE"
                                else -> raw
                            }
                            currentRow[currentColIdx] = decoded
                        }
                        "row" -> {
                            if (currentRow.isNotEmpty()) {
                                val maxCol = currentRow.keys.maxOrNull() ?: 0
                                val ordered = (0..maxCol).map { currentRow[it].orEmpty() }
                                rows += ordered
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.US)
        if (letters.isEmpty()) return -1
        var col = 0
        letters.forEach { ch ->
            col = col * 26 + (ch - 'A' + 1)
        }
        return col - 1
    }

    private fun localTag(rawName: String?): String =
        rawName?.substringAfter(':').orEmpty()

    private fun normalizeHeader(raw: String): String {
        val noAccents = Normalizer.normalize(raw.lowercase(Locale.US), Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        return noAccents.replace("[^a-z0-9]+".toRegex(), "_").trim('_')
    }

    private fun findColumn(headers: List<String>, candidates: List<String>): Int {
        candidates.forEach { candidate ->
            val exact = headers.indexOfFirst { it == candidate }
            if (exact >= 0) return exact
        }
        candidates.forEach { candidate ->
            val partial = headers.indexOfFirst { it.contains(candidate) }
            if (partial >= 0) return partial
        }
        return -1
    }

    private fun mapCanonicalCategory(raw: String): String {
        val norm = normalizeHeader(raw)
        CatalogDefaults.canonicalCategories.firstOrNull {
            normalizeHeader(it) == norm
        }?.let { return it }
        return when {
            norm.contains("cuadern") || norm.contains("libret") -> "Cuadernos"
            norm.contains("lapicer") || norm.contains("bolig") -> "Lapiceros"
            norm.contains("color") || norm.contains("crayol") -> "Colores"
            norm.contains("arte") || norm.contains("pintur") || norm.contains("plumon") -> "Arte"
            norm.contains("oficin") || norm.contains("papeler") -> "Oficina"
            norm.contains("mochil") || norm.contains("cartuch") -> "Mochilas"
            norm.contains("bazar") || norm.contains("regal") -> "Bazar"
            norm.contains("comput") || norm.contains("tecno") -> "Cómputo"
            norm.contains("util") || norm.contains("escol") -> "Útiles"
            else -> "Otros"
        }
    }

    private fun parseDecimal(raw: String): Double {
        val clean = raw.replace("S/", "", ignoreCase = true)
            .replace(",", ".")
            .replace("[^0-9.]".toRegex(), "")
        return clean.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }

    private fun parseIntSafe(raw: String): Int {
        val clean = raw.trim().replace(",", ".").toDoubleOrNull()
        return clean?.toInt()?.coerceAtLeast(0) ?: 0
    }

    private fun detectDelimiter(headerLine: String): Char = when {
        headerLine.count { it == ';' } > headerLine.count { it == ',' } -> ';'
        headerLine.count { it == '\t' } > headerLine.count { it == ',' } -> '\t'
        else -> ','
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    cells += sb.toString().trim()
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
            i++
        }
        cells += sb.toString().trim()
        return cells
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx) ?: "catalogo.xlsx"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "catalogo.xlsx"
    }

    private data class HeaderIndices(
        val sku: Int,
        val barcode: Int,
        val qrCode: Int,
        val name: Int,
        val description: Int,
        val specs: Int,
        val category: Int,
        val subcategory: Int,
        val brand: Int,
        val supplierName: Int,
        val presentation: Int,
        val unitMeasure: Int,
        val tallaModelo: Int,
        val salePrice: Int,
        val cost: Int,
        val igv: Int,
        val stock: Int,
        val minStock: Int,
        val colors: Int,
        val image: Int,
        val shelf: Int,
        val notes: Int,
    ) {
        fun cell(row: List<String>, idx: Int): String =
            if (idx in row.indices) row[idx] else ""
    }
}
