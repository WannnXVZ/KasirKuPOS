package com.kasirkupos.app

import com.kasirkupos.app.domain.model.Product
import com.kasirkupos.app.domain.model.SelectedVariant
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.model.VariantGroup
import com.kasirkupos.app.domain.model.VariantOption
import com.kasirkupos.app.domain.session.CartCalculator
import com.kasirkupos.app.domain.session.CartStateHolder
import com.kasirkupos.app.domain.session.SessionStateHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CartCalculatorUnitTest {
    @Test
    fun calculateLineTotal_matchesAcC2Formula() {
        val variants = listOf(
            SelectedVariant(1, "Ukuran", 10, "Large", 3_000L),
            SelectedVariant(2, "Topping", 20, "Boba", 2_000L),
        )
        assertEquals(25_000L, CartCalculator.calculateUnitPrice(20_000L, variants))
        assertEquals(50_000L, CartCalculator.calculateLineTotal(20_000L, variants, 2))
    }

    @Test
    fun validateVariantSelection_enforcesRequiredAndSingleSelect() {
        val groups = listOf(
            VariantGroup(
                id = 1,
                productId = 1,
                name = "Ukuran",
                isRequired = true,
                isMultiSelect = false,
                sortOrder = 0,
                options = listOf(
                    VariantOption(10, 1, "Regular", 0, 0),
                    VariantOption(11, 1, "Large", 4_000, 1),
                ),
            ),
        )
        assertNotNull(CartCalculator.validateVariantSelection(groups, emptyMap()))
        assertNotNull(CartCalculator.validateVariantSelection(groups, mapOf(1L to setOf(10L, 11L))))
        assertNull(CartCalculator.validateVariantSelection(groups, mapOf(1L to setOf(11L))))
    }

    @Test
    fun quickRoleSwitch_preservesActiveCartItems() {
        val session = SessionStateHolder()
        val cart = CartStateHolder()
        val cashier = User(2, "Kasir Raka", UserRole.CASHIER, isDefaultPin = true, isActive = true)
        val owner = User(1, "Owner Gerai", UserRole.OWNER, isDefaultPin = true, isActive = true)
        val product = Product(1, 1, "Kopi", "Kopi Susu", 18_000L, null, isAvailable = true, isArchived = false, emptyList())

        session.login(cashier)
        cart.addItem(product, emptyList(), "Es sedikit", 2)
        assertEquals(36_000L, cart.state.value.totalAmount)

        session.switchToOwner(owner)
        assertEquals(UserRole.OWNER, session.state.value.currentUser?.role)
        assertEquals(36_000L, cart.state.value.totalAmount)

        session.switchBackToCashier(cashier)
        assertEquals(UserRole.CASHIER, session.state.value.currentUser?.role)
        assertEquals(2, cart.state.value.totalQuantity)
    }

    @Test
    fun outOfStockProduct_isBlockedUntilMarkedAvailable() {
        val cart = CartStateHolder()
        val unavailable = Product(1, 1, "Snack", "Kentang Goreng", 17_000L, null, isAvailable = false, isArchived = false, emptyList())

        cart.addItem(unavailable, emptyList(), "", 1)
        assertEquals(0, cart.state.value.totalQuantity)

        cart.addItem(unavailable.copy(isAvailable = true), emptyList(), "", 1)
        assertEquals(1, cart.state.value.totalQuantity)
        assertEquals(17_000L, cart.state.value.totalAmount)
    }

    @Test
    fun ownerHistoryFilter_separatesOrdersBySelectedCashier() {
        val orderCashierA = com.kasirkupos.app.domain.model.OrderRecord(
            id = 1,
            orderNumber = "KSR-20261129-0001",
            orderType = com.kasirkupos.app.domain.model.OrderType.DINE_IN,
            status = com.kasirkupos.app.domain.model.OrderStatus.COMPLETED,
            subtotal = 20_000L,
            totalAmount = 20_000L,
            cashierId = 2L,
            cashierName = "Kasir Raka",
            voidReason = null,
            voidedById = null,
            voidedAt = null,
            createdAt = 1_000L,
            items = emptyList(),
            payment = null,
        )
        val orderCashierB = orderCashierA.copy(
            id = 2,
            orderNumber = "KSR-20261129-0002",
            cashierId = 3L,
            cashierName = "Kasir Budi",
            customerName = "Sari",
        )
        val ownerState = com.kasirkupos.app.ui.history.HistoryUiState(
            isLoading = false,
            isOwner = true,
            orders = listOf(orderCashierA, orderCashierB),
            cashierFilterId = 3L,
        )
        assertEquals(1, ownerState.filteredOrders.size)
        assertEquals("Kasir Budi", ownerState.filteredOrders.first().cashierName)

        val searchByBuyer = com.kasirkupos.app.ui.history.HistoryUiState(
            isLoading = false,
            isOwner = true,
            orders = listOf(orderCashierA, orderCashierB),
            searchQuery = "sari",
        )
        assertEquals(1, searchByBuyer.filteredOrders.size)
        assertEquals("Sari", searchByBuyer.filteredOrders.first().customerName)
    }
}
