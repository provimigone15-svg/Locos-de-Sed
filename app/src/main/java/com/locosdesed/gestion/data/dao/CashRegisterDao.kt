package com.locodesed.gestion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.locodesed.gestion.data.model.CashRegister
import com.locodesed.gestion.data.model.CashTransaction

@Dao
interface CashRegisterDao {

    @Query("SELECT * FROM cash_register ORDER BY date DESC")
    fun getAllRegisters(): LiveData<List<CashRegister>>

    @Query("SELECT * FROM cash_register WHERE isClosed = 0 ORDER BY date DESC LIMIT 1")
    suspend fun getCurrentOpenRegister(): CashRegister?

    @Query("SELECT * FROM cash_register WHERE id = :registerId")
    suspend fun getRegisterById(registerId: Long): CashRegister?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRegister(cashRegister: CashRegister): Long

    @Update
    suspend fun updateRegister(cashRegister: CashRegister)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: CashTransaction)

    @Delete
    suspend fun deleteRegister(cashRegister: CashRegister)

    @Query("SELECT * FROM cash_transactions WHERE registerId = :registerId ORDER BY date DESC")
    suspend fun getTransactionsByRegister(registerId: Long): List<CashTransaction>

    @Query("SELECT * FROM cash_transactions WHERE registerId = :registerId AND type = :type")
    suspend fun getTransactionsByType(registerId: Long, type: String): List<CashTransaction>
}