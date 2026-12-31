package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Coupon(
    @DocumentId val id: String = "",
    val userId: String = "",
    val titulo: String = "",
    val descuento: String = "",
    val codigo: String = "",
    val description: String = "",
    val imagenUrl: String = "",
    val activo: Boolean = true,
    @ServerTimestamp val fechaCreacion: Timestamp? = null,
    val fechaVencimiento: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)
