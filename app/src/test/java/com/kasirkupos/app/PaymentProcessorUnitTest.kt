package com.kasirkupos.app

import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.domain.model.StoreSettings
import com.kasirkupos.app.domain.model.ThemeMode
import com.kasirkupos.app.domain.payment.CashPaymentProcessor
import com.kasirkupos.app.domain.payment.PaymentFailureReason
import com.kasirkupos.app.domain.payment.PaymentProcessor
import com.kasirkupos.app.domain.payment.PaymentRequest
import com.kasirkupos.app.domain.payment.PaymentResult
import com.kasirkupos.app.domain.payment.QrisStaticPaymentProcessor
import com.kasirkupos.app.domain.payment.TransferPaymentProcessor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentProcessorUnitTest {
    private val configuredSettings = StoreSettings(
        storeName = "Kedai Uji",
        storeAddress = "Jl. Uji",
        qrisImagePath = "images/qris.jpg",
        bankName = "BCA",
        bankAccountNumber = "123456",
        bankAccountHolder = "Owner",
        themeMode = ThemeMode.LIGHT,
        updatedAt = 0L,
    )

    private val emptySettings = configuredSettings.copy(
        qrisImagePath = null,
        bankName = "",
        bankAccountNumber = "",
        bankAccountHolder = "",
    )

    @Test
    fun cashProcessor_computesChangeAndRejectsInsufficientPayment() = runTest {
        val processor: PaymentProcessor = CashPaymentProcessor()

        val paidMore = processor.process(PaymentRequest(PaymentMethod.CASH, 47_000L, 50_000L, configuredSettings))
        assertTrue(paidMore is PaymentResult.Success)
        assertEquals(3_000L, (paidMore as PaymentResult.Success).changeAmount)

        val exact = processor.process(PaymentRequest(PaymentMethod.CASH, 47_000L, 47_000L, configuredSettings))
        assertEquals(0L, (exact as PaymentResult.Success).changeAmount)

        val insufficient = processor.process(PaymentRequest(PaymentMethod.CASH, 47_000L, 40_000L, configuredSettings))
        assertTrue(insufficient is PaymentResult.Failure)
        assertEquals(PaymentFailureReason.INSUFFICIENT_CASH, (insufficient as PaymentResult.Failure).reason)
    }

    @Test
    fun transferAndQrisProcessors_validateStoreConfiguration() = runTest {
        val transfer: PaymentProcessor = TransferPaymentProcessor()
        val qris: PaymentProcessor = QrisStaticPaymentProcessor()

        val unconfiguredBank = transfer.process(PaymentRequest(PaymentMethod.TRANSFER, 25_000L, 25_000L, emptySettings))
        assertEquals(PaymentFailureReason.BANK_NOT_CONFIGURED, (unconfiguredBank as PaymentResult.Failure).reason)

        val okBank = transfer.process(PaymentRequest(PaymentMethod.TRANSFER, 25_000L, 25_000L, configuredSettings))
        assertTrue(okBank is PaymentResult.Success)

        val unconfiguredQris = qris.process(PaymentRequest(PaymentMethod.QRIS_STATIC, 25_000L, 25_000L, emptySettings))
        assertEquals(PaymentFailureReason.QRIS_NOT_CONFIGURED, (unconfiguredQris as PaymentResult.Failure).reason)

        val okQris = qris.process(PaymentRequest(PaymentMethod.QRIS_STATIC, 25_000L, 25_000L, configuredSettings))
        assertTrue(okQris is PaymentResult.Success)
    }

    @Test
    fun strategyContract_supportsNewPaymentMethodWithoutChangingCaller() = runTest {
        val dynamicStub = object : PaymentProcessor {
            override val method: PaymentMethod = PaymentMethod.QRIS_DYNAMIC
            override fun validateAvailability(settings: StoreSettings): PaymentFailureReason? = null
            override suspend fun process(request: PaymentRequest): PaymentResult = PaymentResult.Success(
                method = PaymentMethod.QRIS_DYNAMIC,
                amountDue = request.amountDue,
                amountPaid = request.amountDue,
                changeAmount = 0L,
                externalRef = "QR-DYN-001",
                metadataJson = """{"provider":"stub"}""",
            )
        }
        val registry: Map<PaymentMethod, PaymentProcessor> = mapOf(
            PaymentMethod.CASH to CashPaymentProcessor(),
            PaymentMethod.QRIS_DYNAMIC to dynamicStub,
        )
        val result = registry.getValue(PaymentMethod.QRIS_DYNAMIC)
            .process(PaymentRequest(PaymentMethod.QRIS_DYNAMIC, 30_000L, 30_000L, configuredSettings))
        val success = result as PaymentResult.Success
        assertEquals("QR-DYN-001", success.externalRef)
    }
}
