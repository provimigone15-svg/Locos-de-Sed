package com.locodesed.gestion.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "delivery_zones")
data class DeliveryZone(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,                    // Nombre del barrio/zona
    val latitude: Double,                // Coordenadas
    val longitude: Double,
    val isComplex: Boolean = false,      // Zona peligrosa/compleja
    val notes: String = ""               // Notas adicionales
)

/**
 * Configuración de precios por distancia
 */
object DeliveryPricing {

    // Ubicación del local (San Juan 2901, Rosario)
    const val BASE_LATITUDE = -32.9457745
    const val BASE_LONGITUDE = -60.663938

    /**
     * Calcula el precio de envío según la distancia en kilómetros
     */
    fun calculateDeliveryPrice(distanceKm: Double, isComplexZone: Boolean = false): Int {
        val basePrice = when {
            distanceKm <= 3.0 -> 1500    // 0-3km
            distanceKm <= 4.5 -> 2000    // 3-4km
            distanceKm <= 5.5 -> 2500    // 4-5km
            distanceKm <= 6.5 -> 3000    // 5-6km
            distanceKm <= 7.5 -> 3500    // 7-8km
            distanceKm <= 11.0 -> 4000   // 8-12km
            else -> 4500                 // +12km
        }

        // Recargo por zona compleja (opcional)
        val complexSurcharge = if (isComplexZone) 500 else 0

        return basePrice + complexSurcharge
    }

    /**
     * Obtiene la descripción de la zona según distancia
     */
    fun getZoneDescription(distanceKm: Double): String {
        return when {
            distanceKm <= 3.0 -> "Zona 1"
            distanceKm <= 4.0 -> "Zona 2"
            distanceKm <= 5.0 -> "Zona 3"
            distanceKm <= 6.0 -> "Zona 4"
            distanceKm <= 7.0 -> "Zona 5"
            distanceKm <= 11.0 -> "Zona 6"
            else -> "Zona Gran Rosario"
        }
    }

    /**
     * Calcula la distancia entre dos puntos (fórmula de Haversine)
     */
    fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val earthRadius = 6371.0 // Radio de la Tierra en km

        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)

        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))

        return earthRadius * c
    }
}