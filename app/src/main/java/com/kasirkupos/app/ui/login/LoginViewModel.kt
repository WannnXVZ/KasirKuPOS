package com.kasirkupos.app.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasirkupos.app.data.repository.UserRepository
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.usecase.AuthResult
import com.kasirkupos.app.domain.usecase.PinAuthUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val isLoading: Boolean = true,
    val users: List<User> = emptyList(),
    val selectedUserId: Long? = null,
    val pinInput: String = "",
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
) {
    val selectedUser: User? get() = users.firstOrNull { it.id == selectedUserId } ?: users.firstOrNull()
    val hasDefaultPinUsers: Boolean get() = users.any { it.isDefaultPin }
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val pinAuthUseCase: PinAuthUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userRepository.observeActiveUsers().collect { activeUsers ->
                _uiState.update { current ->
                    val defaultSelection = current.selectedUserId
                        ?.takeIf { id -> activeUsers.any { it.id == id } }
                        ?: activeUsers.firstOrNull()?.id
                    current.copy(
                        isLoading = false,
                        users = activeUsers,
                        selectedUserId = defaultSelection,
                    )
                }
            }
        }
    }

    fun selectUser(userId: Long) {
        _uiState.update { it.copy(selectedUserId = userId, pinInput = "", errorMessage = null) }
    }

    fun appendDigit(digit: String) {
        _uiState.update { current ->
            if (current.pinInput.length >= 4) current
            else current.copy(pinInput = current.pinInput + digit, errorMessage = null)
        }
    }

    fun backspace() {
        _uiState.update { current ->
            current.copy(pinInput = current.pinInput.dropLast(1), errorMessage = null)
        }
    }

    fun clearPin() {
        _uiState.update { it.copy(pinInput = "", errorMessage = null) }
    }

    fun submitLogin(onSuccess: () -> Unit) {
        val current = _uiState.value
        val targetUser = current.selectedUser ?: return
        if (current.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val result = pinAuthUseCase.login(targetUser.id, current.pinInput)) {
                is AuthResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, pinInput = "") }
                    onSuccess()
                }
                is AuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            pinInput = "",
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }
}
