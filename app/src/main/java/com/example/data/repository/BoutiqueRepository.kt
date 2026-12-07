package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CashMovement
import com.example.data.model.CashShift
import com.example.data.model.CatalogDefaults
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.GoodsReceipt
import com.example.data.model.GoodsReceiptLineItem
import com.example.data.model.KardexMovement
import com.example.data.model.OrderHistoryEntry
import com.example.data.model.OrderLineItem
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderLineItem
import com.example.data.model.ReturnLineItem
import com.example.data.model.ReturnRecord
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.data.model.Supplier
import com.example.domain.BusinessLogic
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BoutiqueRepository(
    internal val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    internal val auth = Firebase.auth
    internal val support = FirestoreSupport(db, auth)

    // Real-time observers
    fun observeProducts(uid: String): Flow<List<Product>> =
        support.observeList(uid, "products") { list -> list.sortedBy { it.nombreProducto.lowercase() } }

    fun observeSales(uid: String): Flow<List<Sale>> =
        support.observeList(uid, "sales") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeKardex(uid: String): Flow<List<KardexMovement>> =
        support.observeList(uid, "kardex") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeSuppliers(uid: String): Flow<List<Supplier>> =
        support.observeList(uid, "suppliers") { list -> list.sortedBy { it.razonSocial.lowercase() } }

    fun observePurchaseOrders(uid: String): Flow<List<PurchaseOrder>> =
        support.observeList(uid, "purchaseOrders") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeGoodsReceipts(uid: String): Flow<List<GoodsReceipt>> =
        support.observeList(uid, "goodsReceipts") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeOrders(uid: String): Flow<List<OrderRecord>> =
        support.observeList(uid, "orders") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeCashShifts(uid: String): Flow<List<CashShift>> =
        support.observeList(uid, "cashShifts") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeCashMovements(uid: String): Flow<List<CashMovement>> =
        support.observeList(uid, "cashMovements") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeReturns(uid: String): Flow<List<ReturnRecord>> =
        support.observeList(uid, "returns") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeExpenses(uid: String): Flow<List<Expense>> =
        support.observeList(uid, "expenses") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    private fun variantToMap(v: ProductVariant): Map<String, Any> = mapOf(
        "nombre" to v.nombre.trim().take(60),
        "imagenUrl" to v.imagenUrl.trim().take(500),
        "stockActual" to v.stockActual.coerceAtLeast(0),
        "skuVariante" to v.skuVariante.trim().take(60),
        "codigoBarras" to v.codigoBarras.trim().take(60),
        "precioVenta" to BusinessLogic.round2(v.precioVenta.coerceAtLeast(0.0)),
        "tallaModelo" to v.tallaModelo.trim().take(60),
        "estado" to if (v.estado == "Inactivo") "Inactivo" else "Activo",
    )

    // =========================================================================
    // PRODUCTS & KARDEX
    // =========================================================================
    suspend fun saveProduct(
        product: Product,
        actorName: String,
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            val cleanName = product.nombreProducto.trim()
            require(cleanName.isNotEmpty()) { "El nombre del producto es obligatorio." }
            val cleanCat = product.categoria.trim().ifEmpty { "Otros" }

            val code = product.codigoProducto.trim().ifEmpty {
                val seq = support.nextSequence(uid, "productos", cleanCat)
                BusinessLogic.formatSku(cleanCat, seq)
            }
            if (product.id.isBlank()) {
                val dupSku = support.col(uid, "products").whereEqualTo("codigoProducto", code).get().await()
                require(dupSku.isEmpty) { "Ya existe un producto con el código interno $code." }
                val cleanBarcode = product.codigoBarras.trim()
                if (cleanBarcode.isNotEmpty()) {
                    val dupBar = support.col(uid, "products").whereEqualTo("codigoBarras", cleanBarcode).get().await()
                    require(dupBar.isEmpty) { "Ya existe un producto con el código de barras $cleanBarcode." }
                }
            }
            val normalized = BusinessLogic.normalizeProductName(cleanName)
            val docRef = if (product.id.isBlank()) support.col(uid, "products").document() else support.col(uid, "products").document(product.id)

            val effectiveColors = (product.coloresDisponibles + product.effectiveActiveVariants.map { it.nombre })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)
            val resolvedPrimaryImg = product.imagenUrl.trim().take(500)
            val hasAnyImage = resolvedPrimaryImg.isNotBlank() || product.variantes.any { it.imagenUrl.isNotBlank() } || product.galeriaUrls.any { it.isNotBlank() }
            val hasEffectivePrice = product.precioVenta > 0.0 || product.effectiveActiveVariants.any { it.precioVenta > 0.0 }

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "codigoProducto" to code.take(40),
                "codigoBarras" to product.codigoBarras.trim().take(60),
                "codigoQr" to product.codigoQr.trim().take(120),
                "nombreProducto" to cleanName.take(160),
                "nombreNormalizado" to normalized.take(180),
                "descripcion" to product.descripcion.trim().take(1000),
                "caracteristicas" to product.caracteristicas.trim().take(1000),
                "categoria" to cleanCat.take(60),
                "subcategoria" to product.subcategoria.trim().take(60),
                "marca" to product.marca.trim().take(60),
                "proveedorId" to product.proveedorId.trim().take(128),
                "proveedorNombre" to product.proveedorNombre.trim().take(160),
                "presentacion" to product.presentacion.trim().ifEmpty { "Unidad" }.take(60),
                "unidadMedida" to product.unidadMedida.trim().ifEmpty { "Unidad" }.take(40),
                "tallaModelo" to product.tallaModelo.trim().take(80),
                "coloresDisponibles" to effectiveColors,
                "variantes" to product.variantes.take(50).map(::variantToMap),
                "galeriaUrls" to product.galeriaUrls.map { it.trim().take(500) }.filter { it.isNotBlank() }.distinct().take(15),
                "precioVenta" to BusinessLogic.round2(product.precioVenta.coerceAtLeast(0.0)),
                "precioAnterior" to BusinessLogic.round2(product.precioAnterior.coerceAtLeast(0.0)),
                "precioCompraReferencia" to BusinessLogic.round2(product.precioCompraReferencia.coerceAtLeast(0.0)),
                "igvAplicable" to product.igvAplicable,
                "stockActual" to product.stockActual.coerceAtLeast(0),
                "stockMinimo" to product.stockMinimo.coerceAtLeast(0),
                "cantidadReservada" to product.cantidadReservada.coerceAtLeast(0),
                "estante" to product.estante.trim().take(30),
                "nivel" to product.nivel.trim().take(30),
                "posicion" to product.posicion.trim().take(30),
                "imagenUrl" to resolvedPrimaryImg,
                "pendienteImagen" to !hasAnyImage,
                "requiereCompletarPrecio" to (!hasEffectivePrice || product.requiereCompletarPrecio),
                "destacado" to product.destacado,
                "estado" to if (product.estado == "Inactivo") "Inactivo" else "Activo",
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            if (product.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(docRef, payload)
                if (product.stockActual > 0) {
                    val kRef = support.col(uid, "kardex").document()
                    batch.set(
                        kRef,
                        mapOf(
                            "userId" to uid,
                            "productoId" to docRef.id,
                            "codigoProducto" to code,
                            "nombreProducto" to cleanName.take(160),
                            "tipoMovimiento" to "Ingreso",
                            "cantidad" to product.stockActual,
                            "stockAnterior" to 0,
                            "stockNuevo" to product.stockActual,
                            "referenciaTipo" to "PRODUCTO_INICIAL",
                            "referenciaCodigo" to code,
                            "motivo" to "Stock inicial de catálogo",
                            "usuarioNombre" to actorName.take(120),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                support.appendAuditToBatch(batch, uid, actorName, "CREAR_PRODUCTO", "productos", docRef.id, "Creó $code - $cleanName")
            } else {
                batch.update(docRef, payload)
                support.appendAuditToBatch(batch, uid, actorName, "EDITAR_PRODUCTO", "productos", docRef.id, "Actualizó $code - $cleanName")
            }
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/products")
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(
        product: Product,
        delta: Int,
        motivo: String,
        actorName: String,
    ): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            require(product.id.isNotBlank()) { "Producto inválido." }
            val newStock = (product.stockActual + delta).coerceAtLeast(0)
            val actualDelta = newStock - product.stockActual

            val batch = db.batch()
            val prodRef = support.col(uid, "products").document(product.id)
            batch.update(
                prodRef,
                mapOf(
                    "stockActual" to newStock,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val kRef = support.col(uid, "kardex").document()
            batch.set(
                kRef,
                mapOf(
                    "userId" to uid,
                    "productoId" to product.id,
                    "codigoProducto" to product.codigoProducto,
                    "nombreProducto" to product.nombreProducto,
                    "tipoMovimiento" to "Ajuste",
                    "cantidad" to actualDelta,
                    "stockAnterior" to product.stockActual,
                    "stockNuevo" to newStock,
                    "referenciaTipo" to "AJUSTE_MANUAL",
                    "referenciaCodigo" to product.codigoProducto,
                    "motivo" to motivo.ifBlank { "Ajuste manual de inventario" },
                    "usuarioNombre" to actorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "AJUSTAR_STOCK", "productos", product.id, "${product.codigoProducto}: ${product.stockActual} -> $newStock ($motivo)")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/products/${product.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(product: Product, actorName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            val batch = db.batch()
            batch.delete(support.col(uid, "products").document(product.id))
            support.appendAuditToBatch(batch, uid, actorName, "ELIMINAR_PRODUCTO", "productos", product.id, "Eliminó ${product.codigoProducto} - ${product.nombreProducto}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/products/${product.id}")
            Result.failure(e)
        }
    }

    // =========================================================================
    // POS SALES & VOIDS (ANULACIÓN)
    // =========================================================================
    suspend fun recordPosSale(
        items: List<SaleLineItem>,
        productsById: Map<String, Product>,
        customer: Customer?,
        customerName: String,
        metodoPago: String,
        referenciaPago: String,
        subtotal: Double,
        descuentoTotal: Double,
        descuentoPuntos: Double,
        puntosGanados: Int,
        puntosCanjeados: Int,
        igv: Double,
        total: Double,
        montoRecibido: Double,
        vuelto: Double,
        openShift: CashShift?,
        requiereCajaAbierta: Boolean,
        actorName: String,
        operacionUuid: String = UUID.randomUUID().toString(),
        origen: String = "POS",
    ): Result<Sale> {
        return try {
            val uid = support.requireUserId()
            require(items.isNotEmpty()) { "Agrega al menos un producto al ticket." }
            require(metodoPago in listOf("Efectivo", "Yape")) { "Método de pago inválido." }
            if (requiereCajaAbierta && openShift == null) {
                throw IllegalStateException("Debes abrir un turno de caja antes de registrar cobros.")
            }

            // Idempotency check by operacionUuid
            val dupSnap = support.col(uid, "sales").whereEqualTo("operacionUuid", operacionUuid).get().await()
            if (!dupSnap.isEmpty) {
                val existingSale = dupSnap.documents.first().toObject(Sale::class.java)
                if (existingSale != null) return Result.success(existingSale)
            }

            items.forEach { item ->
                val prod = productsById[item.productoId] ?: throw IllegalStateException("Producto no encontrado: ${item.nombre}")
                require(prod.estado == "Activo") { "El producto ${prod.nombreProducto} está inactivo y no puede venderse." }
                require(item.precioVenta > 0.0 || item.precioOriginal > 0.0) {
                    "El producto ${prod.nombreProducto} requiere precio de venta completo para vender."
                }
                require(prod.stockDisponible >= item.cantidad) { "Stock insuficiente para ${prod.nombreProducto} (disponible: ${prod.stockDisponible})." }
                if (item.colorSeleccionado.isNotBlank() && prod.variantes.any { it.nombre.equals(item.colorSeleccionado, ignoreCase = true) }) {
                    val matchedVar = prod.variantes.first { it.nombre.equals(item.colorSeleccionado, ignoreCase = true) }
                    require(matchedVar.estado != "Inactivo") {
                        "La variante ${item.colorSeleccionado} de ${prod.nombreProducto} está inactiva."
                    }
                    val varAvail = prod.variantStockForColor(item.colorSeleccionado)
                    require(varAvail >= item.cantidad) {
                        "Stock insuficiente en variante ${item.colorSeleccionado} de ${prod.nombreProducto} (disponible: $varAvail)."
                    }
                }
            }

            val seq = support.nextSequence(uid, "ventas")
            val numeroVenta = BusinessLogic.formatVentaNumber(seq)
            val cleanCustomer = customer?.nombreCliente ?: customerName.trim().ifEmpty { "Cliente Mostrador" }

            val saleRef = support.col(uid, "sales").document()
            val itemMaps = items.map { item ->
                mapOf(
                    "productoId" to item.productoId,
                    "codigoProducto" to item.codigoProducto,
                    "nombre" to item.nombre,
                    "categoria" to item.categoria,
                    "colorSeleccionado" to item.colorSeleccionado,
                    "cantidad" to item.cantidad,
                    "precioOriginal" to item.precioOriginal,
                    "precioVenta" to item.precioVenta,
                    "descuentoLinea" to item.descuentoLinea,
                    "promocionId" to item.promocionId,
                    "promocionNombre" to item.promocionNombre,
                    "subtotal" to item.subtotal,
                )
            }

            val batch = db.batch()
            batch.set(
                saleRef,
                mapOf(
                    "userId" to uid,
                    "numeroVenta" to numeroVenta,
                    "clienteId" to (customer?.id ?: ""),
                    "clienteNombre" to cleanCustomer.take(120),
                    "metodoPago" to metodoPago,
                    "referenciaPago" to referenciaPago.trim().take(60),
                    "subtotal" to BusinessLogic.round2(subtotal),
                    "descuentoTotal" to BusinessLogic.round2(descuentoTotal),
                    "descuentoPuntos" to BusinessLogic.round2(descuentoPuntos),
                    "puntosGanados" to puntosGanados,
                    "puntosCanjeados" to puntosCanjeados,
                    "igv" to BusinessLogic.round2(igv),
                    "total" to BusinessLogic.round2(total),
                    "montoRecibido" to BusinessLogic.round2(montoRecibido),
                    "vuelto" to BusinessLogic.round2(vuelto),
                    "pagoValidado" to (metodoPago == "Efectivo" || referenciaPago.isNotBlank()),
                    "origen" to origen,
                    "estado" to "Completada",
                    "motivoAnulacion" to "",
                    "operacionUuid" to operacionUuid,
                    "cajaId" to (openShift?.id ?: ""),
                    "items" to itemMaps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Decrement stock + variant stock + record Kardex
            items.forEach { item ->
                val prod = productsById.getValue(item.productoId)
                val newStock = (prod.stockActual - item.cantidad).coerceAtLeast(0)
                val updatedVariants = BusinessLogic.adjustVariantsStock(prod.variantes, item.colorSeleccionado, -item.cantidad)
                val prodUpdate = mutableMapOf<String, Any>(
                    "stockActual" to newStock,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (prod.variantes.isNotEmpty() && item.colorSeleccionado.isNotBlank()) {
                    prodUpdate["variantes"] = updatedVariants.map(::variantToMap)
                }
                batch.update(
                    support.col(uid, "products").document(prod.id),
                    prodUpdate
                )
                batch.set(
                    support.col(uid, "kardex").document(),
                    mapOf(
                        "userId" to uid,
                        "productoId" to prod.id,
                        "codigoProducto" to prod.codigoProducto,
                        "nombreProducto" to prod.nombreProducto,
                        "tipoMovimiento" to "Venta",
                        "cantidad" to -item.cantidad,
                        "stockAnterior" to prod.stockActual,
                        "stockNuevo" to newStock,
                        "referenciaTipo" to "VENTA",
                        "referenciaCodigo" to numeroVenta,
                        "motivo" to "Venta $origen $numeroVenta",
                        "usuarioNombre" to actorName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // Cash movement + shift accumulators
            if (openShift != null) {
                val movType = if (metodoPago == "Efectivo") "VENTA_EFECTIVO" else "VENTA_YAPE"
                batch.set(
                    support.col(uid, "cashMovements").document(),
                    mapOf(
                        "userId" to uid,
                        "cajaId" to openShift.id,
                        "tipo" to movType,
                        "metodoPago" to metodoPago,
                        "monto" to BusinessLogic.round2(total),
                        "descripcion" to "Venta $numeroVenta ($cleanCustomer)",
                        "referenciaId" to saleRef.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val newCashExpected = if (metodoPago == "Efectivo") {
                    BusinessLogic.round2(openShift.saldoEsperado + total)
                } else {
                    openShift.saldoEsperado
                }
                val newEf = if (metodoPago == "Efectivo") BusinessLogic.round2(openShift.totalVentasEfectivo + total) else openShift.totalVentasEfectivo
                val newYp = if (metodoPago == "Yape") BusinessLogic.round2(openShift.totalVentasYape + total) else openShift.totalVentasYape
                batch.update(
                    support.col(uid, "cashShifts").document(openShift.id),
                    mapOf(
                        "saldoEsperado" to newCashExpected,
                        "totalVentasEfectivo" to newEf,
                        "totalVentasYape" to newYp,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // Update customer loyalty points if linked
            if (customer != null && customer.id.isNotBlank()) {
                val newPoints = (customer.puntosActuales - puntosCanjeados + puntosGanados).coerceAtLeast(0)
                val newHistorical = (customer.puntosAcumuladosHistorico + puntosGanados).coerceAtLeast(0)
                val newLevel = BusinessLogic.computeLoyaltyLevel(newHistorical)
                batch.update(
                    support.col(uid, "customers").document(customer.id),
                    mapOf(
                        "puntosActuales" to newPoints,
                        "puntosAcumuladosHistorico" to newHistorical,
                        "nivelCliente" to newLevel,
                        "comprasTotales" to BusinessLogic.round2(customer.comprasTotales + total),
                        "cantidadCompras" to customer.cantidadCompras + 1,
                        "esClienteFrecuente" to (newHistorical >= 20 || customer.cantidadCompras + 1 >= 3),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            support.appendAuditToBatch(batch, uid, actorName, "REGISTRAR_VENTA", "ventas", saleRef.id, "$numeroVenta por ${BusinessLogic.formatMoney(total)} ($metodoPago)")
            batch.commit().await()

            Result.success(
                Sale(
                    id = saleRef.id,
                    userId = uid,
                    numeroVenta = numeroVenta,
                    clienteId = customer?.id ?: "",
                    clienteNombre = cleanCustomer,
                    metodoPago = metodoPago,
                    referenciaPago = referenciaPago,
                    subtotal = subtotal,
                    descuentoTotal = descuentoTotal,
                    descuentoPuntos = descuentoPuntos,
                    puntosGanados = puntosGanados,
                    puntosCanjeados = puntosCanjeados,
                    igv = igv,
                    total = total,
                    montoRecibido = montoRecibido,
                    vuelto = vuelto,
                    origen = origen,
                    estado = "Completada",
                    operacionUuid = operacionUuid,
                    cajaId = openShift?.id ?: "",
                    items = items,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/sales")
            Result.failure(e)
        }
    }

    suspend fun voidSale(
        sale: Sale,
        reason: String,
        productsById: Map<String, Product>,
        openShift: CashShift?,
        actorName: String,
    ): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            require(sale.estado == "Completada") { "La venta ya fue anulada." }
            val cleanReason = reason.trim().ifEmpty { "Anulación solicitada en tienda" }

            val batch = db.batch()
            // Strict partial update allowed by firestore.rules: ['estado', 'motivoAnulacion', 'updatedAt']
            batch.update(
                support.col(uid, "sales").document(sale.id),
                mapOf(
                    "estado" to "Anulada",
                    "motivoAnulacion" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Restore stock + variant stock + Kardex Anulacion
            sale.items.forEach { item ->
                val prod = productsById[item.productoId] ?: return@forEach
                val restoredStock = prod.stockActual + item.cantidad
                val restoredVariants = BusinessLogic.adjustVariantsStock(prod.variantes, item.colorSeleccionado, item.cantidad)
                val prodUpdate = mutableMapOf<String, Any>(
                    "stockActual" to restoredStock,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (prod.variantes.isNotEmpty() && item.colorSeleccionado.isNotBlank()) {
                    prodUpdate["variantes"] = restoredVariants.map(::variantToMap)
                }
                batch.update(
                    support.col(uid, "products").document(prod.id),
                    prodUpdate
                )
                batch.set(
                    support.col(uid, "kardex").document(),
                    mapOf(
                        "userId" to uid,
                        "productoId" to prod.id,
                        "codigoProducto" to prod.codigoProducto,
                        "nombreProducto" to prod.nombreProducto,
                        "tipoMovimiento" to "Anulacion",
                        "cantidad" to item.cantidad,
                        "stockAnterior" to prod.stockActual,
                        "stockNuevo" to restoredStock,
                        "referenciaTipo" to "ANULACION_VENTA",
                        "referenciaCodigo" to sale.numeroVenta,
                        "motivo" to cleanReason,
                        "usuarioNombre" to actorName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // Cash reversal if Efectivo and shift open
            if (openShift != null && sale.metodoPago == "Efectivo") {
                batch.set(
                    support.col(uid, "cashMovements").document(),
                    mapOf(
                        "userId" to uid,
                        "cajaId" to openShift.id,
                        "tipo" to "DEVOLUCION_EFECTIVO",
                        "metodoPago" to "Efectivo",
                        "monto" to sale.total,
                        "descripcion" to "Anulación ${sale.numeroVenta}: $cleanReason",
                        "referenciaId" to sale.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.update(
                    support.col(uid, "cashShifts").document(openShift.id),
                    mapOf(
                        "saldoEsperado" to BusinessLogic.round2(openShift.saldoEsperado - sale.total),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            support.appendAuditToBatch(batch, uid, actorName, "ANULAR_VENTA", "ventas", sale.id, "Anuló ${sale.numeroVenta}: $cleanReason")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/sales/${sale.id}")
            Result.failure(e)
        }
    }

    // =========================================================================
    // CASH REGISTER (CAJA)
    // =========================================================================
    suspend fun openCashShift(saldoInicial: Double, observacion: String, actorName: String): Result<String> {
        return try {
            val uid = support.requireUserId()
            val ref = support.col(uid, "cashShifts").document()
            val cleanInitial = BusinessLogic.round2(saldoInicial.coerceAtLeast(0.0))
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "estado" to "Abierta",
                    "saldoInicial" to cleanInitial,
                    "saldoEsperado" to cleanInitial,
                    "dineroContado" to 0.0,
                    "diferencia" to 0.0,
                    "totalVentasEfectivo" to 0.0,
                    "totalVentasYape" to 0.0,
                    "observacion" to observacion.trim().take(200),
                    "usuarioApertura" to actorName.take(120),
                    "usuarioCierre" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "ABRIR_CAJA", "caja", ref.id, "Apertura con saldo inicial ${BusinessLogic.formatMoney(cleanInitial)}")
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/cashShifts")
            Result.failure(e)
        }
    }

    suspend fun addCashMovement(
        shift: CashShift,
        tipo: String,
        monto: Double,
        descripcion: String,
        actorName: String,
    ): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            require(shift.estado == "Abierta") { "La caja debe estar abierta." }
            require(monto > 0.0) { "El monto debe ser mayor a 0." }
            require(tipo in listOf("INGRESO_ADICIONAL", "RETIRO")) { "Tipo de movimiento manual inválido." }

            val delta = if (tipo == "INGRESO_ADICIONAL") monto else -monto
            val newExpected = BusinessLogic.round2(shift.saldoEsperado + delta)
            val batch = db.batch()
            batch.set(
                support.col(uid, "cashMovements").document(),
                mapOf(
                    "userId" to uid,
                    "cajaId" to shift.id,
                    "tipo" to tipo,
                    "metodoPago" to "Efectivo",
                    "monto" to BusinessLogic.round2(monto),
                    "descripcion" to descripcion.trim().ifEmpty { tipo }.take(200),
                    "referenciaId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                support.col(uid, "cashShifts").document(shift.id),
                mapOf(
                    "saldoEsperado" to newExpected,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "MOVIMIENTO_CAJA", "caja", shift.id, "$tipo ${BusinessLogic.formatMoney(monto)}: $descripcion")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/cashMovements")
            Result.failure(e)
        }
    }

    suspend fun closeCashShift(
        shift: CashShift,
        dineroContado: Double,
        observacion: String,
        actorName: String,
    ): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            require(shift.estado == "Abierta") { "El turno de caja ya está cerrado." }
            val counted = BusinessLogic.round2(dineroContado.coerceAtLeast(0.0))
            val diff = BusinessLogic.round2(counted - shift.saldoEsperado)
            val batch = db.batch()
            batch.update(
                support.col(uid, "cashShifts").document(shift.id),
                mapOf(
                    "estado" to "Cerrada",
                    "dineroContado" to counted,
                    "diferencia" to diff,
                    "observacion" to observacion.trim().take(200),
                    "usuarioCierre" to actorName.take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "CERRAR_CAJA", "caja", shift.id, "Cierre arqueo: esperado ${BusinessLogic.formatMoney(shift.saldoEsperado)}, contado ${BusinessLogic.formatMoney(counted)}, diff ${BusinessLogic.formatMoney(diff)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/cashShifts/${shift.id}")
            Result.failure(e)
        }
    }

    // =========================================================================
    // EXPENSES & RETURNS
    // =========================================================================
    suspend fun recordExpense(
        categoriaGasto: String,
        descripcion: String,
        importe: Double,
        metodoPago: String,
        pagadoDesdeCaja: Boolean,
        numeroComprobante: String,
        openShift: CashShift?,
        actorName: String,
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            require(importe > 0.0) { "El importe del gasto debe ser mayor a 0." }
            if (pagadoDesdeCaja && openShift == null) {
                throw IllegalStateException("Para pagar un gasto desde caja debes tener un turno de caja abierto.")
            }

            val ref = support.col(uid, "expenses").document()
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "categoriaGasto" to categoriaGasto.trim().take(60),
                    "descripcion" to descripcion.trim().take(200),
                    "importe" to BusinessLogic.round2(importe),
                    "metodoPago" to metodoPago,
                    "pagadoDesdeCaja" to pagadoDesdeCaja,
                    "cajaId" to if (pagadoDesdeCaja) (openShift?.id ?: "") else "",
                    "numeroComprobante" to numeroComprobante.trim().take(50),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (pagadoDesdeCaja && openShift != null) {
                batch.set(
                    support.col(uid, "cashMovements").document(),
                    mapOf(
                        "userId" to uid,
                        "cajaId" to openShift.id,
                        "tipo" to "GASTO_CAJA",
                        "metodoPago" to "Efectivo",
                        "monto" to BusinessLogic.round2(importe),
                        "descripcion" to "Gasto ($categoriaGasto): $descripcion".take(200),
                        "referenciaId" to ref.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.update(
                    support.col(uid, "cashShifts").document(openShift.id),
                    mapOf(
                        "saldoEsperado" to BusinessLogic.round2(openShift.saldoEsperado - importe),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            support.appendAuditToBatch(batch, uid, actorName, "REGISTRAR_GASTO", "gastos", ref.id, "$categoriaGasto ${BusinessLogic.formatMoney(importe)} (Caja=$pagadoDesdeCaja)")
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/expenses")
            Result.failure(e)
        }
    }

    suspend fun recordReturnOrChange(
        sale: Sale,
        tipoOperacion: String,
        motivo: String,
        observaciones: String,
        items: List<ReturnLineItem>,
        reembolsoCaja: Boolean,
        productsById: Map<String, Product>,
        openShift: CashShift?,
        actorName: String,
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            require(items.isNotEmpty()) { "Selecciona al menos un producto para devolver o cambiar." }
            if (reembolsoCaja && openShift == null) {
                throw IllegalStateException("El reembolso en efectivo desde caja exige una caja abierta.")
            }

            val seq = support.nextSequence(uid, "devoluciones")
            val numeroDev = BusinessLogic.formatDevCode(seq)
            val totalDevuelto = BusinessLogic.round2(items.sumOf { it.subtotal })
            val ref = support.col(uid, "returns").document()

            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "numeroDevolucion" to numeroDev,
                    "ventaId" to sale.id,
                    "numeroVenta" to sale.numeroVenta,
                    "tipoOperacion" to tipoOperacion,
                    "motivo" to motivo.trim().take(200),
                    "observaciones" to observaciones.trim().take(300),
                    "totalDevuelto" to totalDevuelto,
                    "reembolsoCaja" to reembolsoCaja,
                    "cajaId" to if (reembolsoCaja) (openShift?.id ?: "") else "",
                    "items" to items.map { item ->
                        mapOf(
                            "productoId" to item.productoId,
                            "nombreProducto" to item.nombreProducto,
                            "cantidad" to item.cantidad,
                            "precioUnitario" to item.precioUnitario,
                            "subtotal" to item.subtotal,
                            "condicionProducto" to item.condicionProducto,
                            "productoCambioId" to item.productoCambioId,
                            "productoCambioNombre" to item.productoCambioNombre,
                            "cantidadCambio" to item.cantidadCambio,
                        )
                    },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            items.forEach { item ->
                val prod = productsById[item.productoId]
                if (prod != null && item.condicionProducto == "Bueno") {
                    val newStock = prod.stockActual + item.cantidad
                    batch.update(
                        support.col(uid, "products").document(prod.id),
                        mapOf("stockActual" to newStock, "updatedAt" to FieldValue.serverTimestamp())
                    )
                    batch.set(
                        support.col(uid, "kardex").document(),
                        mapOf(
                            "userId" to uid,
                            "productoId" to prod.id,
                            "codigoProducto" to prod.codigoProducto,
                            "nombreProducto" to prod.nombreProducto,
                            "tipoMovimiento" to "Devolucion",
                            "cantidad" to item.cantidad,
                            "stockAnterior" to prod.stockActual,
                            "stockNuevo" to newStock,
                            "referenciaTipo" to "DEVOLUCION",
                            "referenciaCodigo" to numeroDev,
                            "motivo" to "Reingreso buen estado ($numeroDev)",
                            "usuarioNombre" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                if (tipoOperacion == "Cambio" && item.productoCambioId.isNotBlank() && item.cantidadCambio > 0) {
                    val repProd = productsById[item.productoCambioId]
                    if (repProd != null) {
                        val repNewStock = (repProd.stockActual - item.cantidadCambio).coerceAtLeast(0)
                        batch.update(
                            support.col(uid, "products").document(repProd.id),
                            mapOf("stockActual" to repNewStock, "updatedAt" to FieldValue.serverTimestamp())
                        )
                        batch.set(
                            support.col(uid, "kardex").document(),
                            mapOf(
                                "userId" to uid,
                                "productoId" to repProd.id,
                                "codigoProducto" to repProd.codigoProducto,
                                "nombreProducto" to repProd.nombreProducto,
                                "tipoMovimiento" to "Ajuste",
                                "cantidad" to -item.cantidadCambio,
                                "stockAnterior" to repProd.stockActual,
                                "stockNuevo" to repNewStock,
                                "referenciaTipo" to "CAMBIO",
                                "referenciaCodigo" to numeroDev,
                                "motivo" to "Entrega por cambio $numeroDev",
                                "usuarioNombre" to actorName,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
            }

            if (reembolsoCaja && openShift != null && totalDevuelto > 0.0) {
                batch.set(
                    support.col(uid, "cashMovements").document(),
                    mapOf(
                        "userId" to uid,
                        "cajaId" to openShift.id,
                        "tipo" to "DEVOLUCION_EFECTIVO",
                        "metodoPago" to "Efectivo",
                        "monto" to totalDevuelto,
                        "descripcion" to "Reembolso $numeroDev (${sale.numeroVenta})",
                        "referenciaId" to ref.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.update(
                    support.col(uid, "cashShifts").document(openShift.id),
                    mapOf(
                        "saldoEsperado" to BusinessLogic.round2(openShift.saldoEsperado - totalDevuelto),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            support.appendAuditToBatch(batch, uid, actorName, "REGISTRAR_DEVOLUCION", "devoluciones", ref.id, "$numeroDev sobre ${sale.numeroVenta} por ${BusinessLogic.formatMoney(totalDevuelto)}")
            batch.commit().await()
            Result.success(numeroDev)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/returns")
            Result.failure(e)
        }
    }

    // =========================================================================
    // SUPPLIERS, PURCHASE ORDERS & GOODS RECEIPTS
    // =========================================================================
    suspend fun saveSupplier(supplier: Supplier, actorName: String): Result<String> {
        return try {
            val uid = support.requireUserId()
            val cleanRuc = supplier.ruc.trim()
            val cleanRazon = supplier.razonSocial.trim()
            val rucCheck = BusinessLogic.validateRucMod11(cleanRuc)
            require(rucCheck.isValid) { rucCheck.message }
            require(cleanRazon.isNotEmpty()) { "La Razón Social es obligatoria." }

            val existingWithSameRuc = support.col(uid, "suppliers")
                .whereEqualTo("ruc", cleanRuc)
                .get()
                .await()
            val hasDuplicateRuc = existingWithSameRuc.documents.any { it.id != supplier.id }
            require(!hasDuplicateRuc) { "Ya existe un proveedor registrado con el RUC $cleanRuc." }

            val supplierCode = supplier.codigoProveedor.trim().ifEmpty {
                val seq = support.nextSequence(uid, "proveedores")
                BusinessLogic.formatProveedorCode(seq)
            }

            val ref = if (supplier.id.isBlank()) support.col(uid, "suppliers").document() else support.col(uid, "suppliers").document(supplier.id)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "codigoProveedor" to supplierCode.take(30),
                "ruc" to cleanRuc,
                "razonSocial" to cleanRazon.take(160),
                "nombreComercial" to supplier.nombreComercial.trim().take(120),
                "nombreContacto" to supplier.nombreContacto.trim().take(120),
                "rubro" to supplier.rubro.trim().ifEmpty { "Librería y Útiles" }.take(80),
                "productosSuministrados" to supplier.productosSuministrados.trim().take(300),
                "estadoSunat" to supplier.estadoSunat,
                "condicionSunat" to supplier.condicionSunat,
                "estadoVerificacion" to supplier.estadoVerificacion,
                "direccionFiscal" to supplier.direccionFiscal.trim().take(200),
                "distrito" to supplier.distrito.trim().take(80),
                "provincia" to supplier.provincia.trim().take(80),
                "departamento" to supplier.departamento.trim().take(80),
                "telefono" to supplier.telefono.trim().take(30),
                "whatsapp" to supplier.whatsapp.trim().take(30),
                "correo" to supplier.correo.trim().take(120),
                "paginaWeb" to supplier.paginaWeb.trim().take(160),
                "condicionesPago" to supplier.condicionesPago.trim().ifEmpty { "Contado" }.take(60),
                "observaciones" to supplier.observaciones.trim().take(400),
                "estado" to if (supplier.estado == "Inactivo") "Inactivo" else "Activo",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            if (supplier.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "CREAR_PROVEEDOR", "proveedores", ref.id, "$supplierCode · RUC $cleanRuc - $cleanRazon")
            } else {
                batch.update(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "EDITAR_PROVEEDOR", "proveedores", ref.id, "$supplierCode · RUC $cleanRuc - $cleanRazon")
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/suppliers")
            Result.failure(e)
        }
    }

    suspend fun setSupplierActive(supplier: Supplier, active: Boolean, actorName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            require(supplier.id.isNotBlank()) { "Proveedor inválido." }
            val nextStatus = if (active) "Activo" else "Inactivo"
            val batch = db.batch()
            batch.update(
                support.col(uid, "suppliers").document(supplier.id),
                mapOf(
                    "estado" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(
                batch,
                uid,
                actorName,
                if (active) "ACTIVAR_PROVEEDOR" else "DESACTIVAR_PROVEEDOR",
                "proveedores",
                supplier.id,
                "${supplier.codigoProveedor} · ${supplier.razonSocial} -> $nextStatus",
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/suppliers/${supplier.id}")
            Result.failure(e)
        }
    }

    suspend fun createPurchaseOrder(
        supplier: Supplier,
        fechaEsperada: String,
        observaciones: String,
        items: List<PurchaseOrderLineItem>,
        actorName: String,
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            require(supplier.puedeEmitirOc) { "Solo proveedores Verificado en SUNAT (ACTIVO + HABIDO) pueden emitir O.C." }
            require(items.isNotEmpty()) { "Agrega al menos un producto a la orden de compra." }

            val seq = support.nextSequence(uid, "ordenesCompra")
            val numeroOrden = BusinessLogic.formatOcCode(seq)
            val total = BusinessLogic.round2(items.sumOf { it.subtotal })
            val ref = support.col(uid, "purchaseOrders").document()

            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "numeroOrden" to numeroOrden,
                    "proveedorId" to supplier.id,
                    "proveedorNombre" to supplier.razonSocial,
                    "fechaEsperada" to fechaEsperada,
                    "totalEstimado" to total,
                    "observaciones" to observaciones.trim().take(300),
                    "estado" to "Pendiente",
                    "items" to items.map { item ->
                        mapOf(
                            "productoId" to item.productoId,
                            "codigoProducto" to item.codigoProducto,
                            "nombreProducto" to item.nombreProducto,
                            "cantidadSolicitada" to item.cantidadSolicitada,
                            "cantidadRecibida" to item.cantidadRecibida,
                            "precioCompraEstimado" to item.precioCompraEstimado,
                            "subtotal" to item.subtotal,
                        )
                    },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "CREAR_OC", "ordenes_compra", ref.id, "$numeroOrden para ${supplier.razonSocial} (${BusinessLogic.formatMoney(total)})")
            batch.commit().await()
            Result.success(numeroOrden)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/purchaseOrders")
            Result.failure(e)
        }
    }

    suspend fun recordGoodsReceipt(
        modo: String,
        supplier: Supplier?,
        purchaseOrder: PurchaseOrder?,
        observacion: String,
        items: List<GoodsReceiptLineItem>,
        productsById: Map<String, Product>,
        estanteOverride: String,
        nivelOverride: String,
        posicionOverride: String,
        actorName: String,
        fechaIngreso: String = BusinessLogic.todayLimaIso(),
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            require(items.isNotEmpty()) { "Agrega al menos un producto al ingreso." }
            val seq = support.nextSequence(uid, "ingresos")
            val numeroIngreso = BusinessLogic.formatIngresoCode(seq)
            val totalIngreso = BusinessLogic.round2(items.sumOf { it.subtotal })
            val ref = support.col(uid, "goodsReceipts").document()
            val cleanFechaIngreso = fechaIngreso.trim().ifBlank { BusinessLogic.todayLimaIso() }.take(20)

            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "numeroIngreso" to numeroIngreso,
                    "proveedorId" to (supplier?.id ?: purchaseOrder?.proveedorId ?: ""),
                    "proveedorNombre" to (supplier?.razonSocial ?: purchaseOrder?.proveedorNombre ?: "Ingreso Directo"),
                    "ordenCompraId" to (purchaseOrder?.id ?: ""),
                    "numeroOrden" to (purchaseOrder?.numeroOrden ?: ""),
                    "modo" to if (modo == "OC") "OC" else "Directo",
                    "fechaIngreso" to cleanFechaIngreso,
                    "observacion" to observacion.trim().take(300),
                    "totalIngreso" to totalIngreso,
                    "items" to items.map { item ->
                        mapOf(
                            "productoId" to item.productoId,
                            "codigoProducto" to item.codigoProducto,
                            "nombreProducto" to item.nombreProducto,
                            "varianteNombre" to item.varianteNombre.trim().take(60),
                            "cantidad" to item.cantidad,
                            "precioCompra" to item.precioCompra,
                            "subtotal" to item.subtotal,
                        )
                    },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            items.forEach { item ->
                val prod = productsById[item.productoId] ?: return@forEach
                val newStock = prod.stockActual + item.cantidad
                val prodUpdates = mutableMapOf<String, Any>(
                    "stockActual" to newStock,
                    "precioCompraReferencia" to BusinessLogic.round2(item.precioCompra),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (item.varianteNombre.isNotBlank() && prod.variantes.isNotEmpty()) {
                    val updatedVariants = BusinessLogic.adjustVariantsStock(prod.variantes, item.varianteNombre, item.cantidad)
                    prodUpdates["variantes"] = updatedVariants.map(::variantToMap)
                }
                if (prod.proveedorId.isBlank() && supplier != null) {
                    prodUpdates["proveedorId"] = supplier.id
                    prodUpdates["proveedorNombre"] = supplier.razonSocial.take(160)
                }
                if (estanteOverride.isNotBlank()) prodUpdates["estante"] = estanteOverride.trim().take(30)
                if (nivelOverride.isNotBlank()) prodUpdates["nivel"] = nivelOverride.trim().take(30)
                if (posicionOverride.isNotBlank()) prodUpdates["posicion"] = posicionOverride.trim().take(30)

                batch.update(support.col(uid, "products").document(prod.id), prodUpdates)
                val varSuffix = if (item.varianteNombre.isNotBlank()) " (${item.varianteNombre})" else ""
                batch.set(
                    support.col(uid, "kardex").document(),
                    mapOf(
                        "userId" to uid,
                        "productoId" to prod.id,
                        "codigoProducto" to prod.codigoProducto,
                        "nombreProducto" to prod.nombreProducto,
                        "tipoMovimiento" to "Ingreso",
                        "cantidad" to item.cantidad,
                        "stockAnterior" to prod.stockActual,
                        "stockNuevo" to newStock,
                        "referenciaTipo" to "INGRESO",
                        "referenciaCodigo" to numeroIngreso,
                        "motivo" to "Ingreso $modo $numeroIngreso$varSuffix ($cleanFechaIngreso)",
                        "usuarioNombre" to actorName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (purchaseOrder != null) {
                val receivedMap = items.associate { it.productoId to it.cantidad }
                val updatedOcItems = purchaseOrder.items.map { line ->
                    val addQty = receivedMap[line.productoId] ?: 0
                    val nextRec = (line.cantidadRecibida + addQty).coerceAtMost(line.cantidadSolicitada)
                    line.copy(cantidadRecibida = nextRec)
                }
                val allDone = updatedOcItems.all { it.cantidadRecibida >= it.cantidadSolicitada }
                val newOcState = if (allDone) "Recibida" else "Parcial"
                batch.update(
                    support.col(uid, "purchaseOrders").document(purchaseOrder.id),
                    mapOf(
                        "estado" to newOcState,
                        "items" to updatedOcItems.map { line ->
                            mapOf(
                                "productoId" to line.productoId,
                                "codigoProducto" to line.codigoProducto,
                                "nombreProducto" to line.nombreProducto,
                                "cantidadSolicitada" to line.cantidadSolicitada,
                                "cantidadRecibida" to line.cantidadRecibida,
                                "precioCompraEstimado" to line.precioCompraEstimado,
                                "subtotal" to line.subtotal,
                            )
                        },
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            support.appendAuditToBatch(batch, uid, actorName, "INGRESO_MERCADERIA", "ingresos", ref.id, "$numeroIngreso ($modo) por ${BusinessLogic.formatMoney(totalIngreso)}")
            batch.commit().await()
            Result.success(numeroIngreso)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/goodsReceipts")
            Result.failure(e)
        }
    }

    // =========================================================================
    // ORDERS (WEB + ENCARGO ESPECIAL)
    // =========================================================================
    suspend fun createOrder(
        order: OrderRecord,
        productsById: Map<String, Product>,
        reserveStock: Boolean,
        actorName: String,
    ): Result<OrderRecord> {
        return try {
            val uid = support.requireUserId()
            require(order.items.isNotEmpty()) { "El pedido debe tener al menos un producto." }
            val opUuid = order.operacionUuid.ifBlank { UUID.randomUUID().toString() }

            val dupSnap = support.col(uid, "orders").whereEqualTo("operacionUuid", opUuid).get().await()
            if (!dupSnap.isEmpty) {
                val existing = dupSnap.documents.first().toObject(OrderRecord::class.java)
                if (existing != null) return Result.success(existing)
            }

            val seq = support.nextSequence(uid, "pedidos")
            val code = BusinessLogic.formatPedidoCode(seq)
            val nowLima = BusinessLogic.formatLimaDateTime(System.currentTimeMillis())
            val ref = support.col(uid, "orders").document()

            val batch = db.batch()
            val preparedItems = order.items.map { line ->
                val prod = productsById[line.productoId]
                val avail = prod?.stockDisponible ?: 0
                val toReserve = if (reserveStock && prod != null && avail > 0) line.cantidad.coerceAtMost(avail) else 0
                if (toReserve > 0 && prod != null) {
                    batch.update(
                        support.col(uid, "products").document(prod.id),
                        mapOf(
                            "cantidadReservada" to (prod.cantidadReservada + toReserve),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                line.copy(
                    disponibleAlRegistrar = avail >= line.cantidad,
                    estadoAbastecimiento = if (avail >= line.cantidad) "Disponible" else "Por conseguir",
                    cantidadReservada = toReserve,
                )
            }

            val historial = listOf(
                OrderHistoryEntry(
                    estadoAnterior = "",
                    estadoNuevo = "Pendiente",
                    comentario = "Pedido registrado (${order.tipoPedido})",
                    fechaCambio = nowLima,
                    usuarioNombre = actorName,
                )
            )

            val saldoPendiente = BusinessLogic.round2((order.totalEstimado - order.adelantoRecibido).coerceAtLeast(0.0))
            val estadoPago = when {
                saldoPendiente <= 0.0 -> "Pagado"
                order.adelantoRecibido > 0.0 -> "Abonado"
                else -> "Pendiente"
            }

            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "codigoPedido" to code,
                    "clienteId" to order.clienteId,
                    "clienteNombre" to order.clienteNombre.ifBlank { "Cliente Web" }.take(120),
                    "telefonoContacto" to order.telefonoContacto.take(30),
                    "fechaEntrega" to order.fechaEntrega.ifBlank { BusinessLogic.todayLimaIso() },
                    "horaEntrega" to order.horaEntrega.ifBlank { "17:00" },
                    "subtotal" to BusinessLogic.round2(order.subtotal),
                    "descuento" to BusinessLogic.round2(order.descuento),
                    "igv" to BusinessLogic.round2(order.igv),
                    "costoEnvio" to BusinessLogic.round2(order.costoEnvio),
                    "totalEstimado" to BusinessLogic.round2(order.totalEstimado),
                    "adelantoRecibido" to BusinessLogic.round2(order.adelantoRecibido),
                    "saldoPendiente" to saldoPendiente,
                    "estadoPago" to estadoPago,
                    "metodoPago" to order.metodoPago,
                    "pagoValidado" to order.pagoValidado,
                    "referenciaPago" to order.referenciaPago.take(60),
                    "estado" to "Pendiente",
                    "tipoPedido" to order.tipoPedido,
                    "modalidadEntrega" to order.modalidadEntrega,
                    "direccionEntregaTexto" to order.direccionEntregaTexto.take(250),
                    "ventaId" to "",
                    "numeroVenta" to "",
                    "motivoCancelacion" to "",
                    "operacionUuid" to opUuid,
                    "items" to preparedItems.map { line ->
                        mapOf(
                            "productoId" to line.productoId,
                            "codigoProducto" to line.codigoProducto,
                            "nombre" to line.nombre,
                            "colorSeleccionado" to line.colorSeleccionado,
                            "cantidad" to line.cantidad,
                            "precioReferencia" to line.precioReferencia,
                            "subtotal" to line.subtotal,
                            "observaciones" to line.observaciones,
                            "disponibleAlRegistrar" to line.disponibleAlRegistrar,
                            "estadoAbastecimiento" to line.estadoAbastecimiento,
                            "cantidadReservada" to line.cantidadReservada,
                        )
                    },
                    "historial" to historial.map { h ->
                        mapOf(
                            "estadoAnterior" to h.estadoAnterior,
                            "estadoNuevo" to h.estadoNuevo,
                            "comentario" to h.comentario,
                            "fechaCambio" to h.fechaCambio,
                            "usuarioNombre" to h.usuarioNombre,
                        )
                    },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                support.col(uid, "notifications").document(),
                mapOf(
                    "userId" to uid,
                    "titulo" to "Pedido $code recibido",
                    "mensaje" to "Tu pedido por ${BusinessLogic.formatMoney(order.totalEstimado)} está en estado Pendiente.",
                    "tipo" to "PEDIDO",
                    "leida" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "CREAR_PEDIDO", "pedidos", ref.id, "$code (${order.tipoPedido}) por ${BusinessLogic.formatMoney(order.totalEstimado)}")
            batch.commit().await()

            Result.success(
                order.copy(
                    id = ref.id,
                    userId = uid,
                    codigoPedido = code,
                    saldoPendiente = saldoPendiente,
                    estadoPago = estadoPago,
                    operacionUuid = opUuid,
                    items = preparedItems,
                    historial = historial,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/orders")
            Result.failure(e)
        }
    }

    suspend fun addOrderPayment(
        order: OrderRecord,
        monto: Double,
        metodoPago: String,
        referencia: String,
        validarYape: Boolean,
        actorName: String,
    ): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            require(monto > 0.0) { "El abono debe ser mayor a 0." }
            val newAdelanto = BusinessLogic.round2(order.adelantoRecibido + monto)
            val newSaldo = BusinessLogic.round2((order.totalEstimado - newAdelanto).coerceAtLeast(0.0))
            val estadoPago = if (newSaldo <= 0.0) "Pagado" else "Abonado"
            val nowLima = BusinessLogic.formatLimaDateTime(System.currentTimeMillis())
            val newHistory = order.historial + OrderHistoryEntry(
                estadoAnterior = order.estado,
                estadoNuevo = order.estado,
                comentario = "Abono ${BusinessLogic.formatMoney(monto)} ($metodoPago)",
                fechaCambio = nowLima,
                usuarioNombre = actorName,
            )

            val batch = db.batch()
            batch.update(
                support.col(uid, "orders").document(order.id),
                mapOf(
                    "adelantoRecibido" to newAdelanto,
                    "saldoPendiente" to newSaldo,
                    "estadoPago" to estadoPago,
                    "metodoPago" to metodoPago,
                    "referenciaPago" to referencia.ifBlank { order.referenciaPago },
                    "pagoValidado" to (validarYape || order.pagoValidado),
                    "historial" to newHistory.map { h ->
                        mapOf(
                            "estadoAnterior" to h.estadoAnterior,
                            "estadoNuevo" to h.estadoNuevo,
                            "comentario" to h.comentario,
                            "fechaCambio" to h.fechaCambio,
                            "usuarioNombre" to h.usuarioNombre,
                        )
                    },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "ABONO_PEDIDO", "pedidos", order.id, "${order.codigoPedido} abono ${BusinessLogic.formatMoney(monto)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/orders/${order.id}")
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(
        order: OrderRecord,
        nuevoEstado: String,
        comentario: String,
        productsById: Map<String, Product>,
        actorName: String,
    ): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            val nowLima = BusinessLogic.formatLimaDateTime(System.currentTimeMillis())
            val newHistory = order.historial + OrderHistoryEntry(
                estadoAnterior = order.estado,
                estadoNuevo = nuevoEstado,
                comentario = comentario.ifBlank { "Cambio de estado a $nuevoEstado" },
                fechaCambio = nowLima,
                usuarioNombre = actorName,
            )
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "estado" to nuevoEstado,
                "historial" to newHistory.map { h ->
                    mapOf(
                        "estadoAnterior" to h.estadoAnterior,
                        "estadoNuevo" to h.estadoNuevo,
                        "comentario" to h.comentario,
                        "fechaCambio" to h.fechaCambio,
                        "usuarioNombre" to h.usuarioNombre,
                    )
                },
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (nuevoEstado == "Cancelado") {
                updates["motivoCancelacion"] = comentario.ifBlank { "Cancelado" }
                order.items.forEach { item ->
                    if (item.cantidadReservada > 0) {
                        val prod = productsById[item.productoId]
                        if (prod != null) {
                            batch.update(
                                support.col(uid, "products").document(prod.id),
                                mapOf(
                                    "cantidadReservada" to (prod.cantidadReservada - item.cantidadReservada).coerceAtLeast(0),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            )
                        }
                    }
                }
            }
            batch.update(support.col(uid, "orders").document(order.id), updates)
            batch.set(
                support.col(uid, "notifications").document(),
                mapOf(
                    "userId" to uid,
                    "titulo" to "Pedido ${order.codigoPedido}: $nuevoEstado",
                    "mensaje" to comentario.ifBlank { "Tu pedido ahora está $nuevoEstado." },
                    "tipo" to "PEDIDO",
                    "leida" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "ESTADO_PEDIDO", "pedidos", order.id, "${order.codigoPedido}: ${order.estado} -> $nuevoEstado")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/orders/${order.id}")
            Result.failure(e)
        }
    }

    suspend fun deliverOrderAsSale(
        order: OrderRecord,
        productsById: Map<String, Product>,
        customer: Customer?,
        metodoPago: String,
        openShift: CashShift?,
        requiereCajaAbierta: Boolean,
        actorName: String,
    ): Result<Sale> {
        return try {
            val uid = support.requireUserId()
            require(order.estado != "Entregado" && order.estado != "Cancelado") { "El pedido no se puede entregar en su estado actual." }
            if (requiereCajaAbierta && openShift == null) {
                throw IllegalStateException("Abre un turno de caja para entregar y facturar el pedido.")
            }

            val seq = support.nextSequence(uid, "ventas")
            val numeroVenta = BusinessLogic.formatVentaNumber(seq)
            val saleRef = support.col(uid, "sales").document()
            val saleItems = order.items.map { line ->
                SaleLineItem(
                    productoId = line.productoId,
                    codigoProducto = line.codigoProducto,
                    nombre = line.nombre,
                    categoria = productsById[line.productoId]?.categoria ?: "Útiles",
                    colorSeleccionado = line.colorSeleccionado,
                    cantidad = line.cantidad,
                    precioOriginal = line.precioReferencia,
                    precioVenta = line.precioReferencia,
                    descuentoLinea = 0.0,
                    subtotal = line.subtotal,
                )
            }
            val totals = BusinessLogic.computeTotalsWithIgv(order.totalEstimado, 0.0, 0.18, true)
            val puntos = BusinessLogic.computePointsEarned(totals.total)
            val nowLima = BusinessLogic.formatLimaDateTime(System.currentTimeMillis())

            val batch = db.batch()
            batch.set(
                saleRef,
                mapOf(
                    "userId" to uid,
                    "numeroVenta" to numeroVenta,
                    "clienteId" to order.clienteId,
                    "clienteNombre" to order.clienteNombre,
                    "metodoPago" to metodoPago,
                    "referenciaPago" to order.referenciaPago,
                    "subtotal" to totals.subtotal,
                    "descuentoTotal" to order.descuento,
                    "descuentoPuntos" to 0.0,
                    "puntosGanados" to puntos,
                    "puntosCanjeados" to 0,
                    "igv" to totals.igv,
                    "total" to totals.total,
                    "montoRecibido" to totals.total,
                    "vuelto" to 0.0,
                    "pagoValidado" to true,
                    "origen" to "PEDIDO",
                    "estado" to "Completada",
                    "motivoAnulacion" to "",
                    "operacionUuid" to "deliv-${order.id}",
                    "cajaId" to (openShift?.id ?: ""),
                    "items" to saleItems.map { item ->
                        mapOf(
                            "productoId" to item.productoId,
                            "codigoProducto" to item.codigoProducto,
                            "nombre" to item.nombre,
                            "categoria" to item.categoria,
                            "colorSeleccionado" to item.colorSeleccionado,
                            "cantidad" to item.cantidad,
                            "precioOriginal" to item.precioOriginal,
                            "precioVenta" to item.precioVenta,
                            "descuentoLinea" to item.descuentoLinea,
                            "subtotal" to item.subtotal,
                        )
                    },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Consume reserve & decrement stock + variant stock
            order.items.forEach { line ->
                val prod = productsById[line.productoId] ?: return@forEach
                val newStock = (prod.stockActual - line.cantidad).coerceAtLeast(0)
                val newReserved = (prod.cantidadReservada - line.cantidadReservada).coerceAtLeast(0)
                val updatedVariants = BusinessLogic.adjustVariantsStock(prod.variantes, line.colorSeleccionado, -line.cantidad)
                val prodUpdate = mutableMapOf<String, Any>(
                    "stockActual" to newStock,
                    "cantidadReservada" to newReserved,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (prod.variantes.isNotEmpty() && line.colorSeleccionado.isNotBlank()) {
                    prodUpdate["variantes"] = updatedVariants.map { v ->
                        mapOf(
                            "nombre" to v.nombre,
                            "imagenUrl" to v.imagenUrl,
                            "stockActual" to v.stockActual,
                            "skuVariante" to v.skuVariante,
                        )
                    }
                }
                batch.update(
                    support.col(uid, "products").document(prod.id),
                    prodUpdate
                )
                batch.set(
                    support.col(uid, "kardex").document(),
                    mapOf(
                        "userId" to uid,
                        "productoId" to prod.id,
                        "codigoProducto" to prod.codigoProducto,
                        "nombreProducto" to prod.nombreProducto,
                        "tipoMovimiento" to "Venta",
                        "cantidad" to -line.cantidad,
                        "stockAnterior" to prod.stockActual,
                        "stockNuevo" to newStock,
                        "referenciaTipo" to "ENTREGA_PEDIDO",
                        "referenciaCodigo" to numeroVenta,
                        "motivo" to "Entrega ${order.codigoPedido} -> $numeroVenta",
                        "usuarioNombre" to actorName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (openShift != null) {
                val movType = if (metodoPago == "Efectivo") "VENTA_EFECTIVO" else "VENTA_YAPE"
                batch.set(
                    support.col(uid, "cashMovements").document(),
                    mapOf(
                        "userId" to uid,
                        "cajaId" to openShift.id,
                        "tipo" to movType,
                        "metodoPago" to metodoPago,
                        "monto" to totals.total,
                        "descripcion" to "Entrega ${order.codigoPedido} -> $numeroVenta",
                        "referenciaId" to saleRef.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val newCashExpected = if (metodoPago == "Efectivo") BusinessLogic.round2(openShift.saldoEsperado + totals.total) else openShift.saldoEsperado
                batch.update(
                    support.col(uid, "cashShifts").document(openShift.id),
                    mapOf(
                        "saldoEsperado" to newCashExpected,
                        "totalVentasEfectivo" to if (metodoPago == "Efectivo") BusinessLogic.round2(openShift.totalVentasEfectivo + totals.total) else openShift.totalVentasEfectivo,
                        "totalVentasYape" to if (metodoPago == "Yape") BusinessLogic.round2(openShift.totalVentasYape + totals.total) else openShift.totalVentasYape,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            val updatedHist = order.historial + OrderHistoryEntry(
                estadoAnterior = order.estado,
                estadoNuevo = "Entregado",
                comentario = "Entregado y facturado como $numeroVenta",
                fechaCambio = nowLima,
                usuarioNombre = actorName,
            )
            batch.update(
                support.col(uid, "orders").document(order.id),
                mapOf(
                    "estado" to "Entregado",
                    "estadoPago" to "Pagado",
                    "adelantoRecibido" to order.totalEstimado,
                    "saldoPendiente" to 0.0,
                    "pagoValidado" to true,
                    "ventaId" to saleRef.id,
                    "numeroVenta" to numeroVenta,
                    "historial" to updatedHist.map { h ->
                        mapOf(
                            "estadoAnterior" to h.estadoAnterior,
                            "estadoNuevo" to h.estadoNuevo,
                            "comentario" to h.comentario,
                            "fechaCambio" to h.fechaCambio,
                            "usuarioNombre" to h.usuarioNombre,
                        )
                    },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (customer != null && customer.id.isNotBlank()) {
                val newHistPts = customer.puntosAcumuladosHistorico + puntos
                batch.update(
                    support.col(uid, "customers").document(customer.id),
                    mapOf(
                        "puntosActuales" to (customer.puntosActuales + puntos),
                        "puntosAcumuladosHistorico" to newHistPts,
                        "nivelCliente" to BusinessLogic.computeLoyaltyLevel(newHistPts),
                        "comprasTotales" to BusinessLogic.round2(customer.comprasTotales + totals.total),
                        "cantidadCompras" to customer.cantidadCompras + 1,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            support.appendAuditToBatch(batch, uid, actorName, "ENTREGAR_PEDIDO", "pedidos", order.id, "${order.codigoPedido} -> $numeroVenta")
            batch.commit().await()

            Result.success(
                Sale(
                    id = saleRef.id,
                    userId = uid,
                    numeroVenta = numeroVenta,
                    clienteNombre = order.clienteNombre,
                    metodoPago = metodoPago,
                    subtotal = totals.subtotal,
                    igv = totals.igv,
                    total = totals.total,
                    puntosGanados = puntos,
                    origen = "PEDIDO",
                    estado = "Completada",
                    items = saleItems,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/orders/${order.id}/deliver")
            Result.failure(e)
        }
    }

    // =========================================================================
    // IDEMPOTENT STARTER SEEDING (10 CANONICAL CATEGORIES, SCHOOL LISTS, PROMOS)
    // =========================================================================
    suspend fun ensureInitialSeed(userEmail: String, userName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            val storeSnap = support.settingsDoc(uid, "store").get().await()
            if (storeSnap.exists()) {
                val existingAddress = storeSnap.getString("direccionTienda").orEmpty()
                if (existingAddress.isBlank() || existingAddress == CatalogDefaults.LEGACY_ADDRESS) {
                    support.settingsDoc(uid, "store").update(
                        mapOf(
                            "direccionTienda" to CatalogDefaults.OFFICIAL_ADDRESS,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                val bannersSnap = support.col(uid, "banners").limit(1).get().await()
                if (bannersSnap.isEmpty) {
                    val bannerBatch = db.batch()
                    BusinessLogic.buildPublicGuestBanners().forEach { b ->
                        bannerBatch.set(
                            support.col(uid, "banners").document(),
                            mapOf(
                                "userId" to uid,
                                "titulo" to b.titulo,
                                "subtitulo" to b.subtitulo,
                                "textoBoton" to b.textoBoton,
                                "imagenUrl" to b.imagenUrl,
                                "accionTipo" to b.accionTipo,
                                "accionDestino" to b.accionDestino,
                                "orden" to b.orden,
                                "activo" to b.activo,
                                "fechaInicio" to b.fechaInicio,
                                "fechaFin" to b.fechaFin,
                                "colorAcentoHex" to b.colorAcentoHex,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                    bannerBatch.commit().await()
                }
                return Result.success(Unit)
            }

            val batch = db.batch()
            // 1. Store config
            batch.set(
                support.settingsDoc(uid, "store"),
                mapOf(
                    "userId" to uid,
                    "nombreComercial" to "Librería y Bazar María José",
                    "nombreCorto" to "MARÍA JOSÉ APP",
                    "rucTienda" to "20601234567",
                    "direccionTienda" to CatalogDefaults.OFFICIAL_ADDRESS,
                    "telefonoTienda" to "987654321",
                    "whatsappTienda" to "51987654321",
                    "moneda" to "PEN",
                    "simboloMoneda" to "S/",
                    "tasaIgv" to 0.18,
                    "preciosIncluyenIgv" to true,
                    "puntosPorSol" to 0.1,
                    "solesPorPunto" to 0.20,
                    "yapeNumero" to "987654321",
                    "yapeTitular" to "María José Bazar",
                    "bannerActivo" to true,
                    "bannerTitulo" to "Campaña Escolar 2026 en Trujillo",
                    "bannerSubtitulo" to "Listas completas en 1 clic · Recojo en tienda o Delivery · Acumula puntos",
                    "bannerTextoBoton" to "Ver listas escolares",
                    "bannerFechaInicio" to "2025-01-01",
                    "bannerFechaFin" to "2027-12-31",
                    "deliveryActivo" to true,
                    "recojoActivo" to true,
                    "costoDelivery" to 6.0,
                    "requiereCajaAbierta" to true,
                    "politicaDevoluciones" to "Cambios y devoluciones dentro de 7 días con comprobante y producto en buen estado.",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // 2. Owner/Role profile — strict RBAC: only OWNER_ADMIN_EMAIL gets ADMINISTRADOR
            val isOwnerAdmin = userEmail.equals(CatalogDefaults.OWNER_ADMIN_EMAIL, ignoreCase = true)
            val role = if (isOwnerAdmin) "ADMINISTRADOR" else "CLIENTE"
            batch.set(
                support.settingsDoc(uid, "profile"),
                mapOf(
                    "userId" to uid,
                    "nombreCliente" to userName.ifBlank { if (isOwnerAdmin) "María José Admin" else "Cliente María José" },
                    "tipoDocumento" to "DNI",
                    "numeroDocumento" to "",
                    "telefono" to "987654321",
                    "correo" to userEmail,
                    "ciudad" to CatalogDefaults.DEFAULT_CITY,
                    "rolAsignado" to role,
                    "previewRole" to role,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                support.settingsDoc(uid, "users"),
                mapOf(
                    "userId" to uid,
                    "users" to listOf(
                        mapOf(
                            "correo" to CatalogDefaults.OWNER_ADMIN_EMAIL,
                            "nombre" to "Administrador Principal",
                            "rol" to "ADMINISTRADOR",
                            "estado" to "Activo",
                        ),
                        mapOf(
                            "correo" to userEmail.ifBlank { "trabajador@mariajose.pe" },
                            "nombre" to userName.ifBlank { "Usuario María José" },
                            "rol" to role,
                            "estado" to "Activo",
                        ),
                    ),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            BusinessLogic.buildPublicGuestBanners().forEach { b ->
                batch.set(
                    support.col(uid, "banners").document(),
                    mapOf(
                        "userId" to uid,
                        "titulo" to b.titulo,
                        "subtitulo" to b.subtitulo,
                        "textoBoton" to b.textoBoton,
                        "imagenUrl" to b.imagenUrl,
                        "accionTipo" to b.accionTipo,
                        "accionDestino" to b.accionDestino,
                        "orden" to b.orden,
                        "activo" to b.activo,
                        "fechaInicio" to b.fechaInicio,
                        "fechaFin" to b.fechaFin,
                        "colorAcentoHex" to b.colorAcentoHex,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // 3. 10 canonical categories + popular brands
            CatalogDefaults.canonicalCategories.forEach { cat ->
                batch.set(
                    support.col(uid, "taxonomies").document(),
                    mapOf(
                        "userId" to uid,
                        "tipo" to "Categoria",
                        "nombre" to cat,
                        "parentNombre" to "",
                        "descripcion" to "Categoría canónica $cat",
                        "estado" to "Activo",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            listOf("Faber-Castell", "Pilot", "Artesco", "Standford", "Alpha", "Crayola").forEach { brand ->
                batch.set(
                    support.col(uid, "taxonomies").document(),
                    mapOf(
                        "userId" to uid,
                        "tipo" to "Marca",
                        "nombre" to brand,
                        "parentNombre" to "",
                        "descripcion" to "Marca comercial",
                        "estado" to "Activo",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // 4. Starter stationery products (matching PDF Cap. 5.2 catalog)
            val prodSeeds = listOf(
                mapOf("sku" to "LAPI-0001", "bar" to "7750001001", "name" to "Lapicero Pilot Frixion Borrable 0.7", "cat" to "Lapiceros", "sub" to "Borrables", "brand" to "Pilot", "colors" to listOf("Negro", "Azul", "Rojo"), "pv" to 8.50, "pc" to 5.20, "st" to 24, "min" to 6, "dest" to true),
                mapOf("sku" to "CUAD-0001", "bar" to "7750002001", "name" to "Cuaderno A4 Standford Cuadriculado 100h", "cat" to "Cuadernos", "sub" to "Empastados", "brand" to "Standford", "colors" to listOf("Morado", "Rosa", "Celeste"), "pv" to 13.50, "pc" to 8.50, "st" to 30, "min" to 8, "dest" to true),
                mapOf("sku" to "COLO-0001", "bar" to "7750003001", "name" to "Colores Faber-Castell Eco x12 Largos", "cat" to "Colores", "sub" to "Escolares", "brand" to "Faber-Castell", "colors" to listOf("Estándar"), "pv" to 16.90, "pc" to 11.00, "st" to 18, "min" to 5, "dest" to true),
                mapOf("sku" to "ARTE-0001", "bar" to "7750004001", "name" to "Plumones Dual Brush Artesco x12", "cat" to "Arte", "sub" to "Lettering", "brand" to "Artesco", "colors" to listOf("Pastel", "Clásico"), "pv" to 28.00, "pc" to 18.50, "st" to 4, "min" to 5, "dest" to true),
                mapOf("sku" to "UTIL-0001", "bar" to "7750005001", "name" to "Resaltadores Pastel x4 Faber-Castell", "cat" to "Útiles", "sub" to "Resaltadores", "brand" to "Faber-Castell", "colors" to listOf("Lavanda", "Rosa", "Menta"), "pv" to 14.50, "pc" to 9.20, "st" to 3, "min" to 5, "dest" to true),
                mapOf("sku" to "ARTE-0002", "bar" to "7750006001", "name" to "Témpera Artesco Rosado Pastel 250ml", "cat" to "Arte", "sub" to "Pinturas", "brand" to "Artesco", "colors" to listOf("Rosado"), "pv" to 9.80, "pc" to 6.10, "st" to 0, "min" to 4, "dest" to false),
                mapOf("sku" to "OFIC-0001", "bar" to "7750007001", "name" to "Tinta Pizarra Pilot WBS V-Board Negro", "cat" to "Oficina", "sub" to "Plumones Pizarra", "brand" to "Pilot", "colors" to listOf("Negro", "Azul"), "pv" to 6.50, "pc" to 3.90, "st" to 22, "min" to 6, "dest" to false),
                mapOf("sku" to "BAZA-0001", "bar" to "7750008001", "name" to "Cartuchera Escolar Doble Cierre Pastel", "cat" to "Bazar", "sub" to "Cartucheras", "brand" to "Alpha", "colors" to listOf("Lila", "Rosa", "Turquesa"), "pv" to 23.50, "pc" to 14.00, "st" to 12, "min" to 4, "dest" to true),
            )
            val createdProdIds = mutableListOf<Triple<String, String, String>>()
            prodSeeds.forEach { p ->
                val pRef = support.col(uid, "products").document()
                val name = p["name"] as String
                val sku = p["sku"] as String
                @Suppress("UNCHECKED_CAST")
                batch.set(
                    pRef,
                    mapOf(
                        "userId" to uid,
                        "codigoProducto" to sku,
                        "codigoBarras" to (p["bar"] as String),
                        "nombreProducto" to name,
                        "nombreNormalizado" to BusinessLogic.normalizeProductName(name),
                        "categoria" to (p["cat"] as String),
                        "subcategoria" to (p["sub"] as String),
                        "marca" to (p["brand"] as String),
                        "presentacion" to "Unidad",
                        "coloresDisponibles" to (p["colors"] as List<String>),
                        "precioVenta" to (p["pv"] as Double),
                        "precioCompraReferencia" to (p["pc"] as Double),
                        "stockActual" to (p["st"] as Int),
                        "stockMinimo" to (p["min"] as Int),
                        "cantidadReservada" to 0,
                        "estante" to "A1",
                        "nivel" to "2",
                        "posicion" to "1",
                        "imagenUrl" to "",
                        "requiereCompletarPrecio" to false,
                        "destacado" to (p["dest"] as Boolean),
                        "estado" to "Activo",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                createdProdIds.add(Triple(pRef.id, sku, name))
            }

            // 5. Verified SUNAT supplier Tai Loy
            batch.set(
                support.col(uid, "suppliers").document(),
                mapOf(
                    "userId" to uid,
                    "ruc" to "20100047218",
                    "razonSocial" to "TAI LOY S.A.",
                    "nombreComercial" to "Tai Loy Mayorista",
                    "rubro" to "Librería y Útiles",
                    "estadoSunat" to "ACTIVO",
                    "condicionSunat" to "HABIDO",
                    "estadoVerificacion" to "Verificado en SUNAT",
                    "direccionFiscal" to "Av. Nicolás Arriola 2250, Lima",
                    "telefono" to "016193000",
                    "correo" to "ventas@tailoy.com.pe",
                    "estado" to "Activo",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // 6. Active Promo + Starter School List
            batch.set(
                support.col(uid, "promotions").document(),
                mapOf(
                    "userId" to uid,
                    "nombrePromocion" to "Campaña Escolar 10% OFF Cuadernos",
                    "tipoDescuento" to "Porcentaje",
                    "valorDescuento" to 10.0,
                    "cantidadMinima" to 2,
                    "aplicaA" to "Categoria",
                    "categoria" to "Cuadernos",
                    "productoId" to "",
                    "productoNombre" to "",
                    "soloFrecuentes" to false,
                    "fechaInicio" to "2025-01-01",
                    "fechaFin" to "2027-12-31",
                    "estado" to "Activa",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.set(
                support.col(uid, "schoolLists").document(),
                mapOf(
                    "userId" to uid,
                    "colegioNombre" to "I.E. Santa Rosa de Lima",
                    "gradoNombre" to "3° Grado",
                    "nivel" to "Primaria",
                    "anioEscolar" to 2026,
                    "estado" to "Activa",
                    "items" to listOf(
                        mapOf("productoId" to createdProdIds[1].first, "codigoProducto" to createdProdIds[1].second, "nombreProducto" to createdProdIds[1].third, "cantidadRequerida" to 4, "observacion" to "Cuadriculados"),
                        mapOf("productoId" to createdProdIds[2].first, "codigoProducto" to createdProdIds[2].second, "nombreProducto" to createdProdIds[2].third, "cantidadRequerida" to 1, "observacion" to "Caja x12"),
                        mapOf("productoId" to createdProdIds[4].first, "codigoProducto" to createdProdIds[4].second, "nombreProducto" to createdProdIds[4].third, "cantidadRequerida" to 1, "observacion" to "Set pastel"),
                    ),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.set(
                support.col(uid, "customers").document(),
                mapOf(
                    "userId" to uid,
                    "nombreCliente" to "María Fernanda Paredes",
                    "tipoDocumento" to "DNI",
                    "numeroDocumento" to "72458910",
                    "telefono" to "984112233",
                    "correo" to "mafe.paredes@correo.pe",
                    "ciudad" to CatalogDefaults.DEFAULT_CITY,
                    "puntosActuales" to 45,
                    "puntosAcumuladosHistorico" to 110,
                    "nivelCliente" to "VIP",
                    "comprasTotales" to 1100.0,
                    "cantidadCompras" to 12,
                    "esClienteFrecuente" to true,
                    "estado" to "Activo",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/seed")
            Result.failure(e)
        }
    }
}
