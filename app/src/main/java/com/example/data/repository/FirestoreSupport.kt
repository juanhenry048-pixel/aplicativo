package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

internal class FirestoreSupport(
    val db: FirebaseFirestore,
    val auth: FirebaseAuth,
) {
    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a los datos.")

    fun userDoc(uid: String): DocumentReference = db.collection("users").document(uid)

    fun col(uid: String, name: String): CollectionReference = userDoc(uid).collection(name)

    fun settingsDoc(uid: String, docId: String): DocumentReference = col(uid, "settings").document(docId)

    inline fun <reified T : Any> observeList(
        uid: String,
        collectionName: String,
        crossinline sorter: (List<T>) -> List<T> = { it },
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$collectionName"
        emitAll(
            col(uid, collectionName)
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    sorter(items)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    inline fun <reified T : Any> observeDoc(
        uid: String,
        collectionName: String,
        docId: String,
    ): Flow<T?> = flow {
        val path = "users/$uid/$collectionName/$docId"
        emitAll(
            col(uid, collectionName).document(docId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            T::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun upsertSettings(uid: String, docId: String, fields: Map<String, Any>) {
        val docRef = settingsDoc(uid, docId)
        val snap = docRef.get().await()
        val payload = fields.toMutableMap().apply {
            put("userId", uid)
            put("updatedAt", FieldValue.serverTimestamp())
            if (!snap.exists()) {
                put("createdAt", FieldValue.serverTimestamp())
            }
        }
        if (snap.exists()) {
            docRef.update(payload).await()
        } else {
            docRef.set(payload).await()
        }
    }

    suspend fun nextSequence(uid: String, field: String, categoryKey: String? = null): Int {
        val seqRef = settingsDoc(uid, "sequences")
        return db.runTransaction { tx ->
            val snap = tx.get(seqRef)
            if (!snap.exists()) {
                val init = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "ventas" to 0,
                    "pedidos" to 0,
                    "ingresos" to 0,
                    "ordenesCompra" to 0,
                    "devoluciones" to 0,
                    "soporte" to 0,
                    "proveedores" to 0,
                    "productosPorCategoria" to emptyMap<String, Int>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                val nextVal = 1
                if (categoryKey != null) {
                    init["productosPorCategoria"] = mapOf(categoryKey to nextVal)
                } else {
                    init[field] = nextVal
                }
                tx.set(seqRef, init)
                nextVal
            } else {
                if (categoryKey != null) {
                    @Suppress("UNCHECKED_CAST")
                    val existingMap = (snap.get("productosPorCategoria") as? Map<String, Any?>)
                        ?.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 0 }
                        ?.toMutableMap()
                        ?: mutableMapOf()
                    val nextVal = (existingMap[categoryKey] ?: 0) + 1
                    existingMap[categoryKey] = nextVal
                    tx.update(
                        seqRef,
                        mapOf(
                            "productosPorCategoria" to existingMap,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    nextVal
                } else {
                    val current = (snap.get(field) as? Number)?.toInt() ?: 0
                    val nextVal = current + 1
                    tx.update(
                        seqRef,
                        mapOf(
                            field to nextVal,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    nextVal
                }
            }
        }.await()
    }

    fun appendAuditToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        uid: String,
        usuarioNombre: String,
        accion: String,
        entidadAfectada: String,
        registroId: String,
        detalle: String,
    ) {
        val ref = col(uid, "auditLogs").document()
        batch.set(
            ref,
            mapOf(
                "userId" to uid,
                "usuarioNombre" to usuarioNombre.take(120).ifBlank { "Sistema" },
                "accion" to accion.take(60),
                "entidadAfectada" to entidadAfectada.take(60),
                "registroId" to registroId.take(128),
                "detalle" to detalle.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
    }

    fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
