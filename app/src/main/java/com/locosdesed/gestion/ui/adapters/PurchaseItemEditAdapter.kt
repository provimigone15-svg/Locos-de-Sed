package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.activities.AddPurchaseActivity

class PurchaseItemEditAdapter(
    private val items: List<AddPurchaseActivity.PurchaseItemData>,
    private val onRemove: (Int) -> Unit
) : RecyclerView.Adapter<PurchaseItemEditAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_purchase_product, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], position)
    }

    override fun getItemCount() = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewProductName)
        private val quantityTextView: TextView = itemView.findViewById(R.id.textViewQuantity)
        private val costTextView: TextView = itemView.findViewById(R.id.textViewCost)
        private val subtotalTextView: TextView = itemView.findViewById(R.id.textViewSubtotal)
        private val removeButton: MaterialButton = itemView.findViewById(R.id.buttonRemove)

        fun bind(item: AddPurchaseActivity.PurchaseItemData, position: Int) {
            nameTextView.text = item.productName
            quantityTextView.text = "Cantidad: ${item.quantity}"
            costTextView.text = "Costo unitario: $${String.format("%.2f", item.unitCost)}"
            val subtotal = item.unitCost * item.quantity
            subtotalTextView.text = "Subtotal: $${String.format("%.2f", subtotal)}"
            removeButton.setOnClickListener { onRemove(position) }
        }
    }
}