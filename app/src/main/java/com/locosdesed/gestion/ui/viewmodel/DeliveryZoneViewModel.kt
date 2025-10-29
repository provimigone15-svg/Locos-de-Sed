package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.DeliveryZone
import kotlinx.coroutines.launch

class DeliveryZoneViewModel(application: Application) : AndroidViewModel(application) {

    private val deliveryZoneDao = AppDatabase.getDatabase(application).deliveryZoneDao()

    val allZones: LiveData<List<DeliveryZone>> = deliveryZoneDao.getAllZones()
    val complexZones: LiveData<List<DeliveryZone>> = deliveryZoneDao.getComplexZones()

    // Alias para compatibilidad con el código existente
    val allActiveZones: LiveData<List<DeliveryZone>> = allZones

    fun insert(zone: DeliveryZone) {
        viewModelScope.launch {
            deliveryZoneDao.insert(zone)
        }
    }

    fun update(zone: DeliveryZone) {
        viewModelScope.launch {
            deliveryZoneDao.update(zone)
        }
    }

    fun delete(zone: DeliveryZone) {
        viewModelScope.launch {
            deliveryZoneDao.delete(zone)
        }
    }

    suspend fun getZoneById(zoneId: Long): DeliveryZone? {
        return deliveryZoneDao.getZoneById(zoneId)
    }
}