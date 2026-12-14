package com.kasirkupos.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasirkupos.app.BuildConfig
import com.kasirkupos.app.core.storage.LocalImageStorage
import com.kasirkupos.app.core.storage.ZipBackupManager
import com.kasirkupos.app.data.local.PosDatabase
import com.kasirkupos.app.data.repository.StoreSettingsRepository
import com.kasirkupos.app.data.repository.UserRepository
import com.kasirkupos.app.domain.model.StoreSettings
import com.kasirkupos.app.domain.model.ThemeMode
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.session.CartStateHolder
import com.kasirkupos.app.domain.session.SessionStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val isLoading: Boolean = true,
    val settings: StoreSettings = StoreSettings(
        storeName = "",
        storeAddress = "",
        qrisImagePath = null,
        bankName = "",
        bankAccountNumber = "",
        bankAccountHolder = "",
        themeMode = ThemeMode.LIGHT,
        updatedAt = 0L,
    ),
    val users: List<User> = emptyList(),
    val isBusyBackupRestore: Boolean = false,
    val busyMessage: String? = null,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val dbVersion: Int = PosDatabase.CURRENT_VERSION,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val storeSettingsRepository: StoreSettingsRepository,
    private val userRepository: UserRepository,
    private val imageStorage: LocalImageStorage,
    private val zipBackupManager: ZipBackupManager,
    private val sessionStateHolder: SessionStateHolder,
    private val cartStateHolder: CartStateHolder,
) : ViewModel() {
    private val busyState = MutableStateFlow<Pair<Boolean, String?>>(false to null)

    val uiState: StateFlow<SettingsUiState> = combine(
        storeSettingsRepository.observeSettings(),
        userRepository.observeAllUsers(),
        busyState,
    ) { settings, users, busy ->
        SettingsUiState(
            isLoading = false,
            settings = settings,
            users = users,
            isBusyBackupRestore = busy.first,
            busyMessage = busy.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    private fun ensureOwner(onDenied: (String) -> Unit): Boolean {
        if (sessionStateHolder.state.value.currentUser?.role == UserRole.OWNER) return true
        onDenied("Akses ditolak. Fitur ini hanya untuk Owner.")
        return false
    }

    fun saveStoreProfileAndBank(
        storeName: String,
        storeAddress: String,
        bankName: String,
        bankAccountNumber: String,
        bankAccountHolder: String,
        onMessage: (String) -> Unit,
    ) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            runCatching {
                val current = storeSettingsRepository.getSettings()
                storeSettingsRepository.saveSettings(
                    current.copy(
                        storeName = storeName,
                        storeAddress = storeAddress,
                        bankName = bankName,
                        bankAccountNumber = bankAccountNumber,
                        bankAccountHolder = bankAccountHolder,
                    ),
                )
            }
                .onSuccess { onMessage("Pengaturan gerai berhasil disimpan.") }
                .onFailure { onMessage(it.message ?: "Gagal menyimpan pengaturan.") }
        }
    }

    fun uploadQrisImage(uri: Uri, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            imageStorage.importFromUri(uri)
                .onSuccess { relativePath ->
                    storeSettingsRepository.updateQrisImagePath(relativePath)
                    onMessage("Gambar QRIS statis berhasil diperbarui.")
                }
                .onFailure { onMessage(it.message ?: "Gagal menyimpan gambar QRIS.") }
        }
    }

    fun updateThemeMode(mode: ThemeMode, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            storeSettingsRepository.updateThemeMode(mode)
            onMessage("Tema aplikasi diperbarui.")
        }
    }

    fun addCashier(name: String, pin: String, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            runCatching { userRepository.addCashier(name, pin) }
                .onSuccess { onMessage("Kasir baru berhasil ditambahkan.") }
                .onFailure { onMessage(it.message ?: "Gagal menambahkan kasir.") }
        }
    }

    fun changeUserPin(userId: Long, newPin: String, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            runCatching { userRepository.changePin(userId, newPin) }
                .onSuccess { onMessage("PIN berhasil diperbarui.") }
                .onFailure { onMessage(it.message ?: "Gagal memperbarui PIN.") }
        }
    }

    fun toggleUserActive(user: User, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            val next = !user.isActive
            runCatching { userRepository.setUserActive(user.id, next) }
                .onSuccess { onMessage("${user.name} ${if (next) "diaktifkan" else "dinonaktifkan"}.") }
                .onFailure { onMessage(it.message ?: "Gagal mengubah status akun.") }
        }
    }

    fun createBackup(uri: Uri, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            busyState.value = true to "Membuat arsip backup ZIP..."
            zipBackupManager.backupToUri(uri)
                .onSuccess { onMessage("Backup berhasil disimpan.") }
                .onFailure { onMessage(it.message ?: "Gagal membuat backup.") }
            busyState.value = false to null
        }
    }

    fun restoreBackup(uri: Uri, onRestoreCompleted: () -> Unit, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            busyState.value = true to "Memeriksa arsip dan memulihkan data..."
            zipBackupManager.restoreFromUri(uri)
                .onSuccess {
                    cartStateHolder.clear()
                    sessionStateHolder.logout()
                    onMessage("Restore berhasil. Silakan masuk kembali.")
                    onRestoreCompleted()
                }
                .onFailure { onMessage(it.message ?: "Restore gagal. Data lokal tetap utuh.") }
            busyState.value = false to null
        }
    }
}
