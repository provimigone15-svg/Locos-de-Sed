package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem
import com.locodesed.gestion.data.repository.OrderRepository
import kotlinx.coroutines.launch

class OrderViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: OrderRepository
    val allOrders: LiveData<List<Order>>

    init {
        val orderDao = AppDatabase.getDatabase(application).orderDao()
        repository = OrderRepository(orderDao)
        allOrders = repository.allOrders
    }

    fun insert(order: Order, onComplete: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insert(order)
        onComplete(id)
    }

    fun update(order: Order) = viewModelScope.launch {
        repository.update(order)
    }

    fun delete(order: Order) = viewModelScope.launch {
        repository.delete(order)
    }

    suspend fun getOrderById(id: Long): Order? {
        return repository.getOrderById(id)
    }

    fun insertOrderItem(orderItem: OrderItem) = viewModelScope.launch {
        repository.insertOrderItem(orderItem)
    }

    suspend fun getOrderItems(orderId: Long): List<OrderItem> {
        return repository.getOrderItems(orderId)
    }

    // NUEVOS MÉTODOS
    fun getOrdersByStatus(status: String): LiveData<List<Order>> {
        return repository.getOrdersByStatus(status)
    }

    fun getOrdersByDateRange(startDate: Long, endDate: Long): LiveData<List<Order>> {
        return repository.getOrdersByDateRange(startDate, endDate)
    }

    fun updateOrderStatus(orderId: Long, status: String) = viewModelScope.launch {
        repository.updateOrderStatus(orderId, status)
    }

    suspend fun getTotalSalesByDateRange(startDate: Long, endDate: Long): Double {
        return repository.getTotalSalesByDateRange(startDate, endDate)
    }

    suspend fun getTotalProfitByDateRange(startDate: Long, endDate: Long): Double {
        return repository.getTotalProfitByDateRange(startDate, endDate)
    }
}