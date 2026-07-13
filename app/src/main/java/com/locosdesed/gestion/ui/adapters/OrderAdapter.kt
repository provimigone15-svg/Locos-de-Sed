package com.locodesed.gestion.ui.adapters

import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Order
import java.text.SimpleDateFormat
import java.util.*

class OrderAdapter(
    private val onOrderClick: (Order, View) -> Unit,
    private val onNavigateClick: ((Order) -> Unit)? = null,
    private val onStatusChange: ((Order, String) -> Unit)? = null  // 🆕 NUEVO callback
) : ListAdapter<Order, OrderAdapter.OrderViewHolder>(OrderDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_order, parent, false)
        return OrderViewHolder(view)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class OrderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val cardProduct: MaterialCardView = itemView.findViewById(R.id.cardProduct)
        private val numberTextView: TextView = itemView.findViewById(R.id.textViewOrderNumber)
        private val customerNameTextView: TextView = itemView.findViewById(R.id.textViewCustomerName)
        private val dateTextView: TextView = itemView.findViewById(R.id.textViewOrderDate)
        private val totalAmountTextView: TextView = itemView.findViewById(R.id.textViewTotalAmount)
        private val profitTextView: TextView = itemView.findViewById(R.id.textViewOrderProfit)
        private val statusTextView: TextView = itemView.findViewById(R.id.textViewOrderStatus)
        private val statusIndicator: View = itemView.findViewById(R.id.statusIndicator)
        private val buttonViewRoute: MaterialButton = itemView.findViewById(R.id.buttonViewRoute)

        // 🆕 Nuevos views para dropdown
        private val cardStatusDropdown: MaterialCardView = itemView.findViewById(R.id.cardStatusDropdown)
        private val imageStatusIcon: ImageView = itemView.findViewById(R.id.imageStatusIcon)

        fun bind(order: Order) {
            numberTextView.text = "Comanda #${order.id}"

            if (order.customerName.isNotEmpty()) {
                customerNameTextView.text = order.customerName
                customerNameTextView.visibility = View.VISIBLE
            } else {
                customerNameTextView.visibility = View.GONE
            }

            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            dateTextView.text = dateFormat.format(Date(order.date))

            totalAmountTextView.text = "Total: $${String.format("%.2f", order.totalAmount)}"
            profitTextView.text = "Ganancia: $${String.format("%.2f", order.totalProfit)}"

            // 🆕 Configurar el dropdown de estado con icono
            setupStatusDropdown(order)

            // Indicador lateral de color según estado
            val indicatorColor = ContextCompat.getColor(
                itemView.context,
                when (order.status) {
                    "PENDIENTE" -> R.color.status_pending
                    "EN CAMINO" -> R.color.status_in_transit
                    "ENTREGADO" -> R.color.profit_positive
                    "CANCELADO" -> R.color.status_cancelled
                    else        -> R.color.text_secondary
                }
            )
            statusIndicator.setBackgroundColor(indicatorColor)

            // Click en toda la card → ir al detalle
            itemView.setOnClickListener {
                onOrderClick(order, cardProduct)  // 🆕 Pasamos la card
            }

            // Click en botón Ruta
            buttonViewRoute.setOnClickListener {
                onNavigateClick?.invoke(order)
            }

            // Ocultar botón de ruta si no hay coordenadas
            val hasLocation = order.latitude != 0.0 && order.longitude != 0.0
            buttonViewRoute.visibility = if (hasLocation) View.VISIBLE else View.GONE
        }

        // 🆕 Configurar el dropdown de estado
        private fun setupStatusDropdown(order: Order) {
            statusTextView.text = order.status

            // Icono según estado
            val (iconRes, bgRes) = when (order.status) {
                "PENDIENTE" -> Pair(R.drawable.ic_clock, R.drawable.status_badge_pending)
                "EN CAMINO" -> Pair(R.drawable.ic_truck, R.drawable.status_badge_in_transit)
                "ENTREGADO" -> Pair(R.drawable.ic_check_circle, R.drawable.status_badge)
                "CANCELADO" -> Pair(R.drawable.ic_cancel, R.drawable.status_badge_cancelled)
                else -> Pair(R.drawable.ic_clock, R.drawable.status_badge)
            }

            imageStatusIcon.setImageResource(iconRes)
            cardStatusDropdown.setCardBackgroundColor(ContextCompat.getColor(itemView.context, android.R.color.transparent))

            // Background del contenido interno
            val innerLayout = cardStatusDropdown.getChildAt(0) as? ViewGroup
            innerLayout?.background = ContextCompat.getDrawable(itemView.context, bgRes)

            // Click en el dropdown → mostrar menú
            cardStatusDropdown.setOnClickListener { view ->
                showStatusPopup(view, order)
            }
        }

        // 🆕 Mostrar popup de cambio de estado
        private fun showStatusPopup(anchorView: View, order: Order) {
            val popup = PopupMenu(itemView.context, anchorView)
            popup.menuInflater.inflate(R.menu.menu_order_status, popup.menu)

            // Ocultar la opción actual (no tiene sentido cambiar al mismo estado)
            when (order.status) {
                "PENDIENTE" -> popup.menu.findItem(R.id.statusPending)?.isVisible = false
                "EN CAMINO" -> popup.menu.findItem(R.id.statusInTransit)?.isVisible = false
                "ENTREGADO" -> popup.menu.findItem(R.id.statusDelivered)?.isVisible = false
                "CANCELADO" -> popup.menu.findItem(R.id.statusCancelled)?.isVisible = false
            }

            popup.setOnMenuItemClickListener { menuItem ->
                val newStatus = when (menuItem.itemId) {
                    R.id.statusPending -> "PENDIENTE"
                    R.id.statusInTransit -> "EN CAMINO"
                    R.id.statusDelivered -> "ENTREGADO"
                    R.id.statusCancelled -> "CANCELADO"
                    else -> order.status
                }

                if (newStatus != order.status) {
                    // 🆕 HAPTIC según el tipo de cambio
                    when (newStatus) {
                        "ENTREGADO" -> anchorView.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        "CANCELADO" -> anchorView.performHapticFeedback(HapticFeedbackConstants.REJECT)
                        else -> anchorView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    }
                    onStatusChange?.invoke(order, newStatus)
                }
                true
            }

            popup.show()
        }
    }

    class OrderDiffCallback : DiffUtil.ItemCallback<Order>() {
        override fun areItemsTheSame(oldItem: Order, newItem: Order): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Order, newItem: Order): Boolean {
            return oldItem == newItem
        }
    }
}