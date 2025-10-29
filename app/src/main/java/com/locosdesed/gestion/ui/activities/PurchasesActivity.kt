package com.locodesed.gestion.ui.activities

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.adapters.PurchaseAdapter
import com.locodesed.gestion.ui.viewmodel.PurchaseViewModel
import com.locodesed.gestion.ui.viewmodel.SupplierViewModel
import kotlinx.coroutines.launch

class PurchasesActivity : AppCompatActivity() {

    private lateinit var purchaseViewModel: PurchaseViewModel
    private lateinit var supplierViewModel: SupplierViewModel
    private lateinit var adapter: PurchaseAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_purchases)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.purchases)

        purchaseViewModel = ViewModelProvider(this)[PurchaseViewModel::class.java]
        supplierViewModel = ViewModelProvider(this)[SupplierViewModel::class.java]

        setupRecyclerView()

        findViewById<FloatingActionButton>(R.id.fabAddPurchase).setOnClickListener {
            startActivity(Intent(this, AddPurchaseActivity::class.java))
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewPurchases)
        adapter = PurchaseAdapter(
            supplierViewModel = supplierViewModel,
            lifecycleOwner = this,
            onDelete = { purchase ->
                purchaseViewModel.deletePurchase(purchase)
                Toast.makeText(this, "Compra eliminada", Toast.LENGTH_SHORT).show()
            }
        )

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        purchaseViewModel.allPurchases.observe(this) { purchases ->
            adapter.submitList(purchases)
            findViewById<View>(R.id.textViewEmpty).visibility =
                if (purchases.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}