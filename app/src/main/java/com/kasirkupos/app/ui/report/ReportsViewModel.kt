package com.kasirkupos.app.ui.report

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.format.ReportPeriodPreset
import com.kasirkupos.app.core.storage.PdfReportWriter
import com.kasirkupos.app.data.repository.ReportRepository
import com.kasirkupos.app.data.repository.StoreSettingsRepository
import com.kasirkupos.app.data.repository.UserRepository
import com.kasirkupos.app.domain.model.ReportSummary
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.session.SessionStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ReportsUiState(
    val isLoading: Boolean = true,
    val storeName: String = "",
    val preset: ReportPeriodPreset = ReportPeriodPreset.TODAY,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now(),
    val cashiers: List<User> = emptyList(),
    val selectedCashierId: Long? = null,
    val summary: ReportSummary = ReportSummary(0L, 0, 0L, emptyList(), emptyList()),
    val isExportingPdf: Boolean = false,
    val dateValidationError: String? = null,
) {
    val selectedCashierLabel: String
        get() = cashiers.firstOrNull { it.id == selectedCashierId }?.name ?: "Semua Kasir"

    fun suggestedPdfFileName(): String {
        val safeScope = selectedCashierLabel
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "semua" }
        return "laporan_kasirkupos_${safeScope}_${startDate}_${endDate}.pdf"
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportRepository: ReportRepository,
    private val storeSettingsRepository: StoreSettingsRepository,
    userRepository: UserRepository,
    private val pdfReportWriter: PdfReportWriter,
    private val sessionStateHolder: SessionStateHolder,
) : ViewModel() {
    private fun ensureOwner(onDenied: (String) -> Unit): Boolean {
        if (sessionStateHolder.state.value.currentUser?.role == UserRole.OWNER) return true
        onDenied("Akses ditolak. Laporan hanya untuk Owner.")
        return false
    }
    private val filterState = MutableStateFlow(ReportFilterSelection())
    private val exportState = MutableStateFlow(ExportLocalState())

    val uiState: StateFlow<ReportsUiState> = combine(
        filterState.flatMapLatest { sel ->
            val (startMillis, endMillis) = DateRangeHelper.toEpochRange(sel.startDate, sel.endDate)
            reportRepository.observeReportSummary(startMillis, endMillis, sel.cashierId)
        },
        storeSettingsRepository.observeSettings(),
        userRepository.observeAllUsers(),
        filterState,
        exportState,
    ) { summary, settings, users, filter, export ->
        ReportsUiState(
            isLoading = false,
            storeName = settings.storeName,
            preset = filter.preset,
            startDate = filter.startDate,
            endDate = filter.endDate,
            cashiers = users,
            selectedCashierId = filter.cashierId,
            summary = summary,
            isExportingPdf = export.isExporting,
            dateValidationError = export.dateError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState(),
    )

    fun selectPreset(preset: ReportPeriodPreset) {
        val (start, end) = DateRangeHelper.presetDates(preset)
        filterState.update { it.copy(preset = preset, startDate = start, endDate = end) }
        exportState.update { it.copy(dateError = null) }
    }

    fun selectCashier(cashierId: Long?) {
        filterState.update { it.copy(cashierId = cashierId) }
        exportState.update { it.copy(dateError = null) }
    }

    fun applyCustomDates(start: LocalDate, end: LocalDate) {
        if (start.isAfter(end)) {
            exportState.update { it.copy(dateError = "Tanggal awal harus lebih awal atau sama dengan tanggal akhir.") }
            return
        }
        filterState.update { it.copy(preset = ReportPeriodPreset.CUSTOM, startDate = start, endDate = end) }
        exportState.update { it.copy(dateError = null) }
    }

    fun savePdfToUri(uri: Uri, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        var shouldProceed = false
        exportState.update { state ->
            if (state.isExporting) state else {
                shouldProceed = true
                state.copy(isExporting = true)
            }
        }
        if (!shouldProceed) return

        val current = uiState.value
        viewModelScope.launch {
            val (startMillis, endMillis) = DateRangeHelper.toEpochRange(current.startDate, current.endDate)
            val settings = storeSettingsRepository.getSettings()
            val orders = reportRepository.getCompletedOrdersInRange(startMillis, endMillis, current.selectedCashierId)
            pdfReportWriter.saveToUri(
                uri = uri,
                settings = settings,
                startDate = current.startDate,
                endDate = current.endDate,
                cashierScopeLabel = current.selectedCashierLabel,
                summary = current.summary,
                orders = orders,
            )
                .onSuccess { onMessage("Laporan PDF (${current.selectedCashierLabel}) berhasil disimpan.") }
                .onFailure { onMessage(it.message ?: "Gagal menyimpan PDF.") }
            exportState.update { it.copy(isExporting = false) }
        }
    }

    fun createSharePdf(onReady: (Uri) -> Unit, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        var shouldProceed = false
        exportState.update { state ->
            if (state.isExporting) state else {
                shouldProceed = true
                state.copy(isExporting = true)
            }
        }
        if (!shouldProceed) return

        val current = uiState.value
        viewModelScope.launch {
            val (startMillis, endMillis) = DateRangeHelper.toEpochRange(current.startDate, current.endDate)
            val settings = storeSettingsRepository.getSettings()
            val orders = reportRepository.getCompletedOrdersInRange(startMillis, endMillis, current.selectedCashierId)
            pdfReportWriter.createShareablePdfUri(
                settings = settings,
                startDate = current.startDate,
                endDate = current.endDate,
                cashierScopeLabel = current.selectedCashierLabel,
                summary = current.summary,
                orders = orders,
            )
                .onSuccess(onReady)
                .onFailure { onMessage(it.message ?: "Gagal menyiapkan PDF untuk dibagikan.") }
            exportState.update { it.copy(isExporting = false) }
        }
    }

    private data class ReportFilterSelection(
        val preset: ReportPeriodPreset = ReportPeriodPreset.TODAY,
        val startDate: LocalDate = LocalDate.now(),
        val endDate: LocalDate = LocalDate.now(),
        val cashierId: Long? = null,
    )

    private data class ExportLocalState(
        val isExporting: Boolean = false,
        val dateError: String? = null,
    )
}
