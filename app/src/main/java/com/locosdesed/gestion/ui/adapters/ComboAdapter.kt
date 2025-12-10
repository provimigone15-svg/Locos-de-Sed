package com.locodesed.gestion.ui.adapters

import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.ImageView // <-- ¡Importación para la imagen!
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
import com.bumptech.glide.Glide // <-- ¡Importación para Glide!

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

        // Referencias del XML
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewComboName)
        private val priceTextView: TextView = itemView.findViewById(R.id.textViewComboPrice)
        private val productsTextView: TextView = itemView.findViewById(R.id.textViewComboProducts)
        private val availableUnitsTextView: TextView = itemView.findViewById(R.id.textViewAvailableUnits)
        private val editButton: MaterialButton = itemView.findViewById(R.id.buttonEdit)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDelete)
        private val imageViewCombo: ImageView = itemView.findViewById(R.id.imageViewCombo) // <-- ¡Referencia de la imagen!

        fun bind(combo: Combo) {
            nameTextView.text = combo.name
            priceTextView.text = "$${combo.salePrice}"

            // 1. 🔥 Lógica para cargar la imagen (con Glide)
            if (combo.imageUri.isNotEmpty()) {
                Glide.with(itemView.context)
                    .load(combo.imageUri) // Carga la URI (local o Firebase Storage)
                    // Asegúrate de que tienes estos drawables de placeholder/error en tu proyecto
                    .placeholder(R.drawable.ic_placeholder)
                    .error(R.drawable.ic_launcher_background)
                    .into(imageViewCombo)
                imageViewCombo.visibility = View.VISIBLE
            } else {
                imageViewCombo.visibility = View.GONE
            }

            // 2. ⚠️ Lógica de rendimiento PROBLEMÁTICA (Acceso a DB en el Adapter)
            // Cargar productos del combo y calcular disponibilidad
            lifecycleOwner.lifecycleScope.launch {
                val comboProducts = comboViewModel.getComboProducts(combo.id)
                // Usar AppDatabase.getDatabase().productDao() es muy costoso y lento.
                val productDao = AppDatabase.getDatabase(itemView.context).productDao()

                val productsText = StringBuilder("Productos:\n")
                var productsFoundCount = 0
                for (comboProduct in comboProducts) {
                    val product = productDao.getProductById(comboProduct.productId)
                    if (product == null) {
                        Log.e(
                            "ComboAdapter",
                            "❌ FALLO DE DATA: Producto base no encontrado. ComboID: ${combo.id}, ProductID: ${comboProduct.productId}"
                        )
                    } else {
                        productsFoundCount++
                        productsText.append("• ${comboProduct.quantity}x ${product.name}\n")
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

        // Esta es la función que debe activarse cuando el combo cambia (incluso sus componentes)
        override fun areContentsTheSame(oldItem: Combo, newItem: Combo): Boolean {
            return oldItem == newItem
        }
    }
}