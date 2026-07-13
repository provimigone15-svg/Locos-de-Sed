package com.locodesed.gestion.ui.adapters

import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.ui.viewmodel.OrderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.bumptech.glide.Glide
import java.text.SimpleDateFormat
import java.util.*

class ComboAdapter(
    private val comboViewModel: ComboViewModel,
    private val orderViewModel: OrderViewModel,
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

        private val stockIndicator: View            = itemView.findViewById(R.id.stockIndicatorCombo)
        private val imageViewCombo: ImageView       = itemView.findViewById(R.id.imageViewCombo)
        private val nameTextView: TextView          = itemView.findViewById(R.id.textViewComboName)
        private val priceTextView: TextView         = itemView.findViewById(R.id.textViewComboPrice)
        private val productsTextView: TextView      = itemView.findViewById(R.id.textViewComboProducts)
        private val stockTextView: TextView         = itemView.findViewById(R.id.textViewComboStock)
        private val btnAddToComanda: MaterialButton = itemView.findViewById(R.id.buttonAddToComanda)
        private val btnShareWhatsApp: MaterialButton = itemView.findViewById(R.id.buttonShareWhatsApp)
        private val btnDelete: MaterialButton       = itemView.findViewById(R.id.buttonDeleteCombo)
        private val iconEdit: ImageView             = itemView.findViewById(R.id.iconEditCombo)

        fun bind(combo: Combo) {

            // ── Datos básicos ────────────────────────────────────────
            nameTextView.text  = combo.name
            priceTextView.text = "$${String.format("%,.0f", combo.salePrice)}"

            // ── Imagen ───────────────────────────────────────────────
            if (combo.imageUri.isNotEmpty()) {
                Glide.with(itemView.context)
                    .load(combo.imageUri)
                    .placeholder(R.drawable.ic_placeholder)
                    .error(R.drawable.ic_placeholder)
                    .centerCrop()
                    .into(imageViewCombo)
                imageViewCombo.visibility = View.VISIBLE
            } else {
                imageViewCombo.visibility = View.GONE
            }

            // ── Carga asincrónica: productos + stock ─────────────────
            lifecycleOwner.lifecycleScope.launch {
                val comboProducts = comboViewModel.getComboProducts(combo.id)
                val productDao = AppDatabase.getDatabase(itemView.context).productDao()

                val sb = StringBuilder()
                for (cp in comboProducts) {
                    val prod = productDao.getProductById(cp.productId)
                    if (prod != null) sb.append("• ${cp.quantity}x ${prod.name}\n")
                }
                val productsText = sb.toString().trimEnd()

                val disponibles = comboViewModel.calculateAvailableComboUnits(combo.id)

                // ── Colores del indicador desde resources (cambian con el tema) ──
                //    ≥ 5 → indicator_ok (verde)
                //    2-4 → indicator_low (amarillo)
                //    0-1 → indicator_critical (rojo)
                val colorRes = when {
                    disponibles >= 5    -> R.color.indicator_ok
                    disponibles in 2..4 -> R.color.indicator_low
                    else                -> R.color.indicator_critical
                }
                val color = ContextCompat.getColor(itemView.context, colorRes)

                withContext(Dispatchers.Main) {
                    stockIndicator.setBackgroundColor(color)
                    stockTextView.setTextColor(color)
                    stockTextView.text    = "Disponibles: $disponibles"
                    productsTextView.text = productsText.ifEmpty { "Sin productos cargados" }
                }
            }

            // ── Botones ──────────────────────────────────────────────
            iconEdit.setOnClickListener { onEdit(combo) }
            itemView.setOnLongClickListener { onEdit(combo); true }
            btnDelete.setOnClickListener { onDelete(combo) }
            btnAddToComanda.setOnClickListener { mostrarDialogoComandas(combo) }
            btnShareWhatsApp.setOnClickListener { compartirPorWhatsApp(combo) }
        }

        // ════════════════════════════════════════════════════════════
        //  DIÁLOGO: elegir comanda abierta
        // ════════════════════════════════════════════════════════════
        private fun mostrarDialogoComandas(combo: Combo) {
            val context = itemView.context

            lifecycleOwner.lifecycleScope.launch {
                val todasLasOrdenes = mutableListOf<Order>()

                withContext(Dispatchers.Main) {
                    orderViewModel.allOrders.observe(lifecycleOwner) { orders ->
                        todasLasOrdenes.clear()
                        todasLasOrdenes.addAll(
                            orders.filter { it.status == "PENDIENTE" || it.status == "EN CAMINO" }
                        )
                    }
                }

                kotlinx.coroutines.delay(300)

                withContext(Dispatchers.Main) {
                    if (todasLasOrdenes.isEmpty()) {
                        AlertDialog.Builder(context)
                            .setTitle("Sin comandas abiertas")
                            .setMessage("No hay comandas pendientes.\n¿Querés crear una nueva?")
                            .setPositiveButton("Crear comanda") { _, _ ->
                                try {
                                    val intent = Intent(
                                        context,
                                        Class.forName("com.locodesed.gestion.ui.activities.CreateOrderActivity")
                                    )
                                    context.startActivity(intent)
                                } catch (e: ClassNotFoundException) {
                                    Toast.makeText(context, "Creá una comanda primero", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .setNegativeButton("Cancelar", null)
                            .show()
                        return@withContext
                    }

                    val dateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                    val opciones = todasLasOrdenes.map { order ->
                        val cliente = if (order.customerName.isNotEmpty()) order.customerName else "Sin nombre"
                        val fecha   = dateFormat.format(Date(order.date))
                        "Comanda #${order.id}  —  $cliente  ($fecha)"
                    }.toTypedArray()

                    AlertDialog.Builder(context)
                        .setTitle("Agregar a comanda")
                        .setItems(opciones) { _, index ->
                            agregarComboAComanda(combo, todasLasOrdenes[index])
                        }
                        .setNegativeButton("Cancelar", null)
                        .show()
                }
            }
        }

        // ════════════════════════════════════════════════════════════
        //  Insertar combo como OrderItem
        // ════════════════════════════════════════════════════════════
        private fun agregarComboAComanda(combo: Combo, orden: Order) {
            val nuevoItem = OrderItem(
                orderId   = orden.id,
                comboId   = combo.id,
                itemName  = combo.name,
                quantity  = 1,
                unitPrice = combo.salePrice
            )
            orderViewModel.insertOrderItem(nuevoItem)
            Toast.makeText(
                itemView.context,
                "✅ ${combo.name} agregado a Comanda #${orden.id}",
                Toast.LENGTH_SHORT
            ).show()
        }

        // ════════════════════════════════════════════════════════════
        //  Compartir por WhatsApp
        // ════════════════════════════════════════════════════════════
        private fun compartirPorWhatsApp(combo: Combo) {
            val context = itemView.context

            lifecycleOwner.lifecycleScope.launch {
                val disponibles   = comboViewModel.calculateAvailableComboUnits(combo.id)
                val comboProducts = comboViewModel.getComboProducts(combo.id)
                val productDao    = AppDatabase.getDatabase(context).productDao()

                val sbProductos = StringBuilder()
                for (cp in comboProducts) {
                    val prod = productDao.getProductById(cp.productId)
                    if (prod != null) sbProductos.append("   • ${cp.quantity}x ${prod.name}\n")
                }

                val texto = """
🍹 *${combo.name}*

💲 Precio: $${String.format("%,.0f", combo.salePrice)}

🛒 Incluye:
${sbProductos.toString().trimEnd()}

¡Consultanos por este combo! 🔥
— *Locos de Sed* 🥤
                """.trimIndent()

                withContext(Dispatchers.Main) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        setPackage("com.whatsapp")
                        putExtra(Intent.EXTRA_TEXT, texto)
                    }
                    try {
                        context.startActivity(intent)
                    } catch (e: ActivityNotFoundException) {
                        val fallback = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, texto)
                        }
                        context.startActivity(Intent.createChooser(fallback, "Compartir combo"))
                    }
                }
            }
        }
    }

    class ComboDiffCallback : DiffUtil.ItemCallback<Combo>() {
        override fun areItemsTheSame(oldItem: Combo, newItem: Combo) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Combo, newItem: Combo) = oldItem == newItem
    }
}