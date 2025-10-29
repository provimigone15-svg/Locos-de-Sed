package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Supplier
import com.locodesed.gestion.data.repository.SupplierRepository
import kotlinx.coroutines.launch

class SupplierViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SupplierRepository
    val allSuppliers: LiveData<List<Supplier>>

    init {
        val supplierDao = AppDatabase.getDatabase(application).supplierDao()
        repository = SupplierRepository(supplierDao)
        allSuppliers = repository.allSuppliers
    }

    fun insert(supplier: Supplier, onComplete: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insert(supplier)
        onComplete(id)
    }

    fun update(supplier: Supplier) = viewModelScope.launch {
        repository.update(supplier)
    }

    fun delete(supplier: Supplier) = viewModelScope.launch {
        repository.delete(supplier)
    }

    suspend fun getSupplierById(id: Long): Supplier? {
        return repository.getSupplierById(id)
    }
}