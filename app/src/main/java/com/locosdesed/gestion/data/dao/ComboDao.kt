package com.locodesed.gestion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct

@Dao
interface ComboDao {

    @Query("SELECT * FROM combos ORDER BY name ASC")
    fun getAllCombos(): LiveData<List<Combo>>

    @Query("SELECT * FROM combos WHERE id = :comboId")
    suspend fun getComboById(comboId: Long): Combo?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCombo(combo: Combo): Long

    @Update
    suspend fun updateCombo(combo: Combo)

    @Delete
    suspend fun deleteCombo(combo: Combo)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComboProduct(comboProduct: ComboProduct)

    @Query("SELECT * FROM combo_products WHERE comboId = :comboId")
    suspend fun getComboProducts(comboId: Long): List<ComboProduct>

    @Query("DELETE FROM combo_products WHERE comboId = :comboId")
    suspend fun deleteComboProducts(comboId: Long)

    @Query("SELECT * FROM combos")
    suspend fun getAllCombosSnapshot(): List<Combo>
}