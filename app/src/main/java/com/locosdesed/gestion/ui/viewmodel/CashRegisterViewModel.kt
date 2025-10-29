package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.CashRegister
import com.locodesed.gestion.data.model.CashTransaction
import com.locodesed.gestion.data.repository.CashRegisterRepository
import kotlinx.coroutines.launch

class CashRegisterViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: CashRegisterRepository
    val allRegisters: LiveData<List<CashRegister>>

    init {
        val cashRegisterDao = AppDatabase.getDatabase(application).cashRegisterDao()
        repository = CashRegisterRepository(cashRegisterDao)
        allRegisters = repository.allRegisters
    }

    fun insertRegister(cashRegister: CashRegister, onComplete: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insertRegister(cashRegister)
        onComplete(id)
    }

    fun updateRegister(cashRegister: CashRegister) = viewModelScope.launch {
        repository.updateRegister(cashRegister)
    }

    suspend fun getCurrentOpenRegister(): CashRegister? {
        return repository.getCurrentOpenRegister()
    }

    suspend fun getRegisterById(id: Long): CashRegister? {
        return repository.getRegisterById(id)
    }

    fun insertTransaction(transaction: CashTransaction) = viewModelScope.launch {
        repository.insertTransaction(transaction)
    }

    fun deleteRegister(register: CashRegister) = viewModelScope.launch {
        repository.deleteRegister(register)
    }

    suspend fun getTransactionsByRegister(registerId: Long): List<CashTransaction> {
        return repository.getTransactionsByRegister(registerId)
    }

    suspend fun getTransactionsByType(registerId: Long, type: String): List<CashTransaction> {
        return repository.getTransactionsByType(registerId, type)
    }
}