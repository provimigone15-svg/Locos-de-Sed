package com.locodesed.gestion.ui.fragments

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.card.MaterialCardView
import com.locodesed.gestion.R
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.ui.activities.CashRegisterActivity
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

    // Sync
    private lateinit var layoutSyncStatus: View
    private lateinit var iconSyncStatus: TextView
    private lateinit var textSyncStatus: TextView
    private lateinit var textLastSync: TextView

    // HOY
    private lateinit var textTodaySales: TextView
    private lateinit var textTodayOrders: TextView
    private lateinit var textTodayProfit: TextView
    private lateinit var textAvgOrder: TextView
    private lateinit var textComparison: TextView
    private lateinit var iconComparison: TextView

    // SEMANA / MES
    private lateinit var textWeekSales: TextView
    private lateinit var textWeekProfit: TextView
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

    private var swipeRefreshLayout: SwipeRefreshLayout? = null

    // Para animar contadores
    private val animators = mutableListOf<ValueAnimator>()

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
        animateEntrance(view)
        observeData()
        setupListeners()
        updateDateTime()
        updateSyncStatus()
    }

    // ════════════════════════════════════════════════════════════
    //  INIT VIEWS
    // ════════════════════════════════════════════════════════════

    private fun initViews(view: View) {
        textViewGreeting    = view.findViewById(R.id.textViewGreeting)
        textViewDate        = view.findViewById(R.id.textViewDate)
        imageViewLogo       = view.findViewById(R.id.imageViewLogo)
        layoutSyncStatus    = view.findViewById(R.id.layoutSyncStatus)
        iconSyncStatus      = view.findViewById(R.id.iconSyncStatus)
        textSyncStatus      = view.findViewById(R.id.textSyncStatus)
        textLastSync        = view.findViewById(R.id.textLastSync)
        textTodaySales      = view.findViewById(R.id.textTodaySales)
        textTodayOrders     = view.findViewById(R.id.textTodayOrders)
        textTodayProfit     = view.findViewById(R.id.textTodayProfit)
        textAvgOrder        = view.findViewById(R.id.textAvgOrder)
        textComparison      = view.findViewById(R.id.textComparison)
        iconComparison      = view.findViewById(R.id.iconComparison)
        textWeekSales       = view.findViewById(R.id.textWeekSales)
        textWeekProfit      = view.findViewById(R.id.textWeekProfit)
        textMonthSales      = view.findViewById(R.id.textMonthSales)
        textMonthProfit     = view.findViewById(R.id.textMonthProfit)
        textPendingOrders   = view.findViewById(R.id.textPendingOrders)
        textInTransitOrders = view.findViewById(R.id.textInTransitOrders)
        cardPending         = view.findViewById(R.id.cardPending)
        textLowStock        = view.findViewById(R.id.textLowStock)
        textCriticalStock   = view.findViewById(R.id.textCriticalStock)
        layoutAlerts        = view.findViewById(R.id.layoutAlerts)
        textCashStatus      = view.findViewById(R.id.textCashStatus)
        textCashBalance     = view.findViewById(R.id.textCashBalance)
        iconCashStatus      = view.findViewById(R.id.iconCashStatus)
        swipeRefreshLayout  = view.findViewById(R.id.swipeRefresh)
    }

    // ════════════════════════════════════════════════════════════
    //  ANIMACIÓN DE ENTRADA — cards aparecen en cascada
    // ════════════════════════════════════════════════════════════

    private fun animateEntrance(root: View) {
        val viewGroup = root as? ViewGroup ?: return
        val children  = (0 until viewGroup.childCount).map { viewGroup.getChildAt(it) }

        children.forEachIndexed { index, child ->
            child.alpha              = 0f
            child.translationY       = 60f
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(350)
                .setStartDelay(index * 80L)
                .setInterpolator(OvershootInterpolator(1.2f))
                .start()
        }

        // Logo gira suavemente al entrar
        imageViewLogo.rotation = -15f
        imageViewLogo.animate()
            .rotation(0f)
            .setDuration(500)
            .setStartDelay(100)
            .setInterpolator(OvershootInterpolator(2f))
            .start()
    }

    // ════════════════════════════════════════════════════════════
    //  OBSERVE DATA
    // ════════════════════════════════════════════════════════════

    private fun observeData() {
        dashboardViewModel.greeting.observe(viewLifecycleOwner) { greeting ->
            textViewGreeting.text = greeting
        }

        dashboardViewModel.dashboardData.observe(viewLifecycleOwner) { data ->
            swipeRefreshLayout?.isRefreshing = false

            // HOY — con animación de contador
            animateMoneyCounter(textTodaySales, data.todaySales)
            animateMoneyCounter(textTodayProfit, data.todayProfit)
            animateMoneyCounter(textAvgOrder, data.avgOrderValue)
            animateIntCounter(textTodayOrders, data.todayOrders)

            // Comparación vs ayer
            updateComparison(data.salesComparison)

            // SEMANA / MES
            animateMoneyCounter(textWeekSales, data.weekSales)
            textWeekProfit.text  = "Ganancia: ${formatMoney(data.weekProfit)}"
            animateMoneyCounter(textMonthSales, data.monthSales)
            textMonthProfit.text = "Ganancia: ${formatMoney(data.monthProfit)}"

            // PENDIENTES — pulso si hay activos
            animateIntCounter(textPendingOrders, data.pendingOrders)
            animateIntCounter(textInTransitOrders, data.inTransitOrders)
            updatePendingCard(data.pendingOrders, data.inTransitOrders)

            // ALERTAS
            textLowStock.text      = "${data.lowStockCount} productos"
            textCriticalStock.text = "${data.criticalStockCount} productos"
            updateAlertsVisibility(data.lowStockCount, data.criticalStockCount)

            // CAJA
            updateCashStatus(data.cashRegisterOpen, data.currentRegisterBalance)
        }
    }

    // ════════════════════════════════════════════════════════════
    //  ANIMACIONES DE DATOS
    // ════════════════════════════════════════════════════════════

    /** Anima un TextView de $0 al valor final */
    private fun animateMoneyCounter(textView: TextView, targetValue: Double) {
        val animator = ValueAnimator.ofFloat(0f, targetValue.toFloat()).apply {
            duration    = 800
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val value = anim.animatedValue as Float
                textView.text = formatMoney(value.toDouble())
            }
        }
        animators.add(animator)
        animator.start()
    }

    /** Anima un contador entero de 0 al valor final */
    private fun animateIntCounter(textView: TextView, targetValue: Int) {
        val animator = ValueAnimator.ofInt(0, targetValue).apply {
            duration     = 600
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                textView.text = "${anim.animatedValue}"
            }
        }
        animators.add(animator)
        animator.start()
    }

    /** Efecto de pulso cuando hay comandas activas */
    private fun updatePendingCard(pending: Int, inTransit: Int) {
        if (pending > 0 || inTransit > 0) {
            cardPending.strokeWidth = 3
            cardPending.strokeColor = ContextCompat.getColor(requireContext(), R.color.warning)

            // Pulso continuo
            val pulseX = ObjectAnimator.ofFloat(cardPending, "scaleX", 1f, 1.02f, 1f).apply {
                duration = 1000
                repeatCount = ObjectAnimator.INFINITE
                interpolator = AccelerateDecelerateInterpolator()
            }
            val pulseY = ObjectAnimator.ofFloat(cardPending, "scaleY", 1f, 1.02f, 1f).apply {
                duration = 1000
                repeatCount = ObjectAnimator.INFINITE
                interpolator = AccelerateDecelerateInterpolator()
            }
            AnimatorSet().apply {
                playTogether(pulseX, pulseY)
                start()
            }
        } else {
            cardPending.strokeWidth = 1
            cardPending.strokeColor = ContextCompat.getColor(requireContext(), R.color.outline_variant)
        }
    }

    private fun updateComparison(salesComparison: Double) {
        if (salesComparison != 0.0) {
            val isPositive = salesComparison > 0
            val pct = String.format("%.1f", Math.abs(salesComparison))
            textComparison.text = "${if (isPositive) "↑" else "↓"} $pct% vs ayer"
            iconComparison.text = if (isPositive) "📈" else "📉"
            textComparison.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isPositive) R.color.profit_positive else R.color.profit_negative
                )
            )
        } else {
            textComparison.text = "Sin datos de ayer"
            iconComparison.text = "➖"
            textComparison.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.on_primary)
            )
        }
    }

    private fun updateAlertsVisibility(lowStock: Int, criticalStock: Int) {
        if (lowStock > 0 || criticalStock > 0) {
            if (layoutAlerts.visibility != View.VISIBLE) {
                layoutAlerts.visibility  = View.VISIBLE
                layoutAlerts.alpha       = 0f
                layoutAlerts.animate().alpha(1f).setDuration(400).start()
            }
        } else {
            layoutAlerts.visibility = View.GONE
        }
    }

    private fun updateCashStatus(isOpen: Boolean, balance: Double) {
        if (isOpen) {
            textCashStatus.text = "CAJA ABIERTA"
            textCashBalance.text = "Saldo inicial: ${formatMoney(balance)}"
            iconCashStatus.text = "✅"
            textCashStatus.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.profit_positive)
            )
        } else {
            textCashStatus.text  = "CAJA CERRADA"
            textCashBalance.text = "Abrí caja para empezar"
            iconCashStatus.text  = "⚠️"
            textCashStatus.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.profit_negative)
            )
        }
    }

    // ════════════════════════════════════════════════════════════
    //  LISTENERS
    // ════════════════════════════════════════════════════════════

    private fun setupListeners() {
        view?.findViewById<MaterialCardView>(R.id.cardQuickOrder)?.setOnClickListener { card ->
            // Animación de press
            card.animate()
                .scaleX(0.96f).scaleY(0.96f)
                .setDuration(100)
                .withEndAction {
                    card.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    startActivity(Intent(requireContext(), CreateOrderActivity::class.java))
                    requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                }
                .start()
        }
        view?.findViewById<MaterialCardView>(R.id.cardCashStatus)?.setOnClickListener {
            it.animate()
                .scaleX(0.96f).scaleY(0.96f)
                .setDuration(100)
                .withEndAction {
                    it.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    startActivity(Intent(requireContext(), CashRegisterActivity::class.java))
                    requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                }
                .start()
        }

        swipeRefreshLayout?.setOnRefreshListener {
            dashboardViewModel.loadDashboardData()
            updateSyncStatus()
        }
    }

    // ════════════════════════════════════════════════════════════
    //  HELPERS
    // ════════════════════════════════════════════════════════════

    private fun updateDateTime() {
        val dateFormat = SimpleDateFormat("EEEE, dd 'de' MMMM", Locale("es", "AR"))
        textViewDate.text = dateFormat.format(Date())
    }

    private fun formatMoney(value: Double): String =
        "$${String.format("%,.0f", value)}"

    private fun updateSyncStatus() {
        val database       = AppDatabase.getDatabase(requireContext())
        val firebaseManager = FirebaseManager(database)

        if (firebaseManager.isOnline) {
            iconSyncStatus.text = "🌐"
            textSyncStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.profit_positive))

            val lastSyncTime = getLastSyncTime()
            textLastSync.text = if (lastSyncTime > 0) {
                val minutes = ((System.currentTimeMillis() - lastSyncTime) / 1000 / 60).toInt()
                when {
                    minutes < 1  -> " · Ahora"
                    minutes < 60 -> " · Hace $minutes min"
                    else         -> " · Hace ${minutes / 60}h"
                }
            } else " · Nunca"
        } else {
            iconSyncStatus.text = "📴"
            textSyncStatus.text = getString(R.string.offline_mode)
            textSyncStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.profit_negative))
            textLastSync.text   = ""
        }
    }

    private fun getLastSyncTime(): Long =
        requireContext()
            .getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .getLong("last_sync_time", 0)

    override fun onResume() {
        super.onResume()
        dashboardViewModel.loadDashboardData()
        updateSyncStatus()
        updateDateTime()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        animators.forEach { it.cancel() }
        animators.clear()
    }
}