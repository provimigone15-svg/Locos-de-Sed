package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.activities.AddEditComboActivity

class ComboProductAdapter(
    private val products: List<AddEditComboActivity.ComboProductItem>,
    private val onRemove: (Int) -> Unit
) : RecyclerView.Adapter<ComboProductAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_combo_product, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(products[position], position)
    }

    override fun getItemCount() = products.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewProductName)
        private val quantityTextView: TextView = itemView.findViewById(R.id.textViewQuantity)
        private val removeButton: MaterialButton = itemView.findViewById(R.id.buttonRemove)

        fun bind(item: AddEditComboActivity.ComboProductItem, position: Int) {
            nameTextView.text = item.product.name
            quantityTextView.text = "x${item.quantity}"
            removeButton.setOnClickListener { onRemove(position) }
        }
    }
}