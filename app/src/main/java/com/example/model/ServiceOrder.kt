package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ServiceOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val vehicleInfo: String = "",
    val category: String = "",
    val faultOrService: String = "",
    val date: String = "",
    val status: String = "Nueva",
    val diagnosis: String = "",
    val quoteAmount: Double = 0.0,
    val internalNotes: String = "",
    val photos: List<String> = emptyList(),
    val clientId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
