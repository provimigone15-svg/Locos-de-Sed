package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.SupplierDao
import com.locodesed.gestion.data.model.Supplier

class SupplierRepository(private val supplierDao: SupplierDao) {

    val allSuppliers: LiveData<List<Supplier>> = supplierDao.getAllSuppliers()

    suspend fun insert(supplier: Supplier): Long {
        return supplierDao.insert(supplier)
    }

    suspend fun update(supplier: Supplier) {
        supplierDao.update(supplier)
    }

    suspend fun delete(supplier: Supplier) {
        supplierDao.delete(supplier)
    }

    suspend fun getSupplierById(id: Long): Supplier? {
        return supplierDao.getSupplierById(id)
    }
}