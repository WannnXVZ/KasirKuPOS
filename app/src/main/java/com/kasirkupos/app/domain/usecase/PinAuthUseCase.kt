package com.kasirkupos.app.domain.usecase

import com.kasirkupos.app.core.security.PinHasher
import com.kasirkupos.app.data.repository.UserRepository
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.session.CartStateHolder
import com.kasirkupos.app.domain.session.SessionStateHolder
import javax.inject.Inject

sealed interface AuthResult {
    data class Success(val user: User) : AuthResult
    data class Error(val message: String) : AuthResult
}

class PinAuthUseCase @Inject constructor(
    private val userRepository: UserRepository,
    private val sessionStateHolder: SessionStateHolder,
    private val cartStateHolder: CartStateHolder,
) {
    suspend fun login(userId: Long, pin: String): AuthResult {
        if (!PinHasher.isValidPinFormat(pin)) {
            return AuthResult.Error("PIN harus terdiri dari 4 digit angka.")
        }
        val entity = userRepository.getEntityById(userId)
            ?: return AuthResult.Error("Akun tidak ditemukan.")
        if (!entity.isActive) {
            return AuthResult.Error("Akun ini sedang dinonaktifkan oleh Owner.")
        }
        if (!PinHasher.verify(pin, entity.pinHash)) {
            return AuthResult.Error("PIN salah. Silakan coba lagi.")
        }
        val user = User(
            id = entity.id,
            name = entity.name,
            role = runCatching { UserRole.valueOf(entity.role) }.getOrDefault(UserRole.CASHIER),
            isDefaultPin = entity.isDefaultPin,
            isActive = entity.isActive,
        )
        // Fresh login starts with a clean cart so unfinished items never leak across cashiers
        if (sessionStateHolder.state.value.currentUser?.id != user.id) {
            cartStateHolder.clear()
        }
        sessionStateHolder.login(user)
        return AuthResult.Success(user)
    }

    suspend fun quickSwitchToOwner(ownerPin: String): AuthResult {
        if (!PinHasher.isValidPinFormat(ownerPin)) {
            return AuthResult.Error("PIN Owner harus terdiri dari 4 digit angka.")
        }
        val ownerEntity = userRepository.getActiveOwnerEntity()
            ?: return AuthResult.Error("Akun Owner aktif tidak ditemukan.")
        if (!PinHasher.verify(ownerPin, ownerEntity.pinHash)) {
            return AuthResult.Error("PIN Owner salah.")
        }
        val owner = User(
            id = ownerEntity.id,
            name = ownerEntity.name,
            role = UserRole.OWNER,
            isDefaultPin = ownerEntity.isDefaultPin,
            isActive = ownerEntity.isActive,
        )
        sessionStateHolder.switchToOwner(owner)
        return AuthResult.Success(owner)
    }

    suspend fun switchToCashier(cashierId: Long, pin: String): AuthResult {
        if (!PinHasher.isValidPinFormat(pin)) {
            return AuthResult.Error("PIN Kasir harus terdiri dari 4 digit angka.")
        }
        val entity = userRepository.getEntityById(cashierId)
            ?: return AuthResult.Error("Akun kasir tidak ditemukan.")
        if (!entity.isActive || entity.role != UserRole.CASHIER.name) {
            return AuthResult.Error("Akun kasir tidak aktif.")
        }
        if (!PinHasher.verify(pin, entity.pinHash)) {
            return AuthResult.Error("PIN Kasir salah.")
        }
        val cashier = User(
            id = entity.id,
            name = entity.name,
            role = UserRole.CASHIER,
            isDefaultPin = entity.isDefaultPin,
            isActive = entity.isActive,
        )
        sessionStateHolder.switchBackToCashier(cashier)
        return AuthResult.Success(cashier)
    }
}
