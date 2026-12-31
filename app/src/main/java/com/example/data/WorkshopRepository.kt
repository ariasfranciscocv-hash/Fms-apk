package com.example.data

import android.content.Context
import com.example.auth.AdminConfig
import com.example.model.Client
import com.example.model.Coupon
import com.example.model.ServiceOrder
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val FIRESTORE_DATABASE_ID =
    "ai-studio-android-fmsautom-86eb8938-4948-48d2-a15b-5869be4c0e62"

data class WorkshopCloudConfig(
    val numeroActivo: String = "",
    val nombreTaller: String = "",
    val firma: String = ""
)

class WorkshopRepository(private val db: FirebaseFirestore) {
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(FirebaseApp.getInstance(), FIRESTORE_DATABASE_ID)
    )

    private val auth = Firebase.auth
    private val ordersCollection = "solicitudes"
    private val couponsCollection = "cupones"
    private val clientsCollection = "clientes"
    private val configCollection = "configuracion"
    private val whatsappConfigDocId = "whatsapp"

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para conectarte a Firestore.")
    }

    private fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return AdminConfig.isAdmin(user.uid, user.email, user.isEmailVerified)
    }

    fun getCurrentMexicoCityTime(): String {
        return try {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX"))
            sdf.timeZone = TimeZone.getTimeZone("America/Mexico_City")
            sdf.format(Date())
        } catch (_: Exception) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        }
    }

    private fun formatMexicoCityDate(timestamp: Timestamp): String {
        return try {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale("es", "MX"))
            sdf.timeZone = TimeZone.getTimeZone("America/Mexico_City")
            sdf.format(timestamp.toDate())
        } catch (_: Exception) {
            ""
        }
    }

    // --- ÓRDENES / SOLICITUDES (addSnapshotListener) ---

    fun observeOrders(): Flow<List<ServiceOrder>> = callbackFlow {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            close(e)
            return@callbackFlow
        }
        val query = if (isCurrentUserAdmin()) {
            db.collection(ordersCollection)
        } else {
            db.collection(ordersCollection).whereEqualTo("userId", uid)
        }
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, ordersCollection)
                }
                close(error)
                return@addSnapshotListener
            }
            val orders = snapshot?.documents.orEmpty().mapNotNull { doc ->
                try {
                    doc.toObject(
                        ServiceOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, doc.reference.path)
                    null
                }
            }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            trySend(orders)
        }
        awaitClose { registration.remove() }
    }

    suspend fun createOrder(
        orderId: String,
        clientName: String,
        clientPhone: String,
        vehicleInfo: String,
        category: String,
        faultOrService: String,
        clientId: String = ""
    ): Result<Unit> {
        var docPath = "$ordersCollection/$orderId"
        return try {
            val uid = requireUserId()
            val safeName = clientName.trim().take(120)
            val safePhone = clientPhone.trim().take(30)
            val safeVehicle = vehicleInfo.trim().take(200)
            val safeCategory = category.trim().take(80)
            val safeFault = faultOrService.trim().take(1000)
            val safeClientId = clientId.trim().take(128)
            require(safeName.isNotEmpty() && safePhone.isNotEmpty() && safeVehicle.isNotEmpty()) {
                "Nombre, teléfono y vehículo son obligatorios."
            }
            val docRef = db.collection(ordersCollection).document(orderId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "clientName" to safeName,
                "clientPhone" to safePhone,
                "vehicleInfo" to safeVehicle,
                "category" to safeCategory,
                "faultOrService" to safeFault,
                "date" to getCurrentMexicoCityTime(),
                "status" to "Nueva",
                "diagnosis" to "",
                "quoteAmount" to 0.0,
                "internalNotes" to "Registro manual en taller FMS.",
                "photos" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeClientId.isNotEmpty()) {
                payload["clientId"] = safeClientId
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderDetails(
        orderId: String,
        newStatus: String,
        diagnosis: String,
        quoteAmount: Double,
        internalNotes: String
    ): Result<Unit> {
        var docPath = "$ordersCollection/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "El folio de la orden no puede estar vacío." }
            val safeQuote = quoteAmount.coerceIn(0.0, 10000000.0)
            val docRef = db.collection(ordersCollection).document(orderId)
            docPath = docRef.path
            val updates = mapOf(
                "status" to newStatus,
                "diagnosis" to diagnosis.trim().take(2000),
                "quoteAmount" to safeQuote,
                "internalNotes" to internalNotes.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> {
        var docPath = "$ordersCollection/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "El folio de la orden no puede estar vacío." }
            val docRef = db.collection(ordersCollection).document(orderId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- CUPONES (addSnapshotListener) ---

    fun observeCoupons(): Flow<List<Coupon>> = callbackFlow {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            close(e)
            return@callbackFlow
        }
        val query = if (isCurrentUserAdmin()) {
            db.collection(couponsCollection)
        } else {
            db.collection(couponsCollection).whereEqualTo("userId", uid)
        }
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, couponsCollection)
                }
                close(error)
                return@addSnapshotListener
            }
            val coupons = snapshot?.documents.orEmpty().mapNotNull { doc ->
                try {
                    doc.toCouponSafe()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, doc.reference.path)
                    null
                }
            }.sortedByDescending { it.fechaCreacion?.toDate()?.time ?: 0L }
            trySend(coupons)
        }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toCouponSafe(): Coupon {
        val rawFechaCreacion = get("fechaCreacion", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val rawCreatedAt = get("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val parsedFechaCreacion: Timestamp? = when (rawFechaCreacion) {
            is Timestamp -> rawFechaCreacion
            else -> rawCreatedAt as? Timestamp
        }

        val rawVencimiento = get("fechaVencimiento") ?: get("validUntil")
        val parsedVencimiento: String = when (rawVencimiento) {
            is String -> rawVencimiento
            is Timestamp -> formatMexicoCityDate(rawVencimiento)
            else -> ""
        }

        val parsedImagenUrl = (get("imagenUrl") as? String)
            ?: (get("urlImagen") as? String)
            ?: ""

        return Coupon(
            id = id,
            userId = getString("userId").orEmpty(),
            titulo = getString("titulo") ?: getString("title").orEmpty(),
            descuento = getString("descuento") ?: getString("discountText").orEmpty(),
            codigo = getString("codigo") ?: getString("code").orEmpty(),
            description = getString("description") ?: getString("descripcion").orEmpty(),
            imagenUrl = parsedImagenUrl,
            activo = getBoolean("activo") ?: getBoolean("active") ?: true,
            fechaCreacion = parsedFechaCreacion,
            fechaVencimiento = parsedVencimiento,
            updatedAt = get("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) as? Timestamp
        )
    }

    suspend fun saveCoupon(
        couponId: String,
        codigo: String,
        titulo: String,
        descuento: String,
        imagenUrl: String,
        fechaVencimiento: String = "",
        description: String = "",
        activo: Boolean = true
    ): Result<Unit> {
        var docPath = "$couponsCollection/$couponId"
        return try {
            val uid = requireUserId()
            val safeCodigo = codigo.trim().uppercase().take(20)
            val safeTitulo = titulo.trim().take(120)
            val safeDescuento = descuento.trim().take(60)
            val safeDescription = description.trim().take(500)
            val safeImagenUrl = imagenUrl.trim().take(2000)
            val safeVencimiento = fechaVencimiento.trim().take(40)
            require(safeCodigo.isNotEmpty() && safeTitulo.isNotEmpty() && safeDescuento.isNotEmpty()) {
                "Completa el código, título y descuento del cupón."
            }
            val docRef = db.collection(couponsCollection).document(couponId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "titulo" to safeTitulo,
                "descuento" to safeDescuento,
                "codigo" to safeCodigo,
                "description" to safeDescription,
                "imagenUrl" to safeImagenUrl,
                "activo" to activo,
                "fechaCreacion" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeVencimiento.isNotEmpty()) {
                payload["fechaVencimiento"] = safeVencimiento
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCoupon(
        couponId: String,
        titulo: String,
        descuento: String,
        imagenUrl: String,
        fechaVencimiento: String,
        description: String,
        activo: Boolean
    ): Result<Unit> {
        var docPath = "$couponsCollection/$couponId"
        return try {
            requireUserId()
            val safeTitulo = titulo.trim().take(120)
            val safeDescuento = descuento.trim().take(60)
            require(couponId.isNotBlank() && safeTitulo.isNotEmpty() && safeDescuento.isNotEmpty()) {
                "Título y descuento son obligatorios."
            }
            val docRef = db.collection(couponsCollection).document(couponId)
            docPath = docRef.path
            val updates = mapOf(
                "titulo" to safeTitulo,
                "descuento" to safeDescuento,
                "description" to description.trim().take(500),
                "imagenUrl" to imagenUrl.trim().take(2000),
                "fechaVencimiento" to fechaVencimiento.trim().take(40),
                "activo" to activo,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCouponActive(couponId: String, active: Boolean): Result<Unit> {
        var docPath = "$couponsCollection/$couponId"
        return try {
            requireUserId()
            require(couponId.isNotBlank()) { "El ID del cupón no puede estar vacío." }
            val docRef = db.collection(couponsCollection).document(couponId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "activo" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCoupon(couponId: String): Result<Unit> {
        var docPath = "$couponsCollection/$couponId"
        return try {
            requireUserId()
            require(couponId.isNotBlank()) { "El ID del cupón no puede estar vacío." }
            val docRef = db.collection(couponsCollection).document(couponId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- CLIENTES (addSnapshotListener) ---

    fun observeClients(): Flow<List<Client>> = callbackFlow {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            close(e)
            return@callbackFlow
        }
        val query = if (isCurrentUserAdmin()) {
            db.collection(clientsCollection)
        } else {
            db.collection(clientsCollection).whereEqualTo("userId", uid)
        }
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, clientsCollection)
                }
                close(error)
                return@addSnapshotListener
            }
            val clients = snapshot?.documents.orEmpty().mapNotNull { doc ->
                try {
                    doc.toObject(
                        Client::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, doc.reference.path)
                    null
                }
            }.sortedBy { it.name.lowercase(Locale.getDefault()) }
            trySend(clients)
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveClient(
        clientId: String,
        name: String,
        phone: String,
        altPhone: String,
        email: String,
        notes: String
    ): Result<String> {
        var docPath = "$clientsCollection/$clientId"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(120)
            val safePhone = phone.trim().take(30)
            require(safeName.isNotEmpty() && safePhone.isNotEmpty()) {
                "Nombre y WhatsApp principal son obligatorios."
            }
            val docRef = db.collection(clientsCollection).document(clientId)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "phone" to safePhone,
                "altPhone" to altPhone.trim().take(30),
                "email" to email.trim().take(150),
                "notes" to notes.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateClient(
        clientId: String,
        name: String,
        phone: String,
        altPhone: String,
        email: String,
        notes: String
    ): Result<Unit> {
        var docPath = "$clientsCollection/$clientId"
        return try {
            requireUserId()
            val safeName = name.trim().take(120)
            val safePhone = phone.trim().take(30)
            require(clientId.isNotBlank() && safeName.isNotEmpty() && safePhone.isNotEmpty()) {
                "Nombre y WhatsApp principal son obligatorios."
            }
            val docRef = db.collection(clientsCollection).document(clientId)
            docPath = docRef.path
            val updates = mapOf(
                "name" to safeName,
                "phone" to safePhone,
                "altPhone" to altPhone.trim().take(30),
                "email" to email.trim().take(150),
                "notes" to notes.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(clientId: String): Result<Unit> {
        var docPath = "$clientsCollection/$clientId"
        return try {
            requireUserId()
            require(clientId.isNotBlank()) { "El ID del cliente no puede estar vacío." }
            val docRef = db.collection(clientsCollection).document(clientId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- CONFIGURACIÓN ---

    suspend fun fetchWorkshopConfig(): Result<WorkshopCloudConfig?> {
        val docPath = "$configCollection/$whatsappConfigDocId"
        return try {
            requireUserId()
            val snap = db.collection(configCollection).document(whatsappConfigDocId).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val data = snap.data ?: emptyMap()
                Result.success(
                    WorkshopCloudConfig(
                        numeroActivo = data["numeroActivo"] as? String ?: "",
                        nombreTaller = data["nombreTaller"] as? String ?: "",
                        firma = data["firma"] as? String ?: ""
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveWorkshopConfig(
        numeroActivo: String,
        nombreTaller: String,
        firma: String
    ): Result<Unit> {
        val docPath = "$configCollection/$whatsappConfigDocId"
        return try {
            requireUserId()
            val payload = mapOf(
                "numeroActivo" to numeroActivo.trim().take(30),
                "nombreTaller" to nombreTaller.trim().take(120),
                "firma" to firma.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(configCollection).document(whatsappConfigDocId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
