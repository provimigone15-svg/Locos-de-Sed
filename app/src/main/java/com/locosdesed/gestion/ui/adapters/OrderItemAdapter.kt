package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.activities.CreateOrderActivity

class OrderItemAdapter(
    private val items: List<CreateOrderActivity.OrderItemData>,
    private val onRemove: (Int) -> Unit
) : RecyclerView.Adapter<OrderItemAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_order_item, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], position)
    }

    override fun getItemCount() = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewItemName)
        private val quantityTextView: TextView = itemView.findViewById(R.id.textViewQuantity)
        private val priceTextView: TextView = itemView.findViewById(R.id.textViewItemPrice)
        private val removeButton: MaterialButton = itemView.findViewById(R.id.buttonRemove)

        fun bind(item: CreateOrderActivity.OrderItemData, position: Int) {
            nameTextView.text = item.name
            quantityTextView.text = "x${item.quantity}"
            priceTextView.text = "$${String.format("%.2f", item.unitPrice)} c/u"
            removeButton.setOnClickListener { onRemove(position) }
        }
    }
}