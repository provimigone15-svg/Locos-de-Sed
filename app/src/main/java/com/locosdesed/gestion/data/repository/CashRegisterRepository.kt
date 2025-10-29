package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.CashRegisterDao
import com.locodesed.gestion.data.model.CashRegister
import com.locodesed.gestion.data.model.CashTransaction

class CashRegisterRepository(private val cashRegisterDao: CashRegisterDao) {

    val allRegisters: LiveData<List<CashRegister>> = cashRegisterDao.getAllRegisters()

    suspend fun insertRegister(cashRegister: CashRegister): Long {
        return cashRegisterDao.insertRegister(cashRegister)
    }

    suspend fun updateRegister(cashRegister: CashRegister) {
        cashRegisterDao.updateRegister(cashRegister)
    }

    suspend fun getCurrentOpenRegister(): CashRegister? {
        return cashRegisterDao.getCurrentOpenRegister()
    }

    suspend fun getRegisterById(id: Long): CashRegister? {
        return cashRegisterDao.getRegisterById(id)
    }

    suspend fun insertTransaction(transaction: CashTransaction) {
        cashRegisterDao.insertTransaction(transaction)
    }

    suspend fun getTransactionsByRegister(registerId: Long): List<CashTransaction> {
        return cashRegisterDao.getTransactionsByRegister(registerId)
    }

    suspend fun getTransactionsByType(registerId: Long, type: String): List<CashTransaction> {
        return cashRegisterDao.getTransactionsByType(registerId, type)
    }

    suspend fun deleteRegister(register: CashRegister) {
        cashRegisterDao.deleteRegister(register)
    }
}