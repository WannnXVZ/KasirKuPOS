package com.kasirkupos.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.kasirkupos.app.core.format.OrderNumberGenerator
import com.kasirkupos.app.data.local.entity.OrderEntity
import com.kasirkupos.app.data.local.entity.OrderItemEntity
import com.kasirkupos.app.data.local.entity.OrderItemVariantEntity
import com.kasirkupos.app.data.local.entity.OrderWithDetails
import com.kasirkupos.app.data.local.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId

data class OrderItemInsertPayload(
    val item: OrderItemEntity,
    val variants: List<OrderItemVariantEntity>,
)

@Dao
interface OrderDao {
    @Transaction
    @Query("SELECT * FROM orders ORDER BY created_at DESC")
    fun observeAllOrdersWithDetails(): Flow<List<OrderWithDetails>>

    @Transaction
    @Query("SELECT * FROM orders WHERE cashier_id = :cashierId ORDER BY created_at DESC")
    fun observeOrdersByCashierWithDetails(cashierId: Long): Flow<List<OrderWithDetails>>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :orderId LIMIT 1")
    fun observeOrderWithDetails(orderId: Long): Flow<OrderWithDetails?>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderWithDetails(orderId: Long): OrderWithDetails?

    @Query("SELECT MAX(order_number) FROM orders WHERE order_number LIKE :prefix || '%'")
    suspend fun getLastOrderNumberByPrefix(prefix: String): String?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrder(order: OrderEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrderItem(item: OrderItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrderItemVariants(variants: List<OrderItemVariantEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Query(
        """
        UPDATE orders
        SET status = 'VOID', void_reason = :reason, voided_by_id = :ownerId, voided_at = :voidedAt
        WHERE id = :orderId AND status = 'COMPLETED'
        """,
    )
    suspend fun markOrderVoid(orderId: Long, reason: String, ownerId: Long, voidedAt: Long): Int

    @Transaction
    suspend fun insertOrderAtomically(
        orderTemplate: OrderEntity,
        items: List<OrderItemInsertPayload>,
        paymentTemplate: PaymentEntity,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<Long, String> {
        val orderDate = Instant.ofEpochMilli(orderTemplate.createdAt).atZone(zoneId).toLocalDate()
        val prefix = OrderNumberGenerator.prefixFor(orderDate)
        val lastNumber = getLastOrderNumberByPrefix(prefix)
        val generatedNumber = if (orderTemplate.orderNumber.isNotBlank()) {
            orderTemplate.orderNumber
        } else {
            OrderNumberGenerator.nextOrderNumber(orderDate, lastNumber)
        }
        val orderId = insertOrder(orderTemplate.copy(id = 0, orderNumber = generatedNumber))
        items.forEach { payload ->
            val orderItemId = insertOrderItem(payload.item.copy(id = 0, orderId = orderId))
            if (payload.variants.isNotEmpty()) {
                insertOrderItemVariants(
                    payload.variants.map { it.copy(id = 0, orderItemId = orderItemId) },
                )
            }
        }
        insertPayment(paymentTemplate.copy(id = 0, orderId = orderId))
        return orderId to generatedNumber
    }
}

data class ReportKpiRow(
    @ColumnInfo(name = "total_revenue") val totalRevenue: Long,
    @ColumnInfo(name = "transaction_count") val transactionCount: Int,
)

data class PaymentBreakdownRow(
    val method: String,
    @ColumnInfo(name = "total_revenue") val totalRevenue: Long,
    @ColumnInfo(name = "transaction_count") val transactionCount: Int,
)

data class TopProductRow(
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "total_qty") val totalQty: Int,
    @ColumnInfo(name = "total_revenue") val totalRevenue: Long,
)

@Dao
interface ReportDao {
    @Query(
        """
        SELECT COALESCE(SUM(total_amount), 0) AS total_revenue,
               COUNT(*) AS transaction_count
        FROM orders
        WHERE status = 'COMPLETED'
          AND created_at BETWEEN :startMillis AND :endMillis
          AND (:cashierId IS NULL OR cashier_id = :cashierId)
        """,
    )
    fun observeKpi(startMillis: Long, endMillis: Long, cashierId: Long? = null): Flow<ReportKpiRow>

    @Query(
        """
        SELECT p.method AS method,
               COALESCE(SUM(o.total_amount), 0) AS total_revenue,
               COUNT(o.id) AS transaction_count
        FROM orders o
        INNER JOIN payments p ON p.order_id = o.id
        WHERE o.status = 'COMPLETED'
          AND o.created_at BETWEEN :startMillis AND :endMillis
          AND (:cashierId IS NULL OR o.cashier_id = :cashierId)
        GROUP BY p.method
        ORDER BY total_revenue DESC
        """,
    )
    fun observePaymentBreakdown(
        startMillis: Long,
        endMillis: Long,
        cashierId: Long? = null,
    ): Flow<List<PaymentBreakdownRow>>

    @Query(
        """
        SELECT oi.product_name_snapshot AS product_name,
               COALESCE(SUM(oi.quantity), 0) AS total_qty,
               COALESCE(SUM(oi.line_total), 0) AS total_revenue
        FROM order_items oi
        INNER JOIN orders o ON o.id = oi.order_id
        WHERE o.status = 'COMPLETED'
          AND o.created_at BETWEEN :startMillis AND :endMillis
          AND (:cashierId IS NULL OR o.cashier_id = :cashierId)
        GROUP BY oi.product_name_snapshot
        ORDER BY total_qty DESC, total_revenue DESC
        """,
    )
    fun observeTopProducts(
        startMillis: Long,
        endMillis: Long,
        cashierId: Long? = null,
    ): Flow<List<TopProductRow>>

    @Transaction
    @Query(
        """
        SELECT * FROM orders
        WHERE status = 'COMPLETED'
          AND created_at BETWEEN :startMillis AND :endMillis
          AND (:cashierId IS NULL OR cashier_id = :cashierId)
        ORDER BY created_at DESC
        """,
    )
    suspend fun getCompletedOrdersInRange(
        startMillis: Long,
        endMillis: Long,
        cashierId: Long? = null,
    ): List<OrderWithDetails>
}
