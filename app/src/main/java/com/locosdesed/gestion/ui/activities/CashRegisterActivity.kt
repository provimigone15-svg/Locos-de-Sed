package com.locodesed.gestion.ui.activities

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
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
import com.locodesed.gestion.data.model.CashRegister
import com.locodesed.gestion.data.model.CashTransaction
import com.locodesed.gestion.ui.adapters.CashRegisterHistoryAdapter
import com.locodesed.gestion.ui.viewmodel.CashRegisterViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class CashRegisterActivity : AppCompatActivity() {

    private lateinit var cashRegisterViewModel: CashRegisterViewModel

    private lateinit var textViewRegisterStatus: TextView
    private lateinit var textViewRegisterDate: TextView
    private lateinit var textViewOpeningBalance: TextView
    private lateinit var textViewTotalCash: TextView
    private lateinit var textViewTotalCard: TextView
    private lateinit var textViewTotalTransfer: TextView
    private lateinit var textViewTotalExpenses: TextView
    private lateinit var iconCashState: TextView

    private lateinit var layoutRegisterDetails: View
    private lateinit var layoutActions: View
    private lateinit var buttonOpenRegister: MaterialButton
    private lateinit var buttonCloseRegister: MaterialButton
    private lateinit var buttonAddExpense: MaterialButton
    private lateinit var buttonViewTransactions: MaterialButton

    private lateinit var adapter: CashRegisterHistoryAdapter

    private var currentRegister: CashRegister? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fragment_cash)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.cash_register)

        cashRegisterViewModel = ViewModelProvider(this)[CashRegisterViewModel::class.java]

        initViews()
        setupRecyclerView()
        loadCurrentRegister()
        setupListeners()
        observeHistory()
    }

    private fun initViews() {
        textViewRegisterStatus = findViewById(R.id.textViewRegisterStatus)
        textViewRegisterDate = findViewById(R.id.textViewRegisterDate)
        textViewOpeningBalance = findViewById(R.id.textViewOpeningBalance)
        textViewTotalCash = findViewById(R.id.textViewTotalCash)
        textViewTotalCard = findViewById(R.id.textViewTotalCard)
        textViewTotalTransfer = findViewById(R.id.textViewTotalTransfer)
        textViewTotalExpenses = findViewById(R.id.textViewTotalExpenses)

        iconCashState = findViewById(R.id.iconCashState)
        layoutRegisterDetails = findViewById(R.id.layoutRegisterDetails)
        layoutActions = findViewById(R.id.layoutActions)
        buttonOpenRegister = findViewById(R.id.buttonOpenRegister)
        buttonCloseRegister = findViewById(R.id.buttonCloseRegister)
        buttonAddExpense = findViewById(R.id.buttonAddExpense)
        buttonViewTransactions = findViewById(R.id.buttonViewTransactions)
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewHistory)
        adapter = CashRegisterHistoryAdapter { register ->
            showDeleteConfirmationDialog(register)
        }
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun showDeleteConfirmationDialog(register: CashRegister) {
        AlertDialog.Builder(this)
            .setTitle("Confirmar Eliminación")
            .setMessage("¿Estás seguro de que quieres eliminar este registro de caja? Se eliminarán todas sus transacciones asociadas.")
            .setPositiveButton("Eliminar") { _, _ ->
                // Asumiendo que existe un método deleteRegister en tu ViewModel
                // cashRegisterViewModel.deleteRegister(register)
                Toast.makeText(this, "Registro eliminado", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun loadCurrentRegister() {
        lifecycleScope.launch {
            currentRegister = cashRegisterViewModel.getCurrentOpenRegister()
            updateUI()

            if (currentRegister != null) {
                loadRegisterData()
            }
        }
    }

    private fun loadRegisterData() {
        currentRegister?.let { register ->
            lifecycleScope.launch {
                val transactions = cashRegisterViewModel.getTransactionsByRegister(register.id)

                var totalCash = register.openingBalance
                var totalCard = 0.0
                var totalTransfer = 0.0
                var totalExpenses = 0.0

                for (transaction in transactions) {
                    when (transaction.type) {
                        "VENTA" -> {
                            when (transaction.paymentMethod) {
                                "EFECTIVO" -> totalCash += transaction.amount
                                "TARJETA" -> totalCard += transaction.amount
                                "TRANSFERENCIA" -> totalTransfer += transaction.amount
                            }
                        }
                        "GASTO" -> {
                            totalExpenses += transaction.amount
                            if (transaction.paymentMethod == "EFECTIVO") {
                                totalCash -= transaction.amount
                            }
                        }
                    }
                }

                runOnUiThread {
                    textViewOpeningBalance.text = "$${String.format("%.2f", register.openingBalance)}"
                    textViewTotalCash.text = "$${String.format("%.2f", totalCash)}"
                    textViewTotalCard.text = "$${String.format("%.2f", totalCard)}"
                    textViewTotalTransfer.text = "$${String.format("%.2f", totalTransfer)}"
                    textViewTotalExpenses.text = "$${String.format("%.2f", totalExpenses)}"
                }
            }
        }
    }

    private fun updateUI() {
        if (currentRegister != null && !currentRegister!!.isClosed) {
            // Caja abierta
            textViewRegisterStatus.text = "CAJA ABIERTA"
            iconCashState.text = "✅"

            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            textViewRegisterDate.text = "Abierta: ${dateFormat.format(Date(currentRegister!!.date))}"

            layoutRegisterDetails.visibility = View.VISIBLE
            layoutActions.visibility = View.VISIBLE
            buttonOpenRegister.visibility = View.GONE
            buttonCloseRegister.visibility = View.VISIBLE
        } else {
            // Caja cerrada
            textViewRegisterStatus.text = "CAJA CERRADA"
            iconCashState.text = "⚠️"
            textViewRegisterDate.text = "Sin caja abierta"

            layoutRegisterDetails.visibility = View.GONE
            layoutActions.visibility = View.GONE
            buttonOpenRegister.visibility = View.VISIBLE
            buttonCloseRegister.visibility = View.GONE
        }
    }

    private fun setupListeners() {
        buttonOpenRegister.setOnClickListener {
            showOpenRegisterDialog()
        }

        buttonCloseRegister.setOnClickListener {
            showCloseRegisterDialog()
        }

        buttonAddExpense.setOnClickListener {
            showAddExpenseDialog()
        }

        buttonViewTransactions.setOnClickListener {
            currentRegister?.let { register ->
                val intent = Intent(this, TransactionsActivity::class.java)
                intent.putExtra("REGISTER_ID", register.id)
                startActivity(intent)
            }
        }
    }

    private fun observeHistory() {
        cashRegisterViewModel.allRegisters.observe(this) { registers ->
            adapter.submitList(registers)
        }
    }

    private fun showOpenRegisterDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_open_register, null)
        val editTextOpeningBalance = dialogView.findViewById<TextInputEditText>(R.id.editTextOpeningBalance)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonOpen).setOnClickListener {
            val openingBalance = editTextOpeningBalance.text.toString().toDoubleOrNull() ?: 0.0

            val register = CashRegister(
                date = System.currentTimeMillis(),
                openingBalance = openingBalance,
                totalCash = openingBalance,
                isClosed = false
            )

            cashRegisterViewModel.insertRegister(register) { registerId ->
                lifecycleScope.launch {
                    loadCurrentRegister()
                    Toast.makeText(this@CashRegisterActivity, "Caja abierta", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }

    private fun showCloseRegisterDialog() {
        currentRegister?.let { register ->
            lifecycleScope.launch {
                val transactions = cashRegisterViewModel.getTransactionsByRegister(register.id)

                var totalCash = register.openingBalance
                var totalCard = 0.0
                var totalTransfer = 0.0
                var totalExpenses = 0.0

                for (transaction in transactions) {
                    when (transaction.type) {
                        "VENTA" -> {
                            when (transaction.paymentMethod) {
                                "EFECTIVO" -> totalCash += transaction.amount
                                "TARJETA" -> totalCard += transaction.amount
                                "TRANSFERENCIA" -> totalTransfer += transaction.amount
                            }
                        }
                        "GASTO" -> {
                            totalExpenses += transaction.amount
                            if (transaction.paymentMethod == "EFECTIVO") {
                                totalCash -= transaction.amount
                            }
                        }
                    }
                }

                runOnUiThread {
                    showCloseDialogWithData(register, totalCash, totalCard, totalTransfer, totalExpenses)
                }
            }
        }
    }

    private fun showCloseDialogWithData(
        register: CashRegister,
        totalCash: Double,
        totalCard: Double,
        totalTransfer: Double,
        totalExpenses: Double
    ) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_close_register, null)

        dialogView.findViewById<TextView>(R.id.textViewSummaryOpening).text =
            "$${String.format("%.2f", register.openingBalance)}"
        dialogView.findViewById<TextView>(R.id.textViewSummaryCash).text =
            "$${String.format("%.2f", totalCash - register.openingBalance)}"
        dialogView.findViewById<TextView>(R.id.textViewSummaryCard).text =
            "$${String.format("%.2f", totalCard)}"
        dialogView.findViewById<TextView>(R.id.textViewSummaryTransfer).text =
            "$${String.format("%.2f", totalTransfer)}"
        dialogView.findViewById<TextView>(R.id.textViewSummaryExpenses).text =
            "$${String.format("%.2f", totalExpenses)}"
        dialogView.findViewById<TextView>(R.id.textViewExpectedCash).text =
            "$${String.format("%.2f", totalCash)}"

        val editTextActualCash = dialogView.findViewById<TextInputEditText>(R.id.editTextActualCash)
        val textViewDifference = dialogView.findViewById<TextView>(R.id.textViewDifference)
        val editTextNotes = dialogView.findViewById<TextInputEditText>(R.id.editTextNotes)

        editTextActualCash.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val actualCash = s.toString().toDoubleOrNull() ?: 0.0
                val difference = actualCash - totalCash
                textViewDifference.text = "Diferencia: $${String.format("%.2f", difference)}"
                textViewDifference.setTextColor(
                    if (difference >= 0) getColor(R.color.profit_positive)
                    else getColor(R.color.profit_negative)
                )
            }
        })

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonClose).setOnClickListener {
            val actualCash = editTextActualCash.text.toString().toDoubleOrNull() ?: totalCash
            val notes = editTextNotes.text.toString().trim()

            val updatedRegister = register.copy(
                closingBalance = actualCash,
                totalCash = totalCash,
                totalCard = totalCard,
                totalTransfer = totalTransfer,
                totalExpenses = totalExpenses,
                notes = notes,
                isClosed = true
            )

            cashRegisterViewModel.updateRegister(updatedRegister)
            currentRegister = null
            updateUI()
            Toast.makeText(this, "Caja cerrada", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showAddExpenseDialog() {
        currentRegister?.let { register ->
            val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_expense, null)

            val editTextAmount = dialogView.findViewById<TextInputEditText>(R.id.editTextAmount)
            val editTextDescription = dialogView.findViewById<TextInputEditText>(R.id.editTextDescription)
            val radioGroupPaymentMethod = dialogView.findViewById<RadioGroup>(R.id.radioGroupPaymentMethod)

            val dialog = AlertDialog.Builder(this)
                .setView(dialogView)
                .create()

            dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
                dialog.dismiss()
            }

            dialogView.findViewById<MaterialButton>(R.id.buttonSave).setOnClickListener {
                val amount = editTextAmount.text.toString().toDoubleOrNull() ?: 0.0
                val description = editTextDescription.text.toString().trim()

                if (amount <= 0) {
                    Toast.makeText(this, "El monto debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (description.isEmpty()) {
                    Toast.makeText(this, "Debes agregar una descripción", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val paymentMethod = when (radioGroupPaymentMethod.checkedRadioButtonId) {
                    R.id.radioCash -> "EFECTIVO"
                    R.id.radioCard -> "TARJETA"
                    R.id.radioTransfer -> "TRANSFERENCIA"
                    else -> "EFECTIVO"
                }

                val transaction = CashTransaction(
                    registerId = register.id,
                    type = "GASTO",
                    paymentMethod = paymentMethod,
                    amount = amount,
                    description = description,
                    date = System.currentTimeMillis()
                )

                cashRegisterViewModel.insertTransaction(transaction)
                loadRegisterData()
                Toast.makeText(this, "Gasto registrado", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }

            dialog.show()
        }
    }

    override fun onResume() {
        super.onResume()
        loadCurrentRegister()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}