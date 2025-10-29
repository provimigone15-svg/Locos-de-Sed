package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cash_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CashRegister::class,
            parentColumns = ["id"],
            childColumns = ["registerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("registerId")]
)
data class CashTransaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val registerId: Long,
    val type: String,  // VENTA, GASTO, ENTRADA, SALIDA
    val paymentMethod: String,  // EFECTIVO, TARJETA, TRANSFERENCIA
    val amount: Double,
    val description: String,
    val date: Long = System.currentTimeMillis(),
    val orderId: Long? = null
)