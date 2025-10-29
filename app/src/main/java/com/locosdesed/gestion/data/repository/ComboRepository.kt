package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.ComboDao
import com.locodesed.gestion.data.dao.ProductDao
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct

class ComboRepository(
    private val comboDao: ComboDao,
    private val productDao: ProductDao
) {

    val allCombos: LiveData<List<Combo>> = comboDao.getAllCombos()

    suspend fun insert(combo: Combo): Long {
        return comboDao.insertCombo(combo)
    }

    suspend fun update(combo: Combo) {
        comboDao.updateCombo(combo)
    }

    suspend fun delete(combo: Combo) {
        comboDao.deleteCombo(combo)
    }

    suspend fun getComboById(id: Long): Combo? {
        return comboDao.getComboById(id)
    }

    suspend fun insertComboProduct(comboProduct: ComboProduct) {
        comboDao.insertComboProduct(comboProduct)
    }

    suspend fun getComboProducts(comboId: Long): List<ComboProduct> {
        return comboDao.getComboProducts(comboId)
    }

    suspend fun deleteComboProducts(comboId: Long) {
        comboDao.deleteComboProducts(comboId)
    }

    suspend fun calculateAvailableComboUnits(comboId: Long): Int {
        val comboProducts = getComboProducts(comboId)
        if (comboProducts.isEmpty()) return 0

        var minAvailable = Int.MAX_VALUE

        for (comboProduct in comboProducts) {
            val product = productDao.getProductById(comboProduct.productId)
            if (product != null) {
                val availableUnits = product.stock / comboProduct.quantity
                if (availableUnits < minAvailable) {
                    minAvailable = availableUnits
                }
            } else {
                return 0
            }
        }

        return if (minAvailable == Int.MAX_VALUE) 0 else minAvailable
    }
}