package com.example.domain

import com.example.data.model.AdminModule
import com.example.data.model.AppRole
import com.example.data.model.BannerItem
import com.example.data.model.CashMovement
import com.example.data.model.CashShift
import com.example.data.model.CatalogDefaults
import com.example.data.model.ClientProfile
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.Promotion
import com.example.data.model.Sale
import com.example.data.model.SchoolList
import com.example.data.model.SchoolListItem
import com.example.data.model.StaffUserEntry
import com.example.data.model.Supplier
import com.example.data.model.WorkerPermissions
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class GreetingPeriod {
    MORNING,
    AFTERNOON,
    NIGHT,
}

data class PeruGreetingInfo(
    val period: GreetingPeriod,
    val baseGreeting: String,
    val firstName: String,
    val headlinePrefix: String,
    val highlightedName: String,
    val fullGreeting: String,
    val subtitle: String,
    val limaTimeLabel: String,
)

data class LineDiscountResult(
    val grossSubtotal: Double,
    val discountAmount: Double,
    val netSubtotal: Double,
    val effectiveUnitPrice: Double,
    val appliedPromoId: String = "",
    val appliedPromoName: String = "",
)

data class TotalsWithIgvResult(
    val netLinesSum: Double,
    val pointsDiscount: Double,
    val subtotal: Double,
    val igv: Double,
    val total: Double,
)

data class ProfitabilityResult(
    val isSufficient: Boolean,
    val totalSales: Double,
    val totalCost: Double,
    val grossProfit: Double,
    val marginPercent: Double,
    val displayLabel: String,
)

data class RucValidationResult(
    val isValid: Boolean,
    val message: String,
    val tipoContribuyente: String = "",
)

data class DuplicateMatch(
    val product: Product,
    val reason: String,
    val similarity: Double,
)

data class SupplierDuplicateMatch(
    val supplier: Supplier,
    val reason: String,
)

data class BarcodeLookupResult(
    val product: Product,
    val matchedVariant: ProductVariant? = null,
)

object BusinessLogic {
    private val limaTz: TimeZone = TimeZone.getTimeZone("America/Lima")
    private val peruLocale: Locale = Locale("es", "PE")

    fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun formatMoney(value: Double, symbol: String = "S/"): String =
        "$symbol ${String.format(Locale.US, "%,.2f", round2(value))}"

    fun todayLimaIso(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = limaTz }
        return fmt.format(Date(nowMillis))
    }

    fun formatLimaDateTime(millis: Long): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", peruLocale).apply { timeZone = limaTz }
        return fmt.format(Date(millis))
    }

    fun formatLimaDate(millis: Long): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy", peruLocale).apply { timeZone = limaTz }
        return fmt.format(Date(millis))
    }

    fun formatLimaTimeShort(millis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = limaTz }
        return fmt.format(Date(millis))
    }

    fun resolveLimaHourOfDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(limaTz).apply {
            timeInMillis = nowMillis
        }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    private fun normalizeGreetingText(input: String): String {
        val noAccents = Normalizer.normalize(input.lowercase(Locale.US), Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        return noAccents
            .replace("[^a-z0-9\\s]".toRegex(), " ")
            .trim()
            .replace("\\s+".toRegex(), " ")
    }

    fun extractGreetingFirstName(rawName: String?): String {
        val clean = rawName?.trim().orEmpty().replace(Regex("\\s+"), " ")
        if (clean.isBlank() || clean.contains("@")) return ""
        val normalizedFull = normalizeGreetingText(clean)
        if (normalizedFull in GENERIC_PLACEHOLDER_NAMES) return ""

        val tokens = clean.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""

        val firstToken = if (tokens.size > 1 && normalizeGreetingText(tokens[0]) in HONORIFIC_PREFIXES) {
            tokens[1]
        } else {
            tokens[0]
        }
        val cleanFirst = firstToken.trim(',', '.', ';', ':')
        val normalizedFirst = normalizeGreetingText(cleanFirst)
        if (
            cleanFirst.isBlank() ||
            cleanFirst.any { it.isDigit() } ||
            normalizedFirst in GENERIC_PLACEHOLDER_SINGLE_TOKENS
        ) {
            return ""
        }
        return if (cleanFirst.all { it.isLowerCase() }) {
            cleanFirst.replaceFirstChar { it.titlecase(peruLocale) }
        } else {
            cleanFirst
        }
    }

    fun buildPeruGreeting(
        rawName: String?,
        nowMillis: Long = System.currentTimeMillis(),
        isGuest: Boolean = false,
    ): PeruGreetingInfo {
        val hour = resolveLimaHourOfDay(nowMillis)
        val (period, baseGreeting) = when (hour) {
            in 0..11 -> GreetingPeriod.MORNING to "Buenos días"
            in 12..18 -> GreetingPeriod.AFTERNOON to "Buenas tardes"
            else -> GreetingPeriod.NIGHT to "Buenas noches"
        }
        val firstName = if (isGuest) "" else extractGreetingFirstName(rawName)
        val headlinePrefix = if (firstName.isNotBlank()) "¡$baseGreeting, " else "¡$baseGreeting!"
        val highlightedName = if (firstName.isNotBlank()) "$firstName!" else ""
        val fullGreeting = if (firstName.isNotBlank()) "¡$baseGreeting, $firstName!" else "¡$baseGreeting!"
        val subtitle = if (isGuest) {
            "Bienvenido a María José App."
        } else {
            "Bienvenido nuevamente a María José App."
        }
        return PeruGreetingInfo(
            period = period,
            baseGreeting = baseGreeting,
            firstName = firstName,
            headlinePrefix = headlinePrefix,
            highlightedName = highlightedName,
            fullGreeting = fullGreeting,
            subtitle = subtitle,
            limaTimeLabel = "${formatLimaTimeShort(nowMillis)} (Perú)",
        )
    }

    private val GENERIC_PLACEHOLDER_NAMES = setOf(
        "visitante",
        "invitado",
        "cliente",
        "usuario",
        "admin",
        "administrador",
        "trabajador",
        "maria jose",
        "maria jose app",
        "maria jose admin",
        "cliente maria jose",
        "usuario maria jose",
        "administrador principal",
    )

    private val GENERIC_PLACEHOLDER_SINGLE_TOKENS = setOf(
        "visitante",
        "invitado",
        "cliente",
        "usuario",
        "admin",
        "administrador",
        "trabajador",
    )

    private val HONORIFIC_PREFIXES = setOf("sr", "sra", "srta", "dr", "dra", "lic", "ing", "prof")

    fun parseIsoToStartMillis(isoDate: String): Long? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = limaTz
                isLenient = false
            }
            fmt.parse(isoDate)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun isDateInRangeLima(todayIso: String, startIso: String, endIso: String): Boolean {
        if (startIso.length != 10 || endIso.length != 10) return false
        return todayIso >= startIso && todayIso <= endIso
    }

    /**
     * Evaluates active promotions without stacking and picks the SINGLE maximum line discount.
     */
    fun computeLineDiscount(
        unitPrice: Double,
        quantity: Int,
        category: String,
        productId: String,
        promotions: List<Promotion>,
        isFrequentCustomer: Boolean,
        todayIso: String = todayLimaIso(),
    ): LineDiscountResult {
        val safeQty = quantity.coerceAtLeast(0)
        val gross = round2(unitPrice * safeQty)
        if (safeQty <= 0 || unitPrice <= 0.0) {
            return LineDiscountResult(gross, 0.0, gross, unitPrice)
        }

        var bestDiscount = 0.0
        var bestPromoId = ""
        var bestPromoName = ""

        promotions.forEach { promo ->
            if (promo.estado != "Activa") return@forEach
            if (!isDateInRangeLima(todayIso, promo.fechaInicio, promo.fechaFin)) return@forEach
            if (safeQty < promo.cantidadMinima) return@forEach
            if (promo.soloFrecuentes && !isFrequentCustomer) return@forEach

            val applies = when (promo.aplicaA) {
                "General" -> true
                "Categoria" -> promo.categoria.equals(category, ignoreCase = true)
                "Producto" -> promo.productoId == productId
                else -> false
            }
            if (!applies) return@forEach

            val rawDiscount = when (promo.tipoDescuento) {
                "Porcentaje" -> gross * (promo.valorDescuento.coerceIn(0.0, 100.0) / 100.0)
                "Importe" -> min(gross, promo.valorDescuento.coerceAtLeast(0.0) * safeQty)
                "2x1" -> (safeQty / 2) * unitPrice
                "PrecioEspecial" -> ((unitPrice - promo.valorDescuento).coerceAtLeast(0.0)) * safeQty
                "PorCantidad" -> {
                    val v = promo.valorDescuento.coerceAtLeast(0.0)
                    if (v in 0.01..100.0) gross * (v / 100.0) else min(gross, v)
                }
                else -> 0.0
            }
            val rounded = round2(rawDiscount.coerceIn(0.0, gross))
            if (rounded > bestDiscount) {
                bestDiscount = rounded
                bestPromoId = promo.id
                bestPromoName = promo.nombrePromocion
            }
        }

        val net = round2((gross - bestDiscount).coerceAtLeast(0.0))
        val effectiveUnit = if (safeQty > 0) round2(net / safeQty) else unitPrice
        return LineDiscountResult(
            grossSubtotal = gross,
            discountAmount = bestDiscount,
            netSubtotal = net,
            effectiveUnitPrice = effectiveUnit,
            appliedPromoId = bestPromoId,
            appliedPromoName = bestPromoName,
        )
    }

    /**
     * Exact IGV 18% calculation from Manual Maestro Cap. 5.1
     */
    fun computeTotalsWithIgv(
        netLinesSum: Double,
        pointsDiscount: Double = 0.0,
        taxRate: Double = 0.18,
        preciosIncluyenIgv: Boolean = true,
    ): TotalsWithIgvResult {
        val base = round2(max(0.0, netLinesSum - pointsDiscount.coerceAtLeast(0.0)))
        val subtotal: Double
        val igv: Double
        val total: Double
        if (preciosIncluyenIgv) {
            total = base
            subtotal = round2(total / (1.0 + taxRate))
            igv = round2(total - subtotal)
        } else {
            subtotal = base
            igv = round2(subtotal * taxRate)
            total = round2(subtotal + igv)
        }
        return TotalsWithIgvResult(
            netLinesSum = round2(netLinesSum),
            pointsDiscount = round2(pointsDiscount.coerceAtLeast(0.0)),
            subtotal = subtotal,
            igv = igv,
            total = total,
        )
    }

    fun computePointsEarned(total: Double, puntosPorSol: Double = 0.1): Int =
        floor(total.coerceAtLeast(0.0) * puntosPorSol).toInt().coerceAtLeast(0)

    fun computePointsRedeemValue(points: Int, solesPorPunto: Double = 0.20): Double =
        round2(points.coerceAtLeast(0) * solesPorPunto)

    fun computeLoyaltyLevel(historicalPoints: Int): String = when {
        historicalPoints >= 100 -> "VIP"
        historicalPoints >= 20 -> "Frecuente"
        else -> "Nuevo"
    }

    fun isPublicCatalogVisible(
        product: Product,
        activeCategories: Set<String>,
        activeBrands: Set<String>,
    ): Boolean {
        if (product.estado != "Activo") return false
        val hasPrice = product.precioVenta > 0.0 || product.effectiveActiveVariants.any { it.precioVenta > 0.0 }
        if (!hasPrice || product.requiereCompletarPrecio) return false
        if (activeCategories.isNotEmpty() && !activeCategories.contains(product.categoria)) return false
        if (product.marca.isNotBlank() && activeBrands.isNotEmpty() && !activeBrands.contains(product.marca)) {
            return false
        }
        return true
    }

    fun isSellableInPos(product: Product, selectedColor: String? = null): Boolean {
        if (product.estado != "Activo") return false
        val cleanColor = selectedColor?.trim().orEmpty()
        if (cleanColor.isNotBlank() && product.variantes.isNotEmpty()) {
            val matched = product.variantes.firstOrNull { it.nombre.equals(cleanColor, ignoreCase = true) }
            if (matched != null && matched.estado == "Inactivo") return false
        }
        val effectivePrice = product.variantPriceForColor(selectedColor)
        if (effectivePrice <= 0.0) return false
        return product.variantStockForColor(selectedColor) > 0
    }

    /**
     * Exact Cash Expected Formula (Cap. 4.2):
     * saldoEsperado = saldoInicial + VENTA_EFECTIVO + INGRESO_ADICIONAL - RETIRO - GASTO_CAJA - DEVOLUCION_EFECTIVO
     * Note: Yape NEVER adds to physical expected cash.
     */
    fun computeCashExpectedBalance(shift: CashShift, movements: List<CashMovement>): Double {
        val shiftMovs = movements.filter { it.cajaId == shift.id }
        var expected = shift.saldoInicial
        shiftMovs.forEach { mov ->
            when (mov.tipo) {
                "VENTA_EFECTIVO", "INGRESO_ADICIONAL" -> expected += mov.monto
                "RETIRO", "GASTO_CAJA", "DEVOLUCION_EFECTIVO" -> expected -= mov.monto
                // VENTA_YAPE does not affect physical cash balance
            }
        }
        return round2(expected)
    }

    /**
     * Strict Profitability (Cap. 4.2):
     * If any sold item has precioCompraReferencia <= 0, returns "Información insuficiente".
     */
    fun computeStrictProfitability(
        sales: List<Sale>,
        productsById: Map<String, Product>,
    ): ProfitabilityResult {
        val completedSales = sales.filter { it.estado == "Completada" }
        val totalSales = round2(completedSales.sumOf { it.total })
        var totalCost = 0.0
        var missingCost = false

        completedSales.forEach { sale ->
            sale.items.forEach { item ->
                val prod = productsById[item.productoId]
                val refCost = prod?.precioCompraReferencia ?: 0.0
                if (refCost <= 0.0) {
                    missingCost = true
                } else {
                    totalCost += refCost * item.cantidad
                }
            }
        }

        if (missingCost) {
            return ProfitabilityResult(
                isSufficient = false,
                totalSales = totalSales,
                totalCost = 0.0,
                grossProfit = 0.0,
                marginPercent = 0.0,
                displayLabel = "Información insuficiente",
            )
        }

        val roundedCost = round2(totalCost)
        val profit = round2(totalSales - roundedCost)
        val margin = if (totalSales > 0.0) round2((profit / totalSales) * 100.0) else 0.0
        return ProfitabilityResult(
            isSufficient = true,
            totalSales = totalSales,
            totalCost = roundedCost,
            grossProfit = profit,
            marginPercent = margin,
            displayLabel = formatMoney(profit),
        )
    }

    /**
     * Exact SUNAT RUC Mod-11 validation (Cap. 5.1):
     * 11 digits, prefix in {10, 15, 16, 17, 20}, weights [5,4,3,2,7,6,5,4,3,2].
     */
    fun validateRucMod11(rawRuc: String): RucValidationResult {
        val ruc = rawRuc.trim()
        if (ruc.length != 11 || !ruc.all { it.isDigit() }) {
            return RucValidationResult(false, "El RUC debe tener exactamente 11 dígitos numéricos.")
        }
        val prefix = ruc.substring(0, 2)
        val tipo = when (prefix) {
            "10" -> "Persona Natural con Negocio"
            "15", "16", "17" -> "Persona Natural / Especial"
            "20" -> "Persona Jurídica (Empresa)"
            else -> return RucValidationResult(false, "Prefijo de RUC inválido ($prefix). Debe iniciar en 10, 15, 16, 17 o 20.")
        }
        val weights = intArrayOf(5, 4, 3, 2, 7, 6, 5, 4, 3, 2)
        var sum = 0
        for (i in 0 until 10) {
            sum += (ruc[i] - '0') * weights[i]
        }
        val remainder = sum % 11
        val diff = 11 - remainder
        val expectedCheckDigit = when (diff) {
            10 -> 0
            11 -> 1
            else -> diff
        }
        val actualCheckDigit = ruc[10] - '0'
        return if (actualCheckDigit == expectedCheckDigit) {
            RucValidationResult(true, "RUC válido ($tipo)", tipo)
        } else {
            RucValidationResult(false, "Dígito verificador Mod-11 inválido (esperado $expectedCheckDigit).")
        }
    }

    fun normalizeProductName(input: String): String {
        val noAccents = Normalizer.normalize(input.lowercase(Locale.US), Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        val cleanTokens = noAccents
            .replace("[^a-z0-9\\s]".toRegex(), " ")
            .trim()
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        return cleanTokens.joinToString(" ")
    }

    fun jaccardSimilarity(nameA: String, nameB: String): Double {
        val setA = normalizeProductName(nameA).split(" ").filter { it.isNotBlank() }.toSet()
        val setB = normalizeProductName(nameB).split(" ").filter { it.isNotBlank() }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        val union = setA.union(setB).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }

    fun findDuplicateProduct(
        candidateName: String,
        candidateSku: String,
        candidateBarcode: String,
        existingProducts: List<Product>,
        excludeProductId: String = "",
    ): DuplicateMatch? {
        val cleanSku = candidateSku.trim()
        val cleanBarcode = candidateBarcode.trim()
        val normalizedCandidate = normalizeProductName(candidateName)

        existingProducts.forEach { prod ->
            if (prod.id == excludeProductId) return@forEach
            if (cleanBarcode.isNotEmpty() && (
                    prod.codigoBarras.equals(cleanBarcode, ignoreCase = true) ||
                        prod.variantes.any { it.codigoBarras.equals(cleanBarcode, ignoreCase = true) }
                    )
            ) {
                return DuplicateMatch(prod, "Código de barras exacto", 1.0)
            }
            if (cleanSku.isNotEmpty() && (
                    prod.codigoProducto.equals(cleanSku, ignoreCase = true) ||
                        prod.variantes.any { it.skuVariante.equals(cleanSku, ignoreCase = true) }
                    )
            ) {
                return DuplicateMatch(prod, "SKU exacto", 1.0)
            }
            val normProd = prod.nombreNormalizado.ifBlank { normalizeProductName(prod.nombreProducto) }
            if (normalizedCandidate.isNotBlank() && normProd == normalizedCandidate) {
                return DuplicateMatch(prod, "Nombre normalizado idéntico", 1.0)
            }
            val score = jaccardSimilarity(candidateName, prod.nombreProducto)
            if (score >= 0.75) {
                return DuplicateMatch(prod, "Similitud Jaccard ${(score * 100).roundToInt()}%", score)
            }
        }
        return null
    }

    fun findDuplicateSupplier(
        candidateRuc: String,
        candidateRazonSocial: String,
        existingSuppliers: List<Supplier>,
        excludeSupplierId: String = "",
    ): SupplierDuplicateMatch? {
        val cleanRuc = candidateRuc.trim()
        val normRazon = normalizeProductName(candidateRazonSocial)
        existingSuppliers.forEach { sup ->
            if (sup.id == excludeSupplierId) return@forEach
            if (cleanRuc.isNotEmpty() && sup.ruc.trim() == cleanRuc) {
                return SupplierDuplicateMatch(sup, "RUC $cleanRuc ya registrado (${sup.razonSocial})")
            }
            if (normRazon.isNotEmpty() && normalizeProductName(sup.razonSocial) == normRazon) {
                return SupplierDuplicateMatch(sup, "Razón Social ya registrada (RUC ${sup.ruc})")
            }
        }
        return null
    }

    fun findProductAndVariantByCode(
        code: String,
        products: List<Product>,
    ): BarcodeLookupResult? {
        val clean = code.trim()
        if (clean.isBlank()) return null
        products.forEach { prod ->
            if (prod.codigoBarras.equals(clean, ignoreCase = true) ||
                prod.codigoProducto.equals(clean, ignoreCase = true) ||
                (prod.codigoQr.isNotBlank() && prod.codigoQr.equals(clean, ignoreCase = true))
            ) {
                return BarcodeLookupResult(prod, null)
            }
            val matchedVar = prod.variantMatchingCode(clean)
            if (matchedVar != null) {
                return BarcodeLookupResult(prod, matchedVar)
            }
        }
        return null
    }

    // Atomic sequence formatting
    fun formatVentaNumber(n: Int): String = "V-${n.toString().padStart(6, '0')}"
    fun formatPedidoCode(n: Int): String = "PE-${n.toString().padStart(3, '0')}"
    fun formatIngresoCode(n: Int): String = "ING-${n.toString().padStart(3, '0')}"
    fun formatOcCode(n: Int): String = "OC-${n.toString().padStart(3, '0')}"
    fun formatDevCode(n: Int): String = "DEV-${n.toString().padStart(3, '0')}"
    fun formatSoporteCode(n: Int): String = "SOP-${n.toString().padStart(3, '0')}"
    fun formatProveedorCode(n: Int): String = "PROV-${n.toString().padStart(4, '0')}"

    fun formatSku(category: String, n: Int): String {
        val prefix = CatalogDefaults.categorySkuPrefixes[category] ?: "OTRO"
        return "$prefix-${n.toString().padStart(4, '0')}"
    }

    /**
     * Strict RBAC: Only OWNER_ADMIN_EMAIL or an active staff entry explicitly registered
     * by the administrator receives ADMIN/TRABAJADOR access. Any other signed-in Google account
     * always resolves to CLIENTE without privilege escalation.
     */
    fun resolveEffectiveRole(
        userEmail: String?,
        profile: ClientProfile?,
        staffUsers: List<StaffUserEntry>,
    ): AppRole {
        val cleanEmail = userEmail?.trim().orEmpty()
        if (cleanEmail.isBlank()) return AppRole.CLIENTE
        if (cleanEmail.equals(CatalogDefaults.OWNER_ADMIN_EMAIL, ignoreCase = true)) {
            return AppRole.ADMINISTRADOR
        }
        val activeStaff = staffUsers.firstOrNull {
            it.correo.equals(cleanEmail, ignoreCase = true) && it.estado.equals("Activo", ignoreCase = true)
        }
        if (activeStaff != null) {
            return AppRole.fromRaw(activeStaff.rol)
        }
        // Only honor stored profile role if it matches the owner or non-privileged CLIENTE
        val profileRole = AppRole.fromRaw(profile?.rolAsignado)
        return if (profileRole == AppRole.CLIENTE) AppRole.CLIENTE else AppRole.CLIENTE
    }

    fun effectivePermissions(role: AppRole, workerPermissions: WorkerPermissions): WorkerPermissions =
        when (role) {
            AppRole.ADMINISTRADOR -> WorkerPermissions.fullAdmin()
            AppRole.TRABAJADOR -> workerPermissions
            AppRole.CLIENTE -> WorkerPermissions.none()
        }

    fun canAccessAdminModule(
        role: AppRole,
        permissions: WorkerPermissions,
        module: AdminModule,
    ): Boolean {
        if (role == AppRole.CLIENTE) return false
        if (role == AppRole.ADMINISTRADOR) return true
        if (module.adminOnly) return false
        return when (module) {
            AdminModule.DASHBOARD, AdminModule.ACERCA -> true
            AdminModule.VENTAS -> permissions.canSellPos
            AdminModule.INVENTARIO -> permissions.canViewCatalogPricesStock ||
                permissions.canCreateProducts ||
                permissions.canEditProducts ||
                permissions.canAdjustStock
            AdminModule.INGRESOS -> permissions.canRegisterGoodsReceipt
            AdminModule.PEDIDOS -> permissions.canManageOrders
            AdminModule.CAJA -> permissions.canManageCash
            AdminModule.DEVOLUCIONES -> permissions.canProcessReturns
            AdminModule.PROVEEDORES -> permissions.canManageSuppliers
            else -> false
        }
    }

    fun resolveModuleAccessError(
        role: AppRole,
        permissions: WorkerPermissions,
        module: AdminModule,
    ): String? {
        if (role == AppRole.CLIENTE) {
            return "Acceso denegado: El rol CLIENTE no puede ingresar a ${module.title}."
        }
        if (role == AppRole.ADMINISTRADOR) return null
        if (module.adminOnly) {
            return "Acceso denegado: ${module.title} es un módulo exclusivo para ADMINISTRADOR."
        }
        if (!canAccessAdminModule(role, permissions, module)) {
            return "Acceso denegado: Tu cuenta de Trabajador no tiene permiso habilitado para ${module.title}."
        }
        return null
    }

    fun adjustVariantsStock(
        variantes: List<ProductVariant>,
        selectedColor: String,
        delta: Int,
    ): List<ProductVariant> {
        if (variantes.isEmpty() || selectedColor.isBlank()) return variantes
        val idx = variantes.indexOfFirst { it.nombre.equals(selectedColor.trim(), ignoreCase = true) }
        if (idx < 0) return variantes
        return variantes.mapIndexed { i, v ->
            if (i == idx) v.copy(stockActual = (v.stockActual + delta).coerceAtLeast(0)) else v
        }
    }

    fun buildPublicGuestProducts(): List<Product> = listOf(
        Product(
            id = "guest-lapi-01",
            codigoProducto = "LAPI-0001",
            codigoBarras = "7750001001",
            nombreProducto = "Lapicero Pilot Frixion Borrable 0.7",
            descripcion = "Tinta termosensible borrable con trazo suave de 0.7mm ideal para apuntes y libretas.",
            caracteristicas = "Punta 0.7mm · Tinta gel borrable · Clip metálico",
            categoria = "Lapiceros",
            subcategoria = "Borrables",
            marca = "Pilot",
            presentacion = "Unidad",
            coloresDisponibles = listOf("Negro", "Azul", "Rojo"),
            variantes = listOf(
                ProductVariant("Negro", "", 10, "LAPI-0001-N"),
                ProductVariant("Azul", "", 8, "LAPI-0001-A"),
                ProductVariant("Rojo", "", 6, "LAPI-0001-R"),
            ),
            precioVenta = 8.50,
            precioAnterior = 10.50,
            stockActual = 24,
            destacado = true,
            pendienteImagen = false,
        ),
        Product(
            id = "guest-cuad-01",
            codigoProducto = "CUAD-0001",
            codigoBarras = "7750002001",
            nombreProducto = "Cuaderno A4 Standford Cuadriculado 100h",
            descripcion = "Tapa dura laminada con diseño moderno, hojas de 70g y espiral doble reforzado.",
            caracteristicas = "Formato A4 · 100 hojas cuadriculadas · Tapa dura",
            categoria = "Cuadernos",
            subcategoria = "Empastados",
            marca = "Standford",
            presentacion = "Unidad",
            coloresDisponibles = listOf("Morado", "Rosa", "Celeste"),
            variantes = listOf(
                ProductVariant("Morado", "", 12, "CUAD-0001-M"),
                ProductVariant("Rosa", "", 10, "CUAD-0001-R"),
                ProductVariant("Celeste", "", 8, "CUAD-0001-C"),
            ),
            precioVenta = 13.50,
            precioAnterior = 15.00,
            stockActual = 30,
            destacado = true,
            pendienteImagen = false,
        ),
        Product(
            id = "guest-colo-01",
            codigoProducto = "COLO-0001",
            codigoBarras = "7750003001",
            nombreProducto = "Colores Faber-Castell Eco x12 Largos",
            descripcion = "Lápices de madera reforestada con mina resistente al quiebre y colores intensos.",
            caracteristicas = "Caja x12 unidades · Forma hexagonal · Incluye tajador",
            categoria = "Colores",
            subcategoria = "Escolares",
            marca = "Faber-Castell",
            presentacion = "Caja x12",
            coloresDisponibles = listOf("Estándar"),
            precioVenta = 16.90,
            stockActual = 18,
            destacado = true,
            pendienteImagen = false,
        ),
        Product(
            id = "guest-arte-01",
            codigoProducto = "ARTE-0001",
            codigoBarras = "7750004001",
            nombreProducto = "Plumones Dual Brush Artesco x12",
            descripcion = "Doble punta: pincel flexible para lettering y punta fina para trazos de precisión.",
            caracteristicas = "Estuche x12 · Tinta lavable a base de agua · Doble punta",
            categoria = "Arte",
            subcategoria = "Lettering",
            marca = "Artesco",
            presentacion = "Estuche x12",
            coloresDisponibles = listOf("Pastel", "Clásico"),
            precioVenta = 28.00,
            precioAnterior = 32.00,
            stockActual = 12,
            destacado = true,
            pendienteImagen = false,
        ),
        Product(
            id = "guest-util-01",
            codigoProducto = "UTIL-0001",
            codigoBarras = "7750005001",
            nombreProducto = "Resaltadores Pastel x4 Faber-Castell",
            descripcion = "Tonos pastel suaves con punta biselada para subrayado fino o grueso.",
            caracteristicas = "Blíster x4 · Tinta universal para papel y copias",
            categoria = "Útiles",
            subcategoria = "Resaltadores",
            marca = "Faber-Castell",
            presentacion = "Set x4",
            coloresDisponibles = listOf("Lavanda", "Rosa", "Menta"),
            precioVenta = 14.50,
            stockActual = 15,
            destacado = true,
            pendienteImagen = false,
        ),
        Product(
            id = "guest-moch-01",
            codigoProducto = "MOCH-0001",
            codigoBarras = "7750008001",
            nombreProducto = "Cartuchera Escolar Doble Cierre Pastel",
            descripcion = "Amplia capacidad con doble compartimento y tela lavable de alta resistencia.",
            caracteristicas = "2 cierres metálicos · Tela poliéster impermeable",
            categoria = "Mochilas",
            subcategoria = "Cartucheras",
            marca = "Alpha",
            presentacion = "Unidad",
            coloresDisponibles = listOf("Lila", "Rosa", "Turquesa"),
            variantes = listOf(
                ProductVariant("Lila", "", 5, "MOCH-0001-L"),
                ProductVariant("Rosa", "", 4, "MOCH-0001-R"),
                ProductVariant("Turquesa", "", 3, "MOCH-0001-T"),
            ),
            precioVenta = 23.50,
            precioAnterior = 27.90,
            stockActual = 12,
            destacado = true,
            pendienteImagen = false,
        ),
    )

    fun buildPublicGuestBanners(): List<BannerItem> = listOf(
        BannerItem(
            id = "banner-escolar",
            titulo = "Campaña Escolar 2026 en Trujillo",
            subtitulo = "Listas completas en 1 clic · Víctor Larco Herrera",
            textoBoton = "Ver listas escolares",
            accionTipo = "Listas",
            accionDestino = "LISTAS",
            orden = 1,
            activo = true,
            colorAcentoHex = "#701880",
        ),
        BannerItem(
            id = "banner-ofertas",
            titulo = "Ofertas en Cuadernos y Lettering",
            subtitulo = "Hasta 15% de descuento y puntos María José en cada compra",
            textoBoton = "Ver ofertas",
            accionTipo = "Ofertas",
            accionDestino = "OFERTAS",
            orden = 2,
            activo = true,
            colorAcentoHex = "#CE2A7E",
        ),
        BannerItem(
            id = "banner-mochilas",
            titulo = "Mochilas, Cartucheras y Arte",
            subtitulo = "Variedad de colores y envío rápido en Víctor Larco y Trujillo",
            textoBoton = "Explorar catálogo",
            accionTipo = "Tab",
            accionDestino = "CATALOGO",
            orden = 3,
            activo = true,
            colorAcentoHex = "#9D42D3",
        ),
    )

    fun buildPublicGuestSchoolLists(products: List<Product>): List<SchoolList> {
        val p1 = products.getOrNull(1)
        val p2 = products.getOrNull(2)
        val p3 = products.getOrNull(4)
        return listOf(
            SchoolList(
                id = "guest-sl-1",
                colegioNombre = "I.E. Víctor Larco Herrera",
                gradoNombre = "3° Grado",
                nivel = "Primaria",
                anioEscolar = 2026,
                estado = "Activa",
                items = listOfNotNull(
                    p1?.let { SchoolListItem(it.id, it.codigoProducto, it.nombreProducto, 4, "Cuadriculados") },
                    p2?.let { SchoolListItem(it.id, it.codigoProducto, it.nombreProducto, 1, "Caja x12") },
                    p3?.let { SchoolListItem(it.id, it.codigoProducto, it.nombreProducto, 1, "Set pastel") },
                ),
            )
        )
    }
}
