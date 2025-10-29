package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.PurchaseDao
import com.locodesed.gestion.data.model.Purchase
import com.locodesed.gestion.data.model.PurchaseItem

class PurchaseRepository(private val purchaseDao: PurchaseDao) {

    val allPurchases: LiveData<List<Purchase>> = purchaseDao.getAllPurchases()

    suspend fun insertPurchase(purchase: Purchase): Long {
        return purchaseDao.insertPurchase(purchase)
    }

    suspend fun updatePurchase(purchase: Purchase) {
        purchaseDao.updatePurchase(purchase)
    }

    suspend fun deletePurchase(purchase: Purchase) {
        purchaseDao.deletePurchase(purchase)
    }

    suspend fun getPurchaseById(id: Long): Purchase? {
        return purchaseDao.getPurchaseById(id)
    }

    fun getPurchasesBySupplier(supplierId: Long): LiveData<List<Purchase>> {
        return purchaseDao.getPurchasesBySupplier(supplierId)
    }

    suspend fun insertPurchaseItem(purchaseItem: PurchaseItem) {
        purchaseDao.insertPurchaseItem(purchaseItem)
    }

    suspend fun getPurchaseItems(purchaseId: Long): List<PurchaseItem> {
        return purchaseDao.getPurchaseItems(purchaseId)
    }

    suspend fun getTotalPurchasesByDateRange(startDate: Long, endDate: Long): Double {
        return purchaseDao.getTotalPurchasesByDateRange(startDate, endDate) ?: 0.0
    }
}