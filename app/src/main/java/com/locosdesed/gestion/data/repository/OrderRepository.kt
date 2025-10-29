package com.locodesed.gestion.data.repository

import androidx.lifecycle.LiveData
import com.locodesed.gestion.data.dao.OrderDao
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem

class OrderRepository(private val orderDao: OrderDao) {

    val allOrders: LiveData<List<Order>> = orderDao.getAllOrders()

    suspend fun insert(order: Order): Long {
        return orderDao.insertOrder(order)
    }

    suspend fun update(order: Order) {
        orderDao.updateOrder(order)
    }

    suspend fun delete(order: Order) {
        orderDao.deleteOrder(order)
    }

    suspend fun getOrderById(id: Long): Order? {
        return orderDao.getOrderById(id)
    }

    suspend fun insertOrderItem(orderItem: OrderItem) {
        orderDao.insertOrderItem(orderItem)
    }

    suspend fun getOrderItems(orderId: Long): List<OrderItem> {
        return orderDao.getOrderItems(orderId)
    }

    // NUEVOS MÉTODOS
    fun getOrdersByStatus(status: String): LiveData<List<Order>> {
        return orderDao.getOrdersByStatus(status)
    }

    fun getOrdersByDateRange(startDate: Long, endDate: Long): LiveData<List<Order>> {
        return orderDao.getOrdersByDateRange(startDate, endDate)
    }

    suspend fun updateOrderStatus(orderId: Long, status: String) {
        orderDao.updateOrderStatus(orderId, status)
    }

    suspend fun getTotalSalesByDateRange(startDate: Long, endDate: Long): Double {
        return orderDao.getTotalSalesByDateRange(startDate, endDate) ?: 0.0
    }

    suspend fun getTotalProfitByDateRange(startDate: Long, endDate: Long): Double {
        return orderDao.getTotalProfitByDateRange(startDate, endDate) ?: 0.0
    }
}