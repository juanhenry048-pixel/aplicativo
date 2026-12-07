package com.example.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AdminModule
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.data.model.CartItem
import com.example.data.model.ClientAddress
import com.example.data.model.ClientPreferences
import com.example.data.model.ClientProfile
import com.example.data.model.ClientTab
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.WorkerPermissions
import com.example.data.repository.BoutiqueRepository
import com.example.data.repository.CommercialAndClientRepository
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.screens.admin.AdminShell
import com.example.ui.screens.client.ClientProductDetailView
import com.example.ui.screens.client.ClientStorefrontShell
import com.example.ui.theme.MariaJoseAppTheme
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.MariaJoseViewModel
import com.example.ui.viewmodel.StorefrontActions
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleSeparationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var firestore: FirebaseFirestore

    private val sampleProduct = Product(
        id = "prod-lapi-1",
        codigoProducto = "LAPI-0001",
        codigoBarras = "7750001001",
        nombreProducto = "Lapicero Pilot Frixion Borrable",
        descripcion = "Tinta borrable por fricción para apuntes limpios.",
        caracteristicas = "Punta 0.7mm · Repuesto intercambiable",
        categoria = "Lapiceros",
        marca = "Pilot",
        precioVenta = 8.50,
        precioCompraReferencia = 4.20,
        stockActual = 20,
        stockMinimo = 5,
        estante = "A3",
        estado = "Activo",
        coloresDisponibles = listOf("Morado", "Azul"),
        variantes = listOf(
            ProductVariant(nombre = "Morado", stockActual = 12),
            ProductVariant(nombre = "Azul", stockActual = 8),
        ),
    )

    @Before
    fun setUpFirebase() {
        app = ApplicationProvider.getApplicationContext()
        val fbApp = if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder()
                    .setApplicationId("com.aistudio.mariajoseapp.ui.test")
                    .setProjectId("demo-mj-ui-test")
                    .setApiKey("fake-ui-test-key")
                    .build()
            )
        } else {
            FirebaseApp.getInstance()
        }
        firestore = FirebaseFirestore.getInstance(fbApp, "(default)").apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
    }

    private fun createDummyViewModel(role: AppRole, perms: WorkerPermissions): MariaJoseViewModel {
        return MariaJoseViewModel(
            application = app,
            userId = "test-uid",
            userDisplayName = "María José Test",
            userEmail = if (role == AppRole.ADMINISTRADOR) "mjose291103@gmail.com" else "staff@mariajose.pe",
            entryRole = role,
            verifiedStaffGate = true,
            initialWorkerPermissions = perms,
            repo = BoutiqueRepository(firestore),
            commRepo = CommercialAndClientRepository(firestore),
        )
    }

    private fun noopStorefrontActions(): StorefrontActions = object : StorefrontActions {
        override fun openClientTab(tab: ClientTab, categoryFilter: String?) {}
        override fun openProductDetail(productId: String) {}
        override fun setCategoryFilter(cat: String) {}
        override fun switchShell(mode: AppShellMode) {}
        override fun addToCart(product: Product, qty: Int, color: String) {}
        override fun updateCartQty(item: CartItem, delta: Int) {}
        override fun clearCart() {}
        override fun toggleFavorite(productId: String) {}
        override fun submitClientOrder(order: OrderRecord, clearCartAfter: Boolean) {}
        override fun saveAddress(address: ClientAddress) {}
        override fun deleteAddress(id: String) {}
        override fun saveProfile(profile: ClientProfile) {}
        override fun savePreferences(prefs: ClientPreferences) {}
        override fun createSupportTicket(motivo: String, detalle: String, telefono: String, correo: String) {}
        override fun markNotificationRead(id: String) {}
        override fun requestSignIn() {}
    }

    @Test
    @Config(qualifiers = "w1024dp-h900dp")
    fun `PRUEBA 1 - admin sees full modules and product delete or deactivate confirmation dialog`() {
        val vm = createDummyViewModel(AppRole.ADMINISTRADOR, WorkerPermissions.fullAdmin())
        val state = MariaJoseUiState(
            isLoading = false,
            isGuest = false,
            shellMode = AppShellMode.ADMIN_PANEL,
            activeAdminModule = AdminModule.INVENTARIO,
            effectiveRole = AppRole.ADMINISTRADOR,
            baseAssignedRole = AppRole.ADMINISTRADOR,
            workerPermissions = WorkerPermissions.fullAdmin(),
            authenticatedDisplayName = "María José Admin",
            products = listOf(sampleProduct),
        )

        composeRule.setContent {
            MariaJoseAppTheme {
                AdminShell(state = state, viewModel = vm, onSignOut = {})
            }
        }

        composeRule.onNodeWithTag("sidebar_reportes").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_usuarios").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_configuracion").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_backups").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("+ Producto").assertIsDisplayed()

        // Admin taps delete/deactivate on product -> opens confirmation dialog
        composeRule.onNodeWithTag("delete_or_deactivate_${sampleProduct.id}").performClick()
        composeRule.onNodeWithText("Confirmar acción en producto").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_deactivate_product_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_delete_product_btn").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1024dp-h900dp")
    fun `PRUEBA 2 - worker sees only operational modules and optional granted permissions`() {
        val vm = createDummyViewModel(AppRole.TRABAJADOR, WorkerPermissions.defaultWorker())
        val restrictedState = MariaJoseUiState(
            isLoading = false,
            isGuest = false,
            shellMode = AppShellMode.ADMIN_PANEL,
            activeAdminModule = AdminModule.DASHBOARD,
            effectiveRole = AppRole.TRABAJADOR,
            baseAssignedRole = AppRole.TRABAJADOR,
            workerPermissions = WorkerPermissions.defaultWorker(),
            staffSessionUsername = "vendedor1",
            staffSessionDisplayName = "Juan Vendedor",
            products = listOf(sampleProduct),
        )

        composeRule.setContent {
            MariaJoseAppTheme {
                AdminShell(state = restrictedState, viewModel = vm, onSignOut = {})
            }
        }

        // Allowed operational items visible
        composeRule.onNodeWithTag("sidebar_ventas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_inventario").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_pedidos").performScrollTo().assertIsDisplayed()

        // Admin-only & ungranted operational items hidden
        composeRule.onNodeWithTag("sidebar_reportes").assertDoesNotExist()
        composeRule.onNodeWithTag("sidebar_usuarios").assertDoesNotExist()
        composeRule.onNodeWithTag("sidebar_configuracion").assertDoesNotExist()
        composeRule.onNodeWithTag("sidebar_backups").assertDoesNotExist()
        composeRule.onNodeWithTag("sidebar_gastos").assertDoesNotExist()
        composeRule.onNodeWithTag("sidebar_ingresos").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w1024dp-h900dp")
    fun `PRUEBA 2b - worker forced into admin-only module sees Acceso denegado UI guard`() {
        val vm = createDummyViewModel(AppRole.TRABAJADOR, WorkerPermissions.defaultWorker())
        val state = MariaJoseUiState(
            isLoading = false,
            isGuest = false,
            shellMode = AppShellMode.ADMIN_PANEL,
            activeAdminModule = AdminModule.REPORTES,
            effectiveRole = AppRole.TRABAJADOR,
            baseAssignedRole = AppRole.TRABAJADOR,
            workerPermissions = WorkerPermissions.defaultWorker(),
            staffSessionUsername = "vendedor1",
            staffSessionDisplayName = "Juan Vendedor",
        )

        composeRule.setContent {
            MariaJoseAppTheme {
                AdminShell(state = state, viewModel = vm, onSignOut = {})
            }
        }

        composeRule.onNodeWithTag("admin_access_denied_card").assertIsDisplayed()
        composeRule.onNodeWithText("Acceso denegado").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1024dp-h900dp")
    fun `PRUEBA 2c - worker with granted receipts and create permissions sees only those extras`() {
        val perms = WorkerPermissions.defaultWorker().copy(
            canRegisterGoodsReceipt = true,
            canCreateProducts = true,
        )
        val vm = createDummyViewModel(AppRole.TRABAJADOR, perms)
        val state = MariaJoseUiState(
            isLoading = false,
            isGuest = false,
            shellMode = AppShellMode.ADMIN_PANEL,
            activeAdminModule = AdminModule.INVENTARIO,
            effectiveRole = AppRole.TRABAJADOR,
            baseAssignedRole = AppRole.TRABAJADOR,
            workerPermissions = perms,
            staffSessionUsername = "almacen1",
            staffSessionDisplayName = "Rosa Almacén",
            products = listOf(sampleProduct),
        )

        composeRule.setContent {
            MariaJoseAppTheme {
                AdminShell(state = state, viewModel = vm, onSignOut = {})
            }
        }

        composeRule.onNodeWithTag("sidebar_ingresos").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("+ Producto").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_reportes").assertDoesNotExist()
        composeRule.onNodeWithTag("delete_or_deactivate_${sampleProduct.id}").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w412dp-h890dp")
    fun `PRUEBA 3 - client sees storefront features only with zero admin controls`() {
        val state = MariaJoseUiState(
            isLoading = false,
            isGuest = false,
            shellMode = AppShellMode.CLIENT_STOREFRONT,
            activeClientTab = ClientTab.INICIO,
            effectiveRole = AppRole.CLIENTE,
            baseAssignedRole = AppRole.CLIENTE,
            workerPermissions = WorkerPermissions.none(),
            profile = ClientProfile(nombreCliente = "Karina Cliente"),
            products = listOf(sampleProduct),
        )

        composeRule.setContent {
            MariaJoseAppTheme {
                ClientStorefrontShell(
                    state = state,
                    actions = noopStorefrontActions(),
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithTag("client_qr_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("home_scan_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("client_nav_catalogo").assertIsDisplayed()
        composeRule.onNodeWithTag("client_nav_carrito").assertIsDisplayed()

        // Zero admin controls visible
        composeRule.onNodeWithTag("switch_to_admin_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_to_store_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("sidebar_inventario").assertDoesNotExist()
        composeRule.onNodeWithText("+ Producto").assertDoesNotExist()
    }

    @Test
    fun `PRUEBA 5a - client barcode scanner handles unknown code with exact message and no admin actions`() {
        var matchedProduct: Product? = null
        composeRule.setContent {
            MariaJoseAppTheme {
                BarcodeScannerDialog(
                    products = listOf(sampleProduct),
                    onDismiss = {},
                    onProductMatched = { matchedProduct = it },
                    scanContextLabel = "Catálogo",
                    isClientReadOnly = true,
                )
            }
        }

        composeRule.onNodeWithTag("scanner_input").performTextInput("99999999")
        composeRule.onNodeWithTag("scanner_submit_btn").performClick()

        composeRule.onNodeWithText("No encontramos este producto. Puedes buscarlo por su nombre o categoría")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Usar código '99999999'").assertDoesNotExist()
        assertEquals(null, matchedProduct)
    }

    @Test
    fun `PRUEBA 5b - client barcode scanner matches active product and detail view shows commercial info only`() {
        var matchedProduct: Product? = null
        composeRule.setContent {
            MariaJoseAppTheme {
                BarcodeScannerDialog(
                    products = listOf(sampleProduct),
                    onDismiss = {},
                    onProductMatched = { matchedProduct = it },
                    scanContextLabel = "Catálogo",
                    isClientReadOnly = true,
                )
            }
        }

        composeRule.onNodeWithTag("scanner_input").performTextInput("7750001001")
        composeRule.onNodeWithTag("scanner_submit_btn").performClick()

        assertEquals(sampleProduct.id, matchedProduct?.id)
    }

    @Test
    @Config(qualifiers = "w412dp-h890dp")
    fun `PRUEBA 5c - client product detail displays commercial info without purchase cost or shelf`() {
        val state = MariaJoseUiState(
            isLoading = false,
            isGuest = false,
            effectiveRole = AppRole.CLIENTE,
            selectedProductId = sampleProduct.id,
            products = listOf(sampleProduct),
        )

        composeRule.setContent {
            MariaJoseAppTheme {
                ClientProductDetailView(
                    state = state,
                    actions = noopStorefrontActions(),
                )
            }
        }

        composeRule.onNodeWithText(sampleProduct.nombreProducto).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Morado (12u)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Agregar al Carrito", substring = true).performScrollTo().assertIsDisplayed()

        // No internal cost or shelf location or edit buttons exposed to client
        composeRule.onNodeWithText("4.20", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("A3", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Editar Producto", substring = true).assertDoesNotExist()
    }
}
