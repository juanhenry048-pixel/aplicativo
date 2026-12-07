package com.example.domain

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthGateResult
import com.example.auth.StaffCredentialStore
import com.example.data.model.AdminModule
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.data.model.Product
import com.example.data.model.WorkerPermissions
import com.example.data.repository.BoutiqueRepository
import com.example.data.repository.CommercialAndClientRepository
import com.example.ui.viewmodel.MariaJoseViewModel
import com.example.util.OfficialReportType
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleAccessControlTest {

    private lateinit var app: Application
    private lateinit var firestore: FirebaseFirestore
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("mj_staff_credentials_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val fbApp = if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder()
                    .setApplicationId("com.aistudio.mariajoseapp.test")
                    .setProjectId("demo-mj-test")
                    .setApiKey("fake-test-key")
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

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `worker permissions persist and update per worker in StaffCredentialStore`() {
        val store = StaffCredentialStore(app)
        store.setupFirstAdmin("admin_mj", "AdminPass2026")
        val initialPerms = WorkerPermissions(
            canSellPos = true,
            canScanProducts = true,
            canManageOrders = true,
            canRegisterGoodsReceipt = true,
            canCreateProducts = true,
            canEditProducts = false,
            canAdjustStock = false,
            canManageCash = false,
            canProcessReturns = false,
        )
        val created = store.authorizeAndCreateWorker(
            adminUsername = "admin_mj",
            adminPassword = "AdminPass2026",
            workerUsername = "cajero1",
            workerDisplayName = "Juan Pérez",
            workerPassword = "WorkerPass1",
            permissions = initialPerms,
        )
        assertTrue(created is AuthGateResult.Success)
        assertEquals(initialPerms, (created as AuthGateResult.Success).permissions)

        val verified = store.verifyWorker("cajero1", "WorkerPass1") as AuthGateResult.Success
        assertTrue(verified.permissions.canRegisterGoodsReceipt)
        assertTrue(verified.permissions.canCreateProducts)
        assertFalse(verified.permissions.canAdjustStock)

        val workerId = store.listWorkers().single().id
        val updatedPerms = initialPerms.copy(canAdjustStock = true, canManageCash = true)
        assertNotNull(store.updateWorkerPermissions(workerId, updatedPerms))

        val reVerified = store.verifyWorker("cajero1", "WorkerPass1") as AuthGateResult.Success
        assertTrue(reVerified.permissions.canAdjustStock)
        assertTrue(reVerified.permissions.canManageCash)
    }

    @Test
    fun `business logic separates admin worker and client module access strictly`() {
        // Admin sees everything
        AdminModule.entries.forEach { mod ->
            assertTrue(BusinessLogic.canAccessAdminModule(AppRole.ADMINISTRADOR, WorkerPermissions.defaultWorker(), mod))
            assertNull(BusinessLogic.resolveModuleAccessError(AppRole.ADMINISTRADOR, WorkerPermissions.defaultWorker(), mod))
        }

        // Default Worker sees only POS, Inventario (read-only lookup), Pedidos, Acerca
        val defaultWorker = WorkerPermissions.defaultWorker()
        assertTrue(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.DASHBOARD))
        assertTrue(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.VENTAS))
        assertTrue(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.INVENTARIO))
        assertTrue(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.PEDIDOS))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.INGRESOS))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.CAJA))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.DEVOLUCIONES))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.REPORTES))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.GASTOS))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.USUARIOS))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, defaultWorker, AdminModule.BACKUPS))

        // Enabling optional operational perms unlocks those specific modules only
        val stockWorker = defaultWorker.copy(canRegisterGoodsReceipt = true, canManageCash = true)
        assertTrue(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, stockWorker, AdminModule.INGRESOS))
        assertTrue(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, stockWorker, AdminModule.CAJA))
        assertFalse(BusinessLogic.canAccessAdminModule(AppRole.TRABAJADOR, stockWorker, AdminModule.REPORTES))

        // Client is denied every AdminModule
        AdminModule.entries.forEach { mod ->
            assertFalse(BusinessLogic.canAccessAdminModule(AppRole.CLIENTE, WorkerPermissions.none(), mod))
            assertNotNull(BusinessLogic.resolveModuleAccessError(AppRole.CLIENTE, WorkerPermissions.none(), mod))
        }
    }

    @Test
    fun `PRUEBA 4 - client attempting admin routes or mutations is rejected with Acceso denegado`() = runTest(testDispatcher) {
        val vm = MariaJoseViewModel(
            application = app,
            userId = "client-uid-1",
            userDisplayName = "Karina Cliente",
            userEmail = "karina@gmail.com",
            entryRole = AppRole.CLIENTE,
            verifiedStaffGate = false,
            initialWorkerPermissions = WorkerPermissions.none(),
            repo = BoutiqueRepository(firestore),
            commRepo = CommercialAndClientRepository(firestore),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.switchShell(AppShellMode.ADMIN_PANEL)
        assertEquals(AppShellMode.CLIENT_STOREFRONT, vm.uiState.value.shellMode)
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        vm.openAdminModule(AdminModule.INVENTARIO)
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        vm.openAdminModule(AdminModule.REPORTES)
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        vm.saveProduct(Product(nombreProducto = "Producto No Autorizado", precioVenta = 10.0))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        vm.exportOfficialReport(app, OfficialReportType.VENTAS)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        vm.exportBackupJson(app)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))

        collectJob.cancel()
    }

    @Test
    fun `worker attempting admin-only or ungranted operational actions is rejected`() = runTest(testDispatcher) {
        val vm = MariaJoseViewModel(
            application = app,
            userId = "worker-uid-1",
            userDisplayName = "María José Tienda",
            userEmail = "tienda@mariajose.pe",
            entryRole = AppRole.TRABAJADOR,
            verifiedStaffGate = true,
            staffUsername = "vendedor1",
            staffDisplayName = "Juan Vendedor",
            initialWorkerPermissions = WorkerPermissions.defaultWorker(),
            repo = BoutiqueRepository(firestore),
            commRepo = CommercialAndClientRepository(firestore),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Permitted module works
        vm.openAdminModule(AdminModule.VENTAS)
        assertEquals(AdminModule.VENTAS, vm.uiState.value.activeAdminModule)
        assertNull(vm.uiState.value.snackbarMessage)

        // Admin-only module blocked
        vm.openAdminModule(AdminModule.REPORTES)
        assertEquals(AdminModule.VENTAS, vm.uiState.value.activeAdminModule)
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        // Optional module without permission blocked
        vm.openAdminModule(AdminModule.INGRESOS)
        assertEquals(AdminModule.VENTAS, vm.uiState.value.activeAdminModule)
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        // Create product without canCreateProducts blocked
        vm.saveProduct(Product(id = "", nombreProducto = "Sin Permiso", precioVenta = 5.0))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))
        vm.clearMessage()

        // Delete product blocked for worker
        vm.deleteProduct(Product(id = "p1", nombreProducto = "Existente"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.snackbarMessage.orEmpty().contains("Acceso denegado", ignoreCase = true))

        collectJob.cancel()
    }
}
