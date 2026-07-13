package com.locodesed.gestion.utils

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirebaseManager(private val database: AppDatabase) {

    private val firestore: FirebaseFirestore = Firebase.firestore
    private val TAG = "FirebaseManager"

    var isOnline = true
        private set

    private val syncQueue = mutableListOf<SyncQueueItem>()

    // ========================================
    // PRODUCTOS
    // ========================================

    suspend fun saveProduct(product: Product) = withContext(Dispatchers.IO) {
        try {
            val productDao = database.productDao()

            val localId = if (product.id == 0L) {
                productDao.insert(product)
            } else {
                productDao.update(product)
                product.id
            }

            val firebaseId = if (product.firebaseId.isEmpty()) {
                localId.toString()
            } else {
                product.firebaseId
            }

            val productWithFirebaseId = product.copy(id = localId, firebaseId = firebaseId)
            productDao.update(productWithFirebaseId)

            Log.d(TAG, "✅ Producto guardado localmente: ${product.name} (ID: $localId, firebaseId: $firebaseId)")

            uploadProductToFirebase(productWithFirebaseId)

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error guardando producto: ${e.message}", e)
        }
    }

    private suspend fun uploadProductToFirebase(product: Product) {
        try {
            val productMap = mapOf(
                "id" to product.id,
                "firebaseId" to product.firebaseId,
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
                    val existingProduct = productDao.getProductByFirebaseId(firebaseId)

                    val product = Product(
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

                    if (existingProduct != null) {
                        productDao.update(product)
                        updatedCount++
                    } else {
                        productDao.insert(product)
                        insertedCount++
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "   ❌ Error con documento ${doc.id}: ${e.message}")
                }
            }

            Log.d(TAG, "✅ Productos sincronizados: $updatedCount actualizados, $insertedCount insertados")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sincronizando productos: ${e.message}", e)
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
                syncOrderToFirebase(order.copy(id = id), emptyList())
            } else {
                addToSyncQueue(SyncOperation.SAVE_ORDER, order.copy(id = id))
            }
            return@withContext id
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error guardando orden: ${e.message}", e)
            throw e
        }
    }

    /**
     * ✅ AHORA PÚBLICO y recibe los items para guardarlos en Firebase también.
     * Así al reinstalar la app se recuperan las comandas completas con su detalle.
     * Usa el firebaseId (UUID) como document ID → nunca hay colisiones.
     */
    suspend fun syncOrderToFirebase(order: Order, items: List<OrderItem>) {
        try {
            val itemsList = items.map { item ->
                mapOf(
                    "id" to item.id,
                    "productId" to item.productId,
                    "comboId" to item.comboId,
                    "quantity" to item.quantity,
                    "itemName" to item.itemName,
                    "unitPrice" to item.unitPrice
                )
            }

            val orderMap = mapOf(
                "id" to order.id,
                "firebaseId" to order.firebaseId,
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
                "source" to order.source,
                "items" to itemsList,   // ✅ Items incluidos para recuperación completa
                "lastModified" to System.currentTimeMillis()
            )

            // ✅ USA firebaseId (UUID) como document ID → nunca hay colisiones entre comandas
            firestore.collection("orders")
                .document(order.firebaseId)
                .set(orderMap)
                .await()

            Log.d(TAG, "☁️ Comanda #${order.id} subida a Firebase (doc: ${order.firebaseId.substring(0, 8)}...)")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sincronizando comanda con Firebase: ${e.message}", e)
            addToSyncQueue(SyncOperation.SAVE_ORDER, order)
        }
    }

    /**
     * Actualiza SOLO el status de una comanda, tanto en Room como en Firebase.
     * Llamar esto en lugar de (o además de) orderDao.updateOrderStatus()
     * para garantizar que el cambio llega a Firebase inmediatamente.
     */
    suspend fun updateOrderStatus(orderId: Long, newStatus: String) = withContext(Dispatchers.IO) {
        try {
            val orderDao = database.orderDao()

            // 1. Actualizar en Room
            orderDao.updateOrderStatus(orderId, newStatus)

            // 2. Subir a Firebase de inmediato
            val updatedOrder = orderDao.getOrderById(orderId) ?: return@withContext

            if (updatedOrder.firebaseId.isNotEmpty()) {
                try {
                    firestore.collection("orders")
                        .document(updatedOrder.firebaseId)
                        .update(
                            mapOf(
                                "status"       to newStatus,
                                "isCompleted"  to (newStatus == "ENTREGADO"),
                                "lastModified" to System.currentTimeMillis()
                            )
                        ).await()
                    Log.d(TAG, "☁️ Status actualizado en Firebase: #$orderId → $newStatus")
                } catch (e: Exception) {
                    // Si falla Firebase, encolar para reintentar
                    Log.w(TAG, "⚠️ No se pudo subir status a Firebase, encolando: ${e.message}")
                    addToSyncQueue(SyncOperation.SAVE_ORDER, updatedOrder)
                }
            } else {
                Log.w(TAG, "⚠️ Comanda #$orderId no tiene firebaseId, no se sincronizó el status")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error actualizando status de orden #$orderId: ${e.message}", e)
        }
    }

    /**
     * ✅ Descarga todas las comandas desde Firebase al reinstalar o cambiar de dispositivo.
     * Restaura también los items de cada comanda.
     */
    suspend fun syncOrdersFromFirebase() = withContext(Dispatchers.IO) {
        val orderDao = database.orderDao()

        try {
            val snapshot = firestore.collection("orders").get().await()
            Log.d(TAG, "⬇️ Sincronizando ${snapshot.size()} órdenes desde Firebase...")

            var updatedCount = 0
            var insertedCount = 0

            for (doc in snapshot.documents) {
                try {
                    // ── Ignorar documentos marcados como borrados ────────────
                    if (doc.contains("deletedAt") && doc.get("deletedAt") != null) {
                        val toDelete = orderDao.getOrderByFirebaseId(doc.id)
                        if (toDelete != null) {
                            orderDao.deleteOrder(toDelete)
                            Log.d(TAG, "🗑️ Orden ${doc.id} borrada localmente (deletedAt en Firebase)")
                        }
                        continue
                    }

                    val firebaseId = doc.id
                    val existingOrder = orderDao.getOrderByFirebaseId(firebaseId)

                    val firebaseStatus  = doc.getString("status") ?: "PENDIENTE"
                    val firebaseLastMod = doc.getLong("lastModified") ?: 0L

                    // ── Prioridad de status ──────────────────────────────────────────
                    // Si la orden ya existe localmente, ganamos el status más avanzado
                    // comparando lastModified. Si el local es más nuevo → lo preservamos
                    // y además re-subimos a Firebase para que quede sincronizado.
                    val resolvedStatus: String
                    val resolvedIsCompleted: Boolean

                    if (existingOrder != null) {
                        val statusRank = mapOf(
                            "PENDIENTE" to 0,
                            "EN CAMINO" to 1,
                            "ENTREGADO" to 2,
                            "CANCELADO" to 2
                        )
                        val localRank    = statusRank[existingOrder.status] ?: 0
                        val firebaseRank = statusRank[firebaseStatus] ?: 0

                        if (localRank >= firebaseRank) {
                            // El local es más avanzado (o igual) → preservarlo
                            resolvedStatus      = existingOrder.status
                            resolvedIsCompleted = existingOrder.isCompleted
                            // Re-subir a Firebase para que quede actualizado allá también
                            if (localRank > firebaseRank) {
                                try {
                                    firestore.collection("orders")
                                        .document(firebaseId)
                                        .update(
                                            mapOf(
                                                "status"      to existingOrder.status,
                                                "isCompleted" to existingOrder.isCompleted,
                                                "lastModified" to System.currentTimeMillis()
                                            )
                                        ).await()
                                    Log.d(TAG, "↑ Status local más avanzado, re-subido: ${existingOrder.status} (comanda ${existingOrder.id})")
                                } catch (e: Exception) {
                                    Log.w(TAG, "No se pudo re-subir status a Firebase: ${e.message}")
                                }
                            }
                        } else {
                            // Firebase tiene un status más avanzado → usar el de Firebase
                            resolvedStatus      = firebaseStatus
                            resolvedIsCompleted = doc.getBoolean("isCompleted") ?: false
                        }
                    } else {
                        // Orden nueva (no existe local) → usar lo que viene de Firebase
                        resolvedStatus      = firebaseStatus
                        resolvedIsCompleted = doc.getBoolean("isCompleted") ?: false
                    }

                    val order = Order(
                        id = existingOrder?.id ?: 0L,
                        firebaseId = firebaseId,
                        date = doc.getLong("date") ?: System.currentTimeMillis(),
                        totalProfit = doc.getDouble("totalProfit") ?: 0.0,
                        totalAmount = doc.getDouble("totalAmount") ?: 0.0,
                        deliveryCost = doc.getDouble("deliveryCost") ?: 0.0,
                        status = resolvedStatus,           // ← status resuelto sin pisar
                        customerName = doc.getString("customerName") ?: "",
                        customerAddress = doc.getString("customerAddress") ?: "",
                        customerPhone = doc.getString("customerPhone") ?: "",
                        latitude = doc.getDouble("latitude") ?: 0.0,
                        longitude = doc.getDouble("longitude") ?: 0.0,
                        deliveryZone = doc.getString("deliveryZone") ?: "",
                        isCompleted = resolvedIsCompleted, // ← ídem
                        source = doc.getString("source") ?: "app"
                    )

                    val savedOrderId: Long
                    if (existingOrder != null) {
                        orderDao.updateOrder(order)
                        savedOrderId = existingOrder.id
                        updatedCount++
                    } else {
                        savedOrderId = orderDao.insertOrder(order)
                        insertedCount++

                        // ✅ Restaurar items de la comanda
                        val itemsList = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                        for (itemMap in itemsList) {
                            try {
                                val orderItem = OrderItem(
                                    orderId = savedOrderId,
                                    productId = (itemMap["productId"] as? Long),
                                    comboId = (itemMap["comboId"] as? Long),
                                    quantity = (itemMap["quantity"] as? Long)?.toInt() ?: 1,
                                    itemName = itemMap["itemName"] as? String ?: "",
                                    unitPrice = itemMap["unitPrice"] as? Double ?: 0.0
                                )
                                orderDao.insertOrderItem(orderItem)
                            } catch (e: Exception) {
                                Log.e(TAG, "   ❌ Error restaurando item de comanda: ${e.message}")
                            }
                        }
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "   ❌ Error con orden ${doc.id}: ${e.message}")
                }
            }

            Log.d(TAG, "✅ Comandas sincronizadas: $updatedCount actualizadas, $insertedCount insertadas")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sincronizando comandas: ${e.message}", e)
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
        } catch (e: Exception) {
            Log.e(TAG, "Error sync combo: ${e.message}")
        }
    }

    suspend fun syncCombosFromFirebase() = withContext(Dispatchers.IO) {
        val comboDao = database.comboDao()
        val productDao = database.productDao()

        try {
            val snapshot = firestore.collection("combos").get().await()
            Log.d(TAG, "⬇️ Sincronizando ${snapshot.size()} combos desde Firebase...")

            for (doc in snapshot.documents) {
                try {
                    // ── Ignorar documentos marcados como borrados ────────────
                    if (doc.contains("deletedAt") && doc.get("deletedAt") != null) {
                        val comboIdToDelete = doc.getLong("id")
                        if (comboIdToDelete != null) {
                            comboDao.deleteComboProducts(comboIdToDelete)
                            Log.d(TAG, "🗑️ Combo ${comboIdToDelete} borrado localmente (deletedAt en Firebase)")
                        }
                        continue
                    }

                    val comboId = doc.getLong("id") ?: continue

                    val combo = Combo(
                        id = comboId,
                        name = doc.getString("name") ?: "",
                        salePrice = doc.getDouble("salePrice") ?: 0.0,
                        imageUri = doc.getString("imageUri") ?: ""
                    )

                    comboDao.insertCombo(combo)
                    comboDao.deleteComboProducts(comboId)

                    val items = doc.get("items_included") as? List<Map<String, Any>> ?: continue
                    for (item in items) {
                        val productId = (item["productId"] as? Long) ?: continue
                        val quantity = (item["quantity"] as? Long)?.toInt() ?: continue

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
            Log.e(TAG, "❌ Error sincronizando combos: ${e.message}", e)
            throw e
        }
    }

    suspend fun uploadComboWithImage(context: android.content.Context, combo: Combo, components: List<ComboProduct>) {
        try {
            var finalImageUri = combo.imageUri

            if (ImageUploader.isLocalUri(combo.imageUri)) {
                val localUri = android.net.Uri.parse(combo.imageUri)
                val publicUrl = ImageUploader.uploadProductImage(context, localUri)
                if (!publicUrl.isNullOrEmpty()) {
                    finalImageUri = publicUrl
                }
            }

            val comboToUpload = combo.copy(imageUri = finalImageUri)
            uploadComboToCloud(comboToUpload, components)

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error subiendo combo con imagen: ${e.message}", e)
        }
    }

    // ========================================
    // DELETE ORDEN
    // ========================================

    /**
     * Borra una orden de Room Y la marca como borrada en Firestore (soft delete).
     * Así la próxima sync no la vuelve a insertar.
     */
    suspend fun deleteOrder(order: Order) = withContext(Dispatchers.IO) {
        try {
            // 1. Borrar localmente
            database.orderDao().deleteOrder(order)
            Log.d(TAG, "🗑️ Orden #${order.id} borrada localmente")

            // 2. Marcar como borrada en Firebase (soft delete)
            if (order.firebaseId.isNotEmpty()) {
                try {
                    firestore.collection("orders")
                        .document(order.firebaseId)
                        .update(
                            mapOf(
                                "deletedAt"    to System.currentTimeMillis(),
                                "lastModified" to System.currentTimeMillis()
                            )
                        ).await()
                    Log.d(TAG, "☁️ Orden #${order.id} marcada como borrada en Firebase")
                } catch (e: Exception) {
                    // Si el documento no existe en Firebase simplemente lo ignoramos
                    Log.w(TAG, "⚠️ No se pudo marcar orden como borrada en Firebase: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error borrando orden #${order.id}: ${e.message}", e)
            throw e
        }
    }

    // ========================================
    // DELETE COMBO
    // ========================================

    /**
     * Borra un combo de Room Y lo marca como borrado en Firestore (soft delete).
     * Así la próxima sync no lo vuelve a insertar.
     */
    suspend fun deleteCombo(combo: Combo) = withContext(Dispatchers.IO) {
        try {
            // 1. Borrar localmente (cascade borra los ComboProducts también)
            database.comboDao().deleteCombo(combo)
            Log.d(TAG, "🗑️ Combo '${combo.name}' borrado localmente")

            // 2. Marcar como borrado en Firebase usando el id como document ID
            try {
                firestore.collection("combos")
                    .document(combo.id.toString())
                    .update(
                        mapOf(
                            "deletedAt"    to System.currentTimeMillis(),
                            "lastModified" to System.currentTimeMillis()
                        )
                    ).await()
                Log.d(TAG, "☁️ Combo '${combo.name}' marcado como borrado en Firebase")
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ No se pudo marcar combo como borrado en Firebase: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error borrando combo '${combo.name}': ${e.message}", e)
            throw e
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
                    SyncOperation.SAVE_PRODUCT  -> uploadProductToFirebase(item.data as Product)
                    SyncOperation.SAVE_ORDER    -> syncOrderToFirebase(item.data as Order, emptyList())
                    SyncOperation.SAVE_COMBO    -> syncComboToFirebase(item.data as Combo)
                    SyncOperation.DELETE_ORDER  -> deleteOrder(item.data as Order)
                    SyncOperation.DELETE_COMBO  -> deleteCombo(item.data as Combo)
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error procesando cola: ${e.message}")
                syncQueue.add(item)
            }
        }
        Log.d(TAG, "✅ Cola procesada")
    }

    enum class SyncOperation {
        SAVE_PRODUCT,
        SAVE_ORDER,
        SAVE_COMBO,
        DELETE_ORDER,
        DELETE_COMBO
    }

    data class SyncQueueItem(
        val operation: SyncOperation,
        val data: Any,
        val timestamp: Long
    )
}