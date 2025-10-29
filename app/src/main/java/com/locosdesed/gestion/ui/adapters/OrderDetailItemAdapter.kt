package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.OrderItem

class OrderDetailItemAdapter :
    ListAdapter<OrderItem, OrderDetailItemAdapter.OrderItemViewHolder>(OrderItemDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderItemViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_order_detail_item, parent, false)
        return OrderItemViewHolder(view)
    }

    override fun onBindViewHolder(holder: OrderItemViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class OrderItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewItemName)
        private val priceTextView: TextView = itemView.findViewById(R.id.textViewItemPrice)
        private val quantityTextView: TextView = itemView.findViewById(R.id.textViewItemQuantity)

        fun bind(item: OrderItem) {
            nameTextView.text = item.itemName

            val totalPrice = item.unitPrice * item.quantity
            priceTextView.text = "$${String.format("%.2f", totalPrice)}"

            quantityTextView.text = "Cantidad: ${item.quantity} x $${String.format("%.2f", item.unitPrice)}"
        }
    }

    class OrderItemDiffCallback : DiffUtil.ItemCallback<OrderItem>() {
        override fun areItemsTheSame(oldItem: OrderItem, newItem: OrderItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: OrderItem, newItem: OrderItem): Boolean {
            return oldItem == newItem
        }
    }
}