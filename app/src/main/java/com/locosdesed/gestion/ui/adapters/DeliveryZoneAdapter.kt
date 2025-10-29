package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.DeliveryZone
import com.locodesed.gestion.data.model.DeliveryPricing

class DeliveryZoneAdapter(
    private val onEdit: (DeliveryZone) -> Unit,
    private val onDelete: (DeliveryZone) -> Unit,
    private val onToggleActive: (DeliveryZone, Boolean) -> Unit
) : ListAdapter<DeliveryZone, DeliveryZoneAdapter.DeliveryZoneViewHolder>(DeliveryZoneDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeliveryZoneViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_delivery_zone, parent, false)
        return DeliveryZoneViewHolder(view)
    }

    override fun onBindViewHolder(holder: DeliveryZoneViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class DeliveryZoneViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewZoneName)
        private val baseCostTextView: TextView = itemView.findViewById(R.id.textViewBaseCost)
        private val maxDistanceTextView: TextView = itemView.findViewById(R.id.textViewMaxDistance)
        private val switchActive: SwitchMaterial = itemView.findViewById(R.id.switchActive)
        private val editButton: MaterialButton = itemView.findViewById(R.id.buttonEdit)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDelete)

        fun bind(zone: DeliveryZone) {
            nameTextView.text = zone.name
            
            val distance = DeliveryPricing.calculateDistance(
                DeliveryPricing.BASE_LATITUDE,
                DeliveryPricing.BASE_LONGITUDE,
                zone.latitude,
                zone.longitude
            )
            val price = DeliveryPricing.calculateDeliveryPrice(distance, zone.isComplex)

            baseCostTextView.text = "Costo: $$price"
            maxDistanceTextView.text = "Distancia: ${"%.2f".format(distance)} km"
            switchActive.isChecked = zone.isComplex

            switchActive.setOnCheckedChangeListener { _, isChecked ->
                onToggleActive(zone, isChecked)
            }

            editButton.setOnClickListener { onEdit(zone) }
            deleteButton.setOnClickListener { onDelete(zone) }
        }
    }

    class DeliveryZoneDiffCallback : DiffUtil.ItemCallback<DeliveryZone>() {
        override fun areItemsTheSame(oldItem: DeliveryZone, newItem: DeliveryZone): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: DeliveryZone, newItem: DeliveryZone): Boolean {
            return oldItem == newItem
        }
    }
}