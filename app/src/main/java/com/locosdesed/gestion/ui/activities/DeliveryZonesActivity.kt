package com.locodesed.gestion.ui.activities

import android.Manifest
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.DeliveryPricing
import java.util.*

class DeliveryZonesActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var map: GoogleMap
    private var selectedLocation: LatLng? = null
    private lateinit var textDistance: TextView
    private lateinit var textZone: TextView
    private lateinit var textPrice: TextView
    private lateinit var editAddress: TextInputEditText
    private lateinit var buttonConfirm: Button
    private lateinit var buttonSearch: Button

    private val baseLocation = LatLng(
        DeliveryPricing.BASE_LATITUDE,
        DeliveryPricing.BASE_LONGITUDE
    )

    companion object {
        private const val LOCATION_PERMISSION_REQUEST = 1
        const val EXTRA_LATITUDE = "latitude"
        const val EXTRA_LONGITUDE = "longitude"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_DISTANCE = "distance"
        const val EXTRA_PRICE = "price"
        const val EXTRA_ZONE = "zone"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Seleccionar ubicación de entrega"

        textDistance = findViewById(R.id.textDistance)
        textZone = findViewById(R.id.textZone)
        textPrice = findViewById(R.id.textPrice)
        editAddress = findViewById(R.id.editAddress)
        buttonConfirm = findViewById(R.id.buttonConfirm)
        buttonSearch = findViewById(R.id.buttonSearch)

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        buttonSearch.setOnClickListener {
            searchAddress()
        }

        buttonConfirm.setOnClickListener {
            confirmLocation()
        }

        checkLocationPermission()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap

        // Configurar mapa
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isCompassEnabled = true

        // Marcar ubicación del local (San Juan 2901)
        map.addMarker(
            MarkerOptions()
                .position(baseLocation)
                .title("Locos de Sed")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
        )

        // Centrar mapa en Rosario
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(baseLocation, 13f))

        // Click en el mapa para seleccionar ubicación
        map.setOnMapClickListener { latLng ->
            selectLocation(latLng)
        }

        // Habilitar ubicación si hay permisos
        enableMyLocation()
    }

    private fun selectLocation(latLng: LatLng) {
        selectedLocation = latLng

        // Limpiar marcadores anteriores (excepto el del local)
        map.clear()

        // Marcar ubicación del local
        map.addMarker(
            MarkerOptions()
                .position(baseLocation)
                .title("Locos de Sed")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
        )

        // Marcar ubicación seleccionada
        map.addMarker(
            MarkerOptions()
                .position(latLng)
                .title("Punto de entrega")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
        )

        // Calcular distancia y precio
        calculateDeliveryInfo(latLng)

        // Obtener dirección
        getAddressFromLocation(latLng)

        buttonConfirm.isEnabled = true
    }

    private fun calculateDeliveryInfo(destination: LatLng) {
        val distance = DeliveryPricing.calculateDistance(
            baseLocation.latitude, baseLocation.longitude,
            destination.latitude, destination.longitude
        )

        val price = DeliveryPricing.calculateDeliveryPrice(distance)
        val zone = DeliveryPricing.getZoneDescription(distance)

        textDistance.text = "Distancia: ${String.format("%.2f", distance)} km"
        textZone.text = "Zona: $zone"
        textPrice.text = "Precio: $${price}"
    }

    private fun getAddressFromLocation(latLng: LatLng) {
        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            val addresses: List<Address>? = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)

            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                val addressText = address.getAddressLine(0)
                editAddress.setText(addressText)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun searchAddress() {
        val addressText = editAddress.text.toString().trim()

        if (addressText.isEmpty()) {
            Toast.makeText(this, "Ingrese una dirección", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            val addresses: List<Address>? = geocoder.getFromLocationName("$addressText, Rosario, Argentina", 5)

            if (addresses.isNullOrEmpty()) {
                Toast.makeText(this, "No se encontró la dirección", Toast.LENGTH_SHORT).show()
                return
            }

            if (addresses.size == 1) {
                val location = LatLng(addresses[0].latitude, addresses[0].longitude)
                selectLocation(location)
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(location, 15f))
            } else {
                // Múltiples resultados, mostrar diálogo de selección
                showAddressSelectionDialog(addresses)
            }

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Error al buscar la dirección", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAddressSelectionDialog(addresses: List<Address>) {
        val addressStrings = addresses.map { it.getAddressLine(0) }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Seleccione una dirección")
            .setItems(addressStrings) { _, which ->
                val selected = addresses[which]
                val location = LatLng(selected.latitude, selected.longitude)
                selectLocation(location)
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(location, 15f))
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun confirmLocation() {
        val location = selectedLocation

        if (location == null) {
            Toast.makeText(this, "Seleccione una ubicación en el mapa", Toast.LENGTH_SHORT).show()
            return
        }

        val distance = DeliveryPricing.calculateDistance(
            baseLocation.latitude, baseLocation.longitude,
            location.latitude, location.longitude
        )

        val price = DeliveryPricing.calculateDeliveryPrice(distance)
        val zone = DeliveryPricing.getZoneDescription(distance)
        val address = editAddress.text.toString()

        // Devolver resultado
        intent.putExtra(EXTRA_LATITUDE, location.latitude)
        intent.putExtra(EXTRA_LONGITUDE, location.longitude)
        intent.putExtra(EXTRA_ADDRESS, address)
        intent.putExtra(EXTRA_DISTANCE, distance)
        intent.putExtra(EXTRA_PRICE, price)
        intent.putExtra(EXTRA_ZONE, zone)

        setResult(RESULT_OK, intent)
        finish()
    }

    private fun checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST
            )
        }
    }

    private fun enableMyLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            map.isMyLocationEnabled = true
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}