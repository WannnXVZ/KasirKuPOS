package com.kasirkupos.app.domain.session

import com.kasirkupos.app.domain.model.CartItem
import com.kasirkupos.app.domain.model.OrderType
import com.kasirkupos.app.domain.model.Product
import com.kasirkupos.app.domain.model.SelectedVariant
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.model.VariantGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class SessionState(
    val currentUser: User? = null,
    val previousCashier: User? = null,
) {
    val isLoggedIn: Boolean get() = currentUser != null
    val isOwner: Boolean get() = currentUser?.role == UserRole.OWNER
}

@Singleton
class SessionStateHolder @Inject constructor() {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    fun login(user: User) {
        _state.value = SessionState(
            currentUser = user,
            previousCashier = if (user.role == UserRole.CASHIER) user else null,
        )
    }

    fun switchToOwner(owner: User) {
        _state.update { current ->
            val savedCashier = if (current.currentUser?.role == UserRole.CASHIER) {
                current.currentUser
            } else {
                current.previousCashier
            }
            SessionState(currentUser = owner, previousCashier = savedCashier)
        }
    }

    fun switchBackToCashier(cashier: User) {
        _state.value = SessionState(currentUser = cashier, previousCashier = cashier)
    }

    fun logout() {
        _state.value = SessionState()
    }
}

object CartCalculator {
    fun calculateUnitPrice(basePrice: Long, selectedVariants: List<SelectedVariant>): Long {
        return basePrice + selectedVariants.sumOf { it.additionalPrice }
    }

    fun calculateLineTotal(basePrice: Long, selectedVariants: List<SelectedVariant>, quantity: Int): Long {
        require(quantity >= 0) { "Kuantitas tidak boleh negatif." }
        return calculateUnitPrice(basePrice, selectedVariants) * quantity
    }

    fun calculateCartTotal(items: List<CartItem>): Long = items.sumOf { it.lineTotal }

    fun validateVariantSelection(
        groups: List<VariantGroup>,
        selectedByGroup: Map<Long, Set<Long>>,
    ): String? {
        for (group in groups) {
            val selectedIds = selectedByGroup[group.id].orEmpty()
            if (group.isRequired && selectedIds.isEmpty()) {
                return "Pilih ${group.name} terlebih dahulu."
            }
            if (!group.isMultiSelect && selectedIds.size > 1) {
                return "Grup ${group.name} hanya boleh memilih satu opsi."
            }
        }
        return null
    }

    fun buildLineId(productId: Long, selectedVariants: List<SelectedVariant>, note: String): String {
        val variantKey = selectedVariants.map { it.optionId }.sorted().joinToString(",")
        return "$productId|$variantKey|${note.trim().lowercase()}"
    }
}

data class CartState(
    val orderType: OrderType = OrderType.DINE_IN,
    val customerName: String = "",
    val items: List<CartItem> = emptyList(),
) {
    val totalQuantity: Int get() = items.sumOf { it.quantity }
    val totalAmount: Long get() = CartCalculator.calculateCartTotal(items)
    val isEmpty: Boolean get() = items.isEmpty()
}

@Singleton
class CartStateHolder @Inject constructor() {
    private val _state = MutableStateFlow(CartState())
    val state: StateFlow<CartState> = _state.asStateFlow()

    fun setOrderType(type: OrderType) {
        _state.update { it.copy(orderType = type) }
    }

    fun setCustomerName(name: String) {
        _state.update { it.copy(customerName = name.take(60)) }
    }

    fun addItem(
        product: Product,
        selectedVariants: List<SelectedVariant>,
        note: String,
        quantity: Int,
    ) {
        if (!product.isAvailable || product.isArchived || quantity <= 0) return
        val trimmedNote = note.trim()
        val lineId = CartCalculator.buildLineId(product.id, selectedVariants, trimmedNote)
        _state.update { current ->
            val existingIdx = current.items.indexOfFirst { it.lineId == lineId }
            val updated = if (existingIdx >= 0) {
                current.items.mapIndexed { idx, item ->
                    if (idx == existingIdx) item.copy(quantity = item.quantity + quantity) else item
                }
            } else {
                current.items + CartItem(
                    lineId = lineId,
                    productId = product.id,
                    productName = product.name,
                    basePrice = product.basePrice,
                    selectedVariants = selectedVariants,
                    note = trimmedNote,
                    quantity = quantity,
                )
            }
            current.copy(items = updated)
        }
    }

    fun updateQuantity(lineId: String, delta: Int) {
        _state.update { current ->
            val updated = current.items.mapNotNull { item ->
                if (item.lineId != lineId) {
                    item
                } else {
                    val nextQty = item.quantity + delta
                    if (nextQty <= 0) null else item.copy(quantity = nextQty)
                }
            }
            current.copy(items = updated)
        }
    }

    fun removeItem(lineId: String) {
        _state.update { current -> current.copy(items = current.items.filterNot { it.lineId == lineId }) }
    }

    fun clear() {
        _state.value = CartState()
    }
}
