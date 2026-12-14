package com.kasirkupos.app.domain.usecase

import com.kasirkupos.app.data.local.dao.OrderItemInsertPayload
import com.kasirkupos.app.data.local.entity.OrderEntity
import com.kasirkupos.app.data.local.entity.OrderItemEntity
import com.kasirkupos.app.data.local.entity.OrderItemVariantEntity
import com.kasirkupos.app.data.local.entity.PaymentEntity
import com.kasirkupos.app.data.repository.CatalogRepository
import com.kasirkupos.app.data.repository.OrderRepository
import com.kasirkupos.app.data.repository.StoreSettingsRepository
import com.kasirkupos.app.domain.model.OrderStatus
import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.domain.payment.PaymentFailureReason
import com.kasirkupos.app.domain.payment.PaymentProcessor
import com.kasirkupos.app.domain.payment.PaymentRequest
import com.kasirkupos.app.domain.payment.PaymentResult
import com.kasirkupos.app.domain.session.CartStateHolder
import com.kasirkupos.app.domain.session.SessionStateHolder
import javax.inject.Inject

sealed interface CheckoutOutcome {
    data class Success(val orderId: Long, val orderNumber: String) : CheckoutOutcome
    data class Error(val message: String, val reason: PaymentFailureReason? = null) : CheckoutOutcome
}

class CheckoutUseCase @Inject constructor(
    private val processors: Map<PaymentMethod, @JvmSuppressWildcards PaymentProcessor>,
    private val catalogRepository: CatalogRepository,
    private val orderRepository: OrderRepository,
    private val storeSettingsRepository: StoreSettingsRepository,
    private val sessionStateHolder: SessionStateHolder,
    private val cartStateHolder: CartStateHolder,
) {
    suspend operator fun invoke(
        method: PaymentMethod,
        amountPaid: Long,
        externalRef: String? = null,
        metadataJson: String? = null,
    ): CheckoutOutcome {
        val cashier = sessionStateHolder.state.value.currentUser
            ?: return CheckoutOutcome.Error("Sesi login tidak ditemukan.")
        val cart = cartStateHolder.state.value
        if (cart.isEmpty) {
            return CheckoutOutcome.Error(
                PaymentFailureReason.EMPTY_CART.defaultMessage,
                PaymentFailureReason.EMPTY_CART,
            )
        }
        val unavailableItem = cart.items.firstOrNull { item ->
            val product = catalogRepository.getProductById(item.productId)
            product == null || !product.isAvailable
        }
        if (unavailableItem != null) {
            return CheckoutOutcome.Error("${unavailableItem.productName} sedang habis atau tidak tersedia.")
        }
        val processor = processors[method]
            ?: return CheckoutOutcome.Error(
                PaymentFailureReason.UNSUPPORTED_METHOD.defaultMessage,
                PaymentFailureReason.UNSUPPORTED_METHOD,
            )

        val settings = storeSettingsRepository.getSettings()
        val paymentResult = processor.process(
            PaymentRequest(
                method = method,
                amountDue = cart.totalAmount,
                amountPaid = amountPaid,
                storeSettings = settings,
                externalRef = externalRef,
                metadataJson = metadataJson,
            ),
        )

        val approved = when (paymentResult) {
            is PaymentResult.Failure -> {
                return CheckoutOutcome.Error(paymentResult.reason.defaultMessage, paymentResult.reason)
            }
            is PaymentResult.Success -> paymentResult
        }

        val now = System.currentTimeMillis()
        val orderEntity = OrderEntity(
            orderNumber = "",
            orderType = cart.orderType.name,
            status = OrderStatus.COMPLETED.name,
            subtotal = cart.totalAmount,
            totalAmount = cart.totalAmount,
            cashierId = cashier.id,
            cashierNameSnapshot = cashier.name,
            customerName = cart.customerName.trim(),
            createdAt = now,
        )
        val itemPayloads = cart.items.map { item ->
            OrderItemInsertPayload(
                item = OrderItemEntity(
                    orderId = 0,
                    productId = item.productId,
                    productNameSnapshot = item.productName,
                    basePriceSnapshot = item.basePrice,
                    unitPriceSnapshot = item.unitPrice,
                    quantity = item.quantity,
                    lineTotal = item.lineTotal,
                    note = item.note,
                ),
                variants = item.selectedVariants.map { v ->
                    OrderItemVariantEntity(
                        orderItemId = 0,
                        groupNameSnapshot = v.groupName,
                        optionNameSnapshot = v.optionName,
                        additionalPriceSnapshot = v.additionalPrice,
                    )
                },
            )
        }
        val paymentEntity = PaymentEntity(
            orderId = 0,
            method = approved.method.name,
            amountDue = approved.amountDue,
            amountPaid = approved.amountPaid,
            changeAmount = approved.changeAmount,
            externalRef = approved.externalRef,
            metadataJson = approved.metadataJson,
            paidAt = now,
        )

        return try {
            val (orderId, orderNumber) = orderRepository.createOrderAtomically(
                orderTemplate = orderEntity,
                items = itemPayloads,
                paymentTemplate = paymentEntity,
            )
            cartStateHolder.clear()
            CheckoutOutcome.Success(orderId, orderNumber)
        } catch (e: Exception) {
            CheckoutOutcome.Error(e.message ?: "Gagal menyimpan transaksi.")
        }
    }
}
