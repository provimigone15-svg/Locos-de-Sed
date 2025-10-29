package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "orders")
data class Order(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long = System.currentTimeMillis(),
    val totalProfit: Double = 0.0,
    val totalAmount: Double = 0.0,  // NUEVO: Monto total a pagar
    val deliveryCost: Double = 0.0,  // NUEVO: Costo de envío
    val status: String = "PENDIENTE",  // NUEVO: PENDIENTE, EN_CAMINO, ENTREGADO, CANCELADO
    val customerName: String = "",  // NUEVO: Nombre del cliente
    val customerAddress: String = "",  // NUEVO: Dirección
    val customerPhone: String = "",  // NUEVO: Teléfono
    val latitude: Double = 0.0,  // NUEVO: Para mapa
    val longitude: Double = 0.0,  // NUEVO: Para mapa
    val deliveryZone: String = "",  // NUEVO: Zona de entrega
    val isCompleted: Boolean = false
)