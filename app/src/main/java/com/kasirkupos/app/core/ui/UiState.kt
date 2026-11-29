package com.kasirkupos.app.core.ui

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Empty(val message: String, val ctaLabel: String? = null) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
