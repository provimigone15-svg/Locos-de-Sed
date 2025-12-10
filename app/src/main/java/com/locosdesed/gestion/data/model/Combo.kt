package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "combos")
data class Combo(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val firebaseId: String = "",
    val name: String,
    val salePrice: Double = 0.0,
    val imageUri: String = ""
)