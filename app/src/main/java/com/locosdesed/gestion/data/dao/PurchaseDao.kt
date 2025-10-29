package com.locodesed.gestion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.locodesed.gestion.data.model.Purchase
import com.locodesed.gestion.data.model.PurchaseItem

@Dao
interface PurchaseDao {

    @Query("SELECT * FROM purchases ORDER BY date DESC")
    fun getAllPurchases(): LiveData<List<Purchase>>

    @Query("SELECT * FROM purchases WHERE id = :purchaseId")
    suspend fun getPurchaseById(purchaseId: Long): Purchase?

    @Query("SELECT * FROM purchases WHERE supplierId = :supplierId ORDER BY date DESC")
    fun getPurchasesBySupplier(supplierId: Long): LiveData<List<Purchase>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: Purchase): Long

    @Update
    suspend fun updatePurchase(purchase: Purchase)

    @Delete
    suspend fun deletePurchase(purchase: Purchase)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItem(purchaseItem: PurchaseItem)

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getPurchaseItems(purchaseId: Long): List<PurchaseItem>

    @Query("SELECT SUM(totalAmount) FROM purchases WHERE date >= :startDate AND date <= :endDate")
    suspend fun getTotalPurchasesByDateRange(startDate: Long, endDate: Long): Double?
}