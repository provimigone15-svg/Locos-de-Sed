package com.locodesed.gestion.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.activities.CreateOrderActivity
import com.locodesed.gestion.ui.activities.OrderDetailActivity
import com.locodesed.gestion.ui.activities.OrdersMapActivity
import com.locodesed.gestion.ui.adapters.OrderAdapter
import com.locodesed.gestion.ui.viewmodel.OrderViewModel

class OrdersFragment : Fragment() {

    private lateinit var orderViewModel: OrderViewModel
    private lateinit var adapter: OrderAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View
    private lateinit var fabNewOrder: FloatingActionButton
    private lateinit var fabMapView: FloatingActionButton

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_orders, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        orderViewModel = ViewModelProvider(this)[OrderViewModel::class.java]

        initViews(view)
        setupRecyclerView()
        observeOrders()
        setupFabs()
    }

    private fun initViews(view: View) {
        recyclerView = view.findViewById(R.id.recyclerViewOrders)
        emptyView = view.findViewById(R.id.textViewEmpty)
        fabNewOrder = view.findViewById(R.id.fabNewOrder)
        fabMapView = view.findViewById(R.id.fabMapView)
    }

    private fun setupRecyclerView() {
        adapter = OrderAdapter { order ->
            // Navegar al detalle de la comanda
            val intent = Intent(requireContext(), OrderDetailActivity::class.java)
            intent.putExtra("ORDER_ID", order.id)
            startActivity(intent)
        }

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
    }

    private fun observeOrders() {
        orderViewModel.allOrders.observe(viewLifecycleOwner) { orders ->
            adapter.submitList(orders)
            updateEmptyView(orders.isEmpty())
        }
    }

    private fun setupFabs() {
        // FAB para crear nuevo pedido
        fabNewOrder.setOnClickListener {
            startActivity(Intent(requireContext(), CreateOrderActivity::class.java))
        }

        // FAB para ver mapa de pedidos
        fabMapView.setOnClickListener {
            startActivity(Intent(requireContext(), OrdersMapActivity::class.java))
        }
    }

    private fun updateEmptyView(isEmpty: Boolean) {
        emptyView.visibility = if (isEmpty) View.VISIBLE else View.GONE
        recyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    override fun onResume() {
        super.onResume()
        // Recargar pedidos al volver al fragment
        orderViewModel.allOrders.observe(viewLifecycleOwner) { orders ->
            adapter.submitList(orders)
            updateEmptyView(orders.isEmpty())
        }
    }
}