package com.example.data

import android.content.Context
import com.example.R
import com.example.auth.AdminConfig
import com.example.model.Coupon
import com.example.model.ServiceOrder
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class WorkshopCloudConfig(
    val numeroActivo: String = "",
    val nombreTaller: String = "",
    val firma: String = ""
)

class WorkshopRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val ordersCollection = "solicitudes"
    private val couponsCollection = "cupones"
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

    fun observeOrders(): Flow<List<ServiceOrder>> = flow {
        val uid = requireUserId()
        val isAdmin = isCurrentUserAdmin()
        val query = if (isAdmin) {
            db.collection(ordersCollection)
        } else {
            db.collection(ordersCollection).whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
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
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, ordersCollection)
                    }
                    throw error
                }
        )
    }

    fun observeCoupons(): Flow<List<Coupon>> = flow {
        val uid = requireUserId()
        val isAdmin = isCurrentUserAdmin()
        val query = if (isAdmin) {
            db.collection(couponsCollection)
        } else {
            db.collection(couponsCollection).whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toCouponSafe()
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.GET, doc.reference.path)
                            null
                        }
                    }.sortedByDescending { it.fechaCreacion?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, couponsCollection)
                    }
                    throw error
                }
        )
    }

    suspend fun createOrder(
        orderId: String,
        clientName: String,
        clientPhone: String,
        vehicleInfo: String,
        category: String,
        faultOrService: String
    ): Result<Unit> {
        var docPath = "$ordersCollection/$orderId"
        return try {
            val uid = requireUserId()
            val safeName = clientName.trim().take(120)
            val safePhone = clientPhone.trim().take(30)
            val safeVehicle = vehicleInfo.trim().take(200)
            val safeCategory = category.trim().take(80)
            val safeFault = faultOrService.trim().take(1000)
            require(safeName.isNotEmpty() && safePhone.isNotEmpty() && safeVehicle.isNotEmpty()) {
                "Nombre, teléfono y vehículo son obligatorios."
            }
            val docRef = db.collection(ordersCollection).document(orderId)
            docPath = docRef.path
            val payload = mapOf(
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

    private fun formatMexicoCityDate(timestamp: Timestamp): String {
        return try {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale("es", "MX"))
            sdf.timeZone = TimeZone.getTimeZone("America/Mexico_City")
            sdf.format(timestamp.toDate())
        } catch (_: Exception) {
            ""
        }
    }

    private fun DocumentSnapshot.toCouponSafe(): Coupon {
        val rawFechaCreacion = get("fechaCreacion", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val rawCreatedAt = get("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val parsedFechaCreacion: Timestamp? = when (rawFechaCreacion) {
            is Timestamp -> rawFechaCreacion
            else -> rawCreatedAt as? Timestamp
        }

        val rawVencimiento = get("fechaVencimiento")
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
            titulo = getString("titulo").orEmpty(),
            descuento = getString("descuento").orEmpty(),
            codigo = getString("codigo").orEmpty(),
            imagenUrl = parsedImagenUrl,
            activo = getBoolean("activo") ?: true,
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
        fechaVencimiento: String = ""
    ): Result<Unit> {
        var docPath = "$couponsCollection/$couponId"
        return try {
            val uid = requireUserId()
            val safeCodigo = codigo.trim().uppercase().take(20)
            val safeTitulo = titulo.trim().take(120)
            val safeDescuento = descuento.trim().take(60)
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
                "imagenUrl" to safeImagenUrl,
                "activo" to true,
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
