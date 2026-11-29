package com.kasirkupos.app.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kasirkupos.app.core.format.OrderNumberGenerator
import com.kasirkupos.app.core.security.PinHasher
import java.time.LocalDate
import java.time.ZoneId

class PosDatabaseCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seedInitialData(db)
    }

    companion object {
        const val DEFAULT_OWNER_PIN = "1234"
        const val DEFAULT_CASHIER_PIN = "0000"

        fun seedInitialData(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            val today = LocalDate.now(ZoneId.systemDefault())
            val ownerPinHash = PinHasher.hash(DEFAULT_OWNER_PIN)
            val cashierPinHash = PinHasher.hash(DEFAULT_CASHIER_PIN)

            db.beginTransaction()
            try {
                val ownerId = db.insert(
                    "users",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("name", "Owner")
                        put("role", "OWNER")
                        put("pin_hash", ownerPinHash)
                        put("is_default_pin", 1)
                        put("is_active", 1)
                        put("created_at", now)
                        put("updated_at", now)
                    },
                )
                val cashierId = db.insert(
                    "users",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("name", "Kasir 1")
                        put("role", "CASHIER")
                        put("pin_hash", cashierPinHash)
                        put("is_default_pin", 1)
                        put("is_active", 1)
                        put("created_at", now)
                        put("updated_at", now)
                    },
                )

                db.insert(
                    "store_settings",
                    SQLiteDatabase.CONFLICT_REPLACE,
                    ContentValues().apply {
                        put("id", 1)
                        put("store_name", "Kedai Kopi KasirKu")
                        put("store_address", "Jl. Merdeka No. 18")
                        putNull("qris_image_path")
                        put("bank_name", "BCA")
                        put("bank_account_number", "1234567890")
                        put("bank_account_holder", "Kedai Kopi KasirKu")
                        put("theme_mode", "LIGHT")
                        put("updated_at", now)
                    },
                )

                fun insertCategory(name: String, sort: Int): Long = db.insert(
                    "categories",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("name", name)
                        put("sort_order", sort)
                        put("created_at", now)
                        put("updated_at", now)
                    },
                )

                val catKopi = insertCategory("Kopi", 0)
                val catNonKopi = insertCategory("Non-Kopi", 1)
                val catSnack = insertCategory("Makanan Ringan", 2)
                val catBerat = insertCategory("Makanan Berat", 3)

                fun insertProduct(catId: Long, name: String, price: Long, available: Boolean = true): Long =
                    db.insert(
                        "products",
                        SQLiteDatabase.CONFLICT_ABORT,
                        ContentValues().apply {
                            put("category_id", catId)
                            put("name", name)
                            put("base_price", price)
                            val seedPath = com.kasirkupos.app.core.storage.LocalImageStorage.SEED_MENU_IMAGES[name]
                            if (seedPath != null) put("image_path", seedPath) else putNull("image_path")
                            put("is_available", if (available) 1 else 0)
                            put("is_archived", 0)
                            put("created_at", now)
                            put("updated_at", now)
                        },
                    )

                fun addVariantGroup(
                    productId: Long,
                    name: String,
                    required: Boolean,
                    multi: Boolean,
                    sort: Int,
                    options: List<Pair<String, Long>>,
                ) {
                    val gid = db.insert(
                        "variant_groups",
                        SQLiteDatabase.CONFLICT_ABORT,
                        ContentValues().apply {
                            put("product_id", productId)
                            put("name", name)
                            put("is_required", if (required) 1 else 0)
                            put("is_multi_select", if (multi) 1 else 0)
                            put("sort_order", sort)
                        },
                    )
                    options.forEachIndexed { idx, (optName, addPrice) ->
                        db.insert(
                            "variant_options",
                            SQLiteDatabase.CONFLICT_ABORT,
                            ContentValues().apply {
                                put("group_id", gid)
                                put("name", optName)
                                put("additional_price", addPrice)
                                put("sort_order", idx)
                            },
                        )
                    }
                }

                val pKopiAren = insertProduct(catKopi, "Kopi Susu Aren", 18_000L)
                addVariantGroup(
                    pKopiAren, "Ukuran", required = true, multi = false, sort = 0,
                    options = listOf("Regular" to 0L, "Large" to 4_000L),
                )
                addVariantGroup(
                    pKopiAren, "Level Gula", required = true, multi = false, sort = 1,
                    options = listOf("Normal" to 0L, "Less Sugar" to 0L, "No Sugar" to 0L),
                )
                addVariantGroup(
                    pKopiAren, "Topping", required = false, multi = true, sort = 2,
                    options = listOf("Extra Shot" to 5_000L, "Boba" to 4_000L, "Cream Cheese" to 5_000L),
                )

                val pAmericano = insertProduct(catKopi, "Americano", 15_000L)
                addVariantGroup(
                    pAmericano, "Sajian", required = true, multi = false, sort = 0,
                    options = listOf("Hot" to 0L, "Iced" to 2_000L),
                )

                val pCappuccino = insertProduct(catKopi, "Cappuccino", 20_000L)
                addVariantGroup(
                    pCappuccino, "Sajian", required = true, multi = false, sort = 0,
                    options = listOf("Hot" to 0L, "Iced" to 2_000L),
                )

                val pMatcha = insertProduct(catNonKopi, "Matcha Latte", 22_000L)
                addVariantGroup(
                    pMatcha, "Ukuran", required = true, multi = false, sort = 0,
                    options = listOf("Regular" to 0L, "Large" to 5_000L),
                )
                addVariantGroup(
                    pMatcha, "Topping", required = false, multi = true, sort = 1,
                    options = listOf("Boba" to 4_000L, "Jelly" to 3_000L),
                )

                insertProduct(catNonKopi, "Es Cokelat", 20_000L)
                insertProduct(catNonKopi, "Lemon Tea", 14_000L)

                val pRotiBakar = insertProduct(catSnack, "Roti Bakar Cokelat", 16_000L)
                addVariantGroup(
                    pRotiBakar, "Tambahan", required = false, multi = true, sort = 0,
                    options = listOf("Keju Parut" to 4_000L, "Susu Kental Manis" to 2_000L),
                )
                insertProduct(catSnack, "Kentang Goreng", 17_000L, available = false)

                val pNasiGoreng = insertProduct(catBerat, "Nasi Goreng Kampung", 25_000L)
                addVariantGroup(
                    pNasiGoreng, "Level Pedas", required = true, multi = false, sort = 0,
                    options = listOf("Tidak Pedas" to 0L, "Sedang" to 0L, "Pedas" to 0L),
                )
                insertProduct(catBerat, "Mie Goreng Spesial", 23_000L)

                // Seed 3 realistic COMPLETED transactions so History & Reports show real SQLite data immediately
                val prefix = OrderNumberGenerator.prefixFor(today)
                val order1Id = db.insert(
                    "orders",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_number", "${prefix}0001")
                        put("order_type", "DINE_IN")
                        put("status", "COMPLETED")
                        put("subtotal", 59_000L)
                        put("total_amount", 59_000L)
                        put("cashier_id", cashierId)
                        put("cashier_name_snapshot", "Kasir 1")
                        put("customer_name", "")
                        put("created_at", now - 7_200_000L)
                    },
                )
                val oi1 = db.insert(
                    "order_items",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order1Id)
                        put("product_id", pKopiAren)
                        put("product_name_snapshot", "Kopi Susu Aren")
                        put("base_price_snapshot", 18_000L)
                        put("unit_price_snapshot", 22_000L)
                        put("quantity", 2)
                        put("line_total", 44_000L)
                        put("note", "Es sedikit")
                    },
                )
                db.insert(
                    "order_item_variants",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_item_id", oi1)
                        put("group_name_snapshot", "Ukuran")
                        put("option_name_snapshot", "Large")
                        put("additional_price_snapshot", 4_000L)
                    },
                )
                db.insert(
                    "order_items",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order1Id)
                        put("product_id", pAmericano)
                        put("product_name_snapshot", "Americano")
                        put("base_price_snapshot", 15_000L)
                        put("unit_price_snapshot", 15_000L)
                        put("quantity", 1)
                        put("line_total", 15_000L)
                        put("note", "")
                    },
                )
                db.insert(
                    "payments",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order1Id)
                        put("method", "CASH")
                        put("amount_due", 59_000L)
                        put("amount_paid", 100_000L)
                        put("change_amount", 41_000L)
                        put("paid_at", now - 7_200_000L)
                    },
                )

                val order2Id = db.insert(
                    "orders",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_number", "${prefix}0002")
                        put("order_type", "TAKEAWAY")
                        put("status", "COMPLETED")
                        put("subtotal", 42_000L)
                        put("total_amount", 42_000L)
                        put("cashier_id", cashierId)
                        put("cashier_name_snapshot", "Kasir 1")
                        put("created_at", now - 3_600_000L)
                    },
                )
                val oi2 = db.insert(
                    "order_items",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order2Id)
                        put("product_id", pMatcha)
                        put("product_name_snapshot", "Matcha Latte")
                        put("base_price_snapshot", 22_000L)
                        put("unit_price_snapshot", 26_000L)
                        put("quantity", 1)
                        put("line_total", 26_000L)
                        put("note", "")
                    },
                )
                db.insert(
                    "order_item_variants",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_item_id", oi2)
                        put("group_name_snapshot", "Topping")
                        put("option_name_snapshot", "Boba")
                        put("additional_price_snapshot", 4_000L)
                    },
                )
                db.insert(
                    "order_items",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order2Id)
                        put("product_id", pRotiBakar)
                        put("product_name_snapshot", "Roti Bakar Cokelat")
                        put("base_price_snapshot", 16_000L)
                        put("unit_price_snapshot", 16_000L)
                        put("quantity", 1)
                        put("line_total", 16_000L)
                        put("note", "")
                    },
                )
                db.insert(
                    "payments",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order2Id)
                        put("method", "TRANSFER")
                        put("amount_due", 42_000L)
                        put("amount_paid", 42_000L)
                        put("change_amount", 0L)
                        put("paid_at", now - 3_600_000L)
                    },
                )

                val order3Id = db.insert(
                    "orders",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_number", "${prefix}0003")
                        put("order_type", "DINE_IN")
                        put("status", "COMPLETED")
                        put("subtotal", 25_000L)
                        put("total_amount", 25_000L)
                        put("cashier_id", ownerId)
                        put("cashier_name_snapshot", "Owner")
                        put("created_at", now - 1_800_000L)
                    },
                )
                db.insert(
                    "order_items",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order3Id)
                        put("product_id", pNasiGoreng)
                        put("product_name_snapshot", "Nasi Goreng Kampung")
                        put("base_price_snapshot", 25_000L)
                        put("unit_price_snapshot", 25_000L)
                        put("quantity", 1)
                        put("line_total", 25_000L)
                        put("note", "Tanpa acar")
                    },
                )
                db.insert(
                    "payments",
                    SQLiteDatabase.CONFLICT_ABORT,
                    ContentValues().apply {
                        put("order_id", order3Id)
                        put("method", "QRIS_STATIC")
                        put("amount_due", 25_000L)
                        put("amount_paid", 25_000L)
                        put("change_amount", 0L)
                        put("paid_at", now - 1_800_000L)
                    },
                )

                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }
}
