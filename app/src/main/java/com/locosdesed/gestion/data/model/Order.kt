package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "orders",
    indices = [Index(value = ["firebaseId"], unique = true)]
)
data class Order(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // 🔥 NUEVO: ID de Firebase para sincronización (igual que productos)
    val firebaseId: String = "",

    val date: Long = System.currentTimeMillis(),
    val totalProfit: Double = 0.0,
    val totalAmount: Double = 0.0,
    val deliveryCost: Double = 0.0,
    val status: String = "PENDIENTE", // PENDIENTE, APROBADO, RECHAZADO, EN_CAMINO, ENTREGADO

    // Datos del cliente
    val customerName: String = "",
    val customerAddress: String = "",
    val customerPhone: String = "",

    // Ubicación
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val deliveryZone: String = "",

    // Estado
    val isCompleted: Boolean = false,

    // 🔥 NUEVO: Origen del pedido ("app" o "whatsapp_bot")
    val source: String = "app"
) {
    // Función para verificar si es del bot
    fun isFromBot(): Boolean = source == "whatsapp_bot"

    // Función para obtener un ícono según el origen
    fun getSourceIcon(): String = when (source) {
        "whatsapp_bot" -> "💬"
        else -> "📱"
    }

    // Función para obtener un resumen
    fun getSummary(): String {
        return when (source) {
            "whatsapp_bot" -> "💬 WhatsApp - $customerPhone"
            else -> "📱 App - ${if (customerName.isNotEmpty()) customerName else "Cliente"}"
        }
    }
}