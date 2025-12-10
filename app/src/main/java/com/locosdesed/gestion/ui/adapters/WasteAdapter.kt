package com.locosdesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Waste
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WasteAdapter(
    private val onDelete: (Waste) -> Unit
) : ListAdapter<Waste, WasteAdapter.WasteViewHolder>(WasteDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WasteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_waste, parent, false)
        return WasteViewHolder(view)
    }

    override fun onBindViewHolder(holder: WasteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class WasteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val productNameTextView: TextView = itemView.findViewById(R.id.textViewProductName)
        private val quantityTextView: TextView = itemView.findViewById(R.id.textViewQuantity)
        private val reasonTextView: TextView = itemView.findViewById(R.id.textViewReason)
        private val costLossTextView: TextView = itemView.findViewById(R.id.textViewCostLoss)
        private val dateTextView: TextView = itemView.findViewById(R.id.textViewDate)
        private val notesTextView: TextView = itemView.findViewById(R.id.textViewNotes)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDelete)

        fun bind(waste: Waste) {
            productNameTextView.text = waste.productName
            quantityTextView.text = "Cantidad: ${waste.quantity} unidades"
            reasonTextView.text = "Motivo: ${waste.reason}"
            costLossTextView.text = "Pérdida: $${String.format("%.2f", waste.costLoss)}"

            val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            dateTextView.text = dateFormat.format(Date(waste.date))

            if (waste.notes.isNotEmpty()) {
                notesTextView.text = "Notas: ${waste.notes}"
                notesTextView.visibility = View.VISIBLE
            } else {
                notesTextView.visibility = View.GONE
            }

            deleteButton.setOnClickListener { onDelete(waste) }
        }
    }

    class WasteDiffCallback : DiffUtil.ItemCallback<Waste>() {
        override fun areItemsTheSame(oldItem: Waste, newItem: Waste): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Waste, newItem: Waste): Boolean {
            return oldItem == newItem
        }
    }
}