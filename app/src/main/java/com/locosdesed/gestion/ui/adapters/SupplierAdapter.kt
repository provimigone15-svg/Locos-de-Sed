package com.locodesed.gestion.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Supplier

class SupplierAdapter(
    private val onEdit: (Supplier) -> Unit,
    private val onDelete: (Supplier) -> Unit
) : ListAdapter<Supplier, SupplierAdapter.SupplierViewHolder>(SupplierDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SupplierViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_supplier, parent, false)
        return SupplierViewHolder(view)
    }

    override fun onBindViewHolder(holder: SupplierViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SupplierViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.textViewSupplierName)
        private val phoneTextView: TextView = itemView.findViewById(R.id.textViewSupplierPhone)
        private val emailTextView: TextView = itemView.findViewById(R.id.textViewSupplierEmail)
        private val editButton: MaterialButton = itemView.findViewById(R.id.buttonEdit)
        private val deleteButton: MaterialButton = itemView.findViewById(R.id.buttonDelete)

        fun bind(supplier: Supplier) {
            nameTextView.text = supplier.name
            phoneTextView.text = supplier.phone.ifEmpty { "Sin teléfono" }
            emailTextView.text = supplier.email.ifEmpty { "Sin email" }

            phoneTextView.visibility = if (supplier.phone.isEmpty()) View.GONE else View.VISIBLE
            emailTextView.visibility = if (supplier.email.isEmpty()) View.GONE else View.VISIBLE

            editButton.setOnClickListener { onEdit(supplier) }
            deleteButton.setOnClickListener { onDelete(supplier) }
        }
    }

    class SupplierDiffCallback : DiffUtil.ItemCallback<Supplier>() {
        override fun areItemsTheSame(oldItem: Supplier, newItem: Supplier): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Supplier, newItem: Supplier): Boolean {
            return oldItem == newItem
        }
    }
}