package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.DeliveryZoneDao
import com.locodesed.gestion.data.model.DeliveryZone

class DeliveryZoneRepository(private val deliveryZoneDao: DeliveryZoneDao) {

    val allActiveZones: LiveData<List<DeliveryZone>> = deliveryZoneDao.getAllActiveZones()
    val allZones: LiveData<List<DeliveryZone>> = deliveryZoneDao.getAllZones()

    suspend fun insert(zone: DeliveryZone): Long {
        return deliveryZoneDao.insert(zone)
    }

    suspend fun update(zone: DeliveryZone) {
        deliveryZoneDao.update(zone)
    }

    suspend fun delete(zone: DeliveryZone) {
        deliveryZoneDao.delete(zone)
    }

    suspend fun getZoneById(id: Long): DeliveryZone? {
        return deliveryZoneDao.getZoneById(id)
    }
}