package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Waste
import com.locodesed.gestion.data.repository.WasteRepository
import kotlinx.coroutines.launch

class WasteViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: WasteRepository
    val allWastes: LiveData<List<Waste>>

    init {
        val wasteDao = AppDatabase.getDatabase(application).wasteDao()
        repository = WasteRepository(wasteDao)
        allWastes = repository.allWastes
    }

    fun insert(waste: Waste, onComplete: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insert(waste)
        onComplete(id)
    }

    fun delete(waste: Waste) = viewModelScope.launch {
        repository.delete(waste)
    }

    fun getWastesByProduct(productId: Long): LiveData<List<Waste>> {
        return repository.getWastesByProduct(productId)
    }

    fun getWastesByDateRange(startDate: Long, endDate: Long): LiveData<List<Waste>> {
        return repository.getWastesByDateRange(startDate, endDate)
    }

    suspend fun getTotalWasteLossByDateRange(startDate: Long, endDate: Long): Double {
        return repository.getTotalWasteLossByDateRange(startDate, endDate)
    }
}