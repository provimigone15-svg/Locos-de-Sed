package com.locodesed.gestion.data.model

data class PriceSource(
    val nombre: String,
    val precio: Double,
    val tieneDescuento: Boolean = false,
    val porcentajeDescuento: Int = 0,
    val url: String = "",
    val tipo: String = "web"
)