package com.example.domain

import com.example.data.model.AppRole
import com.example.data.model.CashMovement
import com.example.data.model.CashShift
import com.example.data.model.CatalogDefaults
import com.example.data.model.ClientProfile
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.Promotion
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.data.model.StaffUserEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessLogicTest {

    @Test
    fun computeLineDiscount_picksSingleMaxWithoutStacking() {
        val promos = listOf(
            Promotion(
                id = "p1",
                nombrePromocion = "10% General",
                tipoDescuento = "Porcentaje",
                valorDescuento = 10.0,
                cantidadMinima = 1,
                aplicaA = "General",
                fechaInicio = "2026-01-01",
                fechaFin = "2026-12-31",
                estado = "Activa",
            ),
            Promotion(
                id = "p2",
                nombrePromocion = "2x1 Lapiceros",
                tipoDescuento = "2x1",
                valorDescuento = 0.0,
                cantidadMinima = 2,
                aplicaA = "Categoria",
                categoria = "Lapiceros",
                fechaInicio = "2026-01-01",
                fechaFin = "2026-12-31",
                estado = "Activa",
            ),
        )
        val res = BusinessLogic.computeLineDiscount(
            unitPrice = 10.0,
            quantity = 2,
            category = "Lapiceros",
            productId = "prod1",
            promotions = promos,
            isFrequentCustomer = false,
            todayIso = "2026-06-15",
        )
        assertEquals(20.0, res.grossSubtotal, 0.01)
        assertEquals(10.0, res.discountAmount, 0.01)
        assertEquals(10.0, res.netSubtotal, 0.01)
        assertEquals("p2", res.appliedPromoId)
    }

    @Test
    fun computeTotalsWithIgv_inclusiveAndExclusive() {
        val inc = BusinessLogic.computeTotalsWithIgv(netLinesSum = 118.0, pointsDiscount = 0.0, taxRate = 0.18, preciosIncluyenIgv = true)
        assertEquals(100.0, inc.subtotal, 0.01)
        assertEquals(18.0, inc.igv, 0.01)
        assertEquals(118.0, inc.total, 0.01)

        val exc = BusinessLogic.computeTotalsWithIgv(netLinesSum = 100.0, pointsDiscount = 0.0, taxRate = 0.18, preciosIncluyenIgv = false)
        assertEquals(100.0, exc.subtotal, 0.01)
        assertEquals(18.0, exc.igv, 0.01)
        assertEquals(118.0, exc.total, 0.01)
    }

    @Test
    fun validateRucMod11_validatesTaiLoyAndRejectsInvalid() {
        assertTrue(BusinessLogic.validateRucMod11("20100047218").isValid)
        assertFalse(BusinessLogic.validateRucMod11("20100047219").isValid)
        assertFalse(BusinessLogic.validateRucMod11("99100047218").isValid)
        assertFalse(BusinessLogic.validateRucMod11("12345").isValid)
    }

    @Test
    fun jaccardDuplicateDetection_catchesSimilarNamesAbove075() {
        val existing = listOf(
            Product(id = "1", codigoProducto = "LAPI-0001", codigoBarras = "7750001", nombreProducto = "Lapicero Pilot Frixion Borrable Negro")
        )
        val match = BusinessLogic.findDuplicateProduct(
            candidateName = "Lapicero Pilot Frixion Negro Borrable",
            candidateSku = "",
            candidateBarcode = "",
            existingProducts = existing,
        )
        assertNotNull(match)
        assertTrue((match?.similarity ?: 0.0) >= 0.75)
    }

    @Test
    fun cashExpected_yapeDoesNotAddToPhysicalCash() {
        val shift = CashShift(id = "c1", saldoInicial = 100.0)
        val movs = listOf(
            CashMovement(cajaId = "c1", tipo = "VENTA_EFECTIVO", monto = 50.0),
            CashMovement(cajaId = "c1", tipo = "VENTA_YAPE", monto = 80.0),
            CashMovement(cajaId = "c1", tipo = "GASTO_CAJA", monto = 15.0),
            CashMovement(cajaId = "c1", tipo = "DEVOLUCION_EFECTIVO", monto = 5.0),
        )
        assertEquals(130.0, BusinessLogic.computeCashExpectedBalance(shift, movs), 0.01)
    }

    @Test
    fun strictProfitability_returnsInsufficientWhenAnySoldProductLacksCost() {
        val sale = Sale(
            estado = "Completada",
            total = 25.0,
            items = listOf(SaleLineItem(productoId = "p1", cantidad = 1, subtotal = 25.0)),
        )
        val res = BusinessLogic.computeStrictProfitability(
            sales = listOf(sale),
            productsById = mapOf("p1" to Product(id = "p1", precioCompraReferencia = 0.0)),
        )
        assertFalse(res.isSufficient)
        assertEquals("Información insuficiente", res.displayLabel)
    }

    @Test
    fun resolveEffectiveRole_enforcesOwnerStaffAndPreventsClientEscalation() {
        val fakeSpoofedProfile = ClientProfile(rolAsignado = "ADMINISTRADOR")
        val staff = listOf(
            StaffUserEntry(correo = "cajero@mariajose.pe", nombre = "Cajero", rol = "TRABAJADOR", estado = "Activo"),
            StaffUserEntry(correo = "inactivo@mariajose.pe", nombre = "Ex", rol = "ADMINISTRADOR", estado = "Inactivo"),
        )

        assertEquals(
            AppRole.ADMINISTRADOR,
            BusinessLogic.resolveEffectiveRole(CatalogDefaults.OWNER_ADMIN_EMAIL.uppercase(), fakeSpoofedProfile, staff),
        )
        assertEquals(
            AppRole.TRABAJADOR,
            BusinessLogic.resolveEffectiveRole("cajero@mariajose.pe", fakeSpoofedProfile, staff),
        )
        assertEquals(
            AppRole.CLIENTE,
            BusinessLogic.resolveEffectiveRole("inactivo@mariajose.pe", fakeSpoofedProfile, staff),
        )
        assertEquals(
            AppRole.CLIENTE,
            BusinessLogic.resolveEffectiveRole("comprador@gmail.com", fakeSpoofedProfile, staff),
        )
        assertEquals(
            AppRole.CLIENTE,
            BusinessLogic.resolveEffectiveRole("", fakeSpoofedProfile, staff),
        )
    }

    @Test
    fun variantStockAndImageHelpers_adjustCorrectVariantOnly() {
        val prod = Product(
            id = "p1",
            precioVenta = 12.0,
            precioAnterior = 15.0,
            stockActual = 10,
            imagenUrl = "https://img/main.jpg",
            variantes = listOf(
                ProductVariant(nombre = "Morado", imagenUrl = "https://img/morado.jpg", stockActual = 6),
                ProductVariant(nombre = "Rosa", imagenUrl = "", stockActual = 4),
            ),
        )
        assertTrue(prod.hasDiscountBadge)
        assertEquals("https://img/morado.jpg", prod.imageForColor("morado"))
        assertEquals("https://img/main.jpg", prod.imageForColor("Rosa"))
        assertEquals(6, prod.variantStockForColor("Morado"))

        val decremented = BusinessLogic.adjustVariantsStock(prod.variantes, "Morado", -2)
        assertEquals(4, decremented[0].stockActual)
        assertEquals(4, decremented[1].stockActual)

        val clamped = BusinessLogic.adjustVariantsStock(decremented, "Morado", -10)
        assertEquals(0, clamped[0].stockActual)
    }

    @Test
    fun officialAddressDefaults_pointToTrujilloVictorLarco() {
        assertTrue(CatalogDefaults.OFFICIAL_ADDRESS.contains("Trujillo"))
        assertTrue(CatalogDefaults.OFFICIAL_ADDRESS.contains("Víctor Larco Herrera"))
        assertEquals("Trujillo", CatalogDefaults.DEFAULT_CITY)
        assertEquals("Av. Principal 245, Lima", CatalogDefaults.LEGACY_ADDRESS)
    }
}
