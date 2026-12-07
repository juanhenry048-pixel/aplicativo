package com.example.auth

import android.content.Context
import android.util.Base64
import com.example.data.model.AppRole
import com.example.data.model.WorkerPermissions
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class WorkerCredentialSummary(
    val id: String,
    val username: String,
    val displayName: String,
    val active: Boolean,
    val updatedAtMs: Long,
    val permissions: WorkerPermissions = WorkerPermissions.defaultWorker(),
)

sealed interface AuthGateResult {
    data class Success(
        val role: AppRole,
        val username: String,
        val displayName: String,
        val permissions: WorkerPermissions = if (role == AppRole.ADMINISTRADOR) {
            WorkerPermissions.fullAdmin()
        } else {
            WorkerPermissions.defaultWorker()
        },
    ) : AuthGateResult

    data class Failure(
        val message: String,
        val lockedSecondsRemaining: Long = 0L,
    ) : AuthGateResult
}

/**
 * Cryptographic local credential store for ADMINISTRADOR and TRABAJADOR portal gates.
 *
 * Security invariants:
 * - Zero hardcoded default passwords or pre-seeded credentials.
 * - Salted PBKDF2 hashing (PBKDF2WithHmacSHA256, fallback PBKDF2WithHmacSHA1 on API 24-25)
 *   with 120,000 iterations and 16-byte SecureRandom salt.
 * - Constant-time hash comparison using MessageDigest.isEqual.
 * - Per-portal brute-force lockout (5 consecutive failed attempts -> 30s cooldown).
 */
class StaffCredentialStore(
    context: Context,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val random = SecureRandom()

    fun hasAdminCredential(): Boolean = readAdminRecord() != null

    fun getAdminUsername(): String? = readAdminRecord()?.optString("username")?.takeIf { it.isNotBlank() }

    fun hasAnyWorkerCredential(): Boolean = readWorkerRecords().isNotEmpty()

    fun hasActiveWorkerCredential(): Boolean = readWorkerRecords().any { it.optBoolean("active", true) }

    fun listWorkers(): List<WorkerCredentialSummary> = readWorkerRecords().map { obj ->
        WorkerCredentialSummary(
            id = obj.optString("id"),
            username = obj.optString("username"),
            displayName = obj.optString("displayName").ifBlank { obj.optString("username") },
            active = obj.optBoolean("active", true),
            updatedAtMs = obj.optLong("updatedAtMs", 0L),
            permissions = parsePermissions(obj.optJSONObject("permissions")),
        )
    }.sortedBy { it.username.lowercase() }

    fun getLockoutRemainingSeconds(role: AppRole): Long {
        val lockKey = lockKeyFor(role)
        val raw = prefs.getString(lockKey, null) ?: return 0L
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return 0L
        val lockedUntil = obj.optLong("lockedUntilMs", 0L)
        val remainingMs = lockedUntil - nowProvider()
        return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L) else 0L
    }

    fun setupFirstAdmin(username: String, password: String): AuthGateResult {
        if (hasAdminCredential()) {
            return AuthGateResult.Failure("Ya existe un usuario Administrador configurado. Inicia sesión con tus credenciales.")
        }
        val validationError = validateCredentials(username, password)
        if (validationError != null) {
            return AuthGateResult.Failure(validationError)
        }
        val cleanUser = username.trim()
        val record = buildCredentialRecord(
            id = "admin",
            username = cleanUser,
            displayName = "Administrador",
            password = password,
            active = true,
        )
        prefs.edit().putString(KEY_ADMIN_RECORD, record.toString()).apply()
        resetLockout(AppRole.ADMINISTRADOR)
        return AuthGateResult.Success(
            role = AppRole.ADMINISTRADOR,
            username = cleanUser,
            displayName = "Administrador",
        )
    }

    fun verifyAdmin(username: String, password: String): AuthGateResult {
        val remaining = getLockoutRemainingSeconds(AppRole.ADMINISTRADOR)
        if (remaining > 0L) {
            return AuthGateResult.Failure(
                message = "Demasiados intentos fallidos. Espera ${remaining}s para volver a intentar.",
                lockedSecondsRemaining = remaining,
            )
        }
        val record = readAdminRecord()
            ?: return AuthGateResult.Failure("No hay credenciales de Administrador configuradas todavía.")

        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return AuthGateResult.Failure("Ingresa tu usuario y contraseña.")
        }

        val expectedUserKey = record.optString("usernameKey")
        val matchesUser = constantTimeEquals(
            cleanUser.lowercase().toByteArray(Charsets.UTF_8),
            expectedUserKey.toByteArray(Charsets.UTF_8),
        )
        val matchesPassword = verifyPasswordAgainstRecord(password, record)

        return if (matchesUser && matchesPassword) {
            resetLockout(AppRole.ADMINISTRADOR)
            AuthGateResult.Success(
                role = AppRole.ADMINISTRADOR,
                username = record.optString("username"),
                displayName = record.optString("displayName").ifBlank { "Administrador" },
            )
        } else {
            val lockSecs = recordFailedAttempt(AppRole.ADMINISTRADOR)
            if (lockSecs > 0L) {
                AuthGateResult.Failure(
                    message = "Credenciales incorrectas. Acceso bloqueado por ${lockSecs}s por seguridad.",
                    lockedSecondsRemaining = lockSecs,
                )
            } else {
                AuthGateResult.Failure("Usuario o contraseña de Administrador incorrectos.")
            }
        }
    }

    fun updateAdminCredential(
        currentUsername: String,
        currentPassword: String,
        newUsername: String,
        newPassword: String,
    ): AuthGateResult {
        val currentCheck = verifyAdmin(currentUsername, currentPassword)
        if (currentCheck is AuthGateResult.Failure) {
            return currentCheck
        }
        val validationError = validateCredentials(newUsername, newPassword)
        if (validationError != null) {
            return AuthGateResult.Failure(validationError)
        }
        val cleanNewUser = newUsername.trim()
        val updated = buildCredentialRecord(
            id = "admin",
            username = cleanNewUser,
            displayName = "Administrador",
            password = newPassword,
            active = true,
        )
        prefs.edit().putString(KEY_ADMIN_RECORD, updated.toString()).apply()
        resetLockout(AppRole.ADMINISTRADOR)
        return AuthGateResult.Success(
            role = AppRole.ADMINISTRADOR,
            username = cleanNewUser,
            displayName = "Administrador",
        )
    }

    fun authorizeAndCreateWorker(
        adminUsername: String,
        adminPassword: String,
        workerUsername: String,
        workerDisplayName: String,
        workerPassword: String,
        permissions: WorkerPermissions = WorkerPermissions.defaultWorker(),
    ): AuthGateResult {
        val adminAuth = verifyAdmin(adminUsername, adminPassword)
        if (adminAuth is AuthGateResult.Failure) {
            return AuthGateResult.Failure(
                message = if (adminAuth.lockedSecondsRemaining > 0L) adminAuth.message
                else "Autorización de Administrador denegada: verifica usuario y contraseña de Administrador.",
                lockedSecondsRemaining = adminAuth.lockedSecondsRemaining,
            )
        }
        return upsertWorkerCredential(
            username = workerUsername,
            displayName = workerDisplayName,
            password = workerPassword,
            active = true,
            permissions = permissions,
        )
    }

    fun upsertWorkerCredential(
        username: String,
        displayName: String,
        password: String,
        active: Boolean = true,
        permissions: WorkerPermissions? = null,
    ): AuthGateResult {
        val cleanUser = username.trim()
        val userValidation = validateUsername(cleanUser)
        if (userValidation != null) {
            return AuthGateResult.Failure(userValidation)
        }
        val existingList = readWorkerRecords().toMutableList()
        val existingIdx = existingList.indexOfFirst {
            it.optString("usernameKey").equals(cleanUser.lowercase(), ignoreCase = false)
        }

        if (existingIdx < 0 && password.isEmpty()) {
            return AuthGateResult.Failure("Ingresa una contraseña para el nuevo Trabajador (mínimo $MIN_PASSWORD_LEN caracteres).")
        }
        if (password.isNotEmpty()) {
            val pwValidation = validatePassword(password)
            if (pwValidation != null) {
                return AuthGateResult.Failure(pwValidation)
            }
        }

        val resolvedPerms = permissions
            ?: if (existingIdx >= 0) parsePermissions(existingList[existingIdx].optJSONObject("permissions"))
            else WorkerPermissions.defaultWorker()

        val cleanDisplay = displayName.trim().ifBlank { cleanUser }
        val newRecord = if (existingIdx >= 0 && password.isEmpty()) {
            JSONObject(existingList[existingIdx].toString()).apply {
                put("username", cleanUser)
                put("usernameKey", cleanUser.lowercase())
                put("displayName", cleanDisplay)
                put("active", active)
                put("permissions", serializePermissions(resolvedPerms))
                put("updatedAtMs", nowProvider())
            }
        } else {
            val id = if (existingIdx >= 0) existingList[existingIdx].optString("id") else UUID.randomUUID().toString()
            buildCredentialRecord(
                id = id,
                username = cleanUser,
                displayName = cleanDisplay,
                password = password,
                active = active,
                permissions = resolvedPerms,
            )
        }

        if (existingIdx >= 0) {
            existingList[existingIdx] = newRecord
        } else {
            existingList.add(newRecord)
        }
        saveWorkerRecords(existingList)
        return AuthGateResult.Success(
            role = AppRole.TRABAJADOR,
            username = cleanUser,
            displayName = cleanDisplay,
            permissions = resolvedPerms,
        )
    }

    fun updateWorkerPermissions(workerId: String, permissions: WorkerPermissions): WorkerCredentialSummary? {
        var updatedSummary: WorkerCredentialSummary? = null
        val updated = readWorkerRecords().map { obj ->
            if (obj.optString("id") == workerId) {
                val next = JSONObject(obj.toString()).apply {
                    put("permissions", serializePermissions(permissions))
                    put("updatedAtMs", nowProvider())
                }
                updatedSummary = WorkerCredentialSummary(
                    id = next.optString("id"),
                    username = next.optString("username"),
                    displayName = next.optString("displayName").ifBlank { next.optString("username") },
                    active = next.optBoolean("active", true),
                    updatedAtMs = next.optLong("updatedAtMs", 0L),
                    permissions = permissions,
                )
                next
            } else {
                obj
            }
        }
        saveWorkerRecords(updated)
        return updatedSummary
    }

    fun setWorkerActive(workerId: String, active: Boolean) {
        val updated = readWorkerRecords().map { obj ->
            if (obj.optString("id") == workerId) {
                JSONObject(obj.toString()).apply {
                    put("active", active)
                    put("updatedAtMs", nowProvider())
                }
            } else {
                obj
            }
        }
        saveWorkerRecords(updated)
    }

    fun deleteWorker(workerId: String) {
        val filtered = readWorkerRecords().filterNot { it.optString("id") == workerId }
        saveWorkerRecords(filtered)
    }

    fun verifyWorker(username: String, password: String): AuthGateResult {
        val remaining = getLockoutRemainingSeconds(AppRole.TRABAJADOR)
        if (remaining > 0L) {
            return AuthGateResult.Failure(
                message = "Demasiados intentos fallidos. Espera ${remaining}s para volver a intentar.",
                lockedSecondsRemaining = remaining,
            )
        }
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return AuthGateResult.Failure("Ingresa tu usuario y contraseña.")
        }
        val workers = readWorkerRecords()
        if (workers.none { it.optBoolean("active", true) }) {
            return AuthGateResult.Failure("No hay cuentas de Trabajador activas. Solicita acceso al Administrador.")
        }

        val cleanKey = cleanUser.lowercase()
        val matched = workers.firstOrNull {
            it.optString("usernameKey") == cleanKey
        }
        if (matched == null) {
            val lockSecs = recordFailedAttempt(AppRole.TRABAJADOR)
            return if (lockSecs > 0L) {
                AuthGateResult.Failure("Acceso bloqueado por ${lockSecs}s tras varios intentos fallidos.", lockSecs)
            } else {
                AuthGateResult.Failure("Usuario o contraseña de Trabajador incorrectos.")
            }
        }
        if (!matched.optBoolean("active", true)) {
            return AuthGateResult.Failure("Esta cuenta de Trabajador está desactivada. Consulta al Administrador.")
        }

        return if (verifyPasswordAgainstRecord(password, matched)) {
            resetLockout(AppRole.TRABAJADOR)
            AuthGateResult.Success(
                role = AppRole.TRABAJADOR,
                username = matched.optString("username"),
                displayName = matched.optString("displayName").ifBlank { matched.optString("username") },
                permissions = parsePermissions(matched.optJSONObject("permissions")),
            )
        } else {
            val lockSecs = recordFailedAttempt(AppRole.TRABAJADOR)
            if (lockSecs > 0L) {
                AuthGateResult.Failure("Credenciales incorrectas. Acceso bloqueado por ${lockSecs}s.", lockSecs)
            } else {
                AuthGateResult.Failure("Usuario o contraseña de Trabajador incorrectos.")
            }
        }
    }

    private fun validateCredentials(username: String, password: String): String? {
        return validateUsername(username) ?: validatePassword(password)
    }

    private fun validateUsername(username: String): String? {
        val clean = username.trim()
        if (clean.length < MIN_USERNAME_LEN || clean.length > MAX_USERNAME_LEN) {
            return "El usuario debe tener entre $MIN_USERNAME_LEN y $MAX_USERNAME_LEN caracteres."
        }
        if (clean.any { it.isWhitespace() }) {
            return "El nombre de usuario no debe contener espacios."
        }
        return null
    }

    private fun validatePassword(password: String): String? {
        if (password.length < MIN_PASSWORD_LEN || password.length > MAX_PASSWORD_LEN) {
            return "La contraseña debe tener entre $MIN_PASSWORD_LEN y $MAX_PASSWORD_LEN caracteres."
        }
        return null
    }

    private fun buildCredentialRecord(
        id: String,
        username: String,
        displayName: String,
        password: String,
        active: Boolean,
        permissions: WorkerPermissions? = null,
    ): JSONObject {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val (algo, hashBytes) = derivePasswordHash(password, salt, ITERATIONS, preferredAlgorithm = null)
        return JSONObject().apply {
            put("id", id)
            put("username", username)
            put("usernameKey", username.lowercase())
            put("displayName", displayName)
            put("active", active)
            if (permissions != null) {
                put("permissions", serializePermissions(permissions))
            }
            put("algo", algo)
            put("iterations", ITERATIONS)
            put("saltB64", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("hashB64", Base64.encodeToString(hashBytes, Base64.NO_WRAP))
            put("updatedAtMs", nowProvider())
        }
    }

    private fun serializePermissions(p: WorkerPermissions): JSONObject = JSONObject().apply {
        put("canSellPos", p.canSellPos)
        put("canManageOrders", p.canManageOrders)
        put("canViewCatalogPricesStock", p.canViewCatalogPricesStock)
        put("canScanProducts", p.canScanProducts)
        put("canRegisterGoodsReceipt", p.canRegisterGoodsReceipt)
        put("canCreateProducts", p.canCreateProducts)
        put("canEditProducts", p.canEditProducts)
        put("canAdjustStock", p.canAdjustStock)
        put("canManageCash", p.canManageCash)
        put("canProcessReturns", p.canProcessReturns)
        put("canManageSuppliers", p.canManageSuppliers)
    }

    private fun parsePermissions(obj: JSONObject?): WorkerPermissions {
        if (obj == null) return WorkerPermissions.defaultWorker()
        return WorkerPermissions(
            canSellPos = obj.optBoolean("canSellPos", true),
            canManageOrders = obj.optBoolean("canManageOrders", true),
            canViewCatalogPricesStock = obj.optBoolean("canViewCatalogPricesStock", true),
            canScanProducts = obj.optBoolean("canScanProducts", true),
            canRegisterGoodsReceipt = obj.optBoolean("canRegisterGoodsReceipt", false),
            canCreateProducts = obj.optBoolean("canCreateProducts", false),
            canEditProducts = obj.optBoolean("canEditProducts", false),
            canAdjustStock = obj.optBoolean("canAdjustStock", false),
            canManageCash = obj.optBoolean("canManageCash", false),
            canProcessReturns = obj.optBoolean("canProcessReturns", false),
            canManageSuppliers = obj.optBoolean("canManageSuppliers", false),
        )
    }

    private fun verifyPasswordAgainstRecord(password: String, record: JSONObject): Boolean {
        val saltB64 = record.optString("saltB64")
        val hashB64 = record.optString("hashB64")
        val algo = record.optString("algo").ifBlank { ALGO_SHA256 }
        val iterations = record.optInt("iterations", ITERATIONS).coerceAtLeast(10_000)
        if (saltB64.isBlank() || hashB64.isBlank()) return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val (_, candidateHash) = derivePasswordHash(password, salt, iterations, preferredAlgorithm = algo)
        return constantTimeEquals(candidateHash, expectedHash)
    }

    private fun derivePasswordHash(
        password: String,
        salt: ByteArray,
        iterations: Int,
        preferredAlgorithm: String?,
    ): Pair<String, ByteArray> {
        val factoryAndAlgo: Pair<String, SecretKeyFactory> = if (preferredAlgorithm != null) {
            preferredAlgorithm to SecretKeyFactory.getInstance(preferredAlgorithm)
        } else {
            try {
                ALGO_SHA256 to SecretKeyFactory.getInstance(ALGO_SHA256)
            } catch (_: NoSuchAlgorithmException) {
                ALGO_SHA1 to SecretKeyFactory.getInstance(ALGO_SHA1)
            }
        }
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            factoryAndAlgo.first to factoryAndAlgo.second.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        return a.size == b.size && MessageDigest.isEqual(a, b)
    }

    private fun readAdminRecord(): JSONObject? {
        val raw = prefs.getString(KEY_ADMIN_RECORD, null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun readWorkerRecords(): List<JSONObject> {
        val raw = prefs.getString(KEY_WORKER_RECORDS, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(it) }
            }
        }
    }

    private fun saveWorkerRecords(records: List<JSONObject>) {
        val arr = JSONArray()
        records.forEach { arr.put(it) }
        prefs.edit().putString(KEY_WORKER_RECORDS, arr.toString()).apply()
    }

    private fun lockKeyFor(role: AppRole): String = "lockout_${role.name}"

    private fun recordFailedAttempt(role: AppRole): Long {
        val lockKey = lockKeyFor(role)
        val raw = prefs.getString(lockKey, null)
        val obj = raw?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
        val prevLockedUntil = obj.optLong("lockedUntilMs", 0L)
        val now = nowProvider()
        val attempts = if (prevLockedUntil in 1..now) 1 else obj.optInt("attempts", 0) + 1
        val lockedUntil = if (attempts >= MAX_FAILED_ATTEMPTS) now + LOCKOUT_DURATION_MS else 0L
        prefs.edit().putString(
            lockKey,
            JSONObject().apply {
                put("attempts", attempts)
                put("lockedUntilMs", lockedUntil)
            }.toString(),
        ).apply()
        return if (lockedUntil > now) ((lockedUntil - now + 999L) / 1000L) else 0L
    }

    private fun resetLockout(role: AppRole) {
        prefs.edit().remove(lockKeyFor(role)).apply()
    }

    companion object {
        private const val PREFS_NAME = "mj_staff_credentials_v1"
        private const val KEY_ADMIN_RECORD = "admin_record"
        private const val KEY_WORKER_RECORDS = "worker_records"
        private const val ALGO_SHA256 = "PBKDF2WithHmacSHA256"
        private const val ALGO_SHA1 = "PBKDF2WithHmacSHA1"
        private const val ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private const val SALT_BYTES = 16
        private const val MIN_USERNAME_LEN = 3
        private const val MAX_USERNAME_LEN = 40
        private const val MIN_PASSWORD_LEN = 6
        private const val MAX_PASSWORD_LEN = 128
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L
    }
}
