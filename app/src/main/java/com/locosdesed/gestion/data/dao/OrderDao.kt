package com.locodesed.gestion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem

@Dao
interface OrderDao {

    @Query("SELECT * FROM orders ORDER BY date DESC")
    fun getAllOrders(): LiveData<List<Order>>

    @Query("SELECT * FROM orders WHERE id = :orderId")
    suspend fun getOrderById(orderId: Long): Order?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: Order): Long

    @Update
    suspend fun updateOrder(order: Order)

    @Delete
    suspend fun deleteOrder(order: Order)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItem(orderItem: OrderItem)

    @Query("SELECT * FROM order_items WHERE orderId = :orderId")
    suspend fun getOrderItems(orderId: Long): List<OrderItem>

    @Query("SELECT * FROM orders WHERE status = :status ORDER BY date DESC")
    fun getOrdersByStatus(status: String): LiveData<List<Order>>

    @Query("SELECT * FROM orders WHERE date >= :startDate AND date <= :endDate ORDER BY date DESC")
    fun getOrdersByDateRange(startDate: Long, endDate: Long): LiveData<List<Order>>

    @Query("UPDATE orders SET status = :status WHERE id = :orderId")
    suspend fun updateOrderStatus(orderId: Long, status: String)

    @Query("SELECT SUM(totalAmount) FROM orders WHERE date >= :startDate AND date <= :endDate AND isCompleted = 1")
    suspend fun getTotalSalesByDateRange(startDate: Long, endDate: Long): Double?

    @Query("SELECT SUM(totalProfit) FROM orders WHERE date >= :startDate AND date <= :endDate AND isCompleted = 1")
    suspend fun getTotalProfitByDateRange(startDate: Long, endDate: Long): Double?
}