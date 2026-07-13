package com.locodesed.gestion.ui.activities

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Address
import android.location.Geocoder
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.android.material.card.MaterialCardView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.DeliveryPricing
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

class DeliveryZonesActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var map: GoogleMap
    private var selectedLocation: LatLng? = null

    // Rutas encontradas
    private var rutas = listOf<Ruta>()
    private var rutaSeleccionada: Ruta? = null

    private lateinit var textDistance: TextView
    private lateinit var textZone: TextView
    private lateinit var textPrice: TextView
    private lateinit var textDuration: TextView
    private lateinit var editAddress: com.google.android.material.textfield.TextInputEditText
    private lateinit var buttonConfirm: Button
    private lateinit var buttonSearch: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var containerRutas: LinearLayout

    private val baseLocation = LatLng(
        DeliveryPricing.BASE_LATITUDE,
        DeliveryPricing.BASE_LONGITUDE
    )

    private val MAPS_API_KEY by lazy {
        packageManager
            .getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            .metaData
            .getString("com.google.android.geo.API_KEY") ?: ""
    }

    companion object {
        private const val LOCATION_PERMISSION_REQUEST = 1
        const val EXTRA_LATITUDE  = "latitude"
        const val EXTRA_LONGITUDE = "longitude"
        const val EXTRA_ADDRESS   = "address"
        const val EXTRA_DISTANCE  = "distance"
        const val EXTRA_PRICE     = "price"
        const val EXTRA_ZONE      = "zone"
        const val EXTRA_DURATION  = "duration_min"
        private const val TAG = "DeliveryZones"
    }

    data class Ruta(
        val distanciaKm: Double,
        val duracionMin: Int,
        val puntos: List<LatLng>,
        val color: Int,
        val etiqueta: String,
        val esSeleccionada: Boolean = false
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Seleccionar ruta de entrega"

        textDistance = findViewById(R.id.textDistance)
        textZone     = findViewById(R.id.textZone)
        textPrice    = findViewById(R.id.textPrice)
        textDuration = findViewById(R.id.textDuration)
        editAddress  = findViewById(R.id.editAddress)
        buttonConfirm = findViewById(R.id.buttonConfirm)
        buttonSearch  = findViewById(R.id.buttonSearch)
        progressBar   = findViewById(R.id.progressBarRoute)
        containerRutas = findViewById(R.id.containerRutas) // Agregar este ID al layout

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        buttonSearch.setOnClickListener { searchAddress() }
        buttonConfirm.setOnClickListener { confirmLocation() }
        checkLocationPermission()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isCompassEnabled = true

        addBaseMarker()
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(baseLocation, 13f))
        map.setOnMapClickListener { latLng -> selectLocation(latLng) }
        enableMyLocation()
    }

    private fun addBaseMarker() {
        map.addMarker(
            MarkerOptions()
                .position(baseLocation)
                .title("Locos de Sed")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
        )
    }

    private fun selectLocation(latLng: LatLng) {
        selectedLocation = latLng
        buttonConfirm.isEnabled = false
        containerRutas.removeAllViews()

        map.clear()
        addBaseMarker()

        map.addMarker(
            MarkerOptions()
                .position(latLng)
                .title("Entrega")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
        )

        CoroutineScope(Dispatchers.IO).launch {
            getAddressFromLocation(latLng)
        }

        fetchRoutes(baseLocation, latLng)
    }

    // ═══════════════════════════════════════════════════
    // DIRECTIONS API CON ALTERNATIVAS
    // ═══════════════════════════════════════════════════

    private fun fetchRoutes(origin: LatLng, destination: LatLng) {
        showLoading(true)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val url = buildDirectionsUrl(origin, destination)
                val connection = URL(url).openConnection() as HttpsURLConnection
                connection.connectTimeout = 15_000
                connection.readTimeout    = 15_000

                val response = connection.inputStream.bufferedReader().readText()
                connection.disconnect()

                val json   = JSONObject(response)
                val status = json.getString("status")

                if (status != "OK") {
                    withContext(Dispatchers.Main) {
                        showLoading(false)
                        fallbackToStraightLine(destination)
                    }
                    return@launch
                }

                val rutasParseadas = parsearRutas(json)

                withContext(Dispatchers.Main) {
                    showLoading(false)

                    if (rutasParseadas.isEmpty()) {
                        fallbackToStraightLine(destination)
                        return@withContext
                    }

                    rutas = rutasParseadas
                    rutaSeleccionada = rutas.first() // La primera por defecto

                    dibujarRutas()
                    mostrarTarjetasRutas()
                    zoomToFitAllRoutes()
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error Directions", e)
                withContext(Dispatchers.Main) {
                    showLoading(false)
                    fallbackToStraightLine(destination)
                }
            }
        }
    }

    private fun buildDirectionsUrl(origin: LatLng, destination: LatLng): String {
        return "https://maps.googleapis.com/maps/api/directions/json" +
                "?origin=${origin.latitude},${origin.longitude}" +
                "&destination=${destination.latitude},${destination.longitude}" +
                "&mode=driving" +
                "&alternatives=true" +  // ← CLAVE: pide rutas alternativas
                "&language=es" +
                "&region=ar" +
                "&key=$MAPS_API_KEY"
    }

    private fun parsearRutas(json: JSONObject): List<Ruta> {
        val rutasList = mutableListOf<Ruta>()
        val routes = json.getJSONArray("routes")

        val colores = listOf(
            Color.parseColor("#00D4FF"), // Cyan - más rápida
            Color.parseColor("#00E676"), // Verde - más corta
            Color.parseColor("#FFB300")  // Amarillo - alternativa
        )

        val etiquetas = listOf("MÁS RÁPIDA", "MÁS CORTA", "ALTERNATIVA")

        for (i in 0 until minOf(routes.length(), 3)) {
            val route = routes.getJSONObject(i)
            val leg = route.getJSONArray("legs").getJSONObject(0)

            val distanciaM = leg.getJSONObject("distance").getInt("value")
            val duracionS = leg.getJSONObject("duration").getInt("value")
            val encodedPoly = route.getJSONObject("overview_polyline").getString("points")

            val puntos = decodePolyline(encodedPoly)

            // Determinar etiqueta según características
            val etiqueta = when {
                i == 0 -> "RECOMENDADA"
                rutasList.isEmpty() -> "MÁS RÁPIDA"
                else -> etiquetas.getOrElse(i) { "RUTA ${i+1}" }
            }

            rutasList.add(Ruta(
                distanciaKm = distanciaM / 1000.0,
                duracionMin = duracionS / 60,
                puntos = puntos,
                color = colores.getOrElse(i) { Color.GRAY },
                etiqueta = etiqueta
            ))
        }

        // Ordenar: primero la más rápida
        return rutasList.sortedBy { it.duracionMin }
    }

    private fun dibujarRutas() {
        rutas.forEach { ruta ->
            val esSeleccionada = ruta == rutaSeleccionada
            val ancho = if (esSeleccionada) 12f else 6f
            val alpha = if (esSeleccionada) 255 else 120

            val polyline = map.addPolyline(
                PolylineOptions()
                    .addAll(ruta.puntos)
                    .width(ancho)
                    .color(ruta.color)
                    .geodesic(true)
            )
            polyline.tag = ruta
        }
    }

    private fun mostrarTarjetasRutas() {
        containerRutas.removeAllViews()
        containerRutas.visibility = View.VISIBLE

        rutas.forEachIndexed { index, ruta ->
            val card = LayoutInflater.from(this).inflate(R.layout.item_route_option, containerRutas, false)

            val cardView = card.findViewById<MaterialCardView>(R.id.cardRoute)
            val txtEtiqueta = card.findViewById<TextView>(R.id.txtEtiqueta)
            val txtTiempo = card.findViewById<TextView>(R.id.txtTiempo)
            val txtDistancia = card.findViewById<TextView>(R.id.txtDistancia)
            val txtPrecio = card.findViewById<TextView>(R.id.txtPrecio)
            val indicador = card.findViewById<View>(R.id.routeIndicator)

            // Datos
            txtEtiqueta.text = ruta.etiqueta
            txtTiempo.text = formatDuration(ruta.duracionMin)
            txtDistancia.text = "%.1f km".format(ruta.distanciaKm)

            val precio = DeliveryPricing.calculateDeliveryPrice(ruta.distanciaKm)
            txtPrecio.text = "$$precio"

            // Estilo según selección
            val esSeleccionada = ruta == rutaSeleccionada
            cardView.strokeWidth = if (esSeleccionada) 3 else 1
            cardView.strokeColor = if (esSeleccionada) ruta.color else Color.parseColor("#333333")
            cardView.alpha = if (esSeleccionada) 1.0f else 0.7f
            indicador.setBackgroundColor(ruta.color)

            // Click para seleccionar
            cardView.setOnClickListener {
                rutaSeleccionada = ruta
                map.clear()
                addBaseMarker()
                selectedLocation?.let { loc ->
                    map.addMarker(
                        MarkerOptions()
                            .position(loc)
                            .title("Entrega")
                            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                    )
                }
                dibujarRutas()
                mostrarTarjetasRutas()
                updateInfoPanel(ruta)
            }

            containerRutas.addView(card)
        }

        // Actualizar panel con la seleccionada
        rutaSeleccionada?.let { updateInfoPanel(it) }
    }

    private fun updateInfoPanel(ruta: Ruta) {
        val price = DeliveryPricing.calculateDeliveryPrice(ruta.distanciaKm)
        val zone = DeliveryPricing.getZoneDescription(ruta.distanciaKm)

        textDistance.text = "🛣️ ${"%.1f".format(ruta.distanciaKm)} km"
        textZone.text     = "📍 $zone"
        textPrice.text    = "💲 $$price"
        textDuration.text = "⏱️ ${formatDuration(ruta.duracionMin)}"

        buttonConfirm.isEnabled = true
    }

    private fun zoomToFitAllRoutes() {
        val builder = LatLngBounds.Builder()
        builder.include(baseLocation)
        selectedLocation?.let { builder.include(it) }

        rutas.forEach { ruta ->
            ruta.puntos.forEach { builder.include(it) }
        }

        try {
            val bounds = builder.build()
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
        } catch (e: Exception) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(baseLocation, 13f))
        }
    }

    private fun fallbackToStraightLine(destination: LatLng) {
        val distanceKm = DeliveryPricing.calculateDistance(
            baseLocation.latitude, baseLocation.longitude,
            destination.latitude, destination.longitude
        )

        val rutaFallback = Ruta(
            distanciaKm = distanceKm,
            duracionMin = 0,
            puntos = listOf(baseLocation, destination),
            color = Color.GRAY,
            etiqueta = "LÍNEA RECTA"
        )

        rutas = listOf(rutaFallback)
        rutaSeleccionada = rutaFallback

        map.addPolyline(
            PolylineOptions()
                .add(baseLocation, destination)
                .width(8f)
                .color(Color.GRAY)
                .pattern(listOf(Dash(20f), Gap(10f)))
        )

        updateInfoPanel(rutaFallback)
        buttonConfirm.isEnabled = true
        containerRutas.visibility = View.GONE
    }

    // ═══════════════════════════════════════════════════
    // DECODE POLYLINE
    // ═══════════════════════════════════════════════════

    private fun decodePolyline(encoded: String): List<LatLng> {
        val poly = mutableListOf<LatLng>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dLat

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dLng

            poly.add(LatLng(lat / 1E5, lng / 1E5))
        }
        return poly
    }

    // ═══════════════════════════════════════════════════
    // BÚSQUEDA Y CONFIRMACIÓN
    // ═══════════════════════════════════════════════════

    private fun searchAddress() {
        val addressText = editAddress.text.toString().trim()
        if (addressText.isEmpty()) {
            Toast.makeText(this, "Ingresá una dirección", Toast.LENGTH_SHORT).show()
            return
        }

        showLoading(true)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val geocoder = Geocoder(this@DeliveryZonesActivity, Locale.getDefault())
                val addresses = geocoder.getFromLocationName("$addressText, Rosario, Argentina", 5)

                withContext(Dispatchers.Main) {
                    showLoading(false)
                    when {
                        addresses.isNullOrEmpty() ->
                            Toast.makeText(this@DeliveryZonesActivity, "No encontrado", Toast.LENGTH_SHORT).show()
                        addresses.size == 1 -> {
                            val loc = LatLng(addresses[0].latitude, addresses[0].longitude)
                            selectLocation(loc)
                            map.animateCamera(CameraUpdateFactory.newLatLngZoom(loc, 15f))
                        }
                        else -> showAddressSelectionDialog(addresses)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    showLoading(false)
                    Toast.makeText(this@DeliveryZonesActivity, "Error", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showAddressSelectionDialog(addresses: List<Address>) {
        val opciones = addresses.map { it.getAddressLine(0) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Seleccioná una dirección")
            .setItems(opciones) { _, which ->
                val loc = LatLng(addresses[which].latitude, addresses[which].longitude)
                selectLocation(loc)
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(loc, 15f))
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private suspend fun getAddressFromLocation(latLng: LatLng) {
        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            val addresses = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                withContext(Dispatchers.Main) {
                    editAddress.setText(addresses[0].getAddressLine(0))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Geocoder error", e)
        }
    }

    private fun confirmLocation() {
        val ruta = rutaSeleccionada ?: run {
            Toast.makeText(this, "Seleccioná una ruta", Toast.LENGTH_SHORT).show()
            return
        }

        val location = selectedLocation ?: return

        intent.putExtra(EXTRA_LATITUDE, location.latitude)
        intent.putExtra(EXTRA_LONGITUDE, location.longitude)
        intent.putExtra(EXTRA_ADDRESS, editAddress.text.toString())
        intent.putExtra(EXTRA_DISTANCE, ruta.distanciaKm)
        intent.putExtra(EXTRA_PRICE, DeliveryPricing.calculateDeliveryPrice(ruta.distanciaKm))
        intent.putExtra(EXTRA_ZONE, DeliveryPricing.getZoneDescription(ruta.distanciaKm))
        intent.putExtra(EXTRA_DURATION, ruta.duracionMin)

        setResult(RESULT_OK, intent)
        finish()
    }

    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        buttonSearch.isEnabled = !show
    }

    private fun formatDuration(minutes: Int): String {
        return when {
            minutes <= 0 -> "--"
            minutes < 60 -> "$minutes min"
            else -> "${minutes / 60}h ${minutes % 60}min"
        }
    }

    // Permisos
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

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST && grantResults.isNotEmpty()
            && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            enableMyLocation()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}