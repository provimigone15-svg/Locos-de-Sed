package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.data.repository.ProductRepository
import kotlinx.coroutines.launch

class ProductViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProductRepository
    val allProducts: LiveData<List<Product>>
    val lowStockProducts: LiveData<List<Product>>
    val criticalStockProducts: LiveData<List<Product>>

    private val _searchResults = MutableLiveData<List<Product>>()
    val searchResults: LiveData<List<Product>> = _searchResults

    init {
        val productDao = AppDatabase.getDatabase(application).productDao()
        repository = ProductRepository(productDao)
        allProducts = repository.allProducts
        lowStockProducts = repository.getLowStockProducts()
        criticalStockProducts = repository.getCriticalStockProducts()
    }

    fun insert(product: Product) = viewModelScope.launch {
        repository.insert(product)
    }

    fun update(product: Product) = viewModelScope.launch {
        repository.update(product)
    }

    fun delete(product: Product) = viewModelScope.launch {
        repository.delete(product)
    }

    suspend fun getProductById(id: Long): Product? {
        return repository.getProductById(id)
    }

    suspend fun getProductByBarcode(barcode: String): Product? {
        return repository.getProductByBarcode(barcode)
    }

    fun addStock(productId: Long, amount: Int) = viewModelScope.launch {
        repository.addStock(productId, amount)
    }

    fun subtractStock(productId: Long, amount: Int) = viewModelScope.launch {
        repository.subtractStock(productId, amount)
    }

    // NUEVOS MÉTODOS
    fun searchProducts(query: String): LiveData<List<Product>> {
        return repository.searchProducts(query)
    }

    fun getProductsByCategory(category: String): LiveData<List<Product>> {
        return repository.getProductsByCategory(category)
    }
}