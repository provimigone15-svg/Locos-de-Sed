package com.locodesed.gestion.ui.activities

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.*
import com.locodesed.gestion.ui.adapters.OrderItemAdapter
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.ui.viewmodel.DeliveryZoneViewModel
import com.locodesed.gestion.ui.viewmodel.OrderViewModel
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.ui.viewmodel.CashRegisterViewModel
import kotlinx.coroutines.launch

class CreateOrderActivity : AppCompatActivity() {

    private lateinit var orderViewModel: OrderViewModel
    private lateinit var productViewModel: ProductViewModel
    private lateinit var comboViewModel: ComboViewModel
    private lateinit var deliveryZoneViewModel: DeliveryZoneViewModel
    private lateinit var cashRegisterViewModel: CashRegisterViewModel

    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var totalAmountTextView: TextView
    private lateinit var totalProfitTextView: TextView
    private lateinit var deliveryCostTextView: TextView
    private lateinit var spinnerDeliveryZone: Spinner

    private lateinit var editTextCustomerName: TextInputEditText
    private lateinit var editTextCustomerPhone: TextInputEditText
    private lateinit var editTextCustomerAddress: TextInputEditText
    private lateinit var buttonOpenMap: MaterialButton
    private lateinit var layoutMapInfo: View
    private lateinit var textMapDistance: TextView
    private lateinit var textMapZone: TextView
    private lateinit var radioGroupPaymentMethod: RadioGroup

    private val orderItems = mutableListOf<OrderItemData>()
    private lateinit var adapter: OrderItemAdapter

    private var availableProducts = listOf<Product>()
    private var availableCombos = listOf<Combo>()
    private var deliveryZones = listOf<DeliveryZone>()
    private var selectedDeliveryZone: DeliveryZone? = null

    // Datos del mapa
    private var deliveryLatitude: Double = 0.0
    private var deliveryLongitude: Double = 0.0
    private var deliveryDistance: Double = 0.0
    private var deliveryPrice: Int = 0
    private var deliveryZoneName: String = ""

    // Launcher para el mapa
    private val mapLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.let { data ->
                deliveryLatitude = data.getDoubleExtra(DeliveryZonesActivity.EXTRA_LATITUDE, 0.0)
                deliveryLongitude = data.getDoubleExtra(DeliveryZonesActivity.EXTRA_LONGITUDE, 0.0)
                deliveryDistance = data.getDoubleExtra(DeliveryZonesActivity.EXTRA_DISTANCE, 0.0)
                deliveryPrice = data.getIntExtra(DeliveryZonesActivity.EXTRA_PRICE, 0)
                deliveryZoneName = data.getStringExtra(DeliveryZonesActivity.EXTRA_ZONE) ?: ""
                val address = data.getStringExtra(DeliveryZonesActivity.EXTRA_ADDRESS) ?: ""

                // Actualizar UI
                editTextCustomerAddress.setText(address)
                textMapDistance.text = "Distancia: ${String.format("%.2f", deliveryDistance)} km"
                textMapZone.text = "Zona: $deliveryZoneName"
                deliveryCostTextView.text = "Costo de envío: $$deliveryPrice"
                layoutMapInfo.visibility = View.VISIBLE

                // Actualizar totales
                updateTotals()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_order)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.new_order)

        orderViewModel = ViewModelProvider(this)[OrderViewModel::class.java]
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]
        comboViewModel = ViewModelProvider(this)[ComboViewModel::class.java]
        deliveryZoneViewModel = ViewModelProvider(this)[DeliveryZoneViewModel::class.java]
        cashRegisterViewModel = ViewModelProvider(this)[CashRegisterViewModel::class.java]

        initViews()
        setupRecyclerView()
        loadData()
        setupListeners()
    }

    private fun initViews() {
        recyclerView = findViewById(R.id.recyclerViewOrderItems)
        emptyView = findViewById(R.id.textViewEmptyOrder)
        totalAmountTextView = findViewById(R.id.textViewTotalAmount)
        totalProfitTextView = findViewById(R.id.textViewTotalProfit)
        deliveryCostTextView = findViewById(R.id.textViewDeliveryCost)
        spinnerDeliveryZone = findViewById(R.id.spinnerDeliveryZone)
        radioGroupPaymentMethod = findViewById(R.id.radioGroupPaymentMethod)

        editTextCustomerName = findViewById(R.id.editTextCustomerName)
        editTextCustomerPhone = findViewById(R.id.editTextCustomerPhone)
        editTextCustomerAddress = findViewById(R.id.editTextCustomerAddress)

        buttonOpenMap = findViewById(R.id.buttonOpenMap)
        layoutMapInfo = findViewById(R.id.layoutMapInfo)
        textMapDistance = findViewById(R.id.textMapDistance)
        textMapZone = findViewById(R.id.textMapZone)
    }

    private fun setupRecyclerView() {
        adapter = OrderItemAdapter(
            items = orderItems,
            onRemove = { position ->
                orderItems.removeAt(position)
                adapter.notifyItemRemoved(position)
                updateTotals()
                updateEmptyView()
            }
        )
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
        updateEmptyView()
    }

    private fun loadData() {
        productViewModel.allProducts.observe(this) { products ->
            availableProducts = products
        }

        comboViewModel.allCombos.observe(this) { combos ->
            availableCombos = combos
        }

        deliveryZoneViewModel.allActiveZones.observe(this) { zones ->
            deliveryZones = zones
            setupDeliveryZoneSpinner()
        }
    }

    private fun setupDeliveryZoneSpinner() {
        val zoneNames = mutableListOf("Sin zona de entrega")
        zoneNames.addAll(deliveryZones.map { it.name })

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, zoneNames)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerDeliveryZone.adapter = adapter

        spinnerDeliveryZone.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position == 0) {
                    selectedDeliveryZone = null
                    // Si hay precio calculado del mapa, usarlo
                    if (deliveryPrice > 0) {
                        deliveryCostTextView.text = "Costo de envío: $deliveryPrice"
                    } else {
                        deliveryCostTextView.text = "Costo de envío: $0"
                    }
                } else {
                    selectedDeliveryZone = deliveryZones[position - 1]
                    deliveryCostTextView.text = "Costo de envío: $0 (usar mapa)"
                }
                updateTotals()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupListeners() {
        findViewById<MaterialButton>(R.id.buttonAddItem).setOnClickListener {
            showAddItemDialog()
        }

        findViewById<MaterialButton>(R.id.buttonCompleteOrder).setOnClickListener {
            completeOrder()
        }

        buttonOpenMap.setOnClickListener {
            openMapActivity()
        }
    }

    private fun openMapActivity() {
        val intent = Intent(this, DeliveryZonesActivity::class.java)
        mapLauncher.launch(intent)
    }

    private fun showAddItemDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_order_item, null)
        val radioGroup = dialogView.findViewById<RadioGroup>(R.id.radioGroupItemType)
        val radioProduct = dialogView.findViewById<RadioButton>(R.id.radioProduct)
        val radioCombo = dialogView.findViewById<RadioButton>(R.id.radioCombo)
        val spinner = dialogView.findViewById<Spinner>(R.id.spinnerItems)
        val editTextQuantity = dialogView.findViewById<TextInputEditText>(R.id.editTextQuantity)

        updateSpinner(spinner, true)

        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.radioProduct -> updateSpinner(spinner, true)
                R.id.radioCombo -> updateSpinner(spinner, false)
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonAdd).setOnClickListener {
            val isProduct = radioProduct.isChecked
            val quantity = editTextQuantity.text.toString().toIntOrNull() ?: 1
            val selectedPosition = spinner.selectedItemPosition

            if (quantity <= 0) {
                Toast.makeText(this, "La cantidad debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                if (isProduct) {
                    if (availableProducts.isNotEmpty()) {
                        val product = availableProducts[selectedPosition]

                        if (product.stock < quantity) {
                            Toast.makeText(
                                this@CreateOrderActivity,
                                "Stock insuficiente (Disponible: ${product.stock})",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@launch
                        }

                        orderItems.add(
                            OrderItemData(
                                productId = product.id,
                                comboId = null,
                                name = product.name,
                                quantity = quantity,
                                unitPrice = product.salePrice,
                                unitCost = product.costPrice
                            )
                        )
                        adapter.notifyItemInserted(orderItems.size - 1)
                    }
                } else {
                    if (availableCombos.isNotEmpty()) {
                        val combo = availableCombos[selectedPosition]
                        val availableUnits = comboViewModel.calculateAvailableComboUnits(combo.id)

                        if (availableUnits < quantity) {
                            Toast.makeText(
                                this@CreateOrderActivity,
                                "No hay suficiente stock para armar $quantity combos (Disponibles: $availableUnits)",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@launch
                        }

                        val comboProducts = comboViewModel.getComboProducts(combo.id)
                        var totalCost = 0.0
                        for (cp in comboProducts) {
                            val product = productViewModel.getProductById(cp.productId)
                            product?.let {
                                totalCost += it.costPrice * cp.quantity
                            }
                        }

                        orderItems.add(
                            OrderItemData(
                                productId = null,
                                comboId = combo.id,
                                name = combo.name,
                                quantity = quantity,
                                unitPrice = combo.salePrice,
                                unitCost = totalCost
                            )
                        )
                        adapter.notifyItemInserted(orderItems.size - 1)
                    }
                }

                updateTotals()
                updateEmptyView()
                dialog.dismiss()
            }
        }

        dialog.show()
    }

    private fun updateSpinner(spinner: Spinner, isProduct: Boolean) {
        val items = if (isProduct) {
            availableProducts.map { it.name }
        } else {
            availableCombos.map { it.name }
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, items)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
    }

    private fun updateTotals() {
        var totalProfit = 0.0
        var totalAmount = 0.0

        for (item in orderItems) {
            val itemTotal = item.unitPrice * item.quantity
            val itemCost = item.unitCost * item.quantity
            totalAmount += itemTotal
            totalProfit += (itemTotal - itemCost)
        }

        // Usar precio del mapa si está disponible
        val deliveryCost = if (deliveryPrice > 0) {
            deliveryPrice.toDouble()
        } else {
            0.0
        }

        totalAmount += deliveryCost

        totalAmountTextView.text = "$${String.format("%.2f", totalAmount)}"
        totalProfitTextView.text = "$${String.format("%.2f", totalProfit)}"
    }

    private fun updateEmptyView() {
        emptyView.visibility = if (orderItems.isEmpty()) View.VISIBLE else View.GONE
        recyclerView.visibility = if (orderItems.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun completeOrder() {
        if (orderItems.isEmpty()) {
            Toast.makeText(this, "Debes agregar al menos un item", Toast.LENGTH_SHORT).show()
            return
        }

        val customerName = editTextCustomerName.text.toString().trim()
        val customerPhone = editTextCustomerPhone.text.toString().trim()
        val customerAddress = editTextCustomerAddress.text.toString().trim()

        lifecycleScope.launch {
            try {
                var totalProfit = 0.0
                var totalAmount = 0.0

                for (item in orderItems) {
                    val itemTotal = item.unitPrice * item.quantity
                    val itemCost = item.unitCost * item.quantity
                    totalAmount += itemTotal
                    totalProfit += (itemTotal - itemCost)
                }

                // Usar precio del mapa si está disponible
                val deliveryCost = if (deliveryPrice > 0) {
                    deliveryPrice.toDouble()
                } else {
                    0.0
                }

                totalAmount += deliveryCost

                val order = Order(
                    date = System.currentTimeMillis(),
                    totalProfit = totalProfit,
                    totalAmount = totalAmount,
                    deliveryCost = deliveryCost,
                    status = "PENDIENTE",
                    customerName = customerName,
                    customerAddress = customerAddress,
                    customerPhone = customerPhone,
                    deliveryZone = if (deliveryZoneName.isNotEmpty()) deliveryZoneName else (selectedDeliveryZone?.name ?: ""),
                    latitude = deliveryLatitude,
                    longitude = deliveryLongitude,
                    isCompleted = true
                )

                orderViewModel.insert(order) { orderId ->
                    lifecycleScope.launch {
                        for (item in orderItems) {
                            val orderItem = OrderItem(
                                orderId = orderId,
                                productId = item.productId,
                                comboId = item.comboId,
                                quantity = item.quantity,
                                itemName = item.name,
                                unitPrice = item.unitPrice
                            )
                            orderViewModel.insertOrderItem(orderItem)

                            if (item.productId != null) {
                                productViewModel.subtractStock(item.productId, item.quantity)
                            } else if (item.comboId != null) {
                                val comboProducts = comboViewModel.getComboProducts(item.comboId)
                                for (cp in comboProducts) {
                                    productViewModel.subtractStock(
                                        cp.productId,
                                        cp.quantity * item.quantity
                                    )
                                }
                            }
                        }

                        val currentCashRegister = cashRegisterViewModel.getCurrentOpenRegister()

                        if (currentCashRegister != null) {
                            val paymentMethod = when (radioGroupPaymentMethod.checkedRadioButtonId) {
                                R.id.radioPaymentCash -> "EFECTIVO"
                                R.id.radioPaymentCard -> "TARJETA"
                                R.id.radioPaymentTransfer -> "TRANSFERENCIA"
                                else -> "EFECTIVO"
                            }

                            val transaction = CashTransaction(
                                registerId = currentCashRegister.id,
                                type = "VENTA",
                                paymentMethod = paymentMethod,
                                amount = totalAmount,
                                description = "Comanda #$orderId - $customerName",
                                date = System.currentTimeMillis(),
                                orderId = orderId
                            )

                            cashRegisterViewModel.insertTransaction(transaction)
                        }

                        runOnUiThread {
                            Toast.makeText(
                                this@CreateOrderActivity,
                                getString(R.string.order_completed),
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this@CreateOrderActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    data class OrderItemData(
        val productId: Long?,
        val comboId: Long?,
        val name: String,
        val quantity: Int,
        val unitPrice: Double,
        val unitCost: Double
    )
}