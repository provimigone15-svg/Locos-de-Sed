package com.locodesed.gestion.ui.activities

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Purchase
import com.locodesed.gestion.data.model.PurchaseItem
import com.locodesed.gestion.ui.adapters.PurchaseItemEditAdapter
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.ui.viewmodel.PurchaseViewModel
import com.locodesed.gestion.ui.viewmodel.SupplierViewModel
import kotlinx.coroutines.launch

class AddPurchaseActivity : AppCompatActivity() {

    private lateinit var purchaseViewModel: PurchaseViewModel
    private lateinit var productViewModel: ProductViewModel
    private lateinit var supplierViewModel: SupplierViewModel

    private lateinit var spinnerSuppliers: Spinner
    private lateinit var editTextInvoiceNumber: TextInputEditText
    private lateinit var editTextNotes: TextInputEditText
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var totalTextView: TextView

    private val purchaseItems = mutableListOf<PurchaseItemData>()
    private lateinit var adapter: PurchaseItemEditAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_purchase)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Nueva Compra"

        purchaseViewModel = ViewModelProvider(this)[PurchaseViewModel::class.java]
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]
        supplierViewModel = ViewModelProvider(this)[SupplierViewModel::class.java]

        initViews()
        setupRecyclerView()
        loadSuppliers()
        setupListeners()
    }

    private fun initViews() {
        spinnerSuppliers = findViewById(R.id.spinnerSuppliers)
        editTextInvoiceNumber = findViewById(R.id.editTextInvoiceNumber)
        editTextNotes = findViewById(R.id.editTextNotes)
        recyclerView = findViewById(R.id.recyclerViewPurchaseItems)
        emptyView = findViewById(R.id.textViewEmptyItems)
        totalTextView = findViewById(R.id.textViewTotal)
    }

    private fun setupRecyclerView() {
        adapter = PurchaseItemEditAdapter(
            items = purchaseItems,
            onRemove = { position ->
                purchaseItems.removeAt(position)
                adapter.notifyItemRemoved(position)
                updateTotal()
                updateEmptyView()
            }
        )
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
        updateEmptyView()
    }

    private fun loadSuppliers() {
        supplierViewModel.allSuppliers.observe(this) { suppliers ->
            val supplierNames = suppliers.map { it.name }
            val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, supplierNames)
            spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerSuppliers.adapter = spinnerAdapter
        }
    }

    private fun setupListeners() {
        findViewById<MaterialButton>(R.id.buttonAddProduct).setOnClickListener {
            showAddProductDialog()
        }

        findViewById<MaterialButton>(R.id.buttonSavePurchase).setOnClickListener {
            savePurchase()
        }
    }

    private fun showAddProductDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_purchase_item, null)
        val spinnerProducts = dialogView.findViewById<Spinner>(R.id.spinnerProducts)
        val editTextQuantity = dialogView.findViewById<TextInputEditText>(R.id.editTextQuantity)
        val editTextUnitCost = dialogView.findViewById<TextInputEditText>(R.id.editTextUnitCost)

        // Cargar productos
        productViewModel.allProducts.observe(this) { products ->
            val productNames = products.map { it.name }
            val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, productNames)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerProducts.adapter = adapter
        }
        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonAdd).setOnClickListener {
            val selectedPosition = spinnerProducts.selectedItemPosition
            val quantity = editTextQuantity.text.toString().toIntOrNull() ?: 0
            val unitCost = editTextUnitCost.text.toString().toDoubleOrNull() ?: 0.0

            if (quantity <= 0) {
                Toast.makeText(this, "La cantidad debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (unitCost <= 0) {
                Toast.makeText(this, "El costo debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val products = productViewModel.allProducts.value ?: emptyList()
            if (products.isNotEmpty()) {
                val product = products[selectedPosition]

                purchaseItems.add(
                    PurchaseItemData(
                        productId = product.id,
                        productName = product.name,
                        quantity = quantity,
                        unitCost = unitCost
                    )
                )
                adapter.notifyItemInserted(purchaseItems.size - 1)
                updateTotal()
                updateEmptyView()
                dialog.dismiss()
            }
        }

        dialog.show()
    }

    private fun updateTotal() {
        var total = 0.0
        for (item in purchaseItems) {
            total += item.unitCost * item.quantity
        }
        totalTextView.text = "$${String.format("%.2f", total)}"
    }

    private fun updateEmptyView() {
        emptyView.visibility = if (purchaseItems.isEmpty()) View.VISIBLE else View.GONE
        recyclerView.visibility = if (purchaseItems.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun savePurchase() {
        if (purchaseItems.isEmpty()) {
            Toast.makeText(this, "Debes agregar al menos un producto", Toast.LENGTH_SHORT).show()
            return
        }

        val invoiceNumber = editTextInvoiceNumber.text.toString().trim()
        val notes = editTextNotes.text.toString().trim()

        lifecycleScope.launch {
            val suppliers = supplierViewModel.allSuppliers.value ?: emptyList()
            val supplierId = if (suppliers.isNotEmpty()) suppliers[spinnerSuppliers.selectedItemPosition].id else null

            var totalAmount = 0.0
            for (item in purchaseItems) {
                totalAmount += item.unitCost * item.quantity
            }

            val purchase = Purchase(
                supplierId = supplierId,
                date = System.currentTimeMillis(),
                totalAmount = totalAmount,
                notes = notes,
                invoiceNumber = invoiceNumber
            )

            purchaseViewModel.insertPurchase(purchase) { purchaseId ->
                lifecycleScope.launch {
                    for (item in purchaseItems) {
                        val purchaseItem = PurchaseItem(
                            purchaseId = purchaseId,
                            productId = item.productId,
                            quantity = item.quantity,
                            unitCost = item.unitCost,
                            productName = item.productName
                        )
                        purchaseViewModel.insertPurchaseItem(purchaseItem)

                        // Agregar al stock y actualizar costo
                        val product = productViewModel.getProductById(item.productId)
                        product?.let {
                            productViewModel.addStock(item.productId, item.quantity)
                            // Actualizar el precio de costo del producto
                            productViewModel.update(it.copy(costPrice = item.unitCost))
                        }
                    }

                    runOnUiThread {
                        Toast.makeText(this@AddPurchaseActivity, "Compra registrada", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    data class PurchaseItemData(
        val productId: Long,
        val productName: String,
        val quantity: Int,
        val unitCost: Double
    )
}