package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Order
import java.text.SimpleDateFormat
import java.util.*

class OrderAdapter(
    private val onOrderClick: (Order) -> Unit
) : ListAdapter<Order, OrderAdapter.OrderViewHolder>(OrderDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_order, parent, false)
        return OrderViewHolder(view)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class OrderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val numberTextView: TextView = itemView.findViewById(R.id.textViewOrderNumber)
        private val customerNameTextView: TextView = itemView.findViewById(R.id.textViewCustomerName)
        private val dateTextView: TextView = itemView.findViewById(R.id.textViewOrderDate)
        private val totalAmountTextView: TextView = itemView.findViewById(R.id.textViewTotalAmount)
        private val profitTextView: TextView = itemView.findViewById(R.id.textViewOrderProfit)
        private val statusTextView: TextView = itemView.findViewById(R.id.textViewOrderStatus)

        fun bind(order: Order) {
            numberTextView.text = "Comanda #${order.id}"

            if (order.customerName.isNotEmpty()) {
                customerNameTextView.text = order.customerName
                customerNameTextView.visibility = View.VISIBLE
            } else {
                customerNameTextView.visibility = View.GONE
            }

            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            dateTextView.text = dateFormat.format(Date(order.date))

            totalAmountTextView.text = "Total: $${String.format("%.2f", order.totalAmount)}"
            profitTextView.text = "Ganancia: $${String.format("%.2f", order.totalProfit)}"

            statusTextView.text = order.status
            statusTextView.setBackgroundResource(
                when (order.status) {
                    "PENDIENTE" -> R.drawable.status_badge_pending
                    "EN CAMINO" -> R.drawable.status_badge_in_transit
                    "ENTREGADO" -> R.drawable.status_badge
                    "CANCELADO" -> R.drawable.status_badge_cancelled
                    else -> R.drawable.status_badge
                }
            )

            itemView.setOnClickListener {
                onOrderClick(order)
            }
        }
    }

    class OrderDiffCallback : DiffUtil.ItemCallback<Order>() {
        override fun areItemsTheSame(oldItem: Order, newItem: Order): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Order, newItem: Order): Boolean {
            return oldItem == newItem
        }
    }
}