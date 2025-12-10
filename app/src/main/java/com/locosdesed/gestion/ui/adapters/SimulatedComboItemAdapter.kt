package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.activities.ComboSimulatorActivity

class SimulatedComboItemAdapter(
    private val items: List<ComboSimulatorActivity.SimulatedComboItem>,
    private val onQuantityChanged: (Int, Int) -> Unit,
    private val onRemove: (Int) -> Unit
) : RecyclerView.Adapter<SimulatedComboItemAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_simulated_combo_product, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], position)
    }

    override fun getItemCount() = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val textName: TextView = itemView.findViewById(R.id.textViewProductName)
        private val textQuantity: TextView = itemView.findViewById(R.id.textViewQuantity)
        private val textCost: TextView = itemView.findViewById(R.id.textViewCost)
        private val textStock: TextView = itemView.findViewById(R.id.textViewStock)
        private val buttonMinus: ImageButton = itemView.findViewById(R.id.buttonMinus)
        private val buttonPlus: ImageButton = itemView.findViewById(R.id.buttonPlus)
        private val buttonRemove: MaterialButton = itemView.findViewById(R.id.buttonRemove)

        fun bind(item: ComboSimulatorActivity.SimulatedComboItem, position: Int) {
            textName.text = item.product.name
            textQuantity.text = "${item.quantity}"

            val totalCost = item.product.costPrice * item.quantity
            textCost.text = "Costo: $${String.format("%.0f", totalCost)}"
            textStock.text = "Stock: ${item.product.stock}"

            // Color del stock
            when {
                item.product.stock < item.quantity -> {
                    textStock.setTextColor(itemView.context.getColor(R.color.profit_negative))
                }
                item.product.stock < item.quantity * 2 -> {
                    textStock.setTextColor(itemView.context.getColor(R.color.warning))
                }
                else -> {
                    textStock.setTextColor(itemView.context.getColor(R.color.profit_positive))
                }
            }

            buttonPlus.setOnClickListener {
                if (item.quantity < item.product.stock) {
                    onQuantityChanged(position, item.quantity + 1)
                    notifyItemChanged(position)
                }
            }

            buttonMinus.setOnClickListener {
                if (item.quantity > 1) {
                    onQuantityChanged(position, item.quantity - 1)
                    notifyItemChanged(position)
                }
            }

            buttonRemove.setOnClickListener {
                onRemove(position)
            }
        }
    }
}