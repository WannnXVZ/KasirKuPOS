package com.kasirkupos.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.kasirkupos.app.data.local.entity.StoreSettingsEntity
import com.kasirkupos.app.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY CASE WHEN role = 'OWNER' THEN 0 ELSE 1 END, id ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE is_active = 1 ORDER BY CASE WHEN role = 'OWNER' THEN 0 ELSE 1 END, id ASC")
    fun observeActiveUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getById(userId: Long): UserEntity?

    @Query("SELECT * FROM users WHERE role = 'OWNER' AND is_active = 1 LIMIT 1")
    suspend fun getActiveOwner(): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Update
    suspend fun update(user: UserEntity)

    @Query("UPDATE users SET pin_hash = :pinHash, is_default_pin = 0, updated_at = :updatedAt WHERE id = :userId")
    suspend fun updatePin(userId: Long, pinHash: String, updatedAt: Long)

    @Query("UPDATE users SET is_active = :isActive, updated_at = :updatedAt WHERE id = :userId")
    suspend fun updateActiveStatus(userId: Long, isActive: Boolean, updatedAt: Long)
}

@Dao
interface StoreSettingsDao {
    @Query("SELECT * FROM store_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<StoreSettingsEntity?>

    @Query("SELECT * FROM store_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): StoreSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: StoreSettingsEntity)

    @Query("UPDATE store_settings SET theme_mode = :themeMode, updated_at = :updatedAt WHERE id = 1")
    suspend fun updateThemeMode(themeMode: String, updatedAt: Long)

    @Query("UPDATE store_settings SET qris_image_path = :relativePath, updated_at = :updatedAt WHERE id = 1")
    suspend fun updateQrisImagePath(relativePath: String?, updatedAt: Long)
}
