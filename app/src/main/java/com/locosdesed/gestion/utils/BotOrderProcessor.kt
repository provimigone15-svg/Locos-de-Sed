package com.locodesed.gestion.utils

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.locodesed.gestion.data.model.DeliveryPricing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.*

/**
 * 🤖 Procesador automático de pedidos del bot
 * Escucha pedidos nuevos y calcula el costo de envío
 */
class BotOrderProcessor(private val context: Context) {

    private val firestore = FirebaseFirestore.getInstance()
    private var listenerRegistration: ListenerRegistration? = null
    private val TAG = "BotOrderProcessor"

    /**
     * Iniciar el listener de pedidos
     */
    fun startListening() {
        Log.d(TAG, "🎧 Iniciando listener de pedidos del bot...")

        // ⭐ FILTRO DE TIEMPO: solo pedidos de hoy y últimos 10 minutos
        val diezMinutosAtras = System.currentTimeMillis() - (10 * 60 * 1000)

        listenerRegistration = firestore.collection("orders")
            .whereEqualTo("source", "whatsapp_bot")
            .whereEqualTo("needsDeliveryCalculation", true)
            .whereGreaterThan("date", diezMinutosAtras) // 👈 NUEVO
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Log.e(TAG, "❌ Error en listener: ${error.message}")
                    return@addSnapshotListener
                }

                if (snapshots == null) return@addSnapshotListener

                for (change in snapshots.documentChanges) {
                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                        val orderId = change.document.id
                        val data = change.document.data

                        Log.d(TAG, "🔔 Nuevo pedido detectado: $orderId")

                        CoroutineScope(Dispatchers.IO).launch {
                            try {
                                processOrder(orderId, data)
                            } catch (e: Exception) {
                                Log.e(TAG, "❌ Error procesando orden $orderId: ${e.message}")
                            }
                        }
                    }
                }
            }
    }

    private suspend fun processOrder(orderId: String, data: Map<String, Any>) {
        try {
            Log.d(TAG, "⚙️ Procesando orden: $orderId")

            val address = data["customerAddress"] as? String ?: ""
            val customerName = data["customerName"] as? String ?: ""
            val items = data["items"] as? List<*> ?: emptyList<Any>()

            if (address.isEmpty()) {
                Log.e(TAG, "❌ Dirección vacía en orden $orderId")
                return
            }

            val coordinates = geocodeAddress(address)

            if (coordinates == null) {
                Log.e(TAG, "❌ No se pudo geocodificar: $address")
                markOrderAsGeocodeError(orderId)
                return
            }

            Log.d(TAG, "📍 Coordenadas obtenidas: ${coordinates.first}, ${coordinates.second}")

            val distance = DeliveryPricing.calculateDistance(
                DeliveryPricing.BASE_LATITUDE,
                DeliveryPricing.BASE_LONGITUDE,
                coordinates.first,
                coordinates.second
            )

            Log.d(TAG, "📏 Distancia calculada: ${"%.2f".format(distance)} km")

            if (distance > 12.0) {
                Log.w(TAG, "⚠️ Orden fuera de zona: ${"%.2f".format(distance)} km")
                markOrderAsOutOfZone(orderId, distance)
                return
            }

            val deliveryPrice = DeliveryPricing.calculateDeliveryPrice(distance, false)
            val zoneName = DeliveryPricing.getZoneDescription(distance)

            Log.d(TAG, "💵 Precio calculado: $$deliveryPrice - Zona: $zoneName")

            val subtotal = calculateSubtotal(items)
            val total = subtotal + deliveryPrice

            Log.d(TAG, "💰 Subtotal: $$subtotal + Envío: $$deliveryPrice = Total: $$total")

            updateOrderWithDeliveryInfo(
                orderId = orderId,
                latitude = coordinates.first,
                longitude = coordinates.second,
                distance = distance,
                deliveryCost = deliveryPrice.toDouble(),
                deliveryZone = zoneName,
                totalAmount = total
            )

            Log.d(TAG, "✅ Orden $orderId procesada exitosamente")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error en processOrder: ${e.message}", e)
        }
    }

    private suspend fun geocodeAddress(address: String): Pair<Double, Double>? {
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val fullAddress = if (address.contains("Rosario")) {
                    address
                } else {
                    "$address, Rosario, Argentina"
                }

                Log.d(TAG, "🔍 Geocodificando: $fullAddress")

                val addresses: List<Address>? = geocoder.getFromLocationName(fullAddress, 1)

                if (addresses.isNullOrEmpty()) {
                    Log.w(TAG, "⚠️ No se encontraron resultados para: $fullAddress")
                    return@withContext null
                }

                val location = addresses[0]
                Pair(location.latitude, location.longitude)

            } catch (e: Exception) {
                Log.e(TAG, "❌ Error en geocodificación: ${e.message}")
                null
            }
        }
    }

    private fun calculateSubtotal(items: List<*>): Double {
        var subtotal = 0.0
        items.forEach { item ->
            if (item is Map<*, *>) {
                val cantidad = (item["cantidad"] as? Long)?.toInt() ?: 0
                val precio = (item["precioUnitario"] as? Number)?.toDouble() ?: 0.0
                subtotal += cantidad * precio
            }
        }
        return subtotal
    }

    private suspend fun updateOrderWithDeliveryInfo(
        orderId: String,
        latitude: Double,
        longitude: Double,
        distance: Double,
        deliveryCost: Double,
        deliveryZone: String,
        totalAmount: Double
    ) {
        try {
            firestore.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "deliveryCost" to deliveryCost,
                        "deliveryZone" to deliveryZone,
                        "totalAmount" to totalAmount,
                        "status" to "CALCULADO",
                        "needsDeliveryCalculation" to false,
                        "deliveryCalculatedAt" to System.currentTimeMillis(),
                        "distanceKm" to distance,
                        "clienteNotificado" to false
                    )
                ).await()

            Log.d(TAG, "✅ Firebase actualizado: $orderId")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error actualizando Firebase: ${e.message}")
            throw e
        }
    }

    private suspend fun markOrderAsGeocodeError(orderId: String) {
        try {
            firestore.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "status" to "ERROR_GEOCODE",
                        "errorMessage" to "No se pudo encontrar la dirección. Verifica que esté correcta.",
                        "needsDeliveryCalculation" to false
                    )
                ).await()

            Log.d(TAG, "⚠️ Orden marcada como error de geocodificación: $orderId")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error marcando error: ${e.message}")
        }
    }

    private suspend fun markOrderAsOutOfZone(orderId: String, distance: Double) {
        try {
            firestore.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "status" to "FUERA_DE_ZONA",
                        "errorMessage" to "Lo sentimos, tu dirección está fuera de nuestra zona de reparto (${"%.2f".format(distance)} km). Máximo: 12 km.",
                        "distanceKm" to distance,
                        "needsDeliveryCalculation" to false
                    )
                ).await()

            Log.d(TAG, "⚠️ Orden marcada como fuera de zona: $orderId")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error marcando fuera de zona: ${e.message}")
        }
    }

    fun stopListening() {
        listenerRegistration?.remove()
        listenerRegistration = null
        Log.d(TAG, "🛑 Listener detenido")
    }
}