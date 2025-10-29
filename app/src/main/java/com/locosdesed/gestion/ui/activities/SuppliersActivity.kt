package com.locodesed.gestion.ui.activities

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Supplier
import com.locodesed.gestion.ui.adapters.SupplierAdapter
import com.locodesed.gestion.ui.viewmodel.SupplierViewModel

class SuppliersActivity : AppCompatActivity() {

    private lateinit var supplierViewModel: SupplierViewModel
    private lateinit var adapter: SupplierAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_suppliers)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.suppliers)

        supplierViewModel = ViewModelProvider(this)[SupplierViewModel::class.java]

        setupRecyclerView()

        findViewById<FloatingActionButton>(R.id.fabAddSupplier).setOnClickListener {
            showAddSupplierDialog()
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewSuppliers)
        adapter = SupplierAdapter(
            onEdit = { supplier ->
                showEditSupplierDialog(supplier)
            },
            onDelete = { supplier ->
                supplierViewModel.delete(supplier)
                Toast.makeText(this, "Proveedor eliminado", Toast.LENGTH_SHORT).show()
            }
        )

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        supplierViewModel.allSuppliers.observe(this) { suppliers ->
            adapter.submitList(suppliers)
            findViewById<View>(R.id.textViewEmpty).visibility =
                if (suppliers.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showAddSupplierDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_supplier, null)

        val editTextName = dialogView.findViewById<TextInputEditText>(R.id.editTextName)
        val editTextPhone = dialogView.findViewById<TextInputEditText>(R.id.editTextPhone)
        val editTextEmail = dialogView.findViewById<TextInputEditText>(R.id.editTextEmail)
        val editTextAddress = dialogView.findViewById<TextInputEditText>(R.id.editTextAddress)
        val editTextNotes = dialogView.findViewById<TextInputEditText>(R.id.editTextNotes)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonSave).setOnClickListener {
            val name = editTextName.text.toString().trim()

            if (name.isEmpty()) {
                Toast.makeText(this, "El nombre es obligatorio", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val supplier = Supplier(
                name = name,
                phone = editTextPhone.text.toString().trim(),
                email = editTextEmail.text.toString().trim(),
                address = editTextAddress.text.toString().trim(),
                notes = editTextNotes.text.toString().trim()
            )

            supplierViewModel.insert(supplier) {}
            Toast.makeText(this, "Proveedor agregado", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showEditSupplierDialog(supplier: Supplier) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_supplier, null)
        val editTextName = dialogView.findViewById<TextInputEditText>(R.id.editTextName)
        val editTextPhone = dialogView.findViewById<TextInputEditText>(R.id.editTextPhone)
        val editTextEmail = dialogView.findViewById<TextInputEditText>(R.id.editTextEmail)
        val editTextAddress = dialogView.findViewById<TextInputEditText>(R.id.editTextAddress)
        val editTextNotes = dialogView.findViewById<TextInputEditText>(R.id.editTextNotes)

        // Cargar datos existentes
        editTextName.setText(supplier.name)
        editTextPhone.setText(supplier.phone)
        editTextEmail.setText(supplier.email)
        editTextAddress.setText(supplier.address)
        editTextNotes.setText(supplier.notes)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonSave).setOnClickListener {
            val name = editTextName.text.toString().trim()

            if (name.isEmpty()) {
                Toast.makeText(this, "El nombre es obligatorio", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val updatedSupplier = supplier.copy(
                name = name,
                phone = editTextPhone.text.toString().trim(),
                email = editTextEmail.text.toString().trim(),
                address = editTextAddress.text.toString().trim(),
                notes = editTextNotes.text.toString().trim()
            )

            supplierViewModel.update(updatedSupplier)
            Toast.makeText(this, "Proveedor actualizado", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }

        dialog.show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}