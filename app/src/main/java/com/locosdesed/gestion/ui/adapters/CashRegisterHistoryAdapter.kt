package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.CashRegister
import java.text.SimpleDateFormat
import java.util.*

class CashRegisterHistoryAdapter(
    private val onDelete: (CashRegister) -> Unit
) : ListAdapter<CashRegister, CashRegisterHistoryAdapter.CashRegisterViewHolder>(CashRegisterDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CashRegisterViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_cash_register_history, parent, false)
        return CashRegisterViewHolder(view)
    }

    override fun onBindViewHolder(holder: CashRegisterViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CashRegisterViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val dateTextView: TextView = itemView.findViewById(R.id.textViewRegisterDate)
        private val statusTextView: TextView = itemView.findViewById(R.id.textViewRegisterStatus)
        private val openingTextView: TextView = itemView.findViewById(R.id.textViewOpeningBalance)
        private val closingTextView: TextView = itemView.findViewById(R.id.textViewClosingBalance)
        private val totalsTextView: TextView = itemView.findViewById(R.id.textViewTotals)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDeleteRegister)
        private val statusIndicator: View = itemView.findViewById(R.id.registerStatusIndicator)

        fun bind(register: CashRegister) {
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            dateTextView.text = dateFormat.format(Date(register.date))

            statusTextView.text = if (register.isClosed) "CERRADA" else "ABIERTA"
            statusTextView.setBackgroundResource(
                if (register.isClosed) R.drawable.status_badge
                else R.drawable.status_badge_pending
            )

            // Indicador lateral de color
            statusIndicator.setBackgroundColor(
                ContextCompat.getColor(
                    itemView.context,
                    if (register.isClosed) R.color.profit_positive else R.color.status_pending
                )
            )

            openingTextView.text = "Apertura: $${String.format("%.2f", register.openingBalance)}"

            if (register.isClosed) {
                closingTextView.text = "Cierre: $${String.format("%.2f", register.closingBalance)}"
                closingTextView.visibility = View.VISIBLE

                totalsTextView.text = "Efectivo: $${String.format("%.2f", register.totalCash)} | " +
                        "Tarjeta: $${String.format("%.2f", register.totalCard)} | " +
                        "Transfer: $${String.format("%.2f", register.totalTransfer)}"
                totalsTextView.visibility = View.VISIBLE

                // Solo mostrar botón eliminar si está cerrada
                deleteButton.visibility = View.VISIBLE
            } else {
                closingTextView.visibility = View.GONE
                totalsTextView.visibility = View.GONE
                deleteButton.visibility = View.GONE
            }

            deleteButton.setOnClickListener { onDelete(register) }
        }
    }

    class CashRegisterDiffCallback : DiffUtil.ItemCallback<CashRegister>() {
        override fun areItemsTheSame(oldItem: CashRegister, newItem: CashRegister): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: CashRegister, newItem: CashRegister): Boolean {
            return oldItem == newItem
        }
    }
}