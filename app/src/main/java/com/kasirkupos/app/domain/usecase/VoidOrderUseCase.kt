package com.kasirkupos.app.domain.usecase

import com.kasirkupos.app.data.repository.OrderRepository
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.session.SessionStateHolder
import javax.inject.Inject

sealed interface VoidOutcome {
    data object Success : VoidOutcome
    data class Error(val message: String) : VoidOutcome
}

class VoidOrderUseCase @Inject constructor(
    private val orderRepository: OrderRepository,
    private val sessionStateHolder: SessionStateHolder,
) {
    suspend operator fun invoke(orderId: Long, reason: String): VoidOutcome {
        val currentUser = sessionStateHolder.state.value.currentUser
            ?: return VoidOutcome.Error("Sesi login tidak ditemukan.")
        if (currentUser.role != UserRole.OWNER) {
            return VoidOutcome.Error("Aksi Void hanya dapat dilakukan oleh Owner.")
        }
        val trimmedReason = reason.trim()
        if (trimmedReason.isEmpty()) {
            return VoidOutcome.Error("Alasan pembatalan wajib diisi.")
        }
        val updated = orderRepository.markOrderVoid(orderId, trimmedReason, currentUser.id)
        return if (updated) {
            VoidOutcome.Success
        } else {
            VoidOutcome.Error("Transaksi tidak ditemukan atau sudah dibatalkan.")
        }
    }
}
