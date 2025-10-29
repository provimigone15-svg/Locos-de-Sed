package com.locodesed.gestion.ui.activities

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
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
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.adapters.OrderDetailItemAdapter
import com.locodesed.gestion.ui.viewmodel.OrderViewModel
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.utils.PdfTicketGenerator
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class OrderDetailActivity : AppCompatActivity() {

    private lateinit var orderViewModel: OrderViewModel
    private lateinit var adapter: OrderDetailItemAdapter
    private lateinit var pdfGenerator: PdfTicketGenerator

    private var orderId: Long = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_detail)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Detalle de Comanda"

        orderViewModel = ViewModelProvider(this)[OrderViewModel::class.java]
        pdfGenerator = PdfTicketGenerator(this)

        orderId = intent.getLongExtra("ORDER_ID", -1)

        if (orderId != -1L) {
            setupRecyclerView()
            loadOrderDetails()
            setupListeners()
        } else {
            Toast.makeText(this, "Error al cargar la comanda", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewItems)
        adapter = OrderDetailItemAdapter()
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun loadOrderDetails() {
        lifecycleScope.launch {
            val order = orderViewModel.getOrderById(orderId)

            if (order != null) {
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

                // Cargar items
                val items = orderViewModel.getOrderItems(orderId)
                adapter.submitList(items)
            }
        }
    }

    private fun setupListeners() {
        // Botón imprimir
        findViewById<MaterialButton>(R.id.buttonPrint).setOnClickListener {
            showPrinterDialog()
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

    private fun showPrinterDialog() {
        AlertDialog.Builder(this)
            .setTitle("Imprimir Ticket")
            .setMessage("Se generará un PDF del ticket que podrás imprimir con cualquier app de impresión (Funny Print, etc.)")
            .setPositiveButton("Generar PDF") { _, _ ->
                generateAndSharePdf()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun generateAndSharePdf() {
        lifecycleScope.launch {
            try {
                // Mostrar progreso
                val progressDialog = AlertDialog.Builder(this@OrderDetailActivity)
                    .setTitle("Generando PDF...")
                    .setMessage("Por favor espere...")
                    .setCancelable(false)
                    .create()
                progressDialog.show()

                // Obtener datos de la orden
                val order = orderViewModel.getOrderById(orderId)
                val items = orderViewModel.getOrderItems(orderId)

                if (order == null) {
                    progressDialog.dismiss()
                    showErrorDialog("Error al cargar los datos de la comanda")
                    return@launch
                }

                // Generar PDF
                val pdfFile = pdfGenerator.generateTicketPdf(order, items)

                progressDialog.dismiss()

                if (pdfFile != null && pdfFile.exists()) {
                    // Abrir PDF con app de impresión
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

            // Intentar abrir con apps de impresión
            val chooser = Intent.createChooser(intent, "Imprimir con...")
            startActivity(chooser)

        } catch (e: Exception) {
            showErrorDialog("No se encontró ninguna app para abrir el PDF. Instale un lector de PDF o Funny Print.")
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

            // Si se cancela una comanda completada, restituir stock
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
                    // Restituir producto individual
                    productViewModel.addStock(item.productId, item.quantity)
                } else if (item.comboId != null) {
                    // Restituir productos del combo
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
        finish()
        return true
    }
}