package com.locodesed.gestion.ui.fragments

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.app.ActivityOptionsCompat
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
import nl.dionsegijn.konfetti.xml.KonfettiView
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import android.graphics.Color
import com.locodesed.gestion.data.model.Order
import nl.dionsegijn.konfetti.core.models.Size
import java.util.concurrent.TimeUnit

class OrdersFragment : Fragment() {

    private lateinit var orderViewModel: OrderViewModel
    private lateinit var adapter: OrderAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View
    private lateinit var fabNewOrder: FloatingActionButton
    private lateinit var fabMapView: FloatingActionButton
    private lateinit var konfettiView: KonfettiView  // 🆕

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
        konfettiView = view.findViewById(R.id.konfettiView)  // 🆕
    }

    private fun setupRecyclerView() {
        adapter = OrderAdapter(
            onOrderClick = { order, sharedView ->  // 🆕 Recibe la vista compartida
                val intent = Intent(requireContext(), OrderDetailActivity::class.java)
                intent.putExtra("ORDER_ID", order.id)

                // 🆕 Opciones de transición compartida
                val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                    requireActivity(),
                    sharedView,
                    "order_card_transition"  // Mismo nombre que en el XML destino
                )

                startActivity(intent, options.toBundle())
            },
            onNavigateClick = { order ->
                openNavigation(order.latitude, order.longitude, order.customerAddress)
            },
            onStatusChange = { order, newStatus ->
                updateOrderStatus(order, newStatus)
            }
        )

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
        fabNewOrder.setOnClickListener {
            startActivity(Intent(requireContext(), CreateOrderActivity::class.java))
        }

        fabMapView.setOnClickListener {
            startActivity(Intent(requireContext(), OrdersMapActivity::class.java))
        }
    }

    // 🆕 CONFETTI + HAPTIC al cambiar estado
    private fun updateOrderStatus(order: Order, newStatus: String) {
        orderViewModel.updateOrderStatus(order.id, newStatus)

        when (newStatus) {
            "ENTREGADO" -> {
                // 🎉 ¡CELEBRACIÓN! Confetti + vibración fuerte
                showConfetti()
                view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)

                Toast.makeText(
                    requireContext(),
                    "🎉 Comanda #${order.id} entregada!",
                    Toast.LENGTH_SHORT
                ).show()
            }
            "CANCELADO" -> {
                // ❌ Vibración de error
                view?.performHapticFeedback(HapticFeedbackConstants.REJECT)

                Toast.makeText(
                    requireContext(),
                    "❌ Comanda #${order.id} cancelada",
                    Toast.LENGTH_SHORT
                ).show()
            }
            "EN CAMINO" -> {
                // 🚚 Vibración de acción
                view?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)

                Toast.makeText(
                    requireContext(),
                    "🚚 Comanda #${order.id} en camino",
                    Toast.LENGTH_SHORT
                ).show()
            }
            else -> {
                // ⏰ Vibración suave
                view?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)

                Toast.makeText(
                    requireContext(),
                    "⏰ Comanda #${order.id} → $newStatus",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // 🆕🎉 FUNCIÓN CONFETTI
    private fun showConfetti() {
        // Explosión de colores desde el centro-arriba
        val party = Party(
            speed = 0f,
            maxSpeed = 40f,
            damping = 0.9f,
            spread = 360,
            colors = listOf(
                Color.parseColor("#FF9800"),
                Color.parseColor("#FFC107"),
                Color.parseColor("#4CAF50"),
                Color.parseColor("#2196F3"),
                Color.parseColor("#E91E63"),
                Color.parseColor("#9C27B0"),
                Color.parseColor("#00BCD4")
            ),
            emitter = Emitter(duration = 400, TimeUnit.MILLISECONDS).max(150),
            position = Position.Relative(0.5, 0.3),
            size = listOf(Size(8), Size(10), Size(12))  // 🆕 ARREGLADO
        )

        konfettiView.start(party)

        // Segunda ronda más suave (lluvia de confeti)
        val partyRain = Party(
            speed = 10f,
            maxSpeed = 20f,
            damping = 0.95f,
            spread = 90,
            angle = 270,
            colors = listOf(
                Color.parseColor("#FF9800"),
                Color.parseColor("#FFC107"),
                Color.parseColor("#4CAF50")
            ),
            emitter = Emitter(duration = 800, TimeUnit.MILLISECONDS).perSecond(50),
            position = Position.Relative(0.0, 0.0).between(Position.Relative(1.0, 0.0)),
            size = listOf(Size(6), Size(8))  // 🆕 ARREGLADO
        )

        view?.postDelayed({
            konfettiView.start(partyRain)
        }, 300)
    }

    private fun openNavigation(latitude: Double, longitude: Double, address: String) {
        if (latitude == 0.0 && longitude == 0.0) {
            Toast.makeText(requireContext(), "Esta comanda no tiene ubicación", Toast.LENGTH_SHORT).show()
            return
        }

        val uri = Uri.parse("google.navigation:q=$latitude,$longitude&mode=d")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            val webUri = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude"
            )
            startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    private fun updateEmptyView(isEmpty: Boolean) {
        emptyView.visibility = if (isEmpty) View.VISIBLE else View.GONE
        recyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    override fun onResume() {
        super.onResume()
        orderViewModel.allOrders.observe(viewLifecycleOwner) { orders ->
            adapter.submitList(orders)
            updateEmptyView(orders.isEmpty())
        }
    }
}