package com.kasirkupos.app.data.repository

import com.kasirkupos.app.core.security.PinHasher
import com.kasirkupos.app.data.local.PosDatabaseProvider
import com.kasirkupos.app.data.local.entity.StoreSettingsEntity
import com.kasirkupos.app.data.local.entity.UserEntity
import com.kasirkupos.app.domain.model.StoreSettings
import com.kasirkupos.app.domain.model.ThemeMode
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class UserRepository @Inject constructor(
    private val databaseProvider: PosDatabaseProvider,
) {
    fun observeAllUsers(): Flow<List<User>> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().userDao().observeAllUsers().map { list -> list.map { it.toDomain() } }
        }

    fun observeActiveUsers(): Flow<List<User>> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().userDao().observeActiveUsers().map { list -> list.map { it.toDomain() } }
        }

    suspend fun getEntityById(userId: Long): UserEntity? =
        databaseProvider.get().userDao().getById(userId)

    suspend fun getActiveOwnerEntity(): UserEntity? =
        databaseProvider.get().userDao().getActiveOwner()

    suspend fun addCashier(name: String, pin: String): Long {
        val now = System.currentTimeMillis()
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Nama kasir wajib diisi." }
        val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
        return databaseProvider.get().userDao().insert(
            UserEntity(
                name = trimmed,
                role = UserRole.CASHIER.name,
                pinHash = hash,
                isDefaultPin = false,
                isActive = true,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun changePin(userId: Long, newPin: String) {
        val hash = withContext(Dispatchers.Default) { PinHasher.hash(newPin) }
        databaseProvider.get().userDao().updatePin(userId, hash, System.currentTimeMillis())
    }

    suspend fun setUserActive(userId: Long, isActive: Boolean) {
        val target = databaseProvider.get().userDao().getById(userId) ?: return
        require(target.role != UserRole.OWNER.name || isActive) { "Akun Owner tidak dapat dinonaktifkan." }
        databaseProvider.get().userDao().updateActiveStatus(userId, isActive, System.currentTimeMillis())
    }

    private fun UserEntity.toDomain() = User(
        id = id,
        name = name,
        role = runCatching { UserRole.valueOf(role) }.getOrDefault(UserRole.CASHIER),
        isDefaultPin = isDefaultPin,
        isActive = isActive,
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class StoreSettingsRepository @Inject constructor(
    private val databaseProvider: PosDatabaseProvider,
) {
    fun observeSettings(): Flow<StoreSettings> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().storeSettingsDao().observeSettings().map { entity ->
                entity?.toDomain() ?: defaultSettings()
            }
        }

    suspend fun getSettings(): StoreSettings =
        databaseProvider.get().storeSettingsDao().getSettings()?.toDomain() ?: defaultSettings()

    suspend fun saveSettings(settings: StoreSettings) {
        databaseProvider.get().storeSettingsDao().upsert(
            StoreSettingsEntity(
                id = 1,
                storeName = settings.storeName.trim(),
                storeAddress = settings.storeAddress.trim(),
                qrisImagePath = settings.qrisImagePath,
                bankName = settings.bankName.trim(),
                bankAccountNumber = settings.bankAccountNumber.trim(),
                bankAccountHolder = settings.bankAccountHolder.trim(),
                themeMode = settings.themeMode.name,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        val existing = databaseProvider.get().storeSettingsDao().getSettings()
        if (existing == null) {
            saveSettings(defaultSettings().copy(themeMode = mode))
        } else {
            databaseProvider.get().storeSettingsDao().updateThemeMode(mode.name, System.currentTimeMillis())
        }
    }

    suspend fun updateQrisImagePath(relativePath: String?) {
        val existing = databaseProvider.get().storeSettingsDao().getSettings()
        if (existing == null) {
            saveSettings(defaultSettings().copy(qrisImagePath = relativePath))
        } else {
            databaseProvider.get().storeSettingsDao().updateQrisImagePath(relativePath, System.currentTimeMillis())
        }
    }

    private fun StoreSettingsEntity.toDomain() = StoreSettings(
        storeName = storeName,
        storeAddress = storeAddress,
        qrisImagePath = qrisImagePath,
        bankName = bankName,
        bankAccountNumber = bankAccountNumber,
        bankAccountHolder = bankAccountHolder,
        themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.LIGHT),
        updatedAt = updatedAt,
    )

    private fun defaultSettings() = StoreSettings(
        storeName = "KasirKuPOS",
        storeAddress = "",
        qrisImagePath = null,
        bankName = "",
        bankAccountNumber = "",
        bankAccountHolder = "",
        themeMode = ThemeMode.LIGHT,
        updatedAt = System.currentTimeMillis(),
    )
}
