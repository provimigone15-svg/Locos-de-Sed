package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Order
import java.text.SimpleDateFormat
import java.util.*

class AddressOrderAdapter(
    private val orders: List<Order>,
    private val onOrderClick: (Order) -> Unit
) : RecyclerView.Adapter<AddressOrderAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_address_order, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(orders[position])
    }

    override fun getItemCount() = orders.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val textOrderNumber: TextView = itemView.findViewById(R.id.textOrderNumber)
        private val textCustomerName: TextView = itemView.findViewById(R.id.textCustomerName)
        private val textDate: TextView = itemView.findViewById(R.id.textDate)
        private val textStatus: TextView = itemView.findViewById(R.id.textStatus)
        private val textAmount: TextView = itemView.findViewById(R.id.textAmount)

        fun bind(order: Order) {
            textOrderNumber.text = "#${order.id}"
            textCustomerName.text = order.customerName.ifEmpty { "Sin nombre" }
            textDate.text = dateFormat.format(Date(order.date))
            textAmount.text = "$${String.format("%,.0f", order.totalAmount)}"

            textStatus.text = order.status
            textStatus.setBackgroundResource(
                when (order.status) {
                    "PENDIENTE" -> R.drawable.status_badge_pending
                    "EN CAMINO" -> R.drawable.status_badge_in_transit
                    "ENTREGADO" -> R.drawable.status_badge
                    "CANCELADO" -> R.drawable.status_badge_cancelled
                    else -> R.drawable.status_badge
                }
            )

            itemView.setOnClickListener { onOrderClick(order) }
        }
    }
}