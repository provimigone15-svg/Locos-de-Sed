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
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Waste
import com.locosdesed.gestion.ui.adapters.WasteAdapter
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.ui.viewmodel.WasteViewModel
import kotlinx.coroutines.launch

class WastesActivity : AppCompatActivity() {

    private lateinit var wasteViewModel: WasteViewModel
    private lateinit var productViewModel: ProductViewModel
    private lateinit var adapter: WasteAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wastes)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.wastes)

        wasteViewModel = ViewModelProvider(this)[WasteViewModel::class.java]
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        setupRecyclerView()

        findViewById<FloatingActionButton>(R.id.fabAddWaste).setOnClickListener {
            showAddWasteDialog()
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewWastes)
        adapter = WasteAdapter(
            onDelete = { waste ->
                wasteViewModel.delete(waste)
                Toast.makeText(this, "Merma eliminada", Toast.LENGTH_SHORT).show()
            }
        )

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        wasteViewModel.allWastes.observe(this) { wastes ->
            adapter.submitList(wastes)
            findViewById<View>(R.id.textViewEmpty).visibility =
                if (wastes.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showAddWasteDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_waste, null)

        val spinnerProducts = dialogView.findViewById<Spinner>(R.id.spinnerProducts)
        val editTextQuantity = dialogView.findViewById<TextInputEditText>(R.id.editTextQuantity)
        val radioGroupReason = dialogView.findViewById<RadioGroup>(R.id.radioGroupReason)
        val editTextNotes = dialogView.findViewById<TextInputEditText>(R.id.editTextNotes)

        // Cargar productos en el spinner
        productViewModel.allProducts.observe(this) { products ->
            val productNames = products.map { it.name }
            val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, productNames)
            spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerProducts.adapter = spinnerAdapter
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonSave).setOnClickListener {
            val selectedPosition = spinnerProducts.selectedItemPosition
            val quantity = editTextQuantity.text.toString().toIntOrNull() ?: 0
            val notes = editTextNotes.text.toString().trim()

            if (quantity <= 0) {
                Toast.makeText(this, "La cantidad debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val reason = when (radioGroupReason.checkedRadioButtonId) {
                R.id.radioRotten -> "ROTO"
                R.id.radioExpired -> "VENCIDO"
                R.id.radioLost -> "PERDIDO"
                else -> "OTRO"
            }

            lifecycleScope.launch {
                val products = productViewModel.allProducts.value ?: emptyList()
                if (products.isNotEmpty()) {
                    val product = products[selectedPosition]
                    val costLoss = product.costPrice * quantity

                    val waste = Waste(
                        productId = product.id,
                        productName = product.name,
                        quantity = quantity,
                        reason = reason,
                        date = System.currentTimeMillis(),
                        notes = notes,
                        costLoss = costLoss
                    )

                    wasteViewModel.insert(waste) {}

                    // Descontar del stock
                    productViewModel.subtractStock(product.id, quantity)

                    Toast.makeText(this@WastesActivity, "Merma registrada", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}