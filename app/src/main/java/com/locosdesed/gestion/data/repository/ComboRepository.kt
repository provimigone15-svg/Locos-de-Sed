package com.locodesed.gestion.data.repository

import android.util.Log
import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.ComboDao
import com.locodesed.gestion.data.dao.ProductDao
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct

class ComboRepository(
    private val comboDao: ComboDao,
    private val productDao: ProductDao
) {

    companion object {
        private const val TAG = "ComboRepository"
    }

    val allCombos: LiveData<List<Combo>> = comboDao.getAllCombos()

    suspend fun insert(combo: Combo): Long = comboDao.insertCombo(combo)
    suspend fun update(combo: Combo) = comboDao.updateCombo(combo)
    suspend fun delete(combo: Combo) = comboDao.deleteCombo(combo)
    suspend fun getComboById(id: Long): Combo? = comboDao.getComboById(id)
    suspend fun getComboProducts(comboId: Long): List<ComboProduct> = comboDao.getComboProducts(comboId)
    suspend fun insertComboProduct(comboProduct: ComboProduct) = comboDao.insertComboProduct(comboProduct)
    suspend fun deleteComboProducts(comboId: Long) = comboDao.deleteComboProducts(comboId)

    /**
     * 🔥 VERSIÓN CORREGIDA: Delega 100% la lógica transaccional y de asignación de ID al DAO.
     */
    suspend fun saveComboWithProducts(
        combo: Combo,
        components: List<ComboProduct>
    ): Long {
        Log.d(TAG, "💾 saveComboWithProducts INICIADO - Llamando a DAO Transaccional")

        // La CLAVE: Llama a la función @Transaction del DAO.
        // El DAO se encarga de: 1) Insertar el Combo, 2) Obtener el ID, 3) Asignar el ID a los items, 4) Guardar los items.
        return comboDao.insertComboWithProducts(combo, components)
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