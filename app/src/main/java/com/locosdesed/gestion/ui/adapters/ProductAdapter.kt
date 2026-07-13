package com.locodesed.gestion.ui.adapters

import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.utils.AnimationUtils.animateBounce
import com.locodesed.gestion.utils.AnimationUtils.animatePress
import com.locodesed.gestion.utils.ViewType
import android.graphics.Color
import java.io.File

class ProductAdapter(
    private var viewType: ViewType = ViewType.CARD,
    private val onAddStock: (Product) -> Unit,
    private val onSubtractStock: (Product) -> Unit,
    private val onEdit: (Product) -> Unit,
    private val onDelete: (Product) -> Unit
) : ListAdapter<Product, RecyclerView.ViewHolder>(ProductDiffCallback()) {

    companion object {
        private const val TAG = "ProductAdapter"
        private const val VIEW_TYPE_CARD = 0
        private const val VIEW_TYPE_GRID = 1
    }

    fun setViewType(newViewType: ViewType) {
        viewType = newViewType
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (viewType) {
            ViewType.CARD -> VIEW_TYPE_CARD
            ViewType.GRID -> VIEW_TYPE_GRID
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_TYPE_GRID -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_product_grid, parent, false)
                GridViewHolder(view)
            }

            else -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_product, parent, false)
                CardViewHolder(view)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val product = getItem(position)
        when (holder) {
            is CardViewHolder -> holder.bind(product)
            is GridViewHolder -> holder.bind(product)
        }
    }

    override fun getItemId(position: Int): Long {
        return getItem(position).id
    }

    inner class CardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cardProduct: MaterialCardView = itemView.findViewById(R.id.cardProduct)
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
            profitTextView.text = "Ganancia: $${String.format("%.2f", profit)} (${
                String.format(
                    "%.1f",
                    profitPercentage
                )
            }%)"

            loadImage(imageView, product.imageUri, product.name)

            when {
                product.isCriticalStock() -> {
                    stockTextView.setTextColor(itemView.context.getColor(R.color.profit_negative))
                    itemView.findViewById<android.view.View>(R.id.stockIndicator)
                        ?.setBackgroundColor(Color.parseColor("#FF3D3D"))
                }
                product.isLowStock() -> {
                    stockTextView.setTextColor(itemView.context.getColor(R.color.warning))
                    itemView.findViewById<android.view.View>(R.id.stockIndicator)
                        ?.setBackgroundColor(Color.parseColor("#FFB300"))
                }
                else -> {
                    stockTextView.setTextColor(itemView.context.getColor(R.color.profit_positive))
                    itemView.findViewById<android.view.View>(R.id.stockIndicator)
                        ?.setBackgroundColor(Color.parseColor("#00E676"))
                }
            }

            cardProduct.setOnClickListener {
                it.animatePress()
                val current = getItem(bindingAdapterPosition) ?: return@setOnClickListener
                onEdit(current)
            }

            addButton.setOnClickListener {
                it.animateBounce()
                val current = getItem(bindingAdapterPosition) ?: return@setOnClickListener
                onAddStock(current)
            }

            subtractButton.setOnClickListener {
                it.animateBounce()
                val current = getItem(bindingAdapterPosition) ?: return@setOnClickListener
                onSubtractStock(current)
            }

            deleteButton.setOnClickListener {
                it.animatePress()
                val current = getItem(bindingAdapterPosition) ?: return@setOnClickListener
                onDelete(current)
            }
        }
    }

    inner class GridViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cardProduct: MaterialCardView = itemView.findViewById(R.id.cardProduct)
        private val imageView: ImageView = itemView.findViewById(R.id.imageViewProduct)
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewProductName)
        private val stockTextView: TextView = itemView.findViewById(R.id.textViewStock)
        private val priceTextView: TextView = itemView.findViewById(R.id.textViewPrice)
        private val addButton: MaterialButton = itemView.findViewById(R.id.buttonAddStock)
        private val subtractButton: MaterialButton = itemView.findViewById(R.id.buttonSubtractStock)

        fun bind(product: Product) {
            nameTextView.text = product.name
            stockTextView.text = "Stock: ${product.stock}"
            priceTextView.text = "$${product.salePrice}"

            loadImage(imageView, product.imageUri, product.name)

            when {
                product.isCriticalStock() -> stockTextView.setTextColor(itemView.context.getColor(R.color.profit_negative))
                product.isLowStock() -> stockTextView.setTextColor(itemView.context.getColor(R.color.warning))
                else -> stockTextView.setTextColor(itemView.context.getColor(R.color.profit_positive))
            }

            cardProduct.setOnClickListener {
                it.animatePress()
                val current = getItem(bindingAdapterPosition) ?: return@setOnClickListener
                onEdit(current)
            }

            addButton.setOnClickListener {
                it.animateBounce()
                val current = getItem(bindingAdapterPosition) ?: return@setOnClickListener
                onAddStock(current)
            }

            subtractButton.setOnClickListener {
                it.animateBounce()
                val current = getItem(bindingAdapterPosition) ?: return@setOnClickListener
                onSubtractStock(current)
            }
        }
    }

    private fun loadImage(imageView: ImageView, imageUri: String, productName: String) {
        Log.d(TAG, "Intentando cargar imagen para: $productName")
        Log.d(TAG, "URI: $imageUri")

        if (imageUri.isNullOrEmpty()) {
            Log.w(TAG, "URI vacía para $productName")
            imageView.setImageResource(R.drawable.ic_placeholder)
            return
        }

        try {
            val uri = Uri.parse(imageUri)
            Log.d(TAG, "URI parseada: $uri")

            if (uri.scheme == "file") {
                val file = File(uri.path ?: "")
                if (!file.exists()) {
                    Log.e(TAG, "El archivo NO existe: ${file.absolutePath}")
                    imageView.setImageResource(R.drawable.ic_placeholder)
                    return
                }
            }

            Glide.with(imageView.context)
                .load(uri)
                .placeholder(R.drawable.ic_placeholder)
                .error(R.drawable.ic_placeholder)
                .fallback(R.drawable.ic_placeholder)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(imageView)

            Log.d(TAG, "Imagen cargada exitosamente para $productName")

        } catch (e: Exception) {
            Log.e(TAG, "Error al cargar imagen para $productName: ${e.message}", e)
            imageView.setImageResource(R.drawable.ic_placeholder)
        }
    }

    class ProductDiffCallback : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem.id == newItem.id
        }
        class ProductDiffCallback2(
            private val oldList: List<Product>,
            private val newList: List<Product>
        ) : DiffUtil.Callback() {

            override fun getOldListSize() = oldList.size
            override fun getNewListSize() = newList.size

            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldList[oldItemPosition].id == newList[newItemPosition].id
            }

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                val old = oldList[oldItemPosition]
                val new = newList[newItemPosition]
                return old == new
            }
        }
        override fun areContentsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem == newItem
        }
    }
}