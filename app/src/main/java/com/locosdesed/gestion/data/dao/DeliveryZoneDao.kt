package com.locodesed.gestion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.locodesed.gestion.data.model.DeliveryZone

@Dao
interface DeliveryZoneDao {

    @Query("SELECT * FROM delivery_zones ORDER BY name ASC")
    fun getAllZones(): LiveData<List<DeliveryZone>>

    @Query("SELECT * FROM delivery_zones ORDER BY name ASC")
    fun getAllActiveZones(): LiveData<List<DeliveryZone>>

    @Query("SELECT * FROM delivery_zones WHERE isComplex = 1")
    fun getComplexZones(): LiveData<List<DeliveryZone>>

    @Query("SELECT * FROM delivery_zones WHERE id = :zoneId")
    suspend fun getZoneById(zoneId: Long): DeliveryZone?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(zone: DeliveryZone): Long

    @Update
    suspend fun update(zone: DeliveryZone)

    @Delete
    suspend fun delete(zone: DeliveryZone)

    @Query("DELETE FROM delivery_zones")
    suspend fun deleteAll()
}