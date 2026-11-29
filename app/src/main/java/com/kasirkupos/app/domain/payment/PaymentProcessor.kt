package com.kasirkupos.app.domain.payment

import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.domain.model.StoreSettings
import javax.inject.Inject

enum class PaymentFailureReason(val defaultMessage: String) {
    INSUFFICIENT_CASH("Uang diterima kurang dari total tagihan."),
    BANK_NOT_CONFIGURED("Informasi rekening bank belum diatur di Pengaturan Toko."),
    QRIS_NOT_CONFIGURED("Gambar QRIS statis belum diunggah di Pengaturan Toko."),
    EMPTY_CART("Keranjang belanja masih kosong."),
    UNSUPPORTED_METHOD("Metode pembayaran belum tersedia."),
}

data class PaymentRequest(
    val method: PaymentMethod,
    val amountDue: Long,
    val amountPaid: Long,
    val storeSettings: StoreSettings,
    val externalRef: String? = null,
    val metadataJson: String? = null,
)

sealed interface PaymentResult {
    data class Success(
        val method: PaymentMethod,
        val amountDue: Long,
        val amountPaid: Long,
        val changeAmount: Long,
        val externalRef: String? = null,
        val metadataJson: String? = null,
    ) : PaymentResult

    data class Failure(val reason: PaymentFailureReason) : PaymentResult
}

interface PaymentProcessor {
    val method: PaymentMethod
    fun validateAvailability(settings: StoreSettings): PaymentFailureReason?
    suspend fun process(request: PaymentRequest): PaymentResult
}

class CashPaymentProcessor @Inject constructor() : PaymentProcessor {
    override val method: PaymentMethod = PaymentMethod.CASH

    override fun validateAvailability(settings: StoreSettings): PaymentFailureReason? = null

    override suspend fun process(request: PaymentRequest): PaymentResult {
        if (request.amountDue <= 0L) {
            return PaymentResult.Failure(PaymentFailureReason.EMPTY_CART)
        }
        if (request.amountPaid < request.amountDue) {
            return PaymentResult.Failure(PaymentFailureReason.INSUFFICIENT_CASH)
        }
        return PaymentResult.Success(
            method = PaymentMethod.CASH,
            amountDue = request.amountDue,
            amountPaid = request.amountPaid,
            changeAmount = request.amountPaid - request.amountDue,
            externalRef = request.externalRef,
            metadataJson = request.metadataJson,
        )
    }
}

class TransferPaymentProcessor @Inject constructor() : PaymentProcessor {
    override val method: PaymentMethod = PaymentMethod.TRANSFER

    override fun validateAvailability(settings: StoreSettings): PaymentFailureReason? {
        return if (settings.isBankConfigured) null else PaymentFailureReason.BANK_NOT_CONFIGURED
    }

    override suspend fun process(request: PaymentRequest): PaymentResult {
        validateAvailability(request.storeSettings)?.let { return PaymentResult.Failure(it) }
        if (request.amountDue <= 0L) {
            return PaymentResult.Failure(PaymentFailureReason.EMPTY_CART)
        }
        return PaymentResult.Success(
            method = PaymentMethod.TRANSFER,
            amountDue = request.amountDue,
            amountPaid = request.amountDue,
            changeAmount = 0L,
            externalRef = request.externalRef,
            metadataJson = request.metadataJson,
        )
    }
}

class QrisStaticPaymentProcessor @Inject constructor() : PaymentProcessor {
    override val method: PaymentMethod = PaymentMethod.QRIS_STATIC

    override fun validateAvailability(settings: StoreSettings): PaymentFailureReason? {
        return if (settings.isQrisConfigured) null else PaymentFailureReason.QRIS_NOT_CONFIGURED
    }

    override suspend fun process(request: PaymentRequest): PaymentResult {
        validateAvailability(request.storeSettings)?.let { return PaymentResult.Failure(it) }
        if (request.amountDue <= 0L) {
            return PaymentResult.Failure(PaymentFailureReason.EMPTY_CART)
        }
        return PaymentResult.Success(
            method = PaymentMethod.QRIS_STATIC,
            amountDue = request.amountDue,
            amountPaid = request.amountDue,
            changeAmount = 0L,
            externalRef = request.externalRef,
            metadataJson = request.metadataJson,
        )
    }
}
