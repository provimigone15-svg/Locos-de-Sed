package com.locodesed.gestion.ui.activities

import android.content.Intent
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
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.ui.adapters.SimulatedComboItemAdapter
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.launch

class ComboSimulatorActivity : AppCompatActivity() {

    private lateinit var productViewModel: ProductViewModel

    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View
    private lateinit var buttonAddProduct: MaterialButton
    private lateinit var buttonClear: MaterialButton
    private lateinit var buttonCreateCombo: MaterialButton

    // Cards de resumen
    private lateinit var cardAnalysis: MaterialCardView
    private lateinit var textTotalCost: TextView
    private lateinit var textSuggestedPrice20: TextView
    private lateinit var textSuggestedPrice30: TextView
    private lateinit var textSuggestedPrice40: TextView
    private lateinit var textMaxUnits: TextView
    private lateinit var textPotentialProfit: TextView
    private lateinit var textRecommendation: TextView

    private val simulatedProducts = mutableListOf<SimulatedComboItem>()
    private lateinit var adapter: SimulatedComboItemAdapter
    private var availableProducts = listOf<Product>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_combo_simulator)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Simulador de Combos"

        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        initViews()
        setupRecyclerView()
        observeProducts()
        setupListeners()
    }

    private fun initViews() {
        recyclerView = findViewById(R.id.recyclerViewSimulatedProducts)
        emptyView = findViewById(R.id.textViewEmpty)
        buttonAddProduct = findViewById(R.id.buttonAddProduct)
        buttonClear = findViewById(R.id.buttonClear)
        buttonCreateCombo = findViewById(R.id.buttonCreateCombo)

        cardAnalysis = findViewById(R.id.cardAnalysis)
        textTotalCost = findViewById(R.id.textTotalCost)
        textSuggestedPrice20 = findViewById(R.id.textSuggestedPrice20)
        textSuggestedPrice30 = findViewById(R.id.textSuggestedPrice30)
        textSuggestedPrice40 = findViewById(R.id.textSuggestedPrice40)
        textMaxUnits = findViewById(R.id.textMaxUnits)
        textPotentialProfit = findViewById(R.id.textPotentialProfit)
        textRecommendation = findViewById(R.id.textRecommendation)

        updateEmptyView()
    }

    private fun setupRecyclerView() {
        adapter = SimulatedComboItemAdapter(
            items = simulatedProducts,
            onQuantityChanged = { position, newQuantity ->
                simulatedProducts[position] = simulatedProducts[position].copy(quantity = newQuantity)
                calculateAnalysis()
            },
            onRemove = { position ->
                simulatedProducts.removeAt(position)
                adapter.notifyItemRemoved(position)
                updateEmptyView()
                calculateAnalysis()
            }
        )
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun observeProducts() {
        productViewModel.allProducts.observe(this) { products ->
            availableProducts = products.filter { it.stock > 0 }
        }
    }

    private fun setupListeners() {
        buttonAddProduct.setOnClickListener {
            showAddProductDialog()
        }

        buttonClear.setOnClickListener {
            simulatedProducts.clear()
            adapter.notifyDataSetChanged()
            updateEmptyView()
            calculateAnalysis()
        }

        buttonCreateCombo.setOnClickListener {
            if (simulatedProducts.isEmpty()) {
                Toast.makeText(this, "Agregá al menos un producto", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showCreateComboDialog()
        }
    }

    private fun showAddProductDialog() {
        if (availableProducts.isEmpty()) {
            Toast.makeText(this, "No hay productos con stock disponible", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_select_product_quantity, null)
        val spinner = dialogView.findViewById<Spinner>(R.id.spinnerProducts)
        val editTextQuantity = dialogView.findViewById<TextInputEditText>(R.id.editTextQuantity)

        val productNames = availableProducts.map { "${it.name} (Stock: ${it.stock})" }
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, productNames)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        val dialog = AlertDialog.Builder(this)
            .setTitle("Agregar Producto")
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

            // Verificar si ya existe el producto
            val existingIndex = simulatedProducts.indexOfFirst { it.product.id == selectedProduct.id }
            if (existingIndex != -1) {
                simulatedProducts[existingIndex] = simulatedProducts[existingIndex].copy(quantity = quantity)
                adapter.notifyItemChanged(existingIndex)
            } else {
                simulatedProducts.add(SimulatedComboItem(selectedProduct, quantity))
                adapter.notifyItemInserted(simulatedProducts.size - 1)
            }

            updateEmptyView()
            calculateAnalysis()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun calculateAnalysis() {
        if (simulatedProducts.isEmpty()) {
            cardAnalysis.visibility = View.GONE
            return
        }

        cardAnalysis.visibility = View.VISIBLE

        // Calcular costo total
        var totalCost = 0.0
        for (item in simulatedProducts) {
            totalCost += item.product.costPrice * item.quantity
        }

        // Precios sugeridos con diferentes márgenes
        val price20 = totalCost * 1.20  // 20% ganancia
        val price30 = totalCost * 1.30  // 30% ganancia
        val price40 = totalCost * 1.40  // 40% ganancia

        // Calcular máximo de unidades según stock
        var maxUnits = Int.MAX_VALUE
        for (item in simulatedProducts) {
            val possibleUnits = item.product.stock / item.quantity
            if (possibleUnits < maxUnits) {
                maxUnits = possibleUnits
            }
        }

        if (maxUnits == Int.MAX_VALUE) maxUnits = 0

        // Ganancia potencial vendiendo todo (usando margen 30%)
        val potentialProfit = if (maxUnits > 0) {
            (price30 - totalCost) * maxUnits
        } else {
            0.0
        }

        // Actualizar UI
        textTotalCost.text = "$${String.format("%,.0f", totalCost)}"
        textSuggestedPrice20.text = "$${String.format("%,.0f", price20)} (20%)"
        textSuggestedPrice30.text = "$${String.format("%,.0f", price30)} (30%)"
        textSuggestedPrice40.text = "$${String.format("%,.0f", price40)} (40%)"
        textMaxUnits.text = "$maxUnits unidades"
        textPotentialProfit.text = "$${String.format("%,.0f", potentialProfit)}"

        // Recomendación
        val recommendation = when {
            maxUnits == 0 -> "⚠️ No hay stock suficiente para armar ningún combo"
            maxUnits < 5 -> "⚠️ Stock bajo: solo podés armar $maxUnits combos"
            maxUnits < 10 -> "✅ Stock aceptable: podés armar $maxUnits combos"
            potentialProfit > 10000 -> "🔥 ¡EXCELENTE! Alta rentabilidad potencial"
            potentialProfit > 5000 -> "💰 Buena opción de combo rentable"
            else -> "✅ Combo viable con ganancia moderada"
        }

        textRecommendation.text = recommendation

        // Resaltar mejor opción (30% es el equilibrio ideal)
        textSuggestedPrice30.setTextColor(getColor(R.color.profit_positive))
        textSuggestedPrice30.textSize = 18f
    }

    private fun showCreateComboDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_create_combo_from_simulator, null)
        val editTextName = dialogView.findViewById<TextInputEditText>(R.id.editTextComboName)
        val editTextPrice = dialogView.findViewById<TextInputEditText>(R.id.editTextComboPrice)

        // Sugerir precio con 30% de ganancia
        var totalCost = 0.0
        for (item in simulatedProducts) {
            totalCost += item.product.costPrice * item.quantity
        }
        val suggestedPrice = totalCost * 1.30
        editTextPrice.setText(String.format("%.0f", suggestedPrice))

        // Sugerir nombre basado en productos
        val productNames = simulatedProducts.map { it.product.name.split(" ")[0] }.take(2)
        val suggestedName = "Combo ${productNames.joinToString(" + ")}"
        editTextName.setText(suggestedName)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Crear Combo")
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonCreate).setOnClickListener {
            val name = editTextName.text.toString().trim()
            val priceText = editTextPrice.text.toString().trim()

            if (name.isEmpty()) {
                Toast.makeText(this, "Ingresá un nombre", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val price = priceText.toDoubleOrNull() ?: 0.0
            if (price <= 0) {
                Toast.makeText(this, "Ingresá un precio válido", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Redirigir a AddEditComboActivity con los datos
            val intent = Intent(this, AddEditComboActivity::class.java)
            intent.putExtra("SUGGESTED_NAME", name)
            intent.putExtra("SUGGESTED_PRICE", price)

            // Pasar IDs de productos y cantidades
            val productIds = simulatedProducts.map { it.product.id }.toLongArray()
            val quantities = simulatedProducts.map { it.quantity }.toIntArray()
            intent.putExtra("PRODUCT_IDS", productIds)
            intent.putExtra("QUANTITIES", quantities)

            startActivity(intent)
            finish()
        }

        dialog.show()
    }

    private fun updateEmptyView() {
        emptyView.visibility = if (simulatedProducts.isEmpty()) View.VISIBLE else View.GONE
        recyclerView.visibility = if (simulatedProducts.isEmpty()) View.GONE else View.VISIBLE
        buttonClear.isEnabled = simulatedProducts.isNotEmpty()
        buttonCreateCombo.isEnabled = simulatedProducts.isNotEmpty()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    data class SimulatedComboItem(
        val product: Product,
        val quantity: Int
    )
}