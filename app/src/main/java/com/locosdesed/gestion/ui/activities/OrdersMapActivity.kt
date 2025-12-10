package com.locodesed.gestion.ui.activities

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.DeliveryPricing
import com.locodesed.gestion.data.model.Order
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

    private val orderMarkers = mutableMapOf<Long, Marker>()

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

        // Configurar mapa
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isCompassEnabled = true
        map.uiSettings.isMyLocationButtonEnabled = false

        // Marcar ubicación del local
        map.addMarker(
            MarkerOptions()
                .position(baseLocation)
                .title("🏪 Locos de Sed")
                .snippet("San Juan 2901, Rosario")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
        )

        // Centrar en Rosario
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(baseLocation, 13f))

        // Click en marcador
        map.setOnMarkerClickListener { marker ->
            val orderId = marker.tag as? Long
            if (orderId != null) {
                showOrderBottomSheet(orderId)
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
            // Mostrar solo pedidos de hoy para "TODOS"
            val startOfToday = getStartOfDay(System.currentTimeMillis())
            allOrders.filter { it.date >= startOfToday }
        } else {
            allOrders.filter { it.status == currentFilter }
        }

        updateMap(filteredOrders)
        updateOrderCount(filteredOrders.size)
    }

    private fun updateMap(orders: List<Order>) {
        // Limpiar marcadores anteriores
        orderMarkers.values.forEach { it.remove() }
        orderMarkers.clear()

        // Agregar nuevos marcadores
        orders.forEach { order ->
            val position = LatLng(order.latitude, order.longitude)
            val marker = map.addMarker(
                MarkerOptions()
                    .position(position)
                    .title("Pedido #${order.id}")
                    .snippet("${order.customerName} - ${order.status}")
                    .icon(getMarkerIcon(order.status))
            )

            marker?.let {
                it.tag = order.id
                orderMarkers[order.id] = it
            }
        }

        // Ajustar cámara para mostrar todos los marcadores
        if (orders.isNotEmpty()) {
            val builder = LatLngBounds.Builder()
            builder.include(baseLocation) // Incluir el local
            orders.forEach { order ->
                builder.include(LatLng(order.latitude, order.longitude))
            }
            try {
                val bounds = builder.build()
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
            } catch (e: Exception) {
                // Si falla, centrar en el local
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(baseLocation, 13f))
            }
        }
    }

    private fun getMarkerIcon(status: String): BitmapDescriptor {
        val hue = when (status) {
            "PENDIENTE" -> BitmapDescriptorFactory.HUE_ORANGE
            "EN_CAMINO" -> BitmapDescriptorFactory.HUE_YELLOW
            "ENTREGADO" -> BitmapDescriptorFactory.HUE_GREEN
            "CANCELADO" -> BitmapDescriptorFactory.HUE_RED
            else -> BitmapDescriptorFactory.HUE_BLUE
        }
        return BitmapDescriptorFactory.defaultMarker(hue)
    }

    private fun createCustomMarker(status: String): BitmapDescriptor {
        val size = 80
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Color según estado
        paint.color = when (status) {
            "PENDIENTE" -> Color.parseColor("#FF9800") // Amarillo
            "EN_CAMINO" -> Color.parseColor("#FFC107") // Azul
            "ENTREGADO" -> Color.parseColor("#4CAF50") // Verde
            "CANCELADO" -> Color.parseColor("#F44336") // Rojo
            else -> Color.parseColor("#2196F3") // Naranja
        }

        // Dibujar círculo
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4, paint)

        // Borde blanco
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = Color.WHITE
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    private fun showOrderBottomSheet(orderId: Long) {
        val order = allOrders.find { it.id == orderId } ?: return

        val bottomSheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_order_map, null)

        // Llenar información
        view.findViewById<TextView>(R.id.textOrderNumber).text = "Pedido #${order.id}"
        view.findViewById<TextView>(R.id.textCustomerName).text = order.customerName
        view.findViewById<TextView>(R.id.textCustomerPhone).text = order.customerPhone
        view.findViewById<TextView>(R.id.textCustomerAddress).text = order.customerAddress
        view.findViewById<TextView>(R.id.textTotalAmount).text =
            "$${String.format("%,.0f", order.totalAmount)}"
        view.findViewById<TextView>(R.id.textStatus).text = order.status

        // Color del estado
        val statusView = view.findViewById<TextView>(R.id.textStatus)
        statusView.setBackgroundResource(
            when (order.status) {
                "PENDIENTE" -> R.drawable.status_badge_pending
                "EN_CAMINO" -> R.drawable.status_badge_in_transit
                "ENTREGADO" -> R.drawable.status_badge
                "CANCELADO" -> R.drawable.status_badge_cancelled
                else -> R.color.primary_dark
            }
        )

        // Fecha
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        view.findViewById<TextView>(R.id.textDate).text = dateFormat.format(Date(order.date))

        // Distancia
        val distance = DeliveryPricing.calculateDistance(
            baseLocation.latitude, baseLocation.longitude,
            order.latitude, order.longitude
        )
        view.findViewById<TextView>(R.id.textDistance).text =
            "${String.format("%.2f", distance)} km del local"

        // Botón ver detalle
        view.findViewById<MaterialButton>(R.id.buttonViewDetail).setOnClickListener {
            val intent = Intent(this, OrderDetailActivity::class.java)
            intent.putExtra("ORDER_ID", order.id)
            startActivity(intent)
            bottomSheet.dismiss()
        }

        // Botón navegar
        view.findViewById<MaterialButton>(R.id.buttonNavigate).setOnClickListener {
            openGoogleMapsNavigation(order.latitude, order.longitude, order.customerAddress)
            bottomSheet.dismiss()
        }

        // Botón llamar
        view.findViewById<MaterialButton>(R.id.buttonCall).setOnClickListener {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:${order.customerPhone}")
            }
            startActivity(intent)
        }

        // Botón WhatsApp
        view.findViewById<MaterialButton>(R.id.buttonWhatsApp).setOnClickListener {
            openWhatsApp(order)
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
            // Si no tiene Google Maps, abrir en navegador
            val browserUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude")
            startActivity(Intent(Intent.ACTION_VIEW, browserUri))
        }
    }

    private fun openWhatsApp(order: Order) {
        val message = """
            🍺 *PEDIDO #${order.id}*
       
            Hola ${order.customerName}!          
            Tu pedido está ${when(order.status) {
            "PENDIENTE" -> "siendo preparado 📦"
            "EN_CAMINO" -> "en camino 🚗"
            "ENTREGADO" -> "entregado ✅"
            else -> "en camino 🚗"
        }}
            
            💰 Total: $${String.format("%,.0f", order.totalAmount)}
            📍 Dirección: ${order.customerAddress}
            
            *Locos de Sed* 🍺
        """.trimIndent()

        val phoneNumber = order.customerPhone.replace("+", "").replace(" ", "")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://wa.me/$phoneNumber?text=${Uri.encode(message)}")
        }
        startActivity(intent)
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