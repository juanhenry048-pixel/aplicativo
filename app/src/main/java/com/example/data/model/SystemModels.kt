package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppRole(val label: String) {
    ADMINISTRADOR("ADMINISTRADOR"),
    TRABAJADOR("TRABAJADOR"),
    CLIENTE("CLIENTE");

    companion object {
        fun fromRaw(raw: String?): AppRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CLIENTE
    }
}

enum class AppShellMode { ADMIN_PANEL, CLIENT_STOREFRONT }

enum class ClientTab(val route: String, val label: String) {
    INICIO("inicio", "Inicio"),
    CATALOGO("catalogo", "Catálogo"),
    CATEGORIAS("categorias", "Categorías"),
    OFERTAS("ofertas", "Ofertas"),
    LISTAS("listas", "Listas"),
    DETALLE("detalle", "Detalle"),
    CARRITO("carrito", "Carrito"),
    PAGO("pago", "Pago"),
    CONFIRMACION("confirmacion", "Confirmación"),
    PEDIDOS("pedidos", "Pedidos"),
    FAVORITOS("favoritos", "Favoritos"),
    DIRECCIONES("direcciones", "Direcciones"),
    PUNTOS("puntos", "Puntos"),
    NOTIFICACIONES("notificaciones", "Notificaciones"),
    PERFIL("perfil", "Perfil"),
    MAS_OPCIONES("mas-opciones", "Más"),
}

enum class AdminGroup(val title: String) {
    OPERACION_DIARIA("Operación Diaria"),
    CONTROL_FINANZAS("Control y Finanzas"),
    COMERCIAL("Comercial"),
    ADMINISTRACION("Administración"),
}

enum class AdminModule(
    val route: String,
    val title: String,
    val group: AdminGroup,
    val adminOnly: Boolean = false,
) {
    DASHBOARD("dashboard", "Inicio", AdminGroup.OPERACION_DIARIA),
    VENTAS("ventas", "Ventas / POS", AdminGroup.OPERACION_DIARIA),
    INVENTARIO("inventario", "Inventario", AdminGroup.OPERACION_DIARIA),
    INGRESOS("ingresos", "Ingreso Mercadería", AdminGroup.OPERACION_DIARIA),
    PEDIDOS("pedidos", "Pedidos Encargo", AdminGroup.OPERACION_DIARIA),
    CAJA("caja", "Control de Caja", AdminGroup.CONTROL_FINANZAS),
    DEVOLUCIONES("devoluciones", "Devoluciones y Cambios", AdminGroup.CONTROL_FINANZAS),
    GASTOS("gastos", "Gastos", AdminGroup.CONTROL_FINANZAS, adminOnly = true),
    REPORTES("reportes", "Reportes y 15 Excel", AdminGroup.CONTROL_FINANZAS, adminOnly = true),
    PROVEEDORES("proveedores", "Proveedores y O.C.", AdminGroup.COMERCIAL, adminOnly = false),
    CLIENTES("clientes", "Clientes y Puntos", AdminGroup.COMERCIAL, adminOnly = true),
    PROMOCIONES("promociones", "Promociones", AdminGroup.COMERCIAL, adminOnly = true),
    BANNERS("banners", "Banners Inicio", AdminGroup.COMERCIAL, adminOnly = true),
    LISTAS_ESCOLARES("listas-escolares", "Listas Escolares", AdminGroup.COMERCIAL, adminOnly = true),
    CATEGORIAS_MARCAS("catalogos", "Categorías y Marcas", AdminGroup.COMERCIAL, adminOnly = true),
    AUDITORIA("auditoria", "Auditoría", AdminGroup.ADMINISTRACION, adminOnly = true),
    USUARIOS("usuarios", "Usuarios y Roles", AdminGroup.ADMINISTRACION, adminOnly = true),
    CONFIGURACION("configuracion", "Configuración", AdminGroup.ADMINISTRACION, adminOnly = true),
    BACKUPS("backups", "Backups SHA-256", AdminGroup.ADMINISTRACION, adminOnly = true),
    ACERCA("acerca", "Acerca de", AdminGroup.ADMINISTRACION),
}

@IgnoreExtraProperties
data class WorkerPermissions(
    val canSellPos: Boolean = true,
    val canManageOrders: Boolean = true,
    val canViewCatalogPricesStock: Boolean = true,
    val canScanProducts: Boolean = true,
    val canRegisterGoodsReceipt: Boolean = false,
    val canCreateProducts: Boolean = false,
    val canEditProducts: Boolean = false,
    val canAdjustStock: Boolean = false,
    val canManageCash: Boolean = false,
    val canProcessReturns: Boolean = false,
    val canManageSuppliers: Boolean = false,
) {
    companion object {
        fun defaultWorker(): WorkerPermissions = WorkerPermissions()

        fun fullAdmin(): WorkerPermissions = WorkerPermissions(
            canSellPos = true,
            canManageOrders = true,
            canViewCatalogPricesStock = true,
            canScanProducts = true,
            canRegisterGoodsReceipt = true,
            canCreateProducts = true,
            canEditProducts = true,
            canAdjustStock = true,
            canManageCash = true,
            canProcessReturns = true,
            canManageSuppliers = true,
        )

        fun none(): WorkerPermissions = WorkerPermissions(
            canSellPos = false,
            canManageOrders = false,
            canViewCatalogPricesStock = false,
            canScanProducts = false,
            canRegisterGoodsReceipt = false,
            canCreateProducts = false,
            canEditProducts = false,
            canAdjustStock = false,
            canManageCash = false,
            canProcessReturns = false,
            canManageSuppliers = false,
        )
    }
}

@IgnoreExtraProperties
data class TaxonomyItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tipo: String = "Categoria",
    val nombre: String = "",
    val parentNombre: String = "",
    val descripcion: String = "",
    val estado: String = "Activo",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class ClientAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val alias: String = "",
    val direccion: String = "",
    val referencia: String = "",
    val ciudad: String = CatalogDefaults.DEFAULT_CITY,
    val tipoDireccion: String = "Casa",
    val esPrincipal: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val codigoTicket: String = "",
    val motivo: String = "",
    val detalle: String = "",
    val telefonoContacto: String = "",
    val correoContacto: String = "",
    val estado: String = "Abierto",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val titulo: String = "",
    val mensaje: String = "",
    val tipo: String = "SISTEMA",
    val leida: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val usuarioNombre: String = "",
    val accion: String = "",
    val entidadAfectada: String = "",
    val registroId: String = "",
    val detalle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class BannerItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val titulo: String = "",
    val subtitulo: String = "",
    val textoBoton: String = "Explorar",
    val imagenUrl: String = "",
    val accionTipo: String = "Tab",
    val accionDestino: String = "CATALOGO",
    val orden: Int = 1,
    val activo: Boolean = true,
    val fechaInicio: String = "2025-01-01",
    val fechaFin: String = "2027-12-31",
    val colorAcentoHex: String = "#701880",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class StoreConfig(
    val userId: String = "",
    val nombreComercial: String = "Librería y Bazar María José",
    val nombreCorto: String = "MARÍA JOSÉ APP",
    val rucTienda: String = "20601234567",
    val direccionTienda: String = CatalogDefaults.OFFICIAL_ADDRESS,
    val telefonoTienda: String = "987654321",
    val whatsappTienda: String = "51987654321",
    val moneda: String = "PEN",
    val simboloMoneda: String = "S/",
    val tasaIgv: Double = 0.18,
    val preciosIncluyenIgv: Boolean = true,
    val puntosPorSol: Double = 0.1,
    val solesPorPunto: Double = 0.20,
    val yapeNumero: String = "987654321",
    val yapeTitular: String = "María José Bazar",
    val bannerActivo: Boolean = true,
    val bannerTitulo: String = "Campaña Escolar 2026",
    val bannerSubtitulo: String = "Listas completas en 1 clic · Recojo en tienda o Delivery · Acumula puntos",
    val bannerTextoBoton: String = "Ver listas escolares",
    val bannerFechaInicio: String = "2025-01-01",
    val bannerFechaFin: String = "2027-12-31",
    val deliveryActivo: Boolean = true,
    val recojoActivo: Boolean = true,
    val costoDelivery: Double = 6.0,
    val requiereCajaAbierta: Boolean = true,
    val politicaDevoluciones: String = "Cambios y devoluciones dentro de 7 días con ticket en buen estado.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class CartItem(
    val productoId: String = "",
    val codigoProducto: String = "",
    val nombreProducto: String = "",
    val categoria: String = "",
    val colorSeleccionado: String = "",
    val precioVenta: Double = 0.0,
    val cantidad: Int = 1,
)

@IgnoreExtraProperties
data class ClientPreferences(
    val userId: String = "",
    val apariencia: String = "Claro",
    val tamanoTexto: String = "Normal",
    val mejorarLegibilidad: Boolean = false,
    val vistaCompacta: Boolean = false,
    val respetarPreferenciasDispositivo: Boolean = false,
    val notifPedidos: Boolean = true,
    val notifOfertas: Boolean = true,
    val notifStock: Boolean = true,
    val notifPuntos: Boolean = true,
    val notifSoporte: Boolean = true,
    val aceptaComunicaciones: Boolean = true,
    val solicitudEliminacionPendiente: Boolean = false,
    val solicitudEliminacionMotivo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class ClientProfile(
    val userId: String = "",
    val nombreCliente: String = "María José",
    val tipoDocumento: String = "DNI",
    val numeroDocumento: String = "",
    val telefono: String = "",
    val correo: String = "",
    val ciudad: String = CatalogDefaults.DEFAULT_CITY,
    val rolAsignado: String = "CLIENTE",
    val previewRole: String = "CLIENTE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class LoyaltyHistoryEntry(
    val tipoMovimiento: String = "Ganancia",
    val puntos: Int = 0,
    val descripcion: String = "",
    val referencia: String = "",
    val fechaLima: String = "",
)

@IgnoreExtraProperties
data class StaffUserEntry(
    val correo: String = "",
    val nombre: String = "",
    val rol: String = "TRABAJADOR",
    val estado: String = "Activo",
)

@IgnoreExtraProperties
data class CatalogImportEntry(
    val nombreArchivo: String = "",
    val fuente: String = "Tai Loy / Excel",
    val filasTotales: Int = 0,
    val creados: Int = 0,
    val actualizados: Int = 0,
    val errores: Int = 0,
    val fechaLima: String = "",
)

@IgnoreExtraProperties
data class BackupMetaEntry(
    val nombreArchivo: String = "",
    val fechaGeneracion: String = "",
    val tamanoBytes: Long = 0L,
    val hashSha256: String = "",
    val estado: String = "Generado",
)

@IgnoreExtraProperties
data class SequencesDoc(
    val userId: String = "",
    val ventas: Int = 0,
    val pedidos: Int = 0,
    val ingresos: Int = 0,
    val ordenesCompra: Int = 0,
    val devoluciones: Int = 0,
    val soporte: Int = 0,
    val proveedores: Int = 0,
    val productosPorCategoria: Map<String, Int> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

object CatalogDefaults {
    const val OWNER_ADMIN_EMAIL = "juanhenry048@gmail.com"
    const val APP_VERSION = "2.0.0-PLUS"
    const val DEFAULT_CITY = "Trujillo"
    const val LEGACY_ADDRESS = "Av. Principal 245, Lima"
    const val OFFICIAL_ADDRESS =
        "Av. Víctor Raúl Haya de la Torre, interior 146, distrito de Víctor Larco Herrera, Trujillo, La Libertad, Perú."

    val canonicalCategories: List<String> = listOf(
        "Útiles",
        "Cuadernos",
        "Lapiceros",
        "Colores",
        "Arte",
        "Oficina",
        "Mochilas",
        "Bazar",
        "Cómputo",
        "Otros",
    )

    val categorySkuPrefixes: Map<String, String> = mapOf(
        "Útiles" to "UTIL",
        "Cuadernos" to "CUAD",
        "Lapiceros" to "LAPI",
        "Colores" to "COLO",
        "Arte" to "ARTE",
        "Oficina" to "OFIC",
        "Mochilas" to "MOCH",
        "Bazar" to "BAZA",
        "Cómputo" to "COMP",
        "Otros" to "OTRO",
    )

    val unitMeasures = listOf("Unidad", "Caja", "Paquete", "Docena", "Blíster", "Set", "Resma", "Bolsa")

    val paymentTerms = listOf("Contado", "Crédito 15 días", "Crédito 30 días", "Crédito 45 días", "Transferencia", "Yape / Plin")

    val paymentMethods = listOf("Efectivo", "Yape")

    val supplierRubros = listOf(
        "Librería y Útiles",
        "Papelería y Cuadernos",
        "Arte y Manualidades",
        "Bazar y Regalos",
        "Cómputo y Oficina",
    )

    val expenseCategories = listOf(
        "Alquiler",
        "Servicios",
        "Transporte / Flete",
        "Útiles de Limpieza",
        "Publicidad",
        "Mantenimiento",
        "Otros",
    )

    val promoTypes = listOf(
        "Porcentaje",
        "Importe",
        "2x1",
        "PrecioEspecial",
        "PorCantidad",
    )

    val schoolLevels = listOf("Inicial", "Primaria", "Secundaria")

    val supportMotives = listOf(
        "Consulta sobre pedido",
        "Problema con pago Yape",
        "Producto dañado o cambio",
        "Lista escolar personalizada",
        "Otro soporte",
    )
}
