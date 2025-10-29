package com.locodesed.gestion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.locodesed.gestion.data.model.Waste

@Dao
interface WasteDao {

    @Query("SELECT * FROM wastes ORDER BY date DESC")
    fun getAllWastes(): LiveData<List<Waste>>

    @Query("SELECT * FROM wastes WHERE productId = :productId ORDER BY date DESC")
    fun getWastesByProduct(productId: Long): LiveData<List<Waste>>

    @Query("SELECT * FROM wastes WHERE date >= :startDate AND date <= :endDate ORDER BY date DESC")
    fun getWastesByDateRange(startDate: Long, endDate: Long): LiveData<List<Waste>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(waste: Waste): Long

    @Delete
    suspend fun delete(waste: Waste)

    @Query("SELECT SUM(costLoss) FROM wastes WHERE date >= :startDate AND date <= :endDate")
    suspend fun getTotalWasteLossByDateRange(startDate: Long, endDate: Long): Double?
}