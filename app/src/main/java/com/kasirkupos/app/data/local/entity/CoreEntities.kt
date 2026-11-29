package com.kasirkupos.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val role: String,
    @ColumnInfo(name = "pin_hash")
    val pinHash: String,
    @ColumnInfo(name = "is_default_pin")
    val isDefaultPin: Boolean = false,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

@Entity(tableName = "store_settings")
data class StoreSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    @ColumnInfo(name = "store_name")
    val storeName: String,
    @ColumnInfo(name = "store_address")
    val storeAddress: String,
    @ColumnInfo(name = "qris_image_path")
    val qrisImagePath: String? = null,
    @ColumnInfo(name = "bank_name")
    val bankName: String = "",
    @ColumnInfo(name = "bank_account_number")
    val bankAccountNumber: String = "",
    @ColumnInfo(name = "bank_account_holder")
    val bankAccountHolder: String = "",
    @ColumnInfo(name = "theme_mode")
    val themeMode: String = "LIGHT",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
