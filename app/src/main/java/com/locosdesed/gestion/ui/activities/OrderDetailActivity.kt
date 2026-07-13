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
import android.widget.ImageButton
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.DeliveryPricing
import com.locodesed.gestion.ui.adapters.OrderDetailItemAdapter
import com.locodesed.gestion.ui.viewmodel.OrderViewModel
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.utils.PdfTicketGenerator
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class OrderDetailActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var orderViewModel: OrderViewModel
    private lateinit var adapter: OrderDetailItemAdapter
    private lateinit var pdfGenerator: PdfTicketGenerator

    private var orderId: Long = -1
    private var currentOrderLatitude: Double = 0.0
    private var currentOrderLongitude: Double = 0.0
    private var currentOrderAddress: String = ""
    private var currentOrderStatus: String = ""

    // Mapa embebido
    private var map: GoogleMap? = null
    private var isMapReady = false

    private val baseLocation = LatLng(
        DeliveryPricing.BASE_LATITUDE,
        DeliveryPricing.BASE_LONGITUDE
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        // ⚠️ IMPORTANTE: Postergar transición ANTES de super.onCreate()
        // para que el sistema la prepare correctamente
        supportPostponeEnterTransition()

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_detail)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Detalle de Comanda"

        orderViewModel = ViewModelProvider(this)[OrderViewModel::class.java]
        pdfGenerator = PdfTicketGenerator(this)

        orderId = intent.getLongExtra("ORDER_ID", -1)

        if (orderId != -1L) {
            setupRecyclerView()
            setupMap()
            loadOrderDetails()
            setupListeners()
        } else {
            Toast.makeText(this, "Error al cargar la comanda", Toast.LENGTH_SHORT).show()
            // ⚠️ Siempre iniciar la transición postergada antes de finish()
            supportStartPostponedEnterTransition()
            finish()
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewItems)
        adapter = OrderDetailItemAdapter()
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
    }

    // Inicializar el mapa embebido
    private fun setupMap() {
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.mapPreview) as? SupportMapFragment
        mapFragment?.getMapAsync(this)
    }

    // Callback cuando el mapa está listo
    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap
        isMapReady = true

        // Configurar mapa como preview (no interactivo con gestos)
        map?.uiSettings?.apply {
            isZoomControlsEnabled = false
            isScrollGesturesEnabled = false
            isZoomGesturesEnabled = false
            isRotateGesturesEnabled = false
            isTiltGesturesEnabled = false
            isMapToolbarEnabled = false
            isMyLocationButtonEnabled = false
        }

        // Si ya tenemos los datos del pedido, mostrar ubicación
        if (currentOrderLatitude != 0.0 && currentOrderLongitude != 0.0) {
            showLocationOnMap()
        }
    }

    // Mostrar ubicación del cliente en el mapa
    private fun showLocationOnMap() {
        if (!isMapReady || map == null) return

        val customerLocation = LatLng(currentOrderLatitude, currentOrderLongitude)

        // Limpiar marcadores anteriores
        map?.clear()

        // Marcador del local (base)
        map?.addMarker(
            MarkerOptions()
                .position(baseLocation)
                .title("🏪 Locos de Sed")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
        )

        // Marcador del cliente
        map?.addMarker(
            MarkerOptions()
                .position(customerLocation)
                .title("📍 Cliente")
                .snippet(currentOrderAddress)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
        )

        // Mover cámara para mostrar ambos puntos
        val builder = LatLngBounds.Builder()
        builder.include(baseLocation)
        builder.include(customerLocation)

        try {
            val bounds = builder.build()
            map?.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 80))
        } catch (e: Exception) {
            map?.moveCamera(CameraUpdateFactory.newLatLngZoom(customerLocation, 15f))
        }
    }

    private fun loadOrderDetails() {
        lifecycleScope.launch {
            val order = orderViewModel.getOrderById(orderId)

            if (order != null) {
                // Guardar datos para navegación
                currentOrderLatitude = order.latitude
                currentOrderLongitude = order.longitude
                currentOrderAddress = order.customerAddress
                currentOrderStatus = order.status

                // Actualizar dirección en el overlay del mapa
                findViewById<TextView>(R.id.textViewAddressOverlay)?.text =
                    if (order.customerAddress.isNotEmpty()) order.customerAddress else "Sin dirección"

                // Mostrar/ocultar mapa según si hay coordenadas
                val hasLocation = order.latitude != 0.0 && order.longitude != 0.0
                val cardMapContainer = findViewById<androidx.cardview.widget.CardView>(R.id.cardMapContainer)

                if (!hasLocation) {
                    cardMapContainer?.visibility = View.GONE
                } else {
                    cardMapContainer?.visibility = View.VISIBLE
                    // Si el mapa ya está listo, mostrar ubicación
                    showLocationOnMap()
                }

                // Información general
                findViewById<TextView>(R.id.textViewOrderNumber).text = "Comanda #${order.id}"

                val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                findViewById<TextView>(R.id.textViewDate).text = dateFormat.format(Date(order.date))

                // Estado
                val statusTextView = findViewById<TextView>(R.id.textViewStatus)
                statusTextView.text = order.status
                statusTextView.setBackgroundResource(
                    when (order.status) {
                        "PENDIENTE" -> R.drawable.status_badge_pending
                        "EN CAMINO" -> R.drawable.status_badge_in_transit
                        "ENTREGADO" -> R.drawable.status_badge
                        "CANCELADO" -> R.drawable.status_badge_cancelled
                        else -> R.drawable.status_badge
                    }
                )

                // Cliente
                val customerNameView = findViewById<TextView>(R.id.textViewCustomerName)
                val customerPhoneView = findViewById<TextView>(R.id.textViewCustomerPhone)
                val customerAddressView = findViewById<TextView>(R.id.textViewCustomerAddress)
                val deliveryZoneView = findViewById<TextView>(R.id.textViewDeliveryZone)

                if (order.customerName.isNotEmpty()) {
                    customerNameView.text = order.customerName
                    customerNameView.visibility = View.VISIBLE
                } else {
                    customerNameView.visibility = View.GONE
                }

                if (order.customerPhone.isNotEmpty()) {
                    customerPhoneView.text = order.customerPhone
                    customerPhoneView.visibility = View.VISIBLE
                } else {
                    customerPhoneView.visibility = View.GONE
                }

                if (order.customerAddress.isNotEmpty()) {
                    customerAddressView.text = order.customerAddress
                    customerAddressView.visibility = View.VISIBLE
                } else {
                    customerAddressView.visibility = View.GONE
                }

                if (order.deliveryZone.isNotEmpty()) {
                    deliveryZoneView.text = "Zona: ${order.deliveryZone}"
                    deliveryZoneView.visibility = View.VISIBLE
                } else {
                    deliveryZoneView.visibility = View.GONE
                }

                // Totales
                findViewById<TextView>(R.id.textViewDeliveryCost).text =
                    "$${String.format("%.2f", order.deliveryCost)}"
                findViewById<TextView>(R.id.textViewTotalAmount).text =
                    "$${String.format("%.2f", order.totalAmount)}"
                findViewById<TextView>(R.id.textViewProfit).text =
                    "$${String.format("%.2f", order.totalProfit)}"

                // Estado actual en el RadioGroup
                val radioGroup = findViewById<RadioGroup>(R.id.radioGroupStatus)
                when (order.status) {
                    "PENDIENTE" -> findViewById<RadioButton>(R.id.radioPending).isChecked = true
                    "EN CAMINO" -> findViewById<RadioButton>(R.id.radioInTransit).isChecked = true
                    "ENTREGADO" -> findViewById<RadioButton>(R.id.radioDelivered).isChecked = true
                    "CANCELADO" -> findViewById<RadioButton>(R.id.radioCancelled).isChecked = true
                }

                // Mostrar/ocultar FAB de navegación
                val fabNavigate = findViewById<ExtendedFloatingActionButton>(R.id.fabNavigate)
                if (hasLocation) {
                    fabNavigate.visibility = View.VISIBLE
                } else {
                    fabNavigate.visibility = View.GONE
                }

                // Cargar items
                val items = orderViewModel.getOrderItems(orderId)
                adapter.submitList(items)

                // 🆕 INICIAR TRANSICIÓN POSTERGADA cuando los datos están listos
                // Esto evita que la animación se vea vacía o crashee
                supportStartPostponedEnterTransition()

            } else {
                // Si no encontró la orden, iniciar transición igual para no quedar colgado
                supportStartPostponedEnterTransition()
                Toast.makeText(this@OrderDetailActivity, "Error al cargar la comanda", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun setupListeners() {
        // Botón imprimir
        findViewById<MaterialButton>(R.id.buttonPrint).setOnClickListener {
            showPrinterDialog()
        }

        // FAB Navegar
        findViewById<ExtendedFloatingActionButton>(R.id.fabNavigate).setOnClickListener {
            openNavigation()
        }

        // Botón ampliar mapa (ir al mapa grande)
        findViewById<ImageButton>(R.id.buttonExpandMap)?.setOnClickListener {
            openMapActivity()
        }

        // Cambiar estado
        findViewById<RadioGroup>(R.id.radioGroupStatus).setOnCheckedChangeListener { _, checkedId ->
            val newStatus = when (checkedId) {
                R.id.radioPending -> "PENDIENTE"
                R.id.radioInTransit -> "EN CAMINO"
                R.id.radioDelivered -> "ENTREGADO"
                R.id.radioCancelled -> "CANCELADO"
                else -> "PENDIENTE"
            }

            updateOrderStatus(newStatus)
        }

        // Eliminar comanda
        findViewById<MaterialButton>(R.id.buttonDelete).setOnClickListener {
            showDeleteConfirmation()
        }
    }

    // Abrir navegación directa con Google Maps
    private fun openNavigation() {
        if (currentOrderLatitude == 0.0 && currentOrderLongitude == 0.0) {
            Toast.makeText(this, "Esta comanda no tiene ubicación", Toast.LENGTH_SHORT).show()
            return
        }

        val uri = Uri.parse("google.navigation:q=$currentOrderLatitude,$currentOrderLongitude&mode=d")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            // Fallback: navegador
            val webUri = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=$currentOrderLatitude,$currentOrderLongitude"
            )
            startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    // Abrir el mapa grande (OrdersMapActivity) con este pedido destacado
    private fun openMapActivity() {
        val intent = Intent(this, OrdersMapActivity::class.java).apply {
            putExtra("HIGHLIGHT_ORDER_ID", orderId)
            putExtra("FOCUS_LATITUDE", currentOrderLatitude)
            putExtra("FOCUS_LONGITUDE", currentOrderLongitude)
        }
        startActivity(intent)
    }

    private fun showPrinterDialog() {
        AlertDialog.Builder(this)
            .setTitle("Imprimir Ticket")
            .setMessage("Se generará un PDF del ticket.")
            .setPositiveButton("Generar PDF") { _, _ ->
                generateAndSharePdf()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun generateAndSharePdf() {
        lifecycleScope.launch {
            try {
                val progressDialog = AlertDialog.Builder(this@OrderDetailActivity)
                    .setTitle("Generando PDF...")
                    .setMessage("Por favor espere...")
                    .setCancelable(false)
                    .create()
                progressDialog.show()

                val order = orderViewModel.getOrderById(orderId)
                val items = orderViewModel.getOrderItems(orderId)

                if (order == null) {
                    progressDialog.dismiss()
                    showErrorDialog("Error al cargar los datos de la comanda")
                    return@launch
                }

                val pdfFile = pdfGenerator.generateTicketPdf(order, items)

                progressDialog.dismiss()

                if (pdfFile != null && pdfFile.exists()) {
                    openPdfFile(pdfFile)
                } else {
                    showErrorDialog("Error al generar el PDF del ticket")
                }

            } catch (e: Exception) {
                showErrorDialog("Error: ${e.message}")
            }
        }
    }

    private fun openPdfFile(file: File) {
        try {
            val uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooser = Intent.createChooser(intent, "Imprimir con...")
            startActivity(chooser)

        } catch (e: Exception) {
            showErrorDialog("No se encontró ninguna app para abrir el PDF. Instale un lector de PDF.")
        }
    }

    private fun showErrorDialog(message: String) {
        AlertDialog.Builder(this)
            .setTitle("Error")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun updateOrderStatus(newStatus: String) {
        lifecycleScope.launch {
            val order = orderViewModel.getOrderById(orderId)

            if (order != null && order.isCompleted && newStatus == "CANCELADO") {
                restoreStock()
            }

            orderViewModel.updateOrderStatus(orderId, newStatus)
            Toast.makeText(this@OrderDetailActivity, "Estado actualizado", Toast.LENGTH_SHORT).show()
        }
    }

    private fun restoreStock() {
        lifecycleScope.launch {
            val items = orderViewModel.getOrderItems(orderId)
            val productViewModel = ViewModelProvider(this@OrderDetailActivity)[ProductViewModel::class.java]
            val comboViewModel = ViewModelProvider(this@OrderDetailActivity)[ComboViewModel::class.java]

            for (item in items) {
                if (item.productId != null) {
                    productViewModel.addStock(item.productId, item.quantity)
                } else if (item.comboId != null) {
                    val comboProducts = comboViewModel.getComboProducts(item.comboId)
                    for (cp in comboProducts) {
                        productViewModel.addStock(cp.productId, cp.quantity * item.quantity)
                    }
                }
            }
        }
    }

    private fun showDeleteConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Eliminar Comanda")
            .setMessage("¿Estás seguro de que deseas eliminar esta comanda? Esta acción no se puede deshacer.")
            .setPositiveButton("Eliminar") { _, _ ->
                deleteOrder()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun deleteOrder() {
        lifecycleScope.launch {
            val order = orderViewModel.getOrderById(orderId)
            if (order != null) {
                orderViewModel.delete(order)
                Toast.makeText(this@OrderDetailActivity, "Comanda eliminada", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        // 🆕 Para que la transición de vuelta funcione correctamente
        supportFinishAfterTransition()
        return true
    }
}