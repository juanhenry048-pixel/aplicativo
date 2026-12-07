package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class ProductVariant(
    val nombre: String = "",
    val imagenUrl: String = "",
    val stockActual: Int = 0,
    val skuVariante: String = "",
    val codigoBarras: String = "",
    val precioVenta: Double = 0.0,
    val tallaModelo: String = "",
    val estado: String = "Activo",
)

@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val codigoProducto: String = "",
    val codigoBarras: String = "",
    val codigoQr: String = "",
    val nombreProducto: String = "",
    val nombreNormalizado: String = "",
    val descripcion: String = "",
    val caracteristicas: String = "",
    val categoria: String = "Útiles",
    val subcategoria: String = "",
    val marca: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val presentacion: String = "Unidad",
    val unidadMedida: String = "Unidad",
    val tallaModelo: String = "",
    val coloresDisponibles: List<String> = emptyList(),
    val variantes: List<ProductVariant> = emptyList(),
    val galeriaUrls: List<String> = emptyList(),
    val precioVenta: Double = 0.0,
    val precioAnterior: Double = 0.0,
    val precioCompraReferencia: Double = 0.0,
    val igvAplicable: Boolean = true,
    val stockMinimo: Int = 5,
    val stockActual: Int = 0,
    val cantidadReservada: Int = 0,
    val estante: String = "",
    val nivel: String = "",
    val posicion: String = "",
    val imagenUrl: String = "",
    val pendienteImagen: Boolean = false,
    val requiereCompletarPrecio: Boolean = false,
    val destacado: Boolean = false,
    val estado: String = "Activo",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val stockDisponible: Int
        get() = (stockActual - cantidadReservada).coerceAtLeast(0)

    val resolvedPrimaryImage: String
        get() = imagenUrl.ifBlank {
            variantes.firstOrNull { it.estado != "Inactivo" && it.imagenUrl.isNotBlank() }?.imagenUrl
                ?: galeriaUrls.firstOrNull { it.isNotBlank() }.orEmpty()
        }

    val allImages: List<String>
        get() = (listOf(imagenUrl) + galeriaUrls + variantes.filter { it.estado != "Inactivo" }.map { it.imagenUrl })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val effectiveActiveVariants: List<ProductVariant>
        get() = variantes.filter { it.estado != "Inactivo" && it.nombre.isNotBlank() }

    val effectiveColors: List<String>
        get() {
            val inactiveNames = variantes
                .filter { it.estado == "Inactivo" }
                .map { it.nombre.trim().lowercase() }
                .toSet()
            return (coloresDisponibles + effectiveActiveVariants.map { it.nombre })
                .map { it.trim() }
                .filter { it.isNotBlank() && it.lowercase() !in inactiveNames }
                .distinct()
        }

    val hasDiscountBadge: Boolean
        get() = precioAnterior > precioVenta && precioVenta > 0.0

    val isCommerciallySellable: Boolean
        get() = estado == "Activo" && (precioVenta > 0.0 || effectiveActiveVariants.any { it.precioVenta > 0.0 })

    fun imageForColor(color: String?): String {
        val clean = color?.trim().orEmpty()
        if (clean.isNotBlank()) {
            val match = variantes.firstOrNull {
                it.nombre.equals(clean, ignoreCase = true) && it.imagenUrl.isNotBlank()
            }
            if (match != null) return match.imagenUrl
        }
        return resolvedPrimaryImage
    }

    fun variantPriceForColor(color: String?): Double {
        val clean = color?.trim().orEmpty()
        if (clean.isNotBlank()) {
            val matched = variantes.firstOrNull { it.nombre.equals(clean, ignoreCase = true) }
            if (matched != null && matched.precioVenta > 0.0) {
                return matched.precioVenta
            }
        }
        return precioVenta
    }

    fun variantStockForColor(color: String?): Int {
        val clean = color?.trim().orEmpty()
        if (clean.isNotBlank() && variantes.isNotEmpty()) {
            val matched = variantes.firstOrNull { it.nombre.equals(clean, ignoreCase = true) }
            if (matched != null) {
                if (matched.estado == "Inactivo") return 0
                val anyVariantHasStock = variantes.any { it.stockActual > 0 }
                return if (anyVariantHasStock) {
                    matched.stockActual.coerceAtLeast(0).coerceAtMost(stockDisponible)
                } else {
                    stockDisponible
                }
            }
        }
        return stockDisponible
    }

    fun variantMatchingCode(code: String): ProductVariant? {
        val clean = code.trim()
        if (clean.isBlank()) return null
        return variantes.firstOrNull { v ->
            (v.codigoBarras.isNotBlank() && v.codigoBarras.equals(clean, ignoreCase = true)) ||
                (v.skuVariante.isNotBlank() && v.skuVariante.equals(clean, ignoreCase = true))
        }
    }

    fun matchesCode(code: String): Boolean {
        val clean = code.trim()
        if (clean.isBlank()) return false
        return codigoBarras.equals(clean, ignoreCase = true) ||
            codigoProducto.equals(clean, ignoreCase = true) ||
            (codigoQr.isNotBlank() && codigoQr.equals(clean, ignoreCase = true)) ||
            variantMatchingCode(clean) != null
    }

    val estadoDisponibilidad: String
        get() = when {
            stockDisponible <= 0 -> "Agotado"
            stockDisponible <= 5 -> "Últimas unidades"
            else -> "Disponible"
        }

    val ubicacionTexto: String
        get() = listOfNotNull(
            estante.takeIf { it.isNotBlank() }?.let { "Est.$it" },
            nivel.takeIf { it.isNotBlank() }?.let { "Niv.$it" },
            posicion.takeIf { it.isNotBlank() }?.let { "Pos.$it" },
        ).joinToString(" · ").ifEmpty { "Sin asignar" }
}

@IgnoreExtraProperties
data class SaleLineItem(
    val productoId: String = "",
    val codigoProducto: String = "",
    val nombre: String = "",
    val categoria: String = "",
    val colorSeleccionado: String = "",
    val cantidad: Int = 1,
    val precioOriginal: Double = 0.0,
    val precioVenta: Double = 0.0,
    val descuentoLinea: Double = 0.0,
    val promocionId: String = "",
    val promocionNombre: String = "",
    val subtotal: Double = 0.0,
)

@IgnoreExtraProperties
data class Sale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val numeroVenta: String = "",
    val clienteId: String = "",
    val clienteNombre: String = "Cliente Mostrador",
    val metodoPago: String = "Efectivo",
    val referenciaPago: String = "",
    val subtotal: Double = 0.0,
    val descuentoTotal: Double = 0.0,
    val descuentoPuntos: Double = 0.0,
    val puntosGanados: Int = 0,
    val puntosCanjeados: Int = 0,
    val igv: Double = 0.0,
    val total: Double = 0.0,
    val montoRecibido: Double = 0.0,
    val vuelto: Double = 0.0,
    val pagoValidado: Boolean = true,
    val origen: String = "POS",
    val estado: String = "Completada",
    val motivoAnulacion: String = "",
    val operacionUuid: String = "",
    val cajaId: String = "",
    val items: List<SaleLineItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class KardexMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productoId: String = "",
    val codigoProducto: String = "",
    val nombreProducto: String = "",
    val tipoMovimiento: String = "Ingreso",
    val cantidad: Int = 0,
    val stockAnterior: Int = 0,
    val stockNuevo: Int = 0,
    val referenciaTipo: String = "",
    val referenciaCodigo: String = "",
    val motivo: String = "",
    val usuarioNombre: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val codigoProveedor: String = "",
    val ruc: String = "",
    val razonSocial: String = "",
    val nombreComercial: String = "",
    val nombreContacto: String = "",
    val rubro: String = "Librería y Útiles",
    val productosSuministrados: String = "",
    val estadoSunat: String = "PENDIENTE",
    val condicionSunat: String = "PENDIENTE",
    val estadoVerificacion: String = "Pendiente de validación",
    val direccionFiscal: String = "",
    val distrito: String = "",
    val provincia: String = "",
    val departamento: String = "",
    val telefono: String = "",
    val whatsapp: String = "",
    val correo: String = "",
    val paginaWeb: String = "",
    val condicionesPago: String = "Contado",
    val observaciones: String = "",
    val estado: String = "Activo",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val puedeEmitirOc: Boolean
        get() = estadoSunat == "ACTIVO" && condicionSunat == "HABIDO" && estado == "Activo"

    val displayName: String
        get() = nombreComercial.ifBlank { razonSocial }

    val ubicacionCompleta: String
        get() = listOf(distrito, provincia, departamento)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" / ")
}

@IgnoreExtraProperties
data class PurchaseOrderLineItem(
    val productoId: String = "",
    val codigoProducto: String = "",
    val nombreProducto: String = "",
    val cantidadSolicitada: Int = 1,
    val cantidadRecibida: Int = 0,
    val precioCompraEstimado: Double = 0.0,
    val subtotal: Double = 0.0,
)

@IgnoreExtraProperties
data class PurchaseOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val numeroOrden: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val fechaEsperada: String = "",
    val totalEstimado: Double = 0.0,
    val observaciones: String = "",
    val estado: String = "Pendiente",
    val items: List<PurchaseOrderLineItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class GoodsReceiptLineItem(
    val productoId: String = "",
    val codigoProducto: String = "",
    val nombreProducto: String = "",
    val varianteNombre: String = "",
    val cantidad: Int = 1,
    val precioCompra: Double = 0.0,
    val subtotal: Double = 0.0,
)

@IgnoreExtraProperties
data class GoodsReceipt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val numeroIngreso: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val ordenCompraId: String = "",
    val numeroOrden: String = "",
    val modo: String = "Directo",
    val fechaIngreso: String = "",
    val observacion: String = "",
    val totalIngreso: Double = 0.0,
    val items: List<GoodsReceiptLineItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class OrderLineItem(
    val productoId: String = "",
    val codigoProducto: String = "",
    val nombre: String = "",
    val colorSeleccionado: String = "",
    val cantidad: Int = 1,
    val precioReferencia: Double = 0.0,
    val subtotal: Double = 0.0,
    val observaciones: String = "",
    val disponibleAlRegistrar: Boolean = true,
    val estadoAbastecimiento: String = "Disponible",
    val cantidadReservada: Int = 0,
)

@IgnoreExtraProperties
data class OrderHistoryEntry(
    val estadoAnterior: String = "",
    val estadoNuevo: String = "",
    val comentario: String = "",
    val fechaCambio: String = "",
    val usuarioNombre: String = "",
)

@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val codigoPedido: String = "",
    val clienteId: String = "",
    val clienteNombre: String = "",
    val telefonoContacto: String = "",
    val fechaEntrega: String = "",
    val horaEntrega: String = "",
    val subtotal: Double = 0.0,
    val descuento: Double = 0.0,
    val igv: Double = 0.0,
    val costoEnvio: Double = 0.0,
    val totalEstimado: Double = 0.0,
    val adelantoRecibido: Double = 0.0,
    val saldoPendiente: Double = 0.0,
    val estadoPago: String = "Pendiente",
    val metodoPago: String = "Efectivo",
    val pagoValidado: Boolean = false,
    val referenciaPago: String = "",
    val estado: String = "Pendiente",
    val tipoPedido: String = "Web",
    val modalidadEntrega: String = "Recojo",
    val direccionEntregaTexto: String = "",
    val ventaId: String = "",
    val numeroVenta: String = "",
    val motivoCancelacion: String = "",
    val operacionUuid: String = "",
    val items: List<OrderLineItem> = emptyList(),
    val historial: List<OrderHistoryEntry> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class CashShift(
    @DocumentId val id: String = "",
    val userId: String = "",
    val estado: String = "Abierta",
    val saldoInicial: Double = 0.0,
    val saldoEsperado: Double = 0.0,
    val dineroContado: Double = 0.0,
    val diferencia: Double = 0.0,
    val totalVentasEfectivo: Double = 0.0,
    val totalVentasYape: Double = 0.0,
    val observacion: String = "",
    val usuarioApertura: String = "",
    val usuarioCierre: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class CashMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cajaId: String = "",
    val tipo: String = "INGRESO_ADICIONAL",
    val metodoPago: String = "Efectivo",
    val monto: Double = 0.0,
    val descripcion: String = "",
    val referenciaId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class ReturnLineItem(
    val productoId: String = "",
    val nombreProducto: String = "",
    val cantidad: Int = 1,
    val precioUnitario: Double = 0.0,
    val subtotal: Double = 0.0,
    val condicionProducto: String = "Bueno",
    val productoCambioId: String = "",
    val productoCambioNombre: String = "",
    val cantidadCambio: Int = 0,
)

@IgnoreExtraProperties
data class ReturnRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val numeroDevolucion: String = "",
    val ventaId: String = "",
    val numeroVenta: String = "",
    val tipoOperacion: String = "Devolucion",
    val motivo: String = "",
    val observaciones: String = "",
    val totalDevuelto: Double = 0.0,
    val reembolsoCaja: Boolean = false,
    val cajaId: String = "",
    val items: List<ReturnLineItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val categoriaGasto: String = "Servicios",
    val descripcion: String = "",
    val importe: Double = 0.0,
    val metodoPago: String = "Efectivo",
    val pagadoDesdeCaja: Boolean = true,
    val cajaId: String = "",
    val numeroComprobante: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nombreCliente: String = "",
    val tipoDocumento: String = "DNI",
    val numeroDocumento: String = "",
    val telefono: String = "",
    val correo: String = "",
    val ciudad: String = "Trujillo",
    val puntosActuales: Int = 0,
    val puntosAcumuladosHistorico: Int = 0,
    val nivelCliente: String = "Nuevo",
    val comprasTotales: Double = 0.0,
    val cantidadCompras: Int = 0,
    val esClienteFrecuente: Boolean = false,
    val estado: String = "Activo",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Promotion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nombrePromocion: String = "",
    val tipoDescuento: String = "Porcentaje",
    val valorDescuento: Double = 0.0,
    val cantidadMinima: Int = 1,
    val aplicaA: String = "General",
    val categoria: String = "",
    val productoId: String = "",
    val productoNombre: String = "",
    val soloFrecuentes: Boolean = false,
    val fechaInicio: String = "",
    val fechaFin: String = "",
    val estado: String = "Activa",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class SchoolListItem(
    val productoId: String = "",
    val codigoProducto: String = "",
    val nombreProducto: String = "",
    val cantidadRequerida: Int = 1,
    val observacion: String = "",
)

@IgnoreExtraProperties
data class SchoolList(
    @DocumentId val id: String = "",
    val userId: String = "",
    val colegioNombre: String = "",
    val gradoNombre: String = "",
    val nivel: String = "Primaria",
    val anioEscolar: Int = 2026,
    val estado: String = "Activa",
    val items: List<SchoolListItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
