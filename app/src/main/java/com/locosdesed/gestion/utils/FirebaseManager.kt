package com.locodesed.gestion.utils

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * 🔥 VERSIÓN SIMPLIFICADA
 * - Firebase = Fuente de verdad (usa document ID como identificador único)
 * - Room = Caché local (se limpia y recarga desde Firebase)
 */
class FirebaseManager(private val database: AppDatabase) {

    private val firestore: FirebaseFirestore = Firebase.firestore
    private val TAG = "FirebaseManager"

    var isOnline = true
        private set

    private val syncQueue = mutableListOf<SyncQueueItem>()

    // ========================================
    // PRODUCTOS - VERSIÓN SIMPLIFICADA
    // ========================================

    /**
     * Guardar producto localmente Y subirlo a Firebase
     */
    suspend fun saveProduct(product: Product) = withContext(Dispatchers.IO) {
        try {
            val productDao = database.productDao()

            // 1. Si es nuevo (id=0), insertarlo localmente primero
            val localId = if (product.id == 0L) {
                productDao.insert(product)
            } else {
                productDao.update(product)
                product.id
            }

            // 2. Asegurar que tiene firebaseId (usar el ID local si está vacío)
            val firebaseId = if (product.firebaseId.isEmpty()) {
                localId.toString()
            } else {
                product.firebaseId
            }

            // 3. Actualizar el producto con el firebaseId correcto
            val productWithFirebaseId = product.copy(
                id = localId,
                firebaseId = firebaseId
            )
            productDao.update(productWithFirebaseId)

            Log.d(TAG, "✅ Producto guardado localmente: ${product.name} (ID: $localId, firebaseId: $firebaseId)")

            // 4. Subir a Firebase usando el firebaseId como document ID
            uploadProductToFirebase(productWithFirebaseId)

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error guardando producto: ${e.message}", e)
        }
    }

    /**
     * Subir un producto a Firebase
     */
    private suspend fun uploadProductToFirebase(product: Product) {
        try {
            val productMap = mapOf(
                "id" to product.id,
                "firebaseId" to product.firebaseId, // 🔥 AGREGAR ESTO
                "name" to product.name,
                "imageUri" to product.imageUri,
                "stock" to product.stock,
                "barcode" to product.barcode,
                "costPrice" to product.costPrice,
                "salePrice" to product.salePrice,
                "minStock" to product.minStock,
                "criticalStock" to product.criticalStock,
                "category" to product.category,
                "lastModified" to System.currentTimeMillis()
            )

            // 🔥 USAR firebaseId como document ID (en lugar del ID local)
            firestore.collection("products")
                .document(product.firebaseId)
                .set(productMap)
                .await()

            Log.d(TAG, "☁️ Producto subido a Firebase: ${product.name} (Doc ID: ${product.firebaseId})")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error subiendo producto: ${e.message}", e)
            addToSyncQueue(SyncOperation.SAVE_PRODUCT, product)
        }
    }

    /**
     * 🔥 DESCARGAR PRODUCTOS DE FIREBASE - VERSIÓN QUE PRESERVA IDs
     * NO borra nada, solo actualiza/inserta manteniendo los IDs locales existentes
     */
    suspend fun syncProductsFromFirebase() = withContext(Dispatchers.IO) {
        val productDao = database.productDao()

        try {
            val snapshot = firestore.collection("products").get().await()
            Log.d(TAG, "⬇️ Sincronizando ${snapshot.size()} productos desde Firebase...")

            var updatedCount = 0
            var insertedCount = 0

            for (doc in snapshot.documents) {
                try {
                    val firebaseId = doc.id

                    // 1️⃣ BUSCAR SI YA EXISTE LOCALMENTE (por firebaseId)
                    val existingProduct = productDao.getProductByFirebaseId(firebaseId)

                    // 2️⃣ CREAR PRODUCTO CON EL ID CORRECTO
                    val product = Product(
                        // 🔥 CRÍTICO: Si existe, usar su ID local. Si no, usar el ID de Firebase
                        id = existingProduct?.id ?: doc.getLong("id") ?: 0L,
                        firebaseId = firebaseId,
                        name = doc.getString("name") ?: "",
                        imageUri = doc.getString("imageUri") ?: "",
                        stock = doc.getLong("stock")?.toInt() ?: 0,
                        barcode = doc.getString("barcode") ?: "",
                        costPrice = doc.getDouble("costPrice") ?: 0.0,
                        salePrice = doc.getDouble("salePrice") ?: 0.0,
                        minStock = doc.getLong("minStock")?.toInt() ?: 5,
                        criticalStock = doc.getLong("criticalStock")?.toInt() ?: 2,
                        category = doc.getString("category") ?: "General"
                    )

                    // 3️⃣ INSERTAR/ACTUALIZAR
                    if (existingProduct != null) {
                        // Ya existe: actualizar (mantiene el mismo ID local)
                        productDao.update(product)
                        updatedCount++
                        Log.d(TAG, "   ✅ Actualizado: ${product.name} (ID local preservado: ${product.id})")
                    } else {
                        // No existe: insertar nuevo
                        productDao.insert(product)
                        insertedCount++
                        Log.d(TAG, "   ➕ Insertado: ${product.name} (ID: ${product.id})")
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "   ❌ Error con documento ${doc.id}: ${e.message}")
                }
            }

            Log.d(TAG, "✅ Sincronización completada:")
            Log.d(TAG, "   - Actualizados: $updatedCount")
            Log.d(TAG, "   - Insertados: $insertedCount")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sincronizando desde Firebase: ${e.message}", e)
            throw e
        }
    }

    // ========================================
    // ÓRDENES
    // ========================================

    suspend fun saveOrder(order: Order): Long = withContext(Dispatchers.IO) {
        try {
            val id = database.orderDao().insertOrder(order)
            Log.d(TAG, "✅ Orden guardada LOCAL: #$id")

            if (isOnline) {
                syncOrderToFirebase(order.copy(id = id))
            } else {
                addToSyncQueue(SyncOperation.SAVE_ORDER, order.copy(id = id))
            }
            return@withContext id
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error guardando orden: ${e.message}", e)
            throw e
        }
    }

    private suspend fun syncOrderToFirebase(order: Order) {
        try {
            val orderMap = mapOf(
                "id" to order.id,
                "date" to order.date,
                "totalProfit" to order.totalProfit,
                "totalAmount" to order.totalAmount,
                "deliveryCost" to order.deliveryCost,
                "status" to order.status,
                "customerName" to order.customerName,
                "customerAddress" to order.customerAddress,
                "customerPhone" to order.customerPhone,
                "latitude" to order.latitude,
                "longitude" to order.longitude,
                "deliveryZone" to order.deliveryZone,
                "isCompleted" to order.isCompleted,
                "lastModified" to System.currentTimeMillis()
            )
            firestore.collection("orders")
                .document(order.id.toString())
                .set(orderMap)
                .await()
        } catch (e: Exception) {
            addToSyncQueue(SyncOperation.SAVE_ORDER, order)
        }
    }

    suspend fun syncOrdersFromFirebase() = withContext(Dispatchers.IO) {
        val orderDao = database.orderDao()

        try {
            val snapshot = firestore.collection("orders").get().await()
            Log.d(TAG, "⬇️ Sincronizando ${snapshot.size()} órdenes desde Firebase...")

            var updatedCount = 0
            var insertedCount = 0

            for (doc in snapshot.documents) {
                try {
                    val firebaseId = doc.id

                    // Buscar si ya existe localmente
                    val existingOrder = orderDao.getOrderByFirebaseId(firebaseId)

                    // Crear orden desde Firebase
                    val order = Order(
                        id = existingOrder?.id ?: 0L,
                        firebaseId = firebaseId,
                        date = doc.getLong("date") ?: System.currentTimeMillis(),
                        totalProfit = doc.getDouble("totalProfit") ?: 0.0,
                        totalAmount = doc.getDouble("totalAmount") ?: 0.0,
                        deliveryCost = doc.getDouble("deliveryCost") ?: 0.0,
                        status = doc.getString("status") ?: "PENDIENTE",
                        customerName = doc.getString("customerName") ?: "",
                        customerAddress = doc.getString("customerAddress") ?: "",
                        customerPhone = doc.getString("customerPhone") ?: "",
                        latitude = doc.getDouble("latitude") ?: 0.0,
                        longitude = doc.getDouble("longitude") ?: 0.0,
                        deliveryZone = doc.getString("deliveryZone") ?: "",
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        source = doc.getString("source") ?: "app" // 🔥 IMPORTANTE
                    )

                    if (existingOrder != null) {
                        orderDao.updateOrder(order)
                        updatedCount++
                        Log.d(TAG, "   ✅ Orden actualizada: #${order.id}")
                    } else {
                        orderDao.insertOrder(order)
                        insertedCount++
                        Log.d(TAG, "   ➕ Orden insertada: #${firebaseId.substring(0, 6)}")
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "   ❌ Error con orden ${doc.id}: ${e.message}")
                }
            }

            Log.d(TAG, "✅ Órdenes sincronizadas:")
            Log.d(TAG, "   - Actualizadas: $updatedCount")
            Log.d(TAG, "   - Insertadas: $insertedCount")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sincronizando órdenes: ${e.message}", e)
        }
    }

    // ========================================
    // COMBOS
    // ========================================

    suspend fun saveCombo(combo: Combo, components: List<ComboProduct>): Long = withContext(Dispatchers.IO) {
        try {
            val finalComboId = database.comboDao().insertComboWithProducts(combo, components)
            uploadComboToCloud(combo.copy(id = finalComboId), components)
            return@withContext finalComboId
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error guardando combo: ${e.message}", e)
            throw e
        }
    }

    suspend fun uploadComboToCloud(combo: Combo, components: List<ComboProduct>) {
        if (isOnline) {
            try {
                val itemsIncluded = components.map { cp ->
                    mapOf(
                        "productId" to cp.productId,
                        "quantity" to cp.quantity
                    )
                }

                val comboMap = mapOf(
                    "id" to combo.id,
                    "name" to combo.name,
                    "salePrice" to combo.salePrice,
                    "imageUri" to combo.imageUri,
                    "items_included" to itemsIncluded,
                    "lastModified" to System.currentTimeMillis()
                )

                firestore.collection("combos")
                    .document(combo.id.toString())
                    .set(comboMap)
                    .await()

                Log.d(TAG, "☁️ Combo subido a Firebase: ${combo.name}")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error subiendo combo: ${e.message}", e)
                addToSyncQueue(SyncOperation.SAVE_COMBO, combo)
            }
        } else {
            addToSyncQueue(SyncOperation.SAVE_COMBO, combo)
        }
    }

    private suspend fun syncComboToFirebase(combo: Combo) {
        try {
            val comboMap = mapOf(
                "id" to combo.id,
                "name" to combo.name,
                "salePrice" to combo.salePrice,
                "imageUri" to combo.imageUri,
                "lastModified" to System.currentTimeMillis()
            )
            firestore.collection("combos")
                .document(combo.id.toString())
                .set(comboMap)
                .await()
        } catch(e: Exception) {
            Log.e(TAG, "Error sync combo: ${e.message}")
        }
    }

    // ========================================
    // COLA DE SINCRONIZACIÓN
    // ========================================

    private fun addToSyncQueue(operation: SyncOperation, data: Any) {
        syncQueue.add(SyncQueueItem(operation, data, System.currentTimeMillis()))
        Log.d(TAG, "📋 Operación en cola: $operation")
    }

    suspend fun processSyncQueue() = withContext(Dispatchers.IO) {
        if (syncQueue.isEmpty()) return@withContext

        Log.d(TAG, "🔄 Procesando ${syncQueue.size} operaciones pendientes...")
        val queueCopy = syncQueue.toList()
        syncQueue.clear()

        for (item in queueCopy) {
            try {
                when (item.operation) {
                    SyncOperation.SAVE_PRODUCT -> uploadProductToFirebase(item.data as Product)
                    SyncOperation.SAVE_ORDER -> syncOrderToFirebase(item.data as Order)
                    SyncOperation.SAVE_COMBO -> syncComboToFirebase(item.data as Combo)
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error procesando cola: ${e.message}")
                syncQueue.add(item)
            }
        }
        Log.d(TAG, "✅ Cola procesada")
    }

    suspend fun uploadComboWithImage(context: android.content.Context, combo: Combo, components: List<ComboProduct>) {
        try {
            var finalImageUri = combo.imageUri

            // 1. Subir imagen si es local
            if (ImageUploader.isLocalUri(combo.imageUri)) {
                val localUri = android.net.Uri.parse(combo.imageUri)
                val publicUrl = ImageUploader.uploadProductImage(context, localUri)
                if (!publicUrl.isNullOrEmpty()) {
                    finalImageUri = publicUrl
                }
            }

            // 2. Subir combo a Firestore
            val comboToUpload = combo.copy(imageUri = finalImageUri)
            uploadComboToCloud(comboToUpload, components)

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error subiendo combo con imagen: ${e.message}", e)
        }
    }

    /**
     * 🔥 DESCARGAR COMBOS DESDE FIREBASE
     * Igual que syncProductsFromFirebase pero para combos
     */
    suspend fun syncCombosFromFirebase() = withContext(Dispatchers.IO) {
        val comboDao = database.comboDao()
        val productDao = database.productDao()

        try {
            val snapshot = firestore.collection("combos").get().await()
            Log.d(TAG, "⬇️ Sincronizando ${snapshot.size()} combos desde Firebase...")

            for (doc in snapshot.documents) {
                try {
                    val comboId = doc.getLong("id") ?: continue

                    // 1. Crear combo
                    val combo = Combo(
                        id = comboId,
                        name = doc.getString("name") ?: "",
                        salePrice = doc.getDouble("salePrice") ?: 0.0,
                        imageUri = doc.getString("imageUri") ?: ""
                    )

                    // 2. Insertar o actualizar combo local
                    comboDao.insertCombo(combo)

                    // 3. Eliminar productos viejos del combo
                    comboDao.deleteComboProducts(comboId)

                    // 4. Insertar productos del combo
                    val items = doc.get("items_included") as? List<Map<String, Any>> ?: continue
                    for (item in items) {
                        val productId = (item["productId"] as? Long) ?: continue
                        val quantity = (item["quantity"] as? Long)?.toInt() ?: continue

                        // Verificar que el producto exista localmente
                        val product = productDao.getProductById(productId)
                        if (product != null) {
                            val comboProduct = ComboProduct(
                                comboId = comboId,
                                productId = productId,
                                quantity = quantity
                            )
                            comboDao.insertComboProduct(comboProduct)
                        }
                    }

                    Log.d(TAG, "✅ Combo sincronizado: ${combo.name}")

                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error procesando combo ${doc.id}: ${e.message}")
                }
            }

            Log.d(TAG, "✅ Sincronización de combos completada")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sincronizando combos desde Firebase: ${e.message}", e)
            throw e
        }
    }

    enum class SyncOperation {
        SAVE_PRODUCT,
        SAVE_ORDER,
        SAVE_COMBO
    }

    data class SyncQueueItem(
        val operation: SyncOperation,
        val data: Any,
        val timestamp: Long
    )
}