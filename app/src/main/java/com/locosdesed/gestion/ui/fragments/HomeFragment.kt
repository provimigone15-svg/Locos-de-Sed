package com.locodesed.gestion.ui.fragments

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.card.MaterialCardView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.ui.activities.CreateOrderActivity
import com.locodesed.gestion.ui.viewmodel.DashboardViewModel
import com.locodesed.gestion.utils.FirebaseManager
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : Fragment() {

    private lateinit var dashboardViewModel: DashboardViewModel

    // Header
    private lateinit var textViewGreeting: TextView
    private lateinit var textViewDate: TextView
    private lateinit var imageViewLogo: ImageView

    // HOY
    private lateinit var textTodaySales: TextView
    private lateinit var textTodayOrders: TextView
    private lateinit var textTodayProfit: TextView
    private lateinit var textAvgOrder: TextView
    private lateinit var textComparison: TextView
    private lateinit var iconComparison: TextView

    // SEMANA
    private lateinit var textWeekSales: TextView
    private lateinit var textWeekProfit: TextView

    // MES
    private lateinit var textMonthSales: TextView
    private lateinit var textMonthProfit: TextView

    // PENDIENTES
    private lateinit var textPendingOrders: TextView
    private lateinit var textInTransitOrders: TextView
    private lateinit var cardPending: MaterialCardView

    // ALERTAS
    private lateinit var textLowStock: TextView
    private lateinit var textCriticalStock: TextView
    private lateinit var layoutAlerts: View

    // CAJA
    private lateinit var textCashStatus: TextView
    private lateinit var textCashBalance: TextView
    private lateinit var iconCashStatus: TextView

    private lateinit var layoutSyncStatus: View
    private lateinit var iconSyncStatus: TextView
    private lateinit var textSyncStatus: TextView
    private lateinit var textLastSync: TextView

    private var swipeRefreshLayout: SwipeRefreshLayout? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dashboardViewModel = ViewModelProvider(this)[DashboardViewModel::class.java]

        initViews(view)
        observeData()
        setupListeners()
        updateDateTime()
        updateSyncStatus()
    }

    private fun initViews(view: View) {
        // Header
        textViewGreeting = view.findViewById(R.id.textViewGreeting)
        textViewDate = view.findViewById(R.id.textViewDate)
        imageViewLogo = view.findViewById(R.id.imageViewLogo)

        layoutSyncStatus = view.findViewById(R.id.layoutSyncStatus)
        iconSyncStatus = view.findViewById(R.id.iconSyncStatus)
        textSyncStatus = view.findViewById(R.id.textSyncStatus)
        textLastSync = view.findViewById(R.id.textLastSync)

        // HOY
        textTodaySales = view.findViewById(R.id.textTodaySales)
        textTodayOrders = view.findViewById(R.id.textTodayOrders)
        textTodayProfit = view.findViewById(R.id.textTodayProfit)
        textAvgOrder = view.findViewById(R.id.textAvgOrder)
        textComparison = view.findViewById(R.id.textComparison)
        iconComparison = view.findViewById(R.id.iconComparison)

        // SEMANA
        textWeekSales = view.findViewById(R.id.textWeekSales)
        textWeekProfit = view.findViewById(R.id.textWeekProfit)

        // MES
        textMonthSales = view.findViewById(R.id.textMonthSales)
        textMonthProfit = view.findViewById(R.id.textMonthProfit)

        // PENDIENTES
        textPendingOrders = view.findViewById(R.id.textPendingOrders)
        textInTransitOrders = view.findViewById(R.id.textInTransitOrders)
        cardPending = view.findViewById(R.id.cardPending)

        // ALERTAS
        textLowStock = view.findViewById(R.id.textLowStock)
        textCriticalStock = view.findViewById(R.id.textCriticalStock)
        layoutAlerts = view.findViewById(R.id.layoutAlerts)

        // CAJA
        textCashStatus = view.findViewById(R.id.textCashStatus)
        textCashBalance = view.findViewById(R.id.textCashBalance)
        iconCashStatus = view.findViewById(R.id.iconCashStatus)

        swipeRefreshLayout = view.findViewById(R.id.swipeRefresh)
    }

    private fun observeData() {
        dashboardViewModel.greeting.observe(viewLifecycleOwner) { greeting ->
            textViewGreeting.text = greeting
        }

        dashboardViewModel.dashboardData.observe(viewLifecycleOwner) { data ->
            swipeRefreshLayout?.isRefreshing = false
            // HOY
            textTodaySales.text = formatMoney(data.todaySales)
            textTodayOrders.text = "${data.todayOrders}"
            textTodayProfit.text = formatMoney(data.todayProfit)
            textAvgOrder.text = formatMoney(data.avgOrderValue)

            // Comparación con ayer
            if (data.salesComparison != 0.0) {
                val comparisonText = if (data.salesComparison > 0) {
                    "↑ ${String.format("%.1f", data.salesComparison)}% vs ayer"
                } else {
                    "↓ ${String.format("%.1f", Math.abs(data.salesComparison))}% vs ayer"
                }
                textComparison.text = comparisonText
                iconComparison.text = if (data.salesComparison > 0) "📈" else "📉"
                textComparison.setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        if (data.salesComparison > 0) R.color.profit_positive else R.color.profit_negative
                    )
                )
            } else {
                textComparison.text = "Sin datos de ayer"
                iconComparison.text = "➖"
            }

            // SEMANA
            textWeekSales.text = formatMoney(data.weekSales)
            textWeekProfit.text = formatMoney(data.weekProfit)

            // MES
            textMonthSales.text = formatMoney(data.monthSales)
            textMonthProfit.text = formatMoney(data.monthProfit)

            // PENDIENTES
            textPendingOrders.text = "${data.pendingOrders}"
            textInTransitOrders.text = "${data.inTransitOrders}"

            // Resaltar si hay pendientes
            if (data.pendingOrders > 0 || data.inTransitOrders > 0) {
                cardPending.strokeWidth = 4
                cardPending.strokeColor = ContextCompat.getColor(requireContext(), R.color.warning)
            } else {
                cardPending.strokeWidth = 0
            }

            // ALERTAS
            textLowStock.text = "${data.lowStockCount} productos"
            textCriticalStock.text = "${data.criticalStockCount} productos"

            // Mostrar/ocultar alertas
            layoutAlerts.visibility = if (data.lowStockCount > 0 || data.criticalStockCount > 0) {
                View.VISIBLE
            } else {
                View.GONE
            }

            // CAJA
            if (data.cashRegisterOpen) {
                textCashStatus.text = "CAJA ABIERTA"
                textCashBalance.text = "Inicio: ${formatMoney(data.currentRegisterBalance)}"
                iconCashStatus.text = "✅"
                textCashStatus.setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        R.color.profit_positive
                    )
                )
            } else {
                textCashStatus.text = "CAJA CERRADA"
                textCashBalance.text = "Abrí caja para empezar"
                iconCashStatus.text = "⚠️"
                textCashStatus.setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        R.color.profit_negative
                    )
                )
            }
        }
    }

    private fun setupListeners() {
        // Botón para crear pedido rápido
        view?.findViewById<MaterialCardView>(R.id.cardQuickOrder)?.setOnClickListener {
            startActivity(Intent(requireContext(), CreateOrderActivity::class.java))
        }

        // Actualizar al hacer pull
        swipeRefreshLayout?.setOnRefreshListener {
            dashboardViewModel.loadDashboardData()
        }
    }

    private fun updateDateTime() {
        val dateFormat = SimpleDateFormat("EEEE, dd 'de' MMMM", Locale("es", "AR"))
        textViewDate.text = dateFormat.format(Date())
    }

    private fun formatMoney(value: Double): String {
        return "$${String.format("%,.0f", value)}"
    }

    private fun updateSyncStatus() {
        val database = AppDatabase.getDatabase(requireContext())
        val firebaseManager = FirebaseManager(database)

        if (firebaseManager.isOnline) {
            iconSyncStatus.text = "🌐"
            textSyncStatus.text = getString(R.string.online_mode)
            textSyncStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.profit_positive))

            val lastSyncTime = getLastSyncTime()
            if (lastSyncTime > 0) {
                val timeDiff = System.currentTimeMillis() - lastSyncTime
                val minutes = (timeDiff / 1000 / 60).toInt()

                textLastSync.text = when {
                    minutes < 1 -> "Ahora"
                    minutes < 60 -> "Hace $minutes min"
                    else -> "Hace ${minutes / 60}h"
                }
            } else {
                textLastSync.text = "Nunca"
            }
        } else {
            iconSyncStatus.text = "📴"
            textSyncStatus.text = getString(R.string.offline_mode)
            textSyncStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.profit_negative))
            textLastSync.text = ""
        }
    }

    private fun getLastSyncTime(): Long {
        val prefs = requireContext().getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)
        return prefs.getLong("last_sync_time", 0)
    }

    private fun saveLastSyncTime() {
        val prefs = requireContext().getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)
        prefs.edit().putLong("last_sync_time", System.currentTimeMillis()).apply()
    }

    override fun onResume() {
        super.onResume()
        dashboardViewModel.loadDashboardData()
        updateSyncStatus()
    }
}