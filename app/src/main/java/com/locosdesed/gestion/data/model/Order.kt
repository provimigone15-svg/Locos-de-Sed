package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "orders",
    indices = [Index(value = ["firebaseId"], unique = true)]
)
data class Order(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // ✅ CORRECCIÓN: UUID único generado automáticamente al crear la comanda.
    // Antes era "" para todas → chocaban en el índice único → Room borraba la anterior.
    val firebaseId: String = UUID.randomUUID().toString(),

    val date: Long = System.currentTimeMillis(),
    val totalProfit: Double = 0.0,
    val totalAmount: Double = 0.0,
    val deliveryCost: Double = 0.0,
    val status: String = "PENDIENTE",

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

    // Origen del pedido ("app" o "whatsapp_bot")
    val source: String = "app"
) {
    fun isFromBot(): Boolean = source == "whatsapp_bot"

    fun getSourceIcon(): String = when (source) {
        "whatsapp_bot" -> "💬"
        else -> "📱"
    }

    fun getSummary(): String {
        return when (source) {
            "whatsapp_bot" -> "💬 WhatsApp - $customerPhone"
            else -> "📱 App - ${if (customerName.isNotEmpty()) customerName else "Cliente"}"
        }
    }
}