package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import kotlinx.coroutines.launch
import java.util.*

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val orderDao = AppDatabase.getDatabase(application).orderDao()
    private val productDao = AppDatabase.getDatabase(application).productDao()
    private val cashRegisterDao = AppDatabase.getDatabase(application).cashRegisterDao()

    private val _dashboardData = MutableLiveData<DashboardData>()
    val dashboardData: LiveData<DashboardData> = _dashboardData

    private val _greeting = MutableLiveData<String>()
    val greeting: LiveData<String> = _greeting

    init {
        updateGreeting()
        loadDashboardData()
    }

    private fun updateGreeting() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        _greeting.value = when (hour) {
            in 0..5 -> "¡Buenas noches, Gustavo! 🌙"
            in 6..11 -> "¡Buenos días, Gustavo! ☀️"
            in 12..18 -> "¡Buenas tardes, Gustavo! 🌤️"
            else -> "¡Buenas noches, Gustavo! 🌙"
        }
    }

    fun loadDashboardData() {
        viewModelScope.launch {
            try {
                // Calcular fechas
                val now = System.currentTimeMillis()
                val startOfToday = getStartOfDay(now)
                val startOfYesterday = getStartOfDay(now - 86400000L)
                val startOfWeek = getStartOfWeek(now)
                val startOfMonth = getStartOfMonth(now)

                // Ventas de HOY
                val todaySales = orderDao.getTotalSalesByDateRange(startOfToday, now) ?: 0.0
                val todayProfit = orderDao.getTotalProfitByDateRange(startOfToday, now) ?: 0.0
                val todayOrders = orderDao.getOrdersByDateRange(startOfToday, now).value?.size ?: 0

                // Ventas de AYER
                val yesterdaySales = orderDao.getTotalSalesByDateRange(startOfYesterday, startOfToday) ?: 0.0

                // Ventas de la SEMANA
                val weekSales = orderDao.getTotalSalesByDateRange(startOfWeek, now) ?: 0.0
                val weekProfit = orderDao.getTotalProfitByDateRange(startOfWeek, now) ?: 0.0

                // Ventas del MES
                val monthSales = orderDao.getTotalSalesByDateRange(startOfMonth, now) ?: 0.0
                val monthProfit = orderDao.getTotalProfitByDateRange(startOfMonth, now) ?: 0.0

                // Pedidos pendientes y en camino
                val pendingOrders = orderDao.getOrdersByStatus("PENDIENTE").value?.size ?: 0
                val inTransitOrders = orderDao.getOrdersByStatus("EN_CAMINO").value?.size ?: 0

                // Stock bajo y crítico
                val lowStockCount = productDao.getLowStockProducts().value?.size ?: 0
                val criticalStockCount = productDao.getCriticalStockProducts().value?.size ?: 0

                // Caja actual
                val currentRegister = cashRegisterDao.getCurrentOpenRegister()
                val cashRegisterOpen = currentRegister != null && !currentRegister.isClosed

                // Promedio por pedido
                val avgOrderValue = if (todayOrders > 0) todaySales / todayOrders else 0.0

                // Comparación con ayer (porcentaje)
                val salesComparison = if (yesterdaySales > 0) {
                    ((todaySales - yesterdaySales) / yesterdaySales) * 100
                } else {
                    0.0
                }

                _dashboardData.postValue(
                    DashboardData(
                        greeting = _greeting.value ?: "¡Hola, Gustavo!",
                        todaySales = todaySales,
                        todayProfit = todayProfit,
                        todayOrders = todayOrders,
                        weekSales = weekSales,
                        weekProfit = weekProfit,
                        monthSales = monthSales,
                        monthProfit = monthProfit,
                        pendingOrders = pendingOrders,
                        inTransitOrders = inTransitOrders,
                        lowStockCount = lowStockCount,
                        criticalStockCount = criticalStockCount,
                        cashRegisterOpen = cashRegisterOpen,
                        avgOrderValue = avgOrderValue,
                        salesComparison = salesComparison,
                        currentRegisterBalance = currentRegister?.openingBalance ?: 0.0
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun getStartOfDay(timestamp: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun getStartOfWeek(timestamp: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun getStartOfMonth(timestamp: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    data class DashboardData(
        val greeting: String,
        val todaySales: Double,
        val todayProfit: Double,
        val todayOrders: Int,
        val weekSales: Double,
        val weekProfit: Double,
        val monthSales: Double,
        val monthProfit: Double,
        val pendingOrders: Int,
        val inTransitOrders: Int,
        val lowStockCount: Int,
        val criticalStockCount: Int,
        val cashRegisterOpen: Boolean,
        val avgOrderValue: Double,
        val salesComparison: Double,
        val currentRegisterBalance: Double
    )
}