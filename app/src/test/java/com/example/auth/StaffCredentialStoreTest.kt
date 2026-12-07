package com.example.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StaffCredentialStoreTest {

    private lateinit var context: Context
    private var fakeNowMs: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("mj_staff_credentials_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        fakeNowMs = 1_700_000_000_000L
    }

    private fun createStore(): StaffCredentialStore = StaffCredentialStore(context) { fakeNowMs }

    @Test
    fun `fresh store contains zero hardcoded default credentials`() {
        val store = createStore()
        assertFalse(store.hasAdminCredential())
        assertFalse(store.hasAnyWorkerCredential())
        assertFalse(store.hasActiveWorkerCredential())
        assertTrue(store.verifyAdmin("admin", "admin123") is AuthGateResult.Failure)
        assertTrue(store.verifyWorker("worker", "123456") is AuthGateResult.Failure)
    }

    @Test
    fun `first admin setup validates inputs verifies and blocks duplicate setup`() {
        val store = createStore()

        assertTrue(store.setupFirstAdmin("ab", "ClaveSegura1") is AuthGateResult.Failure)
        assertTrue(store.setupFirstAdmin("admin user", "ClaveSegura1") is AuthGateResult.Failure)
        assertTrue(store.setupFirstAdmin("mariajose", "12345") is AuthGateResult.Failure)

        val setupRes = store.setupFirstAdmin("MariaJoseAdmin", "MjClave#2026")
        assertTrue(setupRes is AuthGateResult.Success)
        assertTrue(store.hasAdminCredential())

        // Duplicate first-time setup is blocked once configured
        assertTrue(store.setupFirstAdmin("OtroAdmin", "OtraClave123") is AuthGateResult.Failure)

        // Username comparison is trimmed/case-insensitive while password is exact
        val ok = store.verifyAdmin("mariajoseadmin", "MjClave#2026")
        assertTrue(ok is AuthGateResult.Success)
        assertEquals(AppRole.ADMINISTRADOR, (ok as AuthGateResult.Success).role)

        assertTrue(store.verifyAdmin("MariaJoseAdmin", "mjclave#2026") is AuthGateResult.Failure)
    }

    @Test
    fun `brute force lockout activates after five failed admin attempts and resets after cooldown`() {
        val store = createStore()
        store.setupFirstAdmin("admin_mj", "SuperClave99")

        repeat(4) {
            val res = store.verifyAdmin("admin_mj", "Incorrecta")
            assertTrue(res is AuthGateResult.Failure)
            assertEquals(0L, (res as AuthGateResult.Failure).lockedSecondsRemaining)
        }

        val fifth = store.verifyAdmin("admin_mj", "Incorrecta")
        assertTrue(fifth is AuthGateResult.Failure)
        assertTrue((fifth as AuthGateResult.Failure).lockedSecondsRemaining > 0L)

        // Even correct password is rejected during lockout
        val blockedEvenCorrect = store.verifyAdmin("admin_mj", "SuperClave99")
        assertTrue(blockedEvenCorrect is AuthGateResult.Failure)
        assertTrue((blockedEvenCorrect as AuthGateResult.Failure).lockedSecondsRemaining > 0L)

        // Advance clock past 30s lockout
        fakeNowMs += StaffCredentialStore.LOCKOUT_DURATION_MS + 1_000L
        val unlocked = store.verifyAdmin("admin_mj", "SuperClave99")
        assertTrue(unlocked is AuthGateResult.Success)
    }

    @Test
    fun `admin can rotate credentials and isolate worker accounts`() {
        val store = createStore()
        store.setupFirstAdmin("jefe_mj", "ClaveInicial1")

        // Rotating requires current password
        assertTrue(
            store.updateAdminCredential("jefe_mj", "MalaClave", "nuevo_jefe", "NuevaClave2") is AuthGateResult.Failure
        )
        assertTrue(
            store.updateAdminCredential("jefe_mj", "ClaveInicial1", "nuevo_jefe", "NuevaClave2") is AuthGateResult.Success
        )
        assertTrue(store.verifyAdmin("jefe_mj", "ClaveInicial1") is AuthGateResult.Failure)
        assertTrue(store.verifyAdmin("nuevo_jefe", "NuevaClave2") is AuthGateResult.Success)

        // Create worker authorized by Admin
        assertTrue(
            store.authorizeAndCreateWorker("nuevo_jefe", "WrongPass", "caja1", "Ana Caja", "CajaPass1") is AuthGateResult.Failure
        )
        val workerCreated = store.authorizeAndCreateWorker("nuevo_jefe", "NuevaClave2", "caja1", "Ana Caja", "CajaPass1")
        assertTrue(workerCreated is AuthGateResult.Success)
        assertTrue(store.hasActiveWorkerCredential())

        // Cross-role isolation
        assertTrue(store.verifyAdmin("caja1", "CajaPass1") is AuthGateResult.Failure)
        assertTrue(store.verifyWorker("nuevo_jefe", "NuevaClave2") is AuthGateResult.Failure)

        val workerOk = store.verifyWorker("caja1", "CajaPass1")
        assertTrue(workerOk is AuthGateResult.Success)
        assertEquals(AppRole.TRABAJADOR, (workerOk as AuthGateResult.Success).role)

        // Deactivate and delete worker
        val workerId = store.listWorkers().single().id
        store.setWorkerActive(workerId, false)
        assertFalse(store.hasActiveWorkerCredential())
        assertTrue(store.verifyWorker("caja1", "CajaPass1") is AuthGateResult.Failure)

        store.deleteWorker(workerId)
        assertFalse(store.hasAnyWorkerCredential())
    }
}
