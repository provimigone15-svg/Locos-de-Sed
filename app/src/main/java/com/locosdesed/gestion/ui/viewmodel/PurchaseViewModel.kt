package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Purchase
import com.locodesed.gestion.data.model.PurchaseItem
import com.locodesed.gestion.data.repository.PurchaseRepository
import kotlinx.coroutines.launch

class PurchaseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PurchaseRepository
    val allPurchases: LiveData<List<Purchase>>

    init {
        val purchaseDao = AppDatabase.getDatabase(application).purchaseDao()
        repository = PurchaseRepository(purchaseDao)
        allPurchases = repository.allPurchases
    }

    fun insertPurchase(purchase: Purchase, onComplete: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insertPurchase(purchase)
        onComplete(id)
    }

    fun updatePurchase(purchase: Purchase) = viewModelScope.launch {
        repository.updatePurchase(purchase)
    }

    fun deletePurchase(purchase: Purchase) = viewModelScope.launch {
        repository.deletePurchase(purchase)
    }

    suspend fun getPurchaseById(id: Long): Purchase? {
        return repository.getPurchaseById(id)
    }

    fun getPurchasesBySupplier(supplierId: Long): LiveData<List<Purchase>> {
        return repository.getPurchasesBySupplier(supplierId)
    }

    fun insertPurchaseItem(purchaseItem: PurchaseItem) = viewModelScope.launch {
        repository.insertPurchaseItem(purchaseItem)
    }

    suspend fun getPurchaseItems(purchaseId: Long): List<PurchaseItem> {
        return repository.getPurchaseItems(purchaseId)
    }

    suspend fun getTotalPurchasesByDateRange(startDate: Long, endDate: Long): Double {
        return repository.getTotalPurchasesByDateRange(startDate, endDate)
    }
}