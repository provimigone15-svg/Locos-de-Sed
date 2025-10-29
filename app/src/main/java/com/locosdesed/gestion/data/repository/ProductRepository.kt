package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.ProductDao
import com.locodesed.gestion.data.model.Product

class ProductRepository(private val productDao: ProductDao) {

    val allProducts: LiveData<List<Product>> = productDao.getAllProducts()

    suspend fun insert(product: Product): Long {
        return productDao.insert(product)
    }

    suspend fun update(product: Product) {
        productDao.update(product)
    }

    suspend fun delete(product: Product) {
        productDao.delete(product)
    }

    suspend fun getProductById(id: Long): Product? {
        return productDao.getProductById(id)
    }

    suspend fun getProductByBarcode(barcode: String): Product? {
        return productDao.getProductByBarcode(barcode)
    }

    suspend fun addStock(productId: Long, amount: Int) {
        productDao.addStock(productId, amount)
    }

    suspend fun subtractStock(productId: Long, amount: Int) {
        productDao.subtractStock(productId, amount)
    }

    // NUEVOS MÉTODOS
    fun searchProducts(query: String): LiveData<List<Product>> {
        return productDao.searchProducts(query)
    }

    fun getLowStockProducts(): LiveData<List<Product>> {
        return productDao.getLowStockProducts()
    }

    fun getCriticalStockProducts(): LiveData<List<Product>> {
        return productDao.getCriticalStockProducts()
    }

    fun getProductsByCategory(category: String): LiveData<List<Product>> {
        return productDao.getProductsByCategory(category)
    }
}