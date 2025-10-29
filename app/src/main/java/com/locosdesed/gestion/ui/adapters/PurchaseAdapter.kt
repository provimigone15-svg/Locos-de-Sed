package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Purchase
import com.locodesed.gestion.ui.viewmodel.SupplierViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class PurchaseAdapter(
    private val supplierViewModel: SupplierViewModel,
    private val lifecycleOwner: LifecycleOwner,
    private val onDelete: (Purchase) -> Unit
) : ListAdapter<Purchase, PurchaseAdapter.PurchaseViewHolder>(PurchaseDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PurchaseViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_purchase, parent, false)
        return PurchaseViewHolder(view)
    }

    override fun onBindViewHolder(holder: PurchaseViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PurchaseViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val numberTextView: TextView = itemView.findViewById(R.id.textViewPurchaseNumber)
        private val supplierNameTextView: TextView = itemView.findViewById(R.id.textViewSupplierName)
        private val dateTextView: TextView = itemView.findViewById(R.id.textViewDate)
        private val invoiceNumberTextView: TextView = itemView.findViewById(R.id.textViewInvoiceNumber)
        private val totalAmountTextView: TextView = itemView.findViewById(R.id.textViewTotalAmount)
        private val notesTextView: TextView = itemView.findViewById(R.id.textViewNotes)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDelete)

        fun bind(purchase: Purchase) {
            numberTextView.text = "Compra #${purchase.id}"

            // Cargar nombre del proveedor
            if (purchase.supplierId != null) {
                lifecycleOwner.lifecycleScope.launch {
                    val supplier = supplierViewModel.getSupplierById(purchase.supplierId)
                    supplierNameTextView.text = "Proveedor: ${supplier?.name ?: "Sin proveedor"}"
                }
            } else {
                supplierNameTextView.text = "Proveedor: Sin especificar"
            }

            val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            dateTextView.text = dateFormat.format(Date(purchase.date))

            if (purchase.invoiceNumber.isNotEmpty()) {
                invoiceNumberTextView.text = "Factura: ${purchase.invoiceNumber}"
                invoiceNumberTextView.visibility = View.VISIBLE
            } else {
                invoiceNumberTextView.visibility = View.GONE
            }

            totalAmountTextView.text = "Total: $${String.format("%.2f", purchase.totalAmount)}"

            if (purchase.notes.isNotEmpty()) {
                notesTextView.text = "Notas: ${purchase.notes}"
                notesTextView.visibility = View.VISIBLE
            } else {
                notesTextView.visibility = View.GONE
            }

            deleteButton.setOnClickListener { onDelete(purchase) }
        }
    }

    class PurchaseDiffCallback : DiffUtil.ItemCallback<Purchase>() {
        override fun areItemsTheSame(oldItem: Purchase, newItem: Purchase): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Purchase, newItem: Purchase): Boolean {
            return oldItem == newItem
        }
    }
}