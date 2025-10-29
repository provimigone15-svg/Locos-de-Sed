package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cash_register")
data class CashRegister(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long = System.currentTimeMillis(),
    val openingBalance: Double = 0.0,
    val closingBalance: Double = 0.0,
    val totalCash: Double = 0.0,
    val totalCard: Double = 0.0,
    val totalTransfer: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val notes: String = "",
    val isClosed: Boolean = false
)