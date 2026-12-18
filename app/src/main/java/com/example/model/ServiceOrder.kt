package com.example.model

data class ServiceOrder(
    val id: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val vehicleInfo: String = "",
    val category: String = "",
    val faultOrService: String = "",
    val date: String = "",
    val status: String = "Nueva", // Nueva, En revisión, Cotizada, En reparación, Lista, Entregada
    val diagnosis: String = "",
    val quoteAmount: Double = 0.0,
    val internalNotes: String = "",
    val photos: List<String> = emptyList()
)
