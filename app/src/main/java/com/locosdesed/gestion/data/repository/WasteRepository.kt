package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.WasteDao
import com.locodesed.gestion.data.model.Waste

class WasteRepository(private val wasteDao: WasteDao) {

    val allWastes: LiveData<List<Waste>> = wasteDao.getAllWastes()

    suspend fun insert(waste: Waste): Long {
        return wasteDao.insert(waste)
    }

    suspend fun delete(waste: Waste) {
        wasteDao.delete(waste)
    }

    fun getWastesByProduct(productId: Long): LiveData<List<Waste>> {
        return wasteDao.getWastesByProduct(productId)
    }

    fun getWastesByDateRange(startDate: Long, endDate: Long): LiveData<List<Waste>> {
        return wasteDao.getWastesByDateRange(startDate, endDate)
    }

    suspend fun getTotalWasteLossByDateRange(startDate: Long, endDate: Long): Double {
        return wasteDao.getTotalWasteLossByDateRange(startDate, endDate) ?: 0.0
    }
}