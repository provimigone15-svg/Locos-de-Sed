package com.locodesed.gestion.ui.activities

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.adapters.TransactionAdapter
import com.locodesed.gestion.ui.viewmodel.CashRegisterViewModel
import kotlinx.coroutines.launch

class TransactionsActivity : AppCompatActivity() {

    private lateinit var cashRegisterViewModel: CashRegisterViewModel
    private lateinit var adapter: TransactionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_transactions)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Movimientos de Caja"

        cashRegisterViewModel = ViewModelProvider(this)[CashRegisterViewModel::class.java]

        val registerId = intent.getLongExtra("REGISTER_ID", -1)

        if (registerId != -1L) {
            setupRecyclerView()
            loadTransactions(registerId)
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewTransactions)
        adapter = TransactionAdapter()
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun loadTransactions(registerId: Long) {
        lifecycleScope.launch {
            val transactions = cashRegisterViewModel.getTransactionsByRegister(registerId)
            adapter.submitList(transactions)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}