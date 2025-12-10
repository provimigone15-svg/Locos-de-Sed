package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.data.repository.ProductRepository
import com.locodesed.gestion.utils.FirebaseManager
import kotlinx.coroutines.launch

class ProductViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProductRepository
    private val productDao = AppDatabase.getDatabase(application).productDao() // Acceso directo al DAO
    private var firebaseManager: FirebaseManager? = null

    val allProducts: LiveData<List<Product>>
    val lowStockProducts: LiveData<List<Product>>
    val criticalStockProducts: LiveData<List<Product>>

    // Estado de sincronización
    private val _syncStatus = MutableLiveData<SyncStatus>(SyncStatus.Idle)
    val syncStatus: LiveData<SyncStatus> = _syncStatus

    init {
        val database = AppDatabase.getDatabase(application)
        val productDao = database.productDao()

        repository = ProductRepository(productDao)

        allProducts = repository.allProducts
        lowStockProducts = repository.getLowStockProducts()
        criticalStockProducts = repository.getCriticalStockProducts()

        // Intentar inicializar Firebase (sin crashear si falla)
        try {
            firebaseManager = FirebaseManager(database)
            android.util.Log.d("ProductViewModel", "✅ FirebaseManager inicializado")
        } catch (e: Exception) {
            android.util.Log.w("ProductViewModel", "⚠️ Firebase no disponible: ${e.message}")
            firebaseManager = null
        }
    }

    /**
     * 🔥 GUARDAR PRODUCTO - VERSIÓN CORREGIDA SIN DUPLICADOS
     */
    fun insert(product: Product) = viewModelScope.launch {
        try {
            android.util.Log.d("ProductViewModel", "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
            android.util.Log.d("ProductViewModel", "💾 Insertando producto: ${product.name}")
            android.util.Log.d("ProductViewModel", "   ID original: ${product.id}")

            // 1️⃣ INSERTAR EN ROOM PRIMERO - Obtener el ID generado
            val newId = repository.insert(product)
            android.util.Log.d("ProductViewModel", "   ✅ Insertado en Room con ID: $newId")

            // 2️⃣ CREAR PRODUCTO CON EL ID CORRECTO
            val productWithId = product.copy(id = newId)
            android.util.Log.d("ProductViewModel", "   📦 Producto con ID actualizado: ${productWithId.id}")

            // 3️⃣ SINCRONIZAR CON FIREBASE (usando el ID correcto)
            firebaseManager?.let { manager ->
                try {
                    _syncStatus.value = SyncStatus.Syncing
                    android.util.Log.d("ProductViewModel", "   ☁️ Sincronizando con Firebase...")

                    manager.saveProduct(productWithId)

                    _syncStatus.value = SyncStatus.Success
                    android.util.Log.d("ProductViewModel", "   ✅ Sincronizado con Firebase exitosamente")
                } catch (e: Exception) {
                    android.util.Log.w("ProductViewModel", "   ⚠️ Error sincronizando: ${e.message}")
                    _syncStatus.value = SyncStatus.Error(e.message ?: "Error desconocido")
                }
            }

            android.util.Log.d("ProductViewModel", "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")

        } catch (e: Exception) {
            android.util.Log.e("ProductViewModel", "❌ Error guardando producto: ${e.message}")
            _syncStatus.value = SyncStatus.Error(e.message ?: "Error guardando")
        }
    }

    /**
     * ACTUALIZAR PRODUCTO
     */
    fun update(product: Product) = viewModelScope.launch {
        try {
            android.util.Log.d("ProductViewModel", "📝 Actualizando producto: ${product.name} (ID: ${product.id})")

            repository.update(product)
            android.util.Log.d("ProductViewModel", "✅ Producto actualizado localmente")

            // Sincronizar con Firebase si está disponible
            firebaseManager?.let { manager ->
                try {
                    _syncStatus.value = SyncStatus.Syncing
                    manager.saveProduct(product)
                    _syncStatus.value = SyncStatus.Success
                    android.util.Log.d("ProductViewModel", "☁️ Cambios sincronizados con Firebase")
                } catch (e: Exception) {
                    android.util.Log.w("ProductViewModel", "⚠️ Error sincronizando: ${e.message}")
                    _syncStatus.value = SyncStatus.Error(e.message ?: "Error")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ProductViewModel", "❌ Error actualizando: ${e.message}")
        }
    }

    /**
     * ELIMINAR PRODUCTO
     */
    fun delete(product: Product) = viewModelScope.launch {
        try {
            repository.delete(product)
            android.util.Log.d("ProductViewModel", "✅ Producto eliminado localmente: ${product.name}")
        } catch (e: Exception) {
            android.util.Log.e("ProductViewModel", "❌ Error eliminando: ${e.message}")
        }
    }

    suspend fun getProductById(id: Long): Product? {
        return repository.getProductById(id)
    }

    // 🔥 NUEVA FUNCIÓN PUENTE 1: Obtener el firebaseId a partir de un ID local.
    suspend fun getFirebaseIdByProductId(productId: Long): String? {
        return productDao.getFirebaseIdByProductId(productId)
    }

    // 🔥 NUEVA FUNCIÓN PUENTE 2: Obtener el producto por su firebaseId
    suspend fun getProductByFirebaseId(firebaseId: String): Product? {
        return productDao.getProductByFirebaseId(firebaseId)
    }

    suspend fun getProductByBarcode(barcode: String): Product? {
        return repository.getProductByBarcode(barcode)
    }

    fun addStock(productId: Long, amount: Int) = viewModelScope.launch {
        try {
            repository.addStock(productId, amount)
            android.util.Log.d("ProductViewModel", "✅ Stock agregado localmente")

            // Sincronizar cambio con Firebase
            firebaseManager?.let { manager ->
                try {
                    getProductById(productId)?.let { product ->
                        manager.saveProduct(product)
                    }
                } catch (e: Exception) {
                    android.util.Log.w("ProductViewModel", "⚠️ Error sincronizando stock: ${e.message}")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ProductViewModel", "❌ Error agregando stock: ${e.message}")
        }
    }

    fun subtractStock(productId: Long, amount: Int) = viewModelScope.launch {
        try {
            repository.subtractStock(productId, amount)
            android.util.Log.d("ProductViewModel", "✅ Stock restado localmente")

            // Sincronizar cambio con Firebase
            firebaseManager?.let { manager ->
                try {
                    getProductById(productId)?.let { product ->
                        manager.saveProduct(product)
                    }
                } catch (e: Exception) {
                    android.util.Log.w("ProductViewModel", "⚠️ Error sincronizando stock: ${e.message}")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ProductViewModel", "❌ Error restando stock: ${e.message}")
        }
    }

    fun searchProducts(query: String): LiveData<List<Product>> {
        return repository.searchProducts(query)
    }

    fun getProductsByCategory(category: String): LiveData<List<Product>> {
        return repository.getProductsByCategory(category)
    }

    /**
     * SINCRONIZAR CON FIREBASE (manual)
     */
    fun syncFromFirebase() = viewModelScope.launch {
        firebaseManager?.let { manager ->
            try {
                _syncStatus.value = SyncStatus.Syncing
                manager.syncProductsFromFirebase()
                _syncStatus.value = SyncStatus.Success
                android.util.Log.d("ProductViewModel", "✅ Sincronización desde Firebase completada")
            } catch (e: Exception) {
                android.util.Log.w("ProductViewModel", "⚠️ Error sincronizando desde Firebase: ${e.message}")
                _syncStatus.value = SyncStatus.Error(e.message ?: "Error sincronizando")
            }
        } ?: run {
            android.util.Log.w("ProductViewModel", "⚠️ Firebase no disponible para sincronizar")
        }
    }

    /**
     * PROCESAR COLA OFFLINE
     */
    fun processPendingSync() = viewModelScope.launch {
        firebaseManager?.let { manager ->
            try {
                _syncStatus.value = SyncStatus.Syncing
                manager.processSyncQueue()
                _syncStatus.value = SyncStatus.Success
                android.util.Log.d("ProductViewModel", "✅ Cola de sincronización procesada")
            } catch (e: Exception) {
                android.util.Log.w("ProductViewModel", "⚠️ Error procesando cola: ${e.message}")
                _syncStatus.value = SyncStatus.Error(e.message ?: "Error procesando cola")
            }
        }
    }

    // Estados de sincronización
    sealed class SyncStatus {
        object Idle : SyncStatus()
        object Syncing : SyncStatus()
        object Success : SyncStatus()
        data class Error(val message: String) : SyncStatus()
    }
}