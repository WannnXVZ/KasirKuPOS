package com.kasirkupos.app.core.di

import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.domain.payment.CashPaymentProcessor
import com.kasirkupos.app.domain.payment.PaymentProcessor
import com.kasirkupos.app.domain.payment.QrisStaticPaymentProcessor
import com.kasirkupos.app.domain.payment.TransferPaymentProcessor
import dagger.Binds
import dagger.MapKey
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap

@MapKey
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class PaymentMethodKey(val value: PaymentMethod)

@Module
@InstallIn(SingletonComponent::class)
abstract class PaymentModule {
    @Binds
    @IntoMap
    @PaymentMethodKey(PaymentMethod.CASH)
    abstract fun bindCashPayment(impl: CashPaymentProcessor): PaymentProcessor

    @Binds
    @IntoMap
    @PaymentMethodKey(PaymentMethod.TRANSFER)
    abstract fun bindTransferPayment(impl: TransferPaymentProcessor): PaymentProcessor

    @Binds
    @IntoMap
    @PaymentMethodKey(PaymentMethod.QRIS_STATIC)
    abstract fun bindQrisStaticPayment(impl: QrisStaticPaymentProcessor): PaymentProcessor
}
