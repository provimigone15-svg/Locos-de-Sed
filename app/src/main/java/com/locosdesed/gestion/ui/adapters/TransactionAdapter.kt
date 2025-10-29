package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.CashTransaction
import java.text.SimpleDateFormat
import java.util.*

class TransactionAdapter :
    ListAdapter<CashTransaction, TransactionAdapter.TransactionViewHolder>(TransactionDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TransactionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val descriptionTextView: TextView = itemView.findViewById(R.id.textViewDescription)
        private val amountTextView: TextView = itemView.findViewById(R.id.textViewAmount)
        private val typeTextView: TextView = itemView.findViewById(R.id.textViewType)
        private val paymentMethodTextView: TextView = itemView.findViewById(R.id.textViewPaymentMethod)
        private val dateTextView: TextView = itemView.findViewById(R.id.textViewDate)

        fun bind(transaction: CashTransaction) {
            descriptionTextView.text = transaction.description

            val isExpense = transaction.type == "GASTO"
            amountTextView.text = if (isExpense) "-$${String.format("%.2f", transaction.amount)}"
            else "$${String.format("%.2f", transaction.amount)}"
            amountTextView.setTextColor(
                itemView.context.getColor(
                    if (isExpense) R.color.profit_negative else R.color.profit_positive
                )
            )

            typeTextView.text = transaction.type
            typeTextView.setBackgroundResource(
                if (isExpense) R.drawable.status_badge_pending else R.drawable.status_badge
            )

            paymentMethodTextView.text = transaction.paymentMethod

            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            dateTextView.text = dateFormat.format(Date(transaction.date))
        }
    }

    class TransactionDiffCallback : DiffUtil.ItemCallback<CashTransaction>() {
        override fun areItemsTheSame(oldItem: CashTransaction, newItem: CashTransaction): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: CashTransaction, newItem: CashTransaction): Boolean {
            return oldItem == newItem
        }
    }
}