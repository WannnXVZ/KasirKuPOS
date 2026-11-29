package com.kasirkupos.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.format.ReportPeriodPreset
import com.kasirkupos.app.data.repository.OrderRepository
import com.kasirkupos.app.data.repository.StoreSettingsRepository
import com.kasirkupos.app.data.repository.UserRepository
import com.kasirkupos.app.domain.model.OrderRecord
import com.kasirkupos.app.domain.model.OrderStatus
import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.session.SessionStateHolder
import com.kasirkupos.app.domain.usecase.VoidOrderUseCase
import com.kasirkupos.app.domain.usecase.VoidOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class HistoryDateFilter(val label: String) {
    ALL("Semua Tanggal"),
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari"),
    THIS_MONTH("Bulan Ini"),
}

data class HistoryUiState(
    val isLoading: Boolean = true,
    val storeName: String = "",
    val isOwner: Boolean = false,
    val currentCashierName: String = "",
    val cashiers: List<User> = emptyList(),
    val orders: List<OrderRecord> = emptyList(),
    val searchQuery: String = "",
    val dateFilter: HistoryDateFilter = HistoryDateFilter.ALL,
    val statusFilter: OrderStatus? = null,
    val methodFilter: PaymentMethod? = null,
    val cashierFilterId: Long? = null,
    val selectedOrderId: Long? = null,
    val voidTargetOrder: OrderRecord? = null,
) {
    val filteredOrders: List<OrderRecord>
        get() {
            val range = when (dateFilter) {
                HistoryDateFilter.ALL -> null
                HistoryDateFilter.TODAY -> DateRangeHelper.presetDates(ReportPeriodPreset.TODAY)
                HistoryDateFilter.LAST_7_DAYS -> DateRangeHelper.presetDates(ReportPeriodPreset.LAST_7_DAYS)
                HistoryDateFilter.THIS_MONTH -> DateRangeHelper.presetDates(ReportPeriodPreset.THIS_MONTH)
            }?.let { (start, end) -> DateRangeHelper.toEpochRange(start, end) }

            return orders.filter { order ->
                val matchSearch = searchQuery.isBlank() ||
                    order.orderNumber.contains(searchQuery.trim(), ignoreCase = true) ||
                    order.cashierName.contains(searchQuery.trim(), ignoreCase = true) ||
                    order.customerName.contains(searchQuery.trim(), ignoreCase = true)
                val matchDate = range == null || order.createdAt in range.first..range.second
                val matchStatus = statusFilter == null || order.status == statusFilter
                val matchMethod = methodFilter == null || order.payment?.method == methodFilter
                val matchCashier = !isOwner || cashierFilterId == null || order.cashierId == cashierFilterId
                matchSearch && matchDate && matchStatus && matchMethod && matchCashier
            }
        }

    val selectedOrder: OrderRecord?
        get() = filteredOrders.firstOrNull { it.id == selectedOrderId } ?: filteredOrders.firstOrNull()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val orderRepository: OrderRepository,
    storeSettingsRepository: StoreSettingsRepository,
    userRepository: UserRepository,
    sessionStateHolder: SessionStateHolder,
    private val voidOrderUseCase: VoidOrderUseCase,
) : ViewModel() {
    private val localFilter = MutableStateFlow(LocalHistoryState())

    private val scopedOrdersFlow = sessionStateHolder.state.flatMapLatest { session ->
        val user = session.currentUser
        when {
            user == null -> flowOf(emptyList())
            user.role == UserRole.OWNER -> orderRepository.observeAllOrders()
            else -> orderRepository.observeOrdersForCashier(user.id)
        }
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        scopedOrdersFlow,
        storeSettingsRepository.observeSettings(),
        userRepository.observeAllUsers(),
        sessionStateHolder.state,
        localFilter,
    ) { orders, settings, users, session, local ->
        HistoryUiState(
            isLoading = false,
            storeName = settings.storeName,
            isOwner = session.isOwner,
            currentCashierName = session.currentUser?.name.orEmpty(),
            cashiers = users,
            orders = orders,
            searchQuery = local.searchQuery,
            dateFilter = local.dateFilter,
            statusFilter = local.statusFilter,
            methodFilter = local.methodFilter,
            cashierFilterId = if (session.isOwner) local.cashierFilterId else null,
            selectedOrderId = local.selectedOrderId,
            voidTargetOrder = local.voidTargetOrder,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(),
    )

    fun onSearchChange(q: String) = localFilter.update { it.copy(searchQuery = q) }
    fun onDateFilterChange(f: HistoryDateFilter) = localFilter.update { it.copy(dateFilter = f) }
    fun onStatusFilterChange(s: OrderStatus?) = localFilter.update { it.copy(statusFilter = s) }
    fun onMethodFilterChange(m: PaymentMethod?) = localFilter.update { it.copy(methodFilter = m) }
    fun onCashierFilterChange(cashierId: Long?) = localFilter.update { it.copy(cashierFilterId = cashierId) }
    fun onSelectOrder(orderId: Long) = localFilter.update { it.copy(selectedOrderId = orderId) }
    fun onClearFilters() = localFilter.update {
        it.copy(
            searchQuery = "",
            dateFilter = HistoryDateFilter.ALL,
            statusFilter = null,
            methodFilter = null,
            cashierFilterId = null,
        )
    }

    fun onRequestVoid(order: OrderRecord) = localFilter.update { it.copy(voidTargetOrder = order) }
    fun onDismissVoid() = localFilter.update { it.copy(voidTargetOrder = null) }

    fun onConfirmVoid(orderId: Long, reason: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            when (val outcome = voidOrderUseCase(orderId, reason)) {
                VoidOutcome.Success -> {
                    localFilter.update { it.copy(voidTargetOrder = null) }
                    onMessage("Transaksi berhasil dibatalkan (VOID).")
                }
                is VoidOutcome.Error -> onMessage(outcome.message)
            }
        }
    }

    private data class LocalHistoryState(
        val searchQuery: String = "",
        val dateFilter: HistoryDateFilter = HistoryDateFilter.ALL,
        val statusFilter: OrderStatus? = null,
        val methodFilter: PaymentMethod? = null,
        val cashierFilterId: Long? = null,
        val selectedOrderId: Long? = null,
        val voidTargetOrder: OrderRecord? = null,
    )
}
