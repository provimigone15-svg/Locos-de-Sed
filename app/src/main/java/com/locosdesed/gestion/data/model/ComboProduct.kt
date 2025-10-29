package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "combo_products",
    foreignKeys = [
        ForeignKey(
            entity = Combo::class,
            parentColumns = ["id"],
            childColumns = ["comboId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("comboId"), Index("productId")]
)
data class ComboProduct(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val comboId: Long,
    val productId: Long,
    val quantity: Int
)