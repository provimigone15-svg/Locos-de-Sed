package com.locodesed.gestion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.locodesed.gestion.data.model.Product

@Dao
interface ProductDao {

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun getAllProducts(): LiveData<List<Product>>

    @Query("SELECT * FROM products WHERE id = :productId")
    suspend fun getProductById(productId: Long): Product?

    @Query("SELECT * FROM products WHERE barcode = :barcode LIMIT 1")
    suspend fun getProductByBarcode(barcode: String): Product?

    // Consulta por el ID de Firebase (ya existía)
    @Query("SELECT * FROM products WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun getProductByFirebaseId(firebaseId: String): Product?

    // 🔥 NUEVA FUNCIÓN PUENTE: Obtener el firebaseId a partir de un ID local (viejo o nuevo)
    @Query("SELECT firebaseId FROM products WHERE id = :productId LIMIT 1")
    suspend fun getFirebaseIdByProductId(productId: Long): String?

    // Usar REPLACE para que si hay un conflicto (por firebaseId) se reemplace la entrada, previniendo duplicados
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: Product): Long

    @Update
    suspend fun update(product: Product)

    @Delete
    suspend fun delete(product: Product)

    @Query("UPDATE products SET stock = stock + :amount WHERE id = :productId")
    suspend fun addStock(productId: Long, amount: Int)

    @Query("UPDATE products SET stock = stock - :amount WHERE id = :productId")
    suspend fun subtractStock(productId: Long, amount: Int)

    @Query("SELECT * FROM products WHERE name LIKE '%' || :query || '%' OR barcode LIKE '%' || :query || '%' ORDER BY name ASC")
    fun searchProducts(query: String): LiveData<List<Product>>

    @Query("SELECT * FROM products WHERE stock <= minStock ORDER BY stock ASC")
    fun getLowStockProducts(): LiveData<List<Product>>

    @Query("SELECT * FROM products WHERE stock <= criticalStock ORDER BY stock ASC")
    fun getCriticalStockProducts(): LiveData<List<Product>>

    @Query("SELECT * FROM products WHERE category = :category ORDER BY name ASC")
    fun getProductsByCategory(category: String): LiveData<List<Product>>

    @Query("SELECT COUNT(*) FROM products WHERE stock <= minStock")
    suspend fun getLowStockCount(): Int

    @Query("SELECT COUNT(*) FROM products WHERE stock <= criticalStock")
    suspend fun getCriticalStockCount(): Int

    @Query("SELECT * FROM products")
    suspend fun getAllProductsSnapshot(): List<Product>

    // Método para limpiar duplicados
    @Query("DELETE FROM products WHERE id NOT IN (SELECT MIN(id) FROM products GROUP BY firebaseId)")
    suspend fun removeDuplicates(): Int

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun getAllProductsSync(): List<Product>
}