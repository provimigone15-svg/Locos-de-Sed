package com.locodesed.gestion.ui.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Product

class ProductAdapter(
    private val onAddStock: (Product) -> Unit,
    private val onSubtractStock: (Product) -> Unit,
    private val onEdit: (Product) -> Unit,
    private val onDelete: (Product) -> Unit
) : ListAdapter<Product, ProductAdapter.ProductViewHolder>(ProductDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cardProduct: MaterialCardView = itemView.findViewById(R.id.cardProduct)
        private val constraintLayout: ConstraintLayout = itemView.findViewById(R.id.constraintLayoutProduct)
        private val imageView: ImageView = itemView.findViewById(R.id.imageViewProduct)
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewProductName)
        private val stockTextView: TextView = itemView.findViewById(R.id.textViewStock)
        private val pricesTextView: TextView = itemView.findViewById(R.id.textViewPrices)
        private val profitTextView: TextView = itemView.findViewById(R.id.textViewProfit)
        private val addButton: MaterialButton = itemView.findViewById(R.id.buttonAddStock)
        private val subtractButton: MaterialButton = itemView.findViewById(R.id.buttonSubtractStock)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDelete)

        fun bind(product: Product) {
            nameTextView.text = product.name
            stockTextView.text = "Stock: ${product.stock}"
            pricesTextView.text = "Costo: $${product.costPrice} | Venta: $${product.salePrice}"

            val profit = product.calculateProfit()
            val profitPercentage = product.calculateProfitPercentage()
            profitTextView.text = "Ganancia: $${String.format("%.2f", profit)} " +
                    "(${String.format("%.1f", profitPercentage)}%)"

            // Cargar imagen
            if (product.imageUri.isNotEmpty()) {
                Glide.with(itemView.context)
                    .load(Uri.parse(product.imageUri))
                    .placeholder(R.drawable.ic_placeholder)
                    .error(R.drawable.ic_placeholder)
                    .into(imageView)
            } else {
                imageView.setImageResource(R.drawable.ic_placeholder)
            }

            // Todo el card es clickeable para editar
            cardProduct.setOnClickListener {
                onEdit(product)
            }

            // Botones de stock (necesitan detener la propagación del click)
            addButton.setOnClickListener {
                it.isPressed = false // Prevenir efecto ripple del card
                onAddStock(product)
            }

            subtractButton.setOnClickListener {
                it.isPressed = false // Prevenir efecto ripple del card
                onSubtractStock(product)
            }

            // Botón de eliminar
            deleteButton.setOnClickListener {
                it.isPressed = false // Prevenir efecto ripple del card
                onDelete(product)
            }
        }
    }

    class ProductDiffCallback : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem == newItem
        }
    }
}