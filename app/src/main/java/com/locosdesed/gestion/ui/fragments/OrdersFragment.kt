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
import com.locodesed.gestion.ui.adapters.OrderAdapter
import com.locodesed.gestion.ui.viewmodel.OrderViewModel

class OrdersFragment : Fragment() {

    private lateinit var orderViewModel: OrderViewModel
    private lateinit var adapter: OrderAdapter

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

        val recyclerView = view.findViewById<RecyclerView>(R.id.recyclerViewOrders)
        adapter = OrderAdapter { order ->
            // Navegar al detalle de la comanda
            val intent = Intent(requireContext(), OrderDetailActivity::class.java)
            intent.putExtra("ORDER_ID", order.id)
            startActivity(intent)
        }

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        orderViewModel.allOrders.observe(viewLifecycleOwner) { orders ->
            adapter.submitList(orders)
            view.findViewById<View>(R.id.textViewEmpty).visibility =
                if (orders.isEmpty()) View.VISIBLE else View.GONE
        }

        view.findViewById<FloatingActionButton>(R.id.fabNewOrder).setOnClickListener {
            startActivity(Intent(requireContext(), CreateOrderActivity::class.java))
        }
    }
}