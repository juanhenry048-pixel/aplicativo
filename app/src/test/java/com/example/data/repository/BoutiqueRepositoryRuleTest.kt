package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.Product
import com.example.data.model.SaleLineItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BoutiqueRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun saveProduct_andObserve_authenticatedOwner_succeeds() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = BoutiqueRepository(firestore)

        val saveResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.saveProduct(
                product = Product(
                    codigoProducto = "LAPI-0001",
                    nombreProducto = "Lapicero Pilot Frixion Negro",
                    categoria = "Lapiceros",
                    marca = "Pilot",
                    precioVenta = 8.50,
                    precioCompraReferencia = 5.20,
                    stockActual = 15,
                    stockMinimo = 5,
                    estado = "Activo",
                ),
                actorName = "Alice Admin",
            )
        }
        assertTrue("Expected saveProduct success, got $saveResult", saveResult.isSuccess)
        val productId = saveResult.getOrThrow()

        val products = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeProducts(aliceUid).first { list -> list.any { it.id == productId } }
        }
        val created = products.first { it.id == productId }
        assertEquals("Lapicero Pilot Frixion Negro", created.nombreProducto)
        assertEquals(15, created.stockActual)
    }

    @Test
    fun recordPosSale_andVoidSale_updatesStockAndCashAtomically() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = BoutiqueRepository(firestore)

        val productId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.saveProduct(
                product = Product(
                    codigoProducto = "CUAD-0001",
                    nombreProducto = "Cuaderno Standford A4",
                    categoria = "Cuadernos",
                    precioVenta = 13.50,
                    precioCompraReferencia = 8.50,
                    stockActual = 10,
                    stockMinimo = 3,
                    estado = "Activo",
                ),
                actorName = "Alice",
            ).getOrThrow()
        }

        val shiftId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.openCashShift(100.0, "Turno mañana", "Alice").getOrThrow()
        }
        val shift = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeCashShifts(aliceUid).first { it.any { s -> s.id == shiftId } }.first { it.id == shiftId }
        }
        val product = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeProducts(aliceUid).first { it.any { p -> p.id == productId } }.first { it.id == productId }
        }

        val saleResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.recordPosSale(
                items = listOf(
                    SaleLineItem(
                        productoId = product.id,
                        codigoProducto = product.codigoProducto,
                        nombre = product.nombreProducto,
                        categoria = product.categoria,
                        cantidad = 2,
                        precioOriginal = 13.50,
                        precioVenta = 13.50,
                        subtotal = 27.0,
                    )
                ),
                productsById = mapOf(product.id to product),
                customer = null,
                customerName = "María Fernanda",
                metodoPago = "Efectivo",
                referenciaPago = "",
                subtotal = 22.88,
                descuentoTotal = 0.0,
                descuentoPuntos = 0.0,
                puntosGanados = 2,
                puntosCanjeados = 0,
                igv = 4.12,
                total = 27.0,
                montoRecibido = 30.0,
                vuelto = 3.0,
                openShift = shift,
                requiereCajaAbierta = true,
                actorName = "Alice",
            )
        }
        assertTrue("Expected sale success, got $saleResult", saleResult.isSuccess)
        val recordedSale = saleResult.getOrThrow()

        val updatedProduct = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeProducts(aliceUid).first { list -> list.any { it.id == productId && it.stockActual == 8 } }
                .first { it.id == productId }
        }
        assertEquals(8, updatedProduct.stockActual)

        val voidResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.voidSale(
                sale = recordedSale,
                reason = "Devolución inmediata",
                productsById = mapOf(updatedProduct.id to updatedProduct),
                openShift = shift.copy(saldoEsperado = 127.0),
                actorName = "Alice",
            )
        }
        assertTrue("Expected void success, got $voidResult", voidResult.isSuccess)
    }

    @Test
    fun observeProducts_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = BoutiqueRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.saveProduct(
                Product(
                    codigoProducto = "ARTE-0001",
                    nombreProducto = "Témpera Artesco",
                    categoria = "Arte",
                    precioVenta = 9.80,
                    stockActual = 4,
                    stockMinimo = 2,
                ),
                actorName = "Alice",
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = BoutiqueRepository(firestore)
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeProducts(aliceUid).first()
            }
            fail("Expected PERMISSION_DENIED for cross-user access")
        } catch (e: Exception) {
            val firestoreEx = e.unwrapFirestoreException()
            assertNotNull("Expected nested FirebaseFirestoreException, got $e", firestoreEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
        }
    }

    @Test
    fun observeProducts_unauthenticatedCaller_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repository = BoutiqueRepository(firestore)

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeProducts("any_uid").first()
            }
            fail("Expected PERMISSION_DENIED for unauthenticated caller")
        } catch (e: Exception) {
            val firestoreEx = e.unwrapFirestoreException()
            assertNotNull("Expected nested FirebaseFirestoreException, got $e", firestoreEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
        }
    }

    private companion object {
        const val ALICE_EMAIL = "alice_mj_v2@test.com"
        const val BOB_EMAIL = "bob_mj_v2@test.com"
        const val DEFAULT_TIMEOUT_MS = 6000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
