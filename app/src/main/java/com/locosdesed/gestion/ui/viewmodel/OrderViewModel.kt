package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem
import com.locodesed.gestion.data.repository.OrderRepository
import com.locodesed.gestion.utils.FirebaseManager
import kotlinx.coroutines.launch

class OrderViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: OrderRepository
    private val firebaseManager: FirebaseManager
    val allOrders: LiveData<List<Order>>

    init {
        val db       = AppDatabase.getDatabase(application)
        val orderDao = db.orderDao()
        repository      = OrderRepository(orderDao)
        firebaseManager = FirebaseManager(db)
        allOrders       = repository.allOrders
    }

    fun insert(order: Order, onComplete: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insert(order)
        onComplete(id)
    }

    fun update(order: Order) = viewModelScope.launch {
        repository.update(order)
    }

    fun delete(order: Order) = viewModelScope.launch {
        // Borra en Room Y marca como borrada en Firebase para que la sync no la restaure
        firebaseManager.deleteOrder(order)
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

    fun getOrdersByStatus(status: String): LiveData<List<Order>> {
        return repository.getOrdersByStatus(status)
    }

    fun getOrdersByDateRange(startDate: Long, endDate: Long): LiveData<List<Order>> {
        return repository.getOrdersByDateRange(startDate, endDate)
    }

    /**
     * Actualiza el status en Room Y en Firebase inmediatamente.
     * Así el cambio no se pierde en la próxima sincronización.
     */
    fun updateOrderStatus(orderId: Long, status: String) = viewModelScope.launch {
        firebaseManager.updateOrderStatus(orderId, status)
    }

    suspend fun getTotalSalesByDateRange(startDate: Long, endDate: Long): Double {
        return repository.getTotalSalesByDateRange(startDate, endDate)
    }

    suspend fun getTotalProfitByDateRange(startDate: Long, endDate: Long): Double {
        return repository.getTotalProfitByDateRange(startDate, endDate)
    }
}