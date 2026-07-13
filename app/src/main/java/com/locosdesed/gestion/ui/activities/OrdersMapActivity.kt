package com.locodesed.gestion.ui.activities

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.DeliveryPricing
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.ui.adapters.AddressOrderAdapter
import com.locodesed.gestion.ui.viewmodel.OrderViewModel
import java.text.SimpleDateFormat
import java.util.*

class OrdersMapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var map: GoogleMap
    private lateinit var orderViewModel: OrderViewModel
    private lateinit var chipGroup: ChipGroup
    private lateinit var textOrderCount: TextView

    private var allOrders = listOf<Order>()
    private var currentFilter = "TODOS"

    private val baseLocation = LatLng(
        DeliveryPricing.BASE_LATITUDE,
        DeliveryPricing.BASE_LONGITUDE
    )

    // Mapa para agrupar por dirección exacta
    private val addressGroups = mutableMapOf<String, MutableList<Order>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_orders_map)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Mapa de Pedidos"

        orderViewModel = ViewModelProvider(this)[OrderViewModel::class.java]

        chipGroup = findViewById(R.id.chipGroupFilters)
        textOrderCount = findViewById(R.id.textOrderCount)

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        setupFilters()
        observeOrders()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap

        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isCompassEnabled = true
        map.uiSettings.isMyLocationButtonEnabled = false

        // Marcar ubicación del local
        map.addMarker(
            MarkerOptions()
                .position(baseLocation)
                .title("🏪 Locos de Sed")
                .snippet("San Juan 2901, Rosario")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
        )

        // Centrar en Rosario
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(baseLocation, 13f))

        // Click en marcador - mostrar BottomSheet con historial
        map.setOnMarkerClickListener { marker ->
            val addressKey = marker.tag as? String
            if (addressKey != null) {
                showAddressBottomSheet(addressKey)
            }
            true
        }
    }

    private fun setupFilters() {
        chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            if (checkedIds.isNotEmpty()) {
                val chip = findViewById<Chip>(checkedIds[0])
                currentFilter = when (chip.id) {
                    R.id.chipTodos -> "TODOS"
                    R.id.chipPendientes -> "PENDIENTE"
                    R.id.chipEnCamino -> "EN_CAMINO"
                    R.id.chipEntregados -> "ENTREGADO"
                    R.id.chipCancelados -> "CANCELADO"
                    else -> "TODOS"
                }
                filterOrders()
            }
        }
    }

    private fun observeOrders() {
        orderViewModel.allOrders.observe(this) { orders ->
            allOrders = orders.filter {
                it.latitude != 0.0 && it.longitude != 0.0
            }
            filterOrders()
        }
    }

    private fun filterOrders() {
        val filteredOrders = if (currentFilter == "TODOS") {
            val startOfToday = getStartOfDay(System.currentTimeMillis())
            allOrders.filter { it.date >= startOfToday }
        } else {
            allOrders.filter { it.status == currentFilter }
        }

        updateMap(filteredOrders)
        updateOrderCount(filteredOrders.size)
    }

    private fun updateMap(orders: List<Order>) {
        // Limpiar marcadores anteriores (excepto el del local)
        map.clear()

        // Volver a poner el local
        map.addMarker(
            MarkerOptions()
                .position(baseLocation)
                .title("🏪 Locos de Sed")
                .snippet("San Juan 2901, Rosario")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
        )

        // Agrupar por dirección exacta (lat/lng con 5 decimales = ~1 metro)
        addressGroups.clear()

        orders.forEach { order ->
            val latKey = String.format("%.5f", order.latitude)
            val lngKey = String.format("%.5f", order.longitude)
            val addressKey = "${latKey}_${lngKey}"

            addressGroups.getOrPut(addressKey) { mutableListOf() }.add(order)
        }

        // Crear un marcador por dirección única con contador
        addressGroups.forEach { (addressKey, ordersAtAddress) ->
            val firstOrder = ordersAtAddress.first()
            val position = LatLng(firstOrder.latitude, firstOrder.longitude)

            // Contador total histórico (todos los tiempos)
            val totalHistoricalCount = countHistoricalOrdersAtLocation(firstOrder.latitude, firstOrder.longitude)

            // SIEMPRE usar marker con número
            val markerIcon = createNumberedMarker(totalHistoricalCount, firstOrder.status)

            val marker = map.addMarker(
                MarkerOptions()
                    .position(position)
                    .title("${ordersAtAddress.size} pedido${if (ordersAtAddress.size > 1) "s" else ""} aquí")
                    .snippet("${firstOrder.customerAddress}\nTotal histórico: $totalHistoricalCount envíos")
                    .icon(markerIcon)
            )

            marker?.tag = addressKey
        }

        // Ajustar cámara
        if (orders.isNotEmpty()) {
            val builder = LatLngBounds.Builder()
            builder.include(baseLocation)
            orders.forEach { order ->
                builder.include(LatLng(order.latitude, order.longitude))
            }
            try {
                val bounds = builder.build()
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
            } catch (e: Exception) {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(baseLocation, 13f))
            }
        }
    }

    // Contar pedidos históricos en la misma ubicación (todos los tiempos)
    private fun countHistoricalOrdersAtLocation(lat: Double, lng: Double): Int {
        val latKey = String.format("%.5f", lat)
        val lngKey = String.format("%.5f", lng)

        return allOrders.count { order ->
            String.format("%.5f", order.latitude) == latKey &&
                    String.format("%.5f", order.longitude) == lngKey
        }
    }

    // SIEMPRE crear marker con número, no importa si es 1 o 100
    private fun createNumberedMarker(count: Int, status: String): BitmapDescriptor {
        val size = 120
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Color según estado del pedido más reciente
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        circlePaint.color = when (status) {
            "PENDIENTE" -> Color.parseColor("#FF9800")   // Naranja
            "EN_CAMINO" -> Color.parseColor("#FFC107")   // Amarillo
            "ENTREGADO" -> Color.parseColor("#4CAF50")   // Verde
            "CANCELADO" -> Color.parseColor("#F44336")   // Rojo
            else -> Color.parseColor("#2196F3")          // Azul
        }

        // Sombra
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        shadowPaint.color = Color.parseColor("#40000000")
        canvas.drawCircle(size / 2f + 3, size / 2f + 3, size / 2f - 6, shadowPaint)

        // Círculo de fondo
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 6, circlePaint)

        // Borde blanco grueso
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = 5f
        strokePaint.color = Color.WHITE
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 6, strokePaint)

        // Número grande centrado
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        textPaint.color = Color.WHITE
        textPaint.textSize = when {
            count >= 100 -> 42f
            count >= 10 -> 50f
            else -> 58f
        }
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.isFakeBoldText = true

        val text = if (count >= 1000) "999+" else count.toString()
        val bounds = Rect()
        textPaint.getTextBounds(text, 0, text.length, bounds)
        canvas.drawText(text, size / 2f, size / 2f + bounds.height() / 2f - 2, textPaint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    // BottomSheet que muestra TODOS los pedidos de esa dirección
    private fun showAddressBottomSheet(addressKey: String) {
        val ordersAtAddress = addressGroups[addressKey] ?: return

        val bottomSheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_address_history, null)

        // Título con dirección
        val firstOrder = ordersAtAddress.first()
        view.findViewById<TextView>(R.id.textAddressTitle).text =
            firstOrder.customerAddress.ifEmpty { "Sin dirección" }

        // Contador histórico
        val totalCount = countHistoricalOrdersAtLocation(firstOrder.latitude, firstOrder.longitude)
        view.findViewById<TextView>(R.id.textHistoryCount).text =
            "$totalCount envíos totales a esta dirección"

        // Lista de pedidos en esta dirección
        val recyclerView = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerViewAddressOrders)
        recyclerView.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)

        // Adapter simple para la lista
        val adapter = AddressOrderAdapter(ordersAtAddress) { order ->
            // Click en un pedido → ir al detalle
            val intent = Intent(this, OrderDetailActivity::class.java)
            intent.putExtra("ORDER_ID", order.id)
            startActivity(intent)
            bottomSheet.dismiss()
        }
        recyclerView.adapter = adapter

        // Botón navegar a esta dirección
        view.findViewById<MaterialButton>(R.id.buttonNavigateToAddress).setOnClickListener {
            openGoogleMapsNavigation(firstOrder.latitude, firstOrder.longitude, firstOrder.customerAddress)
            bottomSheet.dismiss()
        }

        bottomSheet.setContentView(view)
        bottomSheet.show()
    }

    private fun openGoogleMapsNavigation(latitude: Double, longitude: Double, address: String) {
        val uri = Uri.parse("google.navigation:q=$latitude,$longitude")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        intent.setPackage("com.google.android.apps.maps")

        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            val browserUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude")
            startActivity(Intent(Intent.ACTION_VIEW, browserUri))
        }
    }

    private fun updateOrderCount(count: Int) {
        textOrderCount.text = "$count pedido${if (count != 1) "s" else ""}"
    }

    private fun getStartOfDay(timestamp: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}