package com.example.model

data class Coupon(
    val id: String = "",
    val codigo: String = "",
    val titulo: String = "",
    val descuento: String = "",
    val urlImagen: String = "",
    val activo: Boolean = true,
    val fechaCreacion: String = ""
)
