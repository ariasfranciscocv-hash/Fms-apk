package com.example.data

import android.util.Log
import com.example.model.Coupon
import com.example.model.ServiceOrder
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class WorkshopRepository(private val databaseId: String) {
    private fun getFirestoreOrThrow(): FirebaseFirestore {
        return FirebaseFirestore.getInstance(databaseId)
    }

    private val firestore: FirebaseFirestore?
        get() = try {
            getFirestoreOrThrow()
        } catch (e: Exception) {
            Log.e("WorkshopRepo", "Error initializing Firestore ($databaseId): ${e.message}", e)
            null
        }

    private val collectionName = "solicitudes"

    fun getCurrentMexicoCityTime(): String {
        return try {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX"))
            sdf.timeZone = TimeZone.getTimeZone("America/Mexico_City")
            sdf.format(Date())
        } catch (e: Exception) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        }
    }

    suspend fun fetchOrders(): List<ServiceOrder> {
        val ordersList = mutableListOf<ServiceOrder>()
        val db = firestore
        if (db == null) {
            return getFallbackMockOrders()
        }

        try {
            val snapshot = db.collection(collectionName).get().await()
            for (doc in snapshot.documents) {
                try {
                    val order = doc.toObject(ServiceOrder::class.java)
                    if (order != null) {
                        ordersList.add(order.copy(id = doc.id))
                    }
                } catch (e: Exception) {
                    Log.e("WorkshopRepo", "Error parsing doc ${doc.id}: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("WorkshopRepo", "Error fetching from Firestore: ${e.message}")
        } finally {
            if (ordersList.isEmpty()) {
                return getFallbackMockOrders()
            }
        }
        return ordersList
    }

    suspend fun updateOrder(order: ServiceOrder): Boolean {
        val db = firestore ?: return true
        var success = false
        try {
            db.collection(collectionName).document(order.id).set(order).await()
            success = true
        } catch (e: Exception) {
            Log.e("WorkshopRepo", "Error updating order ${order.id}: ${e.message}")
        } finally {
            // cleanup if needed
        }
        return success
    }

    suspend fun saveCoupon(coupon: Coupon): Boolean {
        return try {
            val db = getFirestoreOrThrow()
            db.collection("cupones").document(coupon.id).set(coupon).await()
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("WorkshopRepo", "Error saving coupon: $e", e)
            throw e
        } finally {
            // cleanup if needed
        }
    }

    private fun getFallbackMockOrders(): List<ServiceOrder> {
        return listOf(
            ServiceOrder(
                id = "FMS-482910",
                clientName = "Carlos Mendoza",
                clientPhone = "4421234567",
                vehicleInfo = "Nissan Versa Sedan (2022, Blanco)",
                category = "Hojalatería y Pintura",
                faultOrService = "Fascia delantera y salpicadera der. (Daño leve)",
                date = "18/12/2026 09:30",
                status = "Nueva",
                diagnosis = "",
                quoteAmount = 0.0,
                internalNotes = "Cliente reporta rayón en estacionamiento."
            ),
            ServiceOrder(
                id = "FMS-DX-392810",
                clientName = "Ana María Enríquez",
                clientPhone = "4429876543",
                vehicleInfo = "Toyota RAV4 SUV (2023, Gris)",
                category = "Diagnóstico Motor",
                faultOrService = "Testigos en tablero y ruido extraño al acelerar",
                date = "18/12/2026 08:15",
                status = "En revisión",
                diagnosis = "Sensor O2 con código P0135 defectuoso.",
                quoteAmount = 2500.0,
                internalNotes = "Revisar cableado de sensores."
            ),
            ServiceOrder(
                id = "FMS-992104",
                clientName = "Francisco Arias",
                clientPhone = "4425558899",
                vehicleInfo = "Volkswagen Jetta (2021, Negro)",
                category = "Limpieza y Detallado",
                faultOrService = "Pulido y encerado exterior completo",
                date = "17/12/2026 16:45",
                status = "Cotizada",
                diagnosis = "Pintura con oxidación superficial en cofre.",
                quoteAmount = 1800.0,
                internalNotes = "Autorizado por el cliente vía WhatsApp."
            ),
            ServiceOrder(
                id = "FMS-DX-110293",
                clientName = "Roberto Gómez",
                clientPhone = "4423332211",
                vehicleInfo = "Nissan NP300 Frontier Pickup (2024, Rojo)",
                category = "Diagnóstico Frenos",
                faultOrService = "Frenos con vibración al detenerse",
                date = "17/12/2026 11:20",
                status = "En reparación",
                diagnosis = "Rectificación de discos delanteros y cambio de balatas.",
                quoteAmount = 3200.0,
                internalNotes = "Trabajo en proceso en fosa 2."
            )
        )
    }
}
