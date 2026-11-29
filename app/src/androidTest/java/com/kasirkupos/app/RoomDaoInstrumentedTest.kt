package com.kasirkupos.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kasirkupos.app.data.local.PosDatabase
import com.kasirkupos.app.data.local.PosDatabaseCallback
import com.kasirkupos.app.data.local.dao.OrderItemInsertPayload
import com.kasirkupos.app.data.local.entity.CategoryEntity
import com.kasirkupos.app.data.local.entity.OrderEntity
import com.kasirkupos.app.data.local.entity.OrderItemEntity
import com.kasirkupos.app.data.local.entity.OrderItemVariantEntity
import com.kasirkupos.app.data.local.entity.PaymentEntity
import com.kasirkupos.app.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomDaoInstrumentedTest {
    private lateinit var db: PosDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .addCallback(PosDatabaseCallback())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun deleteCategory_setsProductCategoryIdNullWithoutBreakingOrders() = runTest {
        val now = System.currentTimeMillis()
        val catId = db.categoryDao().insert(CategoryEntity(name = "Temp", createdAt = now, updatedAt = now))
        val prodId = db.productDao().insertProduct(
            ProductEntity(categoryId = catId, name = "Es Teh", basePrice = 8_000L, createdAt = now, updatedAt = now),
        )
        db.categoryDao().deleteById(catId)
        val loaded = db.productDao().getProductWithDetails(prodId)
        assertNull(loaded?.product?.categoryId)
        assertEquals("Es Teh", loaded?.product?.name)
    }

    @Test
    fun voidOrder_isExcludedFromReportKpiAndSnapshotsRemainImmutable() = runTest {
        val owner = db.userDao().getActiveOwner()!!
        val now = System.currentTimeMillis()
        val prodId = db.productDao().insertProduct(
            ProductEntity(categoryId = null, name = "Kopi Uji", basePrice = 20_000L, createdAt = now, updatedAt = now),
        )
        val (orderId, _) = db.orderDao().insertOrderAtomically(
            orderTemplate = OrderEntity(
                orderNumber = "",
                orderType = "DINE_IN",
                status = "COMPLETED",
                subtotal = 25_000L,
                totalAmount = 25_000L,
                cashierId = owner.id,
                cashierNameSnapshot = owner.name,
                createdAt = now,
            ),
            items = listOf(
                OrderItemInsertPayload(
                    item = OrderItemEntity(
                        orderId = 0,
                        productId = prodId,
                        productNameSnapshot = "Kopi Uji",
                        basePriceSnapshot = 20_000L,
                        unitPriceSnapshot = 25_000L,
                        quantity = 1,
                        lineTotal = 25_000L,
                        note = "",
                    ),
                    variants = listOf(
                        OrderItemVariantEntity(
                            orderItemId = 0,
                            groupNameSnapshot = "Ukuran",
                            optionNameSnapshot = "Large",
                            additionalPriceSnapshot = 5_000L,
                        ),
                    ),
                ),
            ),
            paymentTemplate = PaymentEntity(
                orderId = 0,
                method = "CASH",
                amountDue = 25_000L,
                amountPaid = 30_000L,
                changeAmount = 5_000L,
                paidAt = now,
            ),
        )

        // Mutate product name & price -> order snapshot must stay unchanged (AC-D4)
        db.productDao().updateProduct(
            db.productDao().getProductWithDetails(prodId)!!.product.copy(
                name = "Kopi Berubah",
                basePrice = 99_000L,
            ),
        )
        val snapshot = db.orderDao().getOrderWithDetails(orderId)!!
        assertEquals("Kopi Uji", snapshot.items.first().item.productNameSnapshot)
        assertEquals(25_000L, snapshot.items.first().item.lineTotal)

        val beforeVoid = db.reportDao().observeKpi(0L, now + 1000L).first()
        db.orderDao().markOrderVoid(orderId, "Salah input", owner.id, now + 10L)
        val afterVoid = db.reportDao().observeKpi(0L, now + 1000L).first()
        assertEquals(beforeVoid.totalRevenue - 25_000L, afterVoid.totalRevenue)
        assertEquals(beforeVoid.transactionCount - 1, afterVoid.transactionCount)
        assertTrue(afterVoid.transactionCount >= 0)
    }

    @Test
    fun observeOrdersByCashier_returnsOnlyOrdersOwnedByThatCashier() = runTest {
        val users = db.userDao().observeAllUsers().first()
        val owner = users.first { it.role == "OWNER" }
        val cashier = users.first { it.role == "CASHIER" }

        val cashierOrders = db.orderDao().observeOrdersByCashierWithDetails(cashier.id).first()
        val ownerOrders = db.orderDao().observeOrdersByCashierWithDetails(owner.id).first()

        assertTrue(cashierOrders.isNotEmpty())
        assertTrue(ownerOrders.isNotEmpty())
        assertTrue(cashierOrders.all { it.order.cashierId == cashier.id })
        assertTrue(ownerOrders.all { it.order.cashierId == owner.id })

        val now = System.currentTimeMillis() + 60_000L
        val allKpi = db.reportDao().observeKpi(0L, now, null).first()
        val cashierKpi = db.reportDao().observeKpi(0L, now, cashier.id).first()
        val ownerKpi = db.reportDao().observeKpi(0L, now, owner.id).first()
        assertEquals(allKpi.totalRevenue, cashierKpi.totalRevenue + ownerKpi.totalRevenue)
        assertEquals(allKpi.transactionCount, cashierKpi.transactionCount + ownerKpi.transactionCount)
    }
}
