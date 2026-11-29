package com.kasirkupos.app.data.repository

import com.kasirkupos.app.data.local.PosDatabaseProvider
import com.kasirkupos.app.data.local.dao.OrderItemInsertPayload
import com.kasirkupos.app.data.local.entity.OrderEntity
import com.kasirkupos.app.data.local.entity.OrderItemEntity
import com.kasirkupos.app.data.local.entity.OrderItemVariantEntity
import com.kasirkupos.app.data.local.entity.OrderWithDetails
import com.kasirkupos.app.data.local.entity.PaymentEntity
import com.kasirkupos.app.domain.model.OrderItemSnapshot
import com.kasirkupos.app.domain.model.OrderItemVariantSnapshot
import com.kasirkupos.app.domain.model.OrderRecord
import com.kasirkupos.app.domain.model.OrderStatus
import com.kasirkupos.app.domain.model.OrderType
import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.domain.model.PaymentMethodSummary
import com.kasirkupos.app.domain.model.PaymentRecord
import com.kasirkupos.app.domain.model.ReportSummary
import com.kasirkupos.app.domain.model.TopProductSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class OrderRepository @Inject constructor(
    private val databaseProvider: PosDatabaseProvider,
) {
    fun observeAllOrders(): Flow<List<OrderRecord>> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().orderDao().observeAllOrdersWithDetails().map { list ->
                list.map { it.toDomain() }
            }
        }

    fun observeOrdersForCashier(cashierId: Long): Flow<List<OrderRecord>> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().orderDao().observeOrdersByCashierWithDetails(cashierId).map { list ->
                list.map { it.toDomain() }
            }
        }

    fun observeOrderById(orderId: Long): Flow<OrderRecord?> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().orderDao().observeOrderWithDetails(orderId).map { it?.toDomain() }
        }

    suspend fun getOrderById(orderId: Long): OrderRecord? =
        databaseProvider.get().orderDao().getOrderWithDetails(orderId)?.toDomain()

    suspend fun createOrderAtomically(
        orderTemplate: OrderEntity,
        items: List<OrderItemInsertPayload>,
        paymentTemplate: PaymentEntity,
    ): Pair<Long, String> {
        return databaseProvider.get().orderDao().insertOrderAtomically(
            orderTemplate = orderTemplate,
            items = items,
            paymentTemplate = paymentTemplate,
        )
    }

    suspend fun markOrderVoid(orderId: Long, reason: String, ownerId: Long): Boolean {
        val updated = databaseProvider.get().orderDao().markOrderVoid(
            orderId = orderId,
            reason = reason.trim(),
            ownerId = ownerId,
            voidedAt = System.currentTimeMillis(),
        )
        return updated > 0
    }

    internal fun OrderWithDetails.toDomain(): OrderRecord = OrderRecord(
        id = order.id,
        orderNumber = order.orderNumber,
        orderType = runCatching { OrderType.valueOf(order.orderType) }.getOrDefault(OrderType.DINE_IN),
        status = runCatching { OrderStatus.valueOf(order.status) }.getOrDefault(OrderStatus.COMPLETED),
        subtotal = order.subtotal,
        totalAmount = order.totalAmount,
        cashierId = order.cashierId,
        cashierName = order.cashierNameSnapshot,
        customerName = order.customerName,
        voidReason = order.voidReason,
        voidedById = order.voidedById,
        voidedAt = order.voidedAt,
        createdAt = order.createdAt,
        items = items.map { itemWithVariants ->
            OrderItemSnapshot(
                id = itemWithVariants.item.id,
                productId = itemWithVariants.item.productId,
                productName = itemWithVariants.item.productNameSnapshot,
                basePrice = itemWithVariants.item.basePriceSnapshot,
                unitPrice = itemWithVariants.item.unitPriceSnapshot,
                quantity = itemWithVariants.item.quantity,
                lineTotal = itemWithVariants.item.lineTotal,
                note = itemWithVariants.item.note,
                variants = itemWithVariants.variants.map { v ->
                    OrderItemVariantSnapshot(
                        groupName = v.groupNameSnapshot,
                        optionName = v.optionNameSnapshot,
                        additionalPrice = v.additionalPriceSnapshot,
                    )
                },
            )
        },
        payment = payment?.let { p ->
            PaymentRecord(
                method = runCatching { PaymentMethod.valueOf(p.method) }.getOrDefault(PaymentMethod.CASH),
                amountDue = p.amountDue,
                amountPaid = p.amountPaid,
                changeAmount = p.changeAmount,
                externalRef = p.externalRef,
                metadataJson = p.metadataJson,
                paidAt = p.paidAt,
            )
        },
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ReportRepository @Inject constructor(
    private val databaseProvider: PosDatabaseProvider,
    private val orderRepository: OrderRepository,
) {
    fun observeReportSummary(
        startMillis: Long,
        endMillis: Long,
        cashierId: Long? = null,
    ): Flow<ReportSummary> =
        databaseProvider.generation.flatMapLatest {
            val dao = databaseProvider.get().reportDao()
            combine(
                dao.observeKpi(startMillis, endMillis, cashierId),
                dao.observePaymentBreakdown(startMillis, endMillis, cashierId),
                dao.observeTopProducts(startMillis, endMillis, cashierId),
            ) { kpi, breakdown, topProducts ->
                val avg = if (kpi.transactionCount > 0) kpi.totalRevenue / kpi.transactionCount else 0L
                ReportSummary(
                    totalRevenue = kpi.totalRevenue,
                    transactionCount = kpi.transactionCount,
                    averageOrderValue = avg,
                    paymentBreakdown = breakdown.map { row ->
                        PaymentMethodSummary(
                            method = runCatching { PaymentMethod.valueOf(row.method) }
                                .getOrDefault(PaymentMethod.CASH),
                            totalRevenue = row.totalRevenue,
                            transactionCount = row.transactionCount,
                        )
                    },
                    topProducts = topProducts.map { row ->
                        TopProductSummary(
                            productName = row.productName,
                            totalQty = row.totalQty,
                            totalRevenue = row.totalRevenue,
                        )
                    },
                )
            }
        }

    suspend fun getCompletedOrdersInRange(
        startMillis: Long,
        endMillis: Long,
        cashierId: Long? = null,
    ): List<OrderRecord> {
        return databaseProvider.get().reportDao()
            .getCompletedOrdersInRange(startMillis, endMillis, cashierId)
            .map { with(orderRepository) { it.toDomain() } }
    }
}
