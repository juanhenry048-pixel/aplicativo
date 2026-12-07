package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AuditLog
import com.example.data.model.BackupMetaEntry
import com.example.data.model.BannerItem
import com.example.data.model.CartItem
import com.example.data.model.CatalogDefaults
import com.example.data.model.CatalogImportEntry
import com.example.data.model.ClientAddress
import com.example.data.model.ClientPreferences
import com.example.data.model.ClientProfile
import com.example.data.model.Customer
import com.example.data.model.NotificationItem
import com.example.data.model.Product
import com.example.data.model.Promotion
import com.example.data.model.SchoolList
import com.example.data.model.StaffUserEntry
import com.example.data.model.StoreConfig
import com.example.data.model.Supplier
import com.example.data.model.SupportTicket
import com.example.data.model.TaxonomyItem
import com.example.domain.BusinessLogic
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CommercialAndClientRepository(
    internal val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    internal val auth = Firebase.auth
    internal val support = FirestoreSupport(db, auth)

    fun observeCustomers(uid: String): Flow<List<Customer>> =
        support.observeList(uid, "customers") { list -> list.sortedBy { it.nombreCliente.lowercase() } }

    fun observePromotions(uid: String): Flow<List<Promotion>> =
        support.observeList(uid, "promotions") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeSchoolLists(uid: String): Flow<List<SchoolList>> =
        support.observeList(uid, "schoolLists") { list -> list.sortedBy { it.colegioNombre.lowercase() } }

    fun observeTaxonomies(uid: String): Flow<List<TaxonomyItem>> =
        support.observeList(uid, "taxonomies") { list -> list.sortedBy { it.nombre.lowercase() } }

    fun observeAddresses(uid: String): Flow<List<ClientAddress>> =
        support.observeList(uid, "addresses") { list -> list.sortedByDescending { it.esPrincipal } }

    fun observeSupportTickets(uid: String): Flow<List<SupportTicket>> =
        support.observeList(uid, "supportTickets") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> =
        support.observeList(uid, "notifications") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeAuditLogs(uid: String): Flow<List<AuditLog>> =
        support.observeList(uid, "auditLogs") { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeBanners(uid: String): Flow<List<BannerItem>> =
        support.observeList(uid, "banners") { list -> list.sortedBy { it.orden } }

    fun observeStoreConfig(uid: String): Flow<StoreConfig?> = support.observeDoc(uid, "settings", "store")
    fun observePreferences(uid: String): Flow<ClientPreferences?> = support.observeDoc(uid, "settings", "preferences")
    fun observeProfile(uid: String): Flow<ClientProfile?> = support.observeDoc(uid, "settings", "profile")

    fun observeCart(uid: String): Flow<List<CartItem>> = flow {
        val path = "users/$uid/settings/cart"
        emitAll(
            support.settingsDoc(uid, "cart").snapshots()
                .map { snap ->
                    if (!snap.exists()) emptyList()
                    else {
                        @Suppress("UNCHECKED_CAST")
                        val raw = snap.get("items") as? List<Map<String, Any?>> ?: emptyList()
                        raw.map { m ->
                            CartItem(
                                productoId = m["productoId"] as? String ?: "",
                                codigoProducto = m["codigoProducto"] as? String ?: "",
                                nombreProducto = m["nombreProducto"] as? String ?: "",
                                categoria = m["categoria"] as? String ?: "",
                                colorSeleccionado = m["colorSeleccionado"] as? String ?: "",
                                precioVenta = (m["precioVenta"] as? Number)?.toDouble() ?: 0.0,
                                cantidad = (m["cantidad"] as? Number)?.toInt() ?: 1,
                            )
                        }
                    }
                }
                .catch { e ->
                    support.logStreamErrorIfActive(e, OperationType.GET, path, uid)
                    throw e
                }
        )
    }

    fun observeFavorites(uid: String): Flow<Set<String>> = flow {
        val path = "users/$uid/settings/favorites"
        emitAll(
            support.settingsDoc(uid, "favorites").snapshots()
                .map { snap ->
                    if (!snap.exists()) emptySet()
                    else {
                        @Suppress("UNCHECKED_CAST")
                        (snap.get("productIds") as? List<String>)?.toSet() ?: emptySet()
                    }
                }
                .catch { e ->
                    support.logStreamErrorIfActive(e, OperationType.GET, path, uid)
                    throw e
                }
        )
    }

    fun observeStaffUsers(uid: String): Flow<List<StaffUserEntry>> = flow {
        val path = "users/$uid/settings/users"
        emitAll(
            support.settingsDoc(uid, "users").snapshots()
                .map { snap ->
                    @Suppress("UNCHECKED_CAST")
                    val raw = snap.get("users") as? List<Map<String, Any?>> ?: emptyList()
                    raw.map { m ->
                        StaffUserEntry(
                            correo = m["correo"] as? String ?: "",
                            nombre = m["nombre"] as? String ?: "",
                            rol = m["rol"] as? String ?: "TRABAJADOR",
                            estado = m["estado"] as? String ?: "Activo",
                        )
                    }
                }
                .catch { e ->
                    support.logStreamErrorIfActive(e, OperationType.GET, path, uid)
                    throw e
                }
        )
    }

    fun observeImportHistory(uid: String): Flow<List<CatalogImportEntry>> = flow {
        val path = "users/$uid/settings/importsHistory"
        emitAll(
            support.settingsDoc(uid, "importsHistory").snapshots()
                .map { snap ->
                    @Suppress("UNCHECKED_CAST")
                    val raw = snap.get("entries") as? List<Map<String, Any?>> ?: emptyList()
                    raw.map { m ->
                        CatalogImportEntry(
                            nombreArchivo = m["nombreArchivo"] as? String ?: "",
                            fuente = m["fuente"] as? String ?: "",
                            filasTotales = (m["filasTotales"] as? Number)?.toInt() ?: 0,
                            creados = (m["creados"] as? Number)?.toInt() ?: 0,
                            actualizados = (m["actualizados"] as? Number)?.toInt() ?: 0,
                            errores = (m["errores"] as? Number)?.toInt() ?: 0,
                            fechaLima = m["fechaLima"] as? String ?: "",
                        )
                    }
                }
                .catch { e ->
                    support.logStreamErrorIfActive(e, OperationType.GET, path, uid)
                    throw e
                }
        )
    }

    fun observeBackupsHistory(uid: String): Flow<List<BackupMetaEntry>> = flow {
        val path = "users/$uid/settings/backupsHistory"
        emitAll(
            support.settingsDoc(uid, "backupsHistory").snapshots()
                .map { snap ->
                    @Suppress("UNCHECKED_CAST")
                    val raw = snap.get("entries") as? List<Map<String, Any?>> ?: emptyList()
                    raw.map { m ->
                        BackupMetaEntry(
                            nombreArchivo = m["nombreArchivo"] as? String ?: "",
                            fechaGeneracion = m["fechaGeneracion"] as? String ?: "",
                            tamanoBytes = (m["tamanoBytes"] as? Number)?.toLong() ?: 0L,
                            hashSha256 = m["hashSha256"] as? String ?: "",
                            estado = m["estado"] as? String ?: "",
                        )
                    }
                }
                .catch { e ->
                    support.logStreamErrorIfActive(e, OperationType.GET, path, uid)
                    throw e
                }
        )
    }

    // =========================================================================
    // CUSTOMERS & LOYALTY
    // =========================================================================
    suspend fun saveCustomer(customer: Customer, actorName: String): Result<String> {
        return try {
            val uid = support.requireUserId()
            val ref = if (customer.id.isBlank()) support.col(uid, "customers").document() else support.col(uid, "customers").document(customer.id)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "nombreCliente" to customer.nombreCliente.trim().take(120),
                "tipoDocumento" to customer.tipoDocumento,
                "numeroDocumento" to customer.numeroDocumento.trim().take(20),
                "telefono" to customer.telefono.trim().take(30),
                "correo" to customer.correo.trim().take(120),
                "ciudad" to customer.ciudad.trim().ifEmpty { CatalogDefaults.DEFAULT_CITY }.take(80),
                "puntosActuales" to customer.puntosActuales.coerceAtLeast(0),
                "puntosAcumuladosHistorico" to customer.puntosAcumuladosHistorico.coerceAtLeast(0),
                "nivelCliente" to BusinessLogic.computeLoyaltyLevel(customer.puntosAcumuladosHistorico),
                "comprasTotales" to BusinessLogic.round2(customer.comprasTotales),
                "cantidadCompras" to customer.cantidadCompras.coerceAtLeast(0),
                "esClienteFrecuente" to customer.esClienteFrecuente,
                "estado" to customer.estado,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            if (customer.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "CREAR_CLIENTE", "clientes", ref.id, customer.nombreCliente)
            } else {
                batch.update(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "EDITAR_CLIENTE", "clientes", ref.id, customer.nombreCliente)
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/customers")
            Result.failure(e)
        }
    }

    suspend fun adjustLoyaltyPoints(customer: Customer, deltaPoints: Int, reason: String, actorName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            val newCurrent = (customer.puntosActuales + deltaPoints).coerceAtLeast(0)
            val newHistorical = if (deltaPoints > 0) customer.puntosAcumuladosHistorico + deltaPoints else customer.puntosAcumuladosHistorico
            val batch = db.batch()
            batch.update(
                support.col(uid, "customers").document(customer.id),
                mapOf(
                    "puntosActuales" to newCurrent,
                    "puntosAcumuladosHistorico" to newHistorical,
                    "nivelCliente" to BusinessLogic.computeLoyaltyLevel(newHistorical),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            support.appendAuditToBatch(batch, uid, actorName, "AJUSTAR_PUNTOS", "clientes", customer.id, "${customer.nombreCliente}: $deltaPoints pts ($reason)")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/customers/${customer.id}")
            Result.failure(e)
        }
    }

    // =========================================================================
    // PROMOTIONS, SCHOOL LISTS & TAXONOMIES
    // =========================================================================
    suspend fun savePromotion(promo: Promotion, actorName: String): Result<String> {
        return try {
            val uid = support.requireUserId()
            val ref = if (promo.id.isBlank()) support.col(uid, "promotions").document() else support.col(uid, "promotions").document(promo.id)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "nombrePromocion" to promo.nombrePromocion.trim().take(120),
                "tipoDescuento" to promo.tipoDescuento,
                "valorDescuento" to BusinessLogic.round2(promo.valorDescuento.coerceAtLeast(0.0)),
                "cantidadMinima" to promo.cantidadMinima.coerceAtLeast(1),
                "aplicaA" to promo.aplicaA,
                "categoria" to promo.categoria,
                "productoId" to promo.productoId,
                "productoNombre" to promo.productoNombre,
                "soloFrecuentes" to promo.soloFrecuentes,
                "fechaInicio" to promo.fechaInicio,
                "fechaFin" to promo.fechaFin,
                "estado" to promo.estado,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            if (promo.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "CREAR_PROMO", "promociones", ref.id, promo.nombrePromocion)
            } else {
                batch.update(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "EDITAR_PROMO", "promociones", ref.id, promo.nombrePromocion)
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/promotions")
            Result.failure(e)
        }
    }

    suspend fun saveSchoolList(schoolList: SchoolList, actorName: String): Result<String> {
        return try {
            val uid = support.requireUserId()
            val ref = if (schoolList.id.isBlank()) support.col(uid, "schoolLists").document() else support.col(uid, "schoolLists").document(schoolList.id)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "colegioNombre" to schoolList.colegioNombre.trim().take(120),
                "gradoNombre" to schoolList.gradoNombre.trim().take(80),
                "nivel" to schoolList.nivel,
                "anioEscolar" to schoolList.anioEscolar.coerceIn(2020, 2100),
                "estado" to schoolList.estado,
                "items" to schoolList.items.map { item ->
                    mapOf(
                        "productoId" to item.productoId,
                        "codigoProducto" to item.codigoProducto,
                        "nombreProducto" to item.nombreProducto,
                        "cantidadRequerida" to item.cantidadRequerida,
                        "observacion" to item.observacion,
                    )
                },
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            if (schoolList.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "CREAR_LISTA_ESCOLAR", "listas_escolares", ref.id, "${schoolList.colegioNombre} - ${schoolList.gradoNombre}")
            } else {
                batch.update(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "EDITAR_LISTA_ESCOLAR", "listas_escolares", ref.id, "${schoolList.colegioNombre} - ${schoolList.gradoNombre}")
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/schoolLists")
            Result.failure(e)
        }
    }

    suspend fun saveTaxonomy(item: TaxonomyItem, actorName: String): Result<String> {
        return try {
            val uid = support.requireUserId()
            val ref = if (item.id.isBlank()) support.col(uid, "taxonomies").document() else support.col(uid, "taxonomies").document(item.id)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "tipo" to item.tipo,
                "nombre" to item.nombre.trim().take(80),
                "parentNombre" to item.parentNombre.trim().take(80),
                "descripcion" to item.descripcion.trim().take(160),
                "estado" to item.estado,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            if (item.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, payload)
            } else {
                batch.update(ref, payload)
            }
            support.appendAuditToBatch(batch, uid, actorName, "GUARDAR_TAXONOMIA", "catalogos", ref.id, "${item.tipo}: ${item.nombre}")
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/taxonomies")
            Result.failure(e)
        }
    }

    suspend fun saveBanner(banner: BannerItem, actorName: String): Result<String> {
        return try {
            val uid = support.requireUserId()
            require(banner.titulo.trim().isNotEmpty()) { "El título del banner es obligatorio." }
            val ref = if (banner.id.isBlank()) support.col(uid, "banners").document() else support.col(uid, "banners").document(banner.id)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "titulo" to banner.titulo.trim().take(120),
                "subtitulo" to banner.subtitulo.trim().take(240),
                "textoBoton" to banner.textoBoton.trim().ifEmpty { "Explorar" }.take(60),
                "imagenUrl" to banner.imagenUrl.trim().take(500),
                "accionTipo" to banner.accionTipo.ifBlank { "Tab" },
                "accionDestino" to banner.accionDestino.trim().ifEmpty { "CATALOGO" }.take(120),
                "orden" to banner.orden.coerceIn(0, 1000),
                "activo" to banner.activo,
                "fechaInicio" to banner.fechaInicio.take(10),
                "fechaFin" to banner.fechaFin.take(10),
                "colorAcentoHex" to banner.colorAcentoHex.ifBlank { "#701880" }.take(12),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            if (banner.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "CREAR_BANNER", "banners", ref.id, banner.titulo)
            } else {
                batch.update(ref, payload)
                support.appendAuditToBatch(batch, uid, actorName, "EDITAR_BANNER", "banners", ref.id, banner.titulo)
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/banners")
            Result.failure(e)
        }
    }

    suspend fun deleteBanner(banner: BannerItem, actorName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            val batch = db.batch()
            batch.delete(support.col(uid, "banners").document(banner.id))
            support.appendAuditToBatch(batch, uid, actorName, "ELIMINAR_BANNER", "banners", banner.id, banner.titulo)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/banners/${banner.id}")
            Result.failure(e)
        }
    }

    // =========================================================================
    // CLIENT PORTAL: CART, FAVORITES, ADDRESSES, PROFILE, PREFERENCES, SUPPORT
    // =========================================================================
    suspend fun saveCart(items: List<CartItem>): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            support.upsertSettings(
                uid,
                "cart",
                mapOf(
                    "items" to items.map { item ->
                        mapOf(
                            "productoId" to item.productoId,
                            "codigoProducto" to item.codigoProducto,
                            "nombreProducto" to item.nombreProducto,
                            "categoria" to item.categoria,
                            "colorSeleccionado" to item.colorSeleccionado,
                            "precioVenta" to item.precioVenta,
                            "cantidad" to item.cantidad,
                        )
                    }
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/settings/cart")
            Result.failure(e)
        }
    }

    suspend fun saveFavorites(productIds: Set<String>): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            support.upsertSettings(uid, "favorites", mapOf("productIds" to productIds.toList()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/settings/favorites")
            Result.failure(e)
        }
    }

    suspend fun saveAddress(address: ClientAddress, existingAddresses: List<ClientAddress>): Result<String> {
        return try {
            val uid = support.requireUserId()
            val ref = if (address.id.isBlank()) support.col(uid, "addresses").document() else support.col(uid, "addresses").document(address.id)
            val batch = db.batch()
            if (address.esPrincipal) {
                existingAddresses.filter { it.id != ref.id && it.esPrincipal }.forEach { other ->
                    batch.update(
                        support.col(uid, "addresses").document(other.id),
                        mapOf("esPrincipal" to false, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
            }
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "alias" to address.alias.trim().take(60),
                "direccion" to address.direccion.trim().take(200),
                "referencia" to address.referencia.trim().take(160),
                "ciudad" to address.ciudad.trim().ifEmpty { CatalogDefaults.DEFAULT_CITY }.take(80),
                "tipoDireccion" to address.tipoDireccion,
                "esPrincipal" to address.esPrincipal,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (address.id.isBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, payload)
            } else {
                batch.update(ref, payload)
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/addresses")
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            support.col(uid, "addresses").document(addressId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/addresses/$addressId")
            Result.failure(e)
        }
    }

    suspend fun saveProfile(profile: ClientProfile, customers: List<Customer>): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            val docNum = profile.numeroDocumento.trim()
            if (docNum.isNotEmpty()) {
                val duplicate = customers.firstOrNull {
                    it.numeroDocumento.equals(docNum, ignoreCase = true) && !it.correo.equals(profile.correo, ignoreCase = true)
                }
                require(duplicate == null) { "El documento $docNum ya está registrado en otro cliente." }
            }
            val currentEmail = auth.currentUser?.email.orEmpty()
            val canHoldAdminRole = currentEmail.equals(CatalogDefaults.OWNER_ADMIN_EMAIL, ignoreCase = true)
            val safeRole = if (canHoldAdminRole) profile.rolAsignado else "CLIENTE"
            val safePreview = if (canHoldAdminRole) profile.previewRole else "CLIENTE"
            support.upsertSettings(
                uid,
                "profile",
                mapOf(
                    "nombreCliente" to profile.nombreCliente.trim().take(120),
                    "tipoDocumento" to profile.tipoDocumento,
                    "numeroDocumento" to docNum.take(20),
                    "telefono" to profile.telefono.trim().take(30),
                    "correo" to profile.correo.trim(),
                    "ciudad" to profile.ciudad.trim().ifEmpty { CatalogDefaults.DEFAULT_CITY },
                    "rolAsignado" to safeRole,
                    "previewRole" to safePreview,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/settings/profile")
            Result.failure(e)
        }
    }

    suspend fun savePreferences(prefs: ClientPreferences): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            support.upsertSettings(
                uid,
                "preferences",
                mapOf(
                    "apariencia" to prefs.apariencia,
                    "tamanoTexto" to prefs.tamanoTexto,
                    "mejorarLegibilidad" to prefs.mejorarLegibilidad,
                    "vistaCompacta" to prefs.vistaCompacta,
                    "respetarPreferenciasDispositivo" to prefs.respetarPreferenciasDispositivo,
                    "notifPedidos" to prefs.notifPedidos,
                    "notifOfertas" to prefs.notifOfertas,
                    "notifStock" to prefs.notifStock,
                    "notifPuntos" to prefs.notifPuntos,
                    "notifSoporte" to prefs.notifSoporte,
                    "aceptaComunicaciones" to prefs.aceptaComunicaciones,
                    "solicitudEliminacionPendiente" to prefs.solicitudEliminacionPendiente,
                    "solicitudEliminacionMotivo" to prefs.solicitudEliminacionMotivo,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/settings/preferences")
            Result.failure(e)
        }
    }

    suspend fun createSupportTicket(
        motivo: String,
        detalle: String,
        telefono: String,
        correo: String,
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            val seq = support.nextSequence(uid, "soporte")
            val codigo = BusinessLogic.formatSoporteCode(seq)
            val batch = db.batch()
            val ref = support.col(uid, "supportTickets").document()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "codigoTicket" to codigo,
                    "motivo" to motivo.trim().take(100),
                    "detalle" to detalle.trim().take(1000),
                    "telefonoContacto" to telefono.trim().take(30),
                    "correoContacto" to correo.trim().take(120),
                    "estado" to "Abierto",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                support.col(uid, "notifications").document(),
                mapOf(
                    "userId" to uid,
                    "titulo" to "Ticket $codigo registrado",
                    "mensaje" to "Recibimos tu consulta: $motivo. Nuestro equipo te responderá pronto.",
                    "tipo" to "SOPORTE",
                    "leida" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(codigo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/supportTickets")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            support.col(uid, "notifications").document(notificationId).update(
                mapOf("leida" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun saveStoreConfig(config: StoreConfig, actorName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            support.upsertSettings(
                uid,
                "store",
                mapOf(
                    "nombreComercial" to config.nombreComercial.trim(),
                    "nombreCorto" to config.nombreCorto.trim(),
                    "rucTienda" to config.rucTienda.trim(),
                    "direccionTienda" to config.direccionTienda.trim(),
                    "telefonoTienda" to config.telefonoTienda.trim(),
                    "whatsappTienda" to config.whatsappTienda.trim(),
                    "moneda" to "PEN",
                    "simboloMoneda" to config.simboloMoneda.ifBlank { "S/" },
                    "tasaIgv" to config.tasaIgv,
                    "preciosIncluyenIgv" to config.preciosIncluyenIgv,
                    "puntosPorSol" to config.puntosPorSol,
                    "solesPorPunto" to config.solesPorPunto,
                    "yapeNumero" to config.yapeNumero.trim(),
                    "yapeTitular" to config.yapeTitular.trim(),
                    "bannerActivo" to config.bannerActivo,
                    "bannerTitulo" to config.bannerTitulo.trim(),
                    "bannerSubtitulo" to config.bannerSubtitulo.trim(),
                    "bannerTextoBoton" to config.bannerTextoBoton.trim(),
                    "bannerFechaInicio" to config.bannerFechaInicio,
                    "bannerFechaFin" to config.bannerFechaFin,
                    "deliveryActivo" to config.deliveryActivo,
                    "recojoActivo" to config.recojoActivo,
                    "costoDelivery" to config.costoDelivery.coerceAtLeast(0.0),
                    "requiereCajaAbierta" to config.requiereCajaAbierta,
                    "politicaDevoluciones" to config.politicaDevoluciones.trim(),
                )
            )
            val batch = db.batch()
            support.appendAuditToBatch(batch, uid, actorName, "ACTUALIZAR_CONFIG", "configuracion", "store", "Actualizó configuración global")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/settings/store")
            Result.failure(e)
        }
    }

    suspend fun saveStaffUsers(users: List<StaffUserEntry>, actorName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            support.upsertSettings(
                uid,
                "users",
                mapOf(
                    "users" to users.map { u ->
                        mapOf(
                            "correo" to u.correo.trim(),
                            "nombre" to u.nombre.trim(),
                            "rol" to u.rol,
                            "estado" to u.estado,
                        )
                    }
                )
            )
            val batch = db.batch()
            support.appendAuditToBatch(batch, uid, actorName, "GESTION_USUARIOS", "usuarios", "users", "Actualizó lista de ${users.size} usuarios RBAC")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/settings/users")
            Result.failure(e)
        }
    }

    suspend fun executeCatalogImport(
        fileName: String,
        source: String,
        newProducts: List<Product>,
        updatedProducts: List<Product>,
        errorCount: Int,
        existingHistory: List<CatalogImportEntry>,
        actorName: String,
        overwriteExistingPrices: Boolean = false,
        overwriteExistingStock: Boolean = true,
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            // Chunk Firestore batch writes below 450 operations limit
            val allOperations = mutableListOf<() -> com.google.firebase.firestore.WriteBatch>()
            var batch = db.batch()
            var opsInBatch = 0

            fun flushIfNeeded() {
                if (opsInBatch >= 400) {
                    val ready = batch
                    allOperations += { ready }
                    batch = db.batch()
                    opsInBatch = 0
                }
            }

            newProducts.forEach { p ->
                flushIfNeeded()
                val ref = support.col(uid, "products").document()
                val cleanSalePrice = BusinessLogic.round2(p.precioVenta.coerceAtLeast(0.0))
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "codigoProducto" to p.codigoProducto,
                        "codigoBarras" to p.codigoBarras,
                        "codigoQr" to p.codigoQr,
                        "nombreProducto" to p.nombreProducto,
                        "nombreNormalizado" to BusinessLogic.normalizeProductName(p.nombreProducto),
                        "descripcion" to p.descripcion.take(1000),
                        "caracteristicas" to p.caracteristicas.take(1000),
                        "categoria" to p.categoria,
                        "subcategoria" to p.subcategoria,
                        "marca" to p.marca,
                        "proveedorId" to p.proveedorId,
                        "proveedorNombre" to p.proveedorNombre,
                        "presentacion" to p.presentacion,
                        "unidadMedida" to p.unidadMedida,
                        "tallaModelo" to p.tallaModelo,
                        "coloresDisponibles" to p.coloresDisponibles.take(20),
                        "variantes" to p.variantes.take(50).map { v ->
                            mapOf(
                                "nombre" to v.nombre,
                                "imagenUrl" to v.imagenUrl,
                                "stockActual" to v.stockActual.coerceAtLeast(0),
                                "skuVariante" to v.skuVariante,
                                "codigoBarras" to v.codigoBarras,
                                "precioVenta" to BusinessLogic.round2(v.precioVenta.coerceAtLeast(0.0)),
                                "tallaModelo" to v.tallaModelo,
                                "estado" to v.estado,
                            )
                        },
                        "galeriaUrls" to p.galeriaUrls.take(15),
                        "precioVenta" to cleanSalePrice,
                        "precioAnterior" to 0.0,
                        "precioCompraReferencia" to BusinessLogic.round2(p.precioCompraReferencia),
                        "igvAplicable" to p.igvAplicable,
                        "stockActual" to p.stockActual.coerceAtLeast(0),
                        "stockMinimo" to p.stockMinimo.coerceAtLeast(0),
                        "cantidadReservada" to 0,
                        "estante" to p.estante,
                        "nivel" to p.nivel,
                        "posicion" to p.posicion,
                        "imagenUrl" to p.imagenUrl.take(500),
                        "pendienteImagen" to p.imagenUrl.isBlank(),
                        "requiereCompletarPrecio" to (cleanSalePrice <= 0.0),
                        "destacado" to false,
                        "estado" to p.estado,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                opsInBatch++
            }
            updatedProducts.forEach { p ->
                if (p.id.isNotBlank()) {
                    flushIfNeeded()
                    val updates = mutableMapOf<String, Any>(
                        "precioCompraReferencia" to BusinessLogic.round2(p.precioCompraReferencia),
                        "subcategoria" to p.subcategoria,
                        "marca" to p.marca,
                        "presentacion" to p.presentacion,
                        "unidadMedida" to p.unidadMedida,
                        "tallaModelo" to p.tallaModelo,
                        "igvAplicable" to p.igvAplicable,
                        "coloresDisponibles" to p.coloresDisponibles.take(20),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (p.proveedorId.isNotBlank()) updates["proveedorId"] = p.proveedorId
                    if (p.proveedorNombre.isNotBlank()) updates["proveedorNombre"] = p.proveedorNombre
                    if (p.codigoQr.isNotBlank()) updates["codigoQr"] = p.codigoQr
                    if (overwriteExistingStock) {
                        updates["stockActual"] = p.stockActual.coerceAtLeast(0)
                    }
                    if (overwriteExistingPrices && p.precioVenta > 0.0) {
                        updates["precioVenta"] = BusinessLogic.round2(p.precioVenta)
                        updates["requiereCompletarPrecio"] = false
                    }
                    if (p.descripcion.isNotBlank()) updates["descripcion"] = p.descripcion.take(1000)
                    if (p.caracteristicas.isNotBlank()) updates["caracteristicas"] = p.caracteristicas.take(1000)
                    if (p.imagenUrl.isNotBlank()) {
                        updates["imagenUrl"] = p.imagenUrl.take(500)
                        updates["pendienteImagen"] = false
                    }
                    batch.update(support.col(uid, "products").document(p.id), updates)
                    opsInBatch++
                }
            }
            support.appendAuditToBatch(batch, uid, actorName, "IMPORTAR_CATALOGO", "importaciones_catalogo", fileName, "Importó $fileName ($source): ${newProducts.size} nuevos, ${updatedProducts.size} actualizados")
            allOperations += { batch }
            allOperations.forEach { it().commit().await() }

            val entry = CatalogImportEntry(
                nombreArchivo = fileName,
                fuente = source,
                filasTotales = newProducts.size + updatedProducts.size + errorCount,
                creados = newProducts.size,
                actualizados = updatedProducts.size,
                errores = errorCount,
                fechaLima = BusinessLogic.formatLimaDateTime(System.currentTimeMillis()),
            )
            val updatedEntries = (listOf(entry) + existingHistory).take(20)
            support.upsertSettings(
                uid,
                "importsHistory",
                mapOf(
                    "entries" to updatedEntries.map { e ->
                        mapOf(
                            "nombreArchivo" to e.nombreArchivo,
                            "fuente" to e.fuente,
                            "filasTotales" to e.filasTotales,
                            "creados" to e.creados,
                            "actualizados" to e.actualizados,
                            "errores" to e.errores,
                            "fechaLima" to e.fechaLima,
                        )
                    }
                )
            )
            Result.success("Importación completada: ${newProducts.size} creados, ${updatedProducts.size} actualizados.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/imports")
            Result.failure(e)
        }
    }

    suspend fun executeSuppliersImport(
        fileName: String,
        source: String,
        newSuppliers: List<Supplier>,
        updatedSuppliers: List<Supplier>,
        errorCount: Int,
        existingHistory: List<CatalogImportEntry>,
        actorName: String,
    ): Result<String> {
        return try {
            val uid = support.requireUserId()
            val allOperations = mutableListOf<() -> com.google.firebase.firestore.WriteBatch>()
            var batch = db.batch()
            var opsInBatch = 0

            fun flushIfNeeded() {
                if (opsInBatch >= 400) {
                    val ready = batch
                    allOperations += { ready }
                    batch = db.batch()
                    opsInBatch = 0
                }
            }

            newSuppliers.forEach { s ->
                flushIfNeeded()
                val code = s.codigoProveedor.ifBlank {
                    BusinessLogic.formatProveedorCode(support.nextSequence(uid, "proveedores"))
                }
                val ref = support.col(uid, "suppliers").document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "codigoProveedor" to code.take(30),
                        "ruc" to s.ruc.trim(),
                        "razonSocial" to s.razonSocial.trim().take(160),
                        "nombreComercial" to s.nombreComercial.trim().take(120),
                        "nombreContacto" to s.nombreContacto.trim().take(120),
                        "rubro" to s.rubro.trim().ifEmpty { "Librería y Útiles" }.take(80),
                        "productosSuministrados" to s.productosSuministrados.trim().take(300),
                        "estadoSunat" to s.estadoSunat,
                        "condicionSunat" to s.condicionSunat,
                        "estadoVerificacion" to s.estadoVerificacion,
                        "direccionFiscal" to s.direccionFiscal.trim().take(200),
                        "distrito" to s.distrito.trim().take(80),
                        "provincia" to s.provincia.trim().take(80),
                        "departamento" to s.departamento.trim().take(80),
                        "telefono" to s.telefono.trim().take(30),
                        "whatsapp" to s.whatsapp.trim().take(30),
                        "correo" to s.correo.trim().take(120),
                        "paginaWeb" to s.paginaWeb.trim().take(160),
                        "condicionesPago" to s.condicionesPago.trim().ifEmpty { "Contado" }.take(60),
                        "observaciones" to s.observaciones.trim().take(400),
                        "estado" to if (s.estado == "Inactivo") "Inactivo" else "Activo",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                opsInBatch++
            }

            updatedSuppliers.forEach { s ->
                if (s.id.isNotBlank()) {
                    flushIfNeeded()
                    batch.update(
                        support.col(uid, "suppliers").document(s.id),
                        mapOf(
                            "razonSocial" to s.razonSocial.trim().take(160),
                            "nombreComercial" to s.nombreComercial.trim().take(120),
                            "nombreContacto" to s.nombreContacto.trim().take(120),
                            "rubro" to s.rubro.trim().ifEmpty { "Librería y Útiles" }.take(80),
                            "productosSuministrados" to s.productosSuministrados.trim().take(300),
                            "direccionFiscal" to s.direccionFiscal.trim().take(200),
                            "distrito" to s.distrito.trim().take(80),
                            "provincia" to s.provincia.trim().take(80),
                            "departamento" to s.departamento.trim().take(80),
                            "telefono" to s.telefono.trim().take(30),
                            "whatsapp" to s.whatsapp.trim().take(30),
                            "correo" to s.correo.trim().take(120),
                            "paginaWeb" to s.paginaWeb.trim().take(160),
                            "condicionesPago" to s.condicionesPago.trim().ifEmpty { "Contado" }.take(60),
                            "observaciones" to s.observaciones.trim().take(400),
                            "estado" to if (s.estado == "Inactivo") "Inactivo" else "Activo",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    opsInBatch++
                }
            }

            support.appendAuditToBatch(batch, uid, actorName, "IMPORTAR_PROVEEDORES", "proveedores", fileName, "Importó $fileName ($source): ${newSuppliers.size} nuevos, ${updatedSuppliers.size} actualizados")
            allOperations += { batch }
            allOperations.forEach { it().commit().await() }

            val entry = CatalogImportEntry(
                nombreArchivo = fileName,
                fuente = "Proveedores ($source)",
                filasTotales = newSuppliers.size + updatedSuppliers.size + errorCount,
                creados = newSuppliers.size,
                actualizados = updatedSuppliers.size,
                errores = errorCount,
                fechaLima = BusinessLogic.formatLimaDateTime(System.currentTimeMillis()),
            )
            val updatedEntries = (listOf(entry) + existingHistory).take(20)
            support.upsertSettings(
                uid,
                "importsHistory",
                mapOf(
                    "entries" to updatedEntries.map { e ->
                        mapOf(
                            "nombreArchivo" to e.nombreArchivo,
                            "fuente" to e.fuente,
                            "filasTotales" to e.filasTotales,
                            "creados" to e.creados,
                            "actualizados" to e.actualizados,
                            "errores" to e.errores,
                            "fechaLima" to e.fechaLima,
                        )
                    }
                )
            )
            Result.success("Proveedores importados: ${newSuppliers.size} creados, ${updatedSuppliers.size} actualizados.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/suppliers")
            Result.failure(e)
        }
    }

    suspend fun recordBackupMetadata(entry: BackupMetaEntry, existing: List<BackupMetaEntry>, actorName: String): Result<Unit> {
        return try {
            val uid = support.requireUserId()
            val updated = (listOf(entry) + existing).take(20)
            support.upsertSettings(
                uid,
                "backupsHistory",
                mapOf(
                    "entries" to updated.map { b ->
                        mapOf(
                            "nombreArchivo" to b.nombreArchivo,
                            "fechaGeneracion" to b.fechaGeneracion,
                            "tamanoBytes" to b.tamanoBytes,
                            "hashSha256" to b.hashSha256,
                            "estado" to b.estado,
                        )
                    }
                )
            )
            val batch = db.batch()
            support.appendAuditToBatch(batch, uid, actorName, "GENERAR_BACKUP", "copias_seguridad", entry.nombreArchivo, "SHA-256: ${entry.hashSha256.take(16)}...")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/backups")
            Result.failure(e)
        }
    }
}
