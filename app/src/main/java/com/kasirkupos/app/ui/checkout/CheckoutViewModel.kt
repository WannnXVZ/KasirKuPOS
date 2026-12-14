package com.kasirkupos.app.ui.checkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasirkupos.app.data.repository.OrderRepository
import com.kasirkupos.app.data.repository.StoreSettingsRepository
import com.kasirkupos.app.domain.model.OrderRecord
import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.domain.model.StoreSettings
import com.kasirkupos.app.domain.model.ThemeMode
import com.kasirkupos.app.domain.session.CartState
import com.kasirkupos.app.domain.session.CartStateHolder
import com.kasirkupos.app.domain.session.SessionStateHolder
import com.kasirkupos.app.domain.usecase.CheckoutOutcome
import com.kasirkupos.app.domain.usecase.CheckoutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CheckoutUiState(
    val cart: CartState = CartState(),
    val storeSettings: StoreSettings = StoreSettings(
        storeName = "",
        storeAddress = "",
        qrisImagePath = null,
        bankName = "",
        bankAccountNumber = "",
        bankAccountHolder = "",
        themeMode = ThemeMode.LIGHT,
        updatedAt = 0L,
    ),
    val isOwner: Boolean = false,
    val selectedMethod: PaymentMethod = PaymentMethod.CASH,
    val cashInputDigits: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val showQrisFullScreen: Boolean = false,
) {
    val cashAmountPaid: Long get() = cashInputDigits.toLongOrNull() ?: 0L
    val cashChange: Long get() = (cashAmountPaid - cart.totalAmount).coerceAtLeast(0L)
    val isCashSufficient: Boolean get() = cashAmountPaid >= cart.totalAmount && cart.totalAmount > 0L
}

@HiltViewModel
class CheckoutViewModel @Inject constructor(
    cartStateHolder: CartStateHolder,
    storeSettingsRepository: StoreSettingsRepository,
    sessionStateHolder: SessionStateHolder,
    private val checkoutUseCase: CheckoutUseCase,
    private val orderRepository: OrderRepository,
) : ViewModel() {
    private val localState = MutableStateFlow(LocalCheckoutState())

    val uiState: StateFlow<CheckoutUiState> = combine(
        cartStateHolder.state,
        storeSettingsRepository.observeSettings(),
        sessionStateHolder.state,
        localState,
    ) { cart, settings, session, local ->
        CheckoutUiState(
            cart = cart,
            storeSettings = settings,
            isOwner = session.isOwner,
            selectedMethod = local.selectedMethod,
            cashInputDigits = local.cashInputDigits,
            isSubmitting = local.isSubmitting,
            errorMessage = local.errorMessage,
            showQrisFullScreen = local.showQrisFullScreen,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CheckoutUiState(),
    )

    private val _completedOrder = MutableStateFlow<OrderRecord?>(null)
    val completedOrder: StateFlow<OrderRecord?> = _completedOrder.asStateFlow()

    private val _orderNotFound = MutableStateFlow(false)
    val orderNotFound: StateFlow<Boolean> = _orderNotFound.asStateFlow()

    fun selectMethod(method: PaymentMethod) {
        localState.update { it.copy(selectedMethod = method, errorMessage = null) }
    }

    fun appendCashDigit(digits: String) {
        localState.update { current ->
            val next = (current.cashInputDigits + digits).trimStart('0').ifEmpty { "0" }
            if (next.length > 10) current else current.copy(cashInputDigits = next, errorMessage = null)
        }
    }

    fun backspaceCash() {
        localState.update { it.copy(cashInputDigits = it.cashInputDigits.dropLast(1), errorMessage = null) }
    }

    fun setCashAmount(amount: Long) {
        localState.update { it.copy(cashInputDigits = amount.toString(), errorMessage = null) }
    }

    fun openQrisDialog() {
        localState.update { it.copy(showQrisFullScreen = true, errorMessage = null) }
    }

    fun closeQrisDialog() {
        localState.update { it.copy(showQrisFullScreen = false) }
    }

    fun confirmCheckout(onSuccess: (Long) -> Unit) {
        var shouldProceed = false
        localState.update { state ->
            if (state.isSubmitting) {
                state
            } else {
                shouldProceed = true
                state.copy(isSubmitting = true, errorMessage = null)
            }
        }
        if (!shouldProceed) return

        val current = uiState.value
        val amountPaid = when (current.selectedMethod) {
            PaymentMethod.CASH -> current.cashAmountPaid
            else -> current.cart.totalAmount
        }
        viewModelScope.launch {
            when (val result = checkoutUseCase(current.selectedMethod, amountPaid)) {
                is CheckoutOutcome.Success -> {
                    localState.update {
                        it.copy(isSubmitting = false, showQrisFullScreen = false, cashInputDigits = "")
                    }
                    onSuccess(result.orderId)
                }
                is CheckoutOutcome.Error -> {
                    localState.update {
                        it.copy(isSubmitting = false, showQrisFullScreen = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun loadCompletedOrder(orderId: Long) {
        viewModelScope.launch {
            _orderNotFound.value = false
            val loaded = orderRepository.getOrderById(orderId)
            _completedOrder.value = loaded
            _orderNotFound.value = loaded == null
        }
    }

    private data class LocalCheckoutState(
        val selectedMethod: PaymentMethod = PaymentMethod.CASH,
        val cashInputDigits: String = "",
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null,
        val showQrisFullScreen: Boolean = false,
    )
}
