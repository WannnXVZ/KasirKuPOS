package com.kasirkupos.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kasirkupos.app.data.local.dao.CategoryDao
import com.kasirkupos.app.data.local.dao.OrderDao
import com.kasirkupos.app.data.local.dao.ProductDao
import com.kasirkupos.app.data.local.dao.ReportDao
import com.kasirkupos.app.data.local.dao.StoreSettingsDao
import com.kasirkupos.app.data.local.dao.UserDao
import com.kasirkupos.app.data.local.entity.CategoryEntity
import com.kasirkupos.app.data.local.entity.OrderEntity
import com.kasirkupos.app.data.local.entity.OrderItemEntity
import com.kasirkupos.app.data.local.entity.OrderItemVariantEntity
import com.kasirkupos.app.data.local.entity.PaymentEntity
import com.kasirkupos.app.data.local.entity.ProductEntity
import com.kasirkupos.app.data.local.entity.StoreSettingsEntity
import com.kasirkupos.app.data.local.entity.UserEntity
import com.kasirkupos.app.data.local.entity.VariantGroupEntity
import com.kasirkupos.app.data.local.entity.VariantOptionEntity

@Database(
    entities = [
        UserEntity::class,
        StoreSettingsEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        VariantGroupEntity::class,
        VariantOptionEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        OrderItemVariantEntity::class,
        PaymentEntity::class,
    ],
    version = PosDatabase.CURRENT_VERSION,
    exportSchema = true,
)
abstract class PosDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun storeSettingsDao(): StoreSettingsDao
    abstract fun categoryDao(): CategoryDao
    abstract fun productDao(): ProductDao
    abstract fun orderDao(): OrderDao
    abstract fun reportDao(): ReportDao

    companion object {
        const val DB_NAME = "pos.db"
        const val CURRENT_VERSION = 2

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN customer_name TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
