package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import kotlinx.coroutines.launch

class ComboAdapter(
    private val comboViewModel: ComboViewModel,
    private val lifecycleOwner: LifecycleOwner,
    private val onEdit: (Combo) -> Unit,
    private val onDelete: (Combo) -> Unit
) : ListAdapter<Combo, ComboAdapter.ComboViewHolder>(ComboDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ComboViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_combo, parent, false)
        return ComboViewHolder(view)
    }

    override fun onBindViewHolder(holder: ComboViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ComboViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewComboName)
        private val priceTextView: TextView = itemView.findViewById(R.id.textViewComboPrice)
        private val availableUnitsTextView: TextView = itemView.findViewById(R.id.textViewAvailableUnits)
        private val productsTextView: TextView = itemView.findViewById(R.id.textViewComboProducts)
        private val editButton: MaterialButton = itemView.findViewById(R.id.buttonEdit)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDelete)

        fun bind(combo: Combo) {
            nameTextView.text = combo.name
            priceTextView.text = "Precio: $${combo.salePrice}"

            // Cargar productos del combo y calcular disponibilidad
            lifecycleOwner.lifecycleScope.launch {
                val comboProducts = comboViewModel.getComboProducts(combo.id)
                val productDao = AppDatabase.getDatabase(itemView.context).productDao()

                val productsText = StringBuilder("Productos:\n")
                for (comboProduct in comboProducts) {
                    val product = productDao.getProductById(comboProduct.productId)
                    product?.let {
                        productsText.append("• ${comboProduct.quantity}x ${it.name}\n")
                    }
                }
                productsTextView.text = productsText.toString().trim()

                // Calcular unidades disponibles
                val availableUnits = comboViewModel.calculateAvailableComboUnits(combo.id)
                availableUnitsTextView.text = "Disponibles: $availableUnits unidades"
            }

            editButton.setOnClickListener { onEdit(combo) }
            deleteButton.setOnClickListener { onDelete(combo) }
        }
    }

    class ComboDiffCallback : DiffUtil.ItemCallback<Combo>() {
        override fun areItemsTheSame(oldItem: Combo, newItem: Combo): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Combo, newItem: Combo): Boolean {
            return oldItem == newItem
        }
    }
}