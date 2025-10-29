package com.locodesed.gestion.ui.activities

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.ui.adapters.ComboProductAdapter
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.launch

class AddEditComboActivity : AppCompatActivity() {

    private lateinit var comboViewModel: ComboViewModel
    private lateinit var productViewModel: ProductViewModel
    private var comboId: Long = -1
    private var currentCombo: Combo? = null

    private lateinit var editTextName: TextInputEditText
    private lateinit var editTextPrice: TextInputEditText
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View

    private val selectedProducts = mutableListOf<ComboProductItem>()
    private lateinit var adapter: ComboProductAdapter
    private var availableProducts = listOf<Product>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_combo)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        comboViewModel = ViewModelProvider(this)[ComboViewModel::class.java]
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        initViews()
        setupRecyclerView()
        loadProducts()

        comboId = intent.getLongExtra("COMBO_ID", -1)

        if (comboId != -1L) {
            supportActionBar?.title = getString(R.string.edit_combo)
            loadCombo()
        } else {
            supportActionBar?.title = getString(R.string.add_combo)
        }

        setupListeners()
    }

    private fun initViews() {
        editTextName = findViewById(R.id.editTextComboName)
        editTextPrice = findViewById(R.id.editTextComboPrice)
        recyclerView = findViewById(R.id.recyclerViewSelectedProducts)
        emptyView = findViewById(R.id.textViewEmptyProducts)
    }

    private fun setupRecyclerView() {
        adapter = ComboProductAdapter(
            products = selectedProducts,
            onRemove = { position ->
                selectedProducts.removeAt(position)
                adapter.notifyItemRemoved(position)
                updateEmptyView()
            }
        )
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
        updateEmptyView()
    }

    private fun loadProducts() {
        productViewModel.allProducts.observe(this) { products ->
            availableProducts = products
        }
    }

    private fun loadCombo() {
        lifecycleScope.launch {
            currentCombo = comboViewModel.getComboById(comboId)
            currentCombo?.let { combo ->
                editTextName.setText(combo.name)
                editTextPrice.setText(combo.salePrice.toString())

                val comboProducts = comboViewModel.getComboProducts(combo.id)
                for (comboProduct in comboProducts) {
                    val product = productViewModel.getProductById(comboProduct.productId)
                    product?.let {
                        selectedProducts.add(
                            ComboProductItem(
                                product = it,
                                quantity = comboProduct.quantity
                            )
                        )
                    }
                }
                adapter.notifyDataSetChanged()
                updateEmptyView()
            }
        }
    }

    private fun setupListeners() {
        findViewById<MaterialButton>(R.id.buttonAddProduct).setOnClickListener {
            showProductSelectionDialog()
        }

        findViewById<MaterialButton>(R.id.buttonSaveCombo).setOnClickListener {
            saveCombo()
        }
    }

    private fun showProductSelectionDialog() {
        if (availableProducts.isEmpty()) {
            Toast.makeText(this, "No hay productos disponibles", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_select_product, null)
        val spinner = dialogView.findViewById<Spinner>(R.id.spinnerProducts)
        val editTextQuantity = dialogView.findViewById<TextInputEditText>(R.id.editTextQuantity)

        val productNames = availableProducts.map { it.name }
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, productNames)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonAdd).setOnClickListener {
            val selectedPosition = spinner.selectedItemPosition
            val quantity = editTextQuantity.text.toString().toIntOrNull() ?: 1

            if (quantity <= 0) {
                Toast.makeText(this, "La cantidad debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedProduct = availableProducts[selectedPosition]

            // Verificar si el producto ya está agregado
            val existingIndex = selectedProducts.indexOfFirst { it.product.id == selectedProduct.id }
            if (existingIndex != -1) {
                selectedProducts[existingIndex] = selectedProducts[existingIndex].copy(quantity = quantity)
                adapter.notifyItemChanged(existingIndex)
            } else {
                selectedProducts.add(ComboProductItem(selectedProduct, quantity))
                adapter.notifyItemInserted(selectedProducts.size - 1)
            }

            updateEmptyView()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun saveCombo() {
        val name = editTextName.text.toString().trim()
        val priceText = editTextPrice.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, "El nombre es obligatorio", Toast.LENGTH_SHORT).show()
            return
        }

        if (selectedProducts.isEmpty()) {
            Toast.makeText(this, "Debes agregar al menos un producto", Toast.LENGTH_SHORT).show()
            return
        }

        val price = priceText.toDoubleOrNull() ?: 0.0

        val combo = Combo(
            id = if (comboId != -1L) comboId else 0,
            name = name,
            salePrice = price
        )

        lifecycleScope.launch {
            if (comboId != -1L) {
                comboViewModel.update(combo)
                comboViewModel.deleteComboProducts(comboId)
            } else {
                comboViewModel.insert(combo) { newComboId ->
                    lifecycleScope.launch {
                        saveComboProducts(newComboId)
                    }
                    return@insert
                }
                finish()
                return@launch
            }

            saveComboProducts(comboId)
            Toast.makeText(this@AddEditComboActivity, getString(R.string.success_saved), Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private suspend fun saveComboProducts(comboId: Long) {
        for (item in selectedProducts) {
            val comboProduct = ComboProduct(
                comboId = comboId,
                productId = item.product.id,
                quantity = item.quantity
            )
            comboViewModel.insertComboProduct(comboProduct)
        }
    }

    private fun updateEmptyView() {
        emptyView.visibility = if (selectedProducts.isEmpty()) View.VISIBLE else View.GONE
        recyclerView.visibility = if (selectedProducts.isEmpty()) View.GONE else View.VISIBLE
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    data class ComboProductItem(
        val product: Product,
        val quantity: Int
    )
}