package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct
import com.locodesed.gestion.data.repository.ComboRepository
import kotlinx.coroutines.launch

class ComboViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ComboRepository
    val allCombos: LiveData<List<Combo>>

    init {
        val database = AppDatabase.getDatabase(application)
        repository = ComboRepository(database.comboDao(), database.productDao())
        allCombos = repository.allCombos
    }

    fun insert(combo: Combo, onComplete: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insert(combo)
        onComplete(id)
    }

    fun update(combo: Combo) = viewModelScope.launch {
        repository.update(combo)
    }

    fun delete(combo: Combo) = viewModelScope.launch {
        repository.delete(combo)
    }

    suspend fun getComboById(id: Long): Combo? {
        return repository.getComboById(id)
    }

    fun insertComboProduct(comboProduct: ComboProduct) = viewModelScope.launch {
        repository.insertComboProduct(comboProduct)
    }

    suspend fun getComboProducts(comboId: Long): List<ComboProduct> {
        return repository.getComboProducts(comboId)
    }

    fun deleteComboProducts(comboId: Long) = viewModelScope.launch {
        repository.deleteComboProducts(comboId)
    }

    suspend fun calculateAvailableComboUnits(comboId: Long): Int {
        return repository.calculateAvailableComboUnits(comboId)
    }
}