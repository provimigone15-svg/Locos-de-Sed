package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val imageUri: String = "",
    val stock: Int = 0,
    val barcode: String = "",
    val costPrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val minStock: Int = 5,  // NUEVO: Stock mínimo para alerta
    val criticalStock: Int = 2,  // NUEVO: Stock crítico
    val category: String = "General",  // NUEVO: Categoría
    val firebaseId: String
) {
    fun calculateProfit(): Double {
        return salePrice - costPrice
    }

    fun calculateProfitPercentage(): Double {
        return if (costPrice > 0) {
            ((salePrice - costPrice) / costPrice) * 100
        } else {
            0.0
        }
    }

    fun isLowStock(): Boolean = stock <= minStock && stock > criticalStock

    fun isCriticalStock(): Boolean = stock <= criticalStock
}