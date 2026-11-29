package com.kasirkupos.app.ui.report

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.format.ReportPeriodPreset
import com.kasirkupos.app.core.format.RupiahFormatter
import com.kasirkupos.app.core.ui.EmptyStateView
import com.kasirkupos.app.core.ui.LoadingStateView
import com.kasirkupos.app.domain.model.PaymentMethodSummary
import com.kasirkupos.app.ui.history.paymentMethodLabel
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    isWideLayout: Boolean,
    onShowMessage: (String) -> Unit,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            viewModel.savePdfToUri(uri, onShowMessage)
        }
    }

    if (state.isLoading) {
        LoadingStateView(label = "Memuat laporan omzet...")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val exportActions: @Composable (Boolean) -> Unit = { fillRow ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = if (fillRow) Modifier.fillMaxWidth() else Modifier,
            ) {
                OutlinedButton(
                    onClick = { savePdfLauncher.launch(state.suggestedPdfFileName()) },
                    enabled = !state.isExportingPdf,
                    modifier = (if (fillRow) Modifier.weight(1f) else Modifier).heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Simpan PDF")
                }
                Button(
                    onClick = {
                        viewModel.createSharePdf(
                            onReady = { pdfUri ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Bagikan Laporan PDF"))
                            },
                            onMessage = onShowMessage,
                        )
                    },
                    enabled = !state.isExportingPdf,
                    modifier = (if (fillRow) Modifier.weight(1f) else Modifier).heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Bagikan PDF")
                }
            }
        }

        if (isWideLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Laporan omzet", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${state.storeName.ifBlank { "KasirKuPOS" }} · ${state.selectedCashierLabel} · ${DateRangeHelper.formatDate(state.startDate)} s.d. ${DateRangeHelper.formatDate(state.endDate)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                exportActions(false)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Laporan omzet", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "${state.storeName.ifBlank { "KasirKuPOS" }} · ${state.selectedCashierLabel} · ${DateRangeHelper.formatDate(state.startDate)} s.d. ${DateRangeHelper.formatDate(state.endDate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                exportActions(true)
            }
        }

        if (state.isExportingPdf) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = state.preset == ReportPeriodPreset.TODAY,
                    onClick = { viewModel.selectPreset(ReportPeriodPreset.TODAY) },
                    label = { Text("Hari Ini") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.preset == ReportPeriodPreset.LAST_7_DAYS,
                    onClick = { viewModel.selectPreset(ReportPeriodPreset.LAST_7_DAYS) },
                    label = { Text("7 Hari Terakhir") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.preset == ReportPeriodPreset.THIS_MONTH,
                    onClick = { viewModel.selectPreset(ReportPeriodPreset.THIS_MONTH) },
                    label = { Text("Bulan Ini") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.preset == ReportPeriodPreset.CUSTOM,
                    onClick = { showCustomRangeDialog = true },
                    label = { Text("Rentang Kustom") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        if (state.cashiers.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedCashierId == null,
                        onClick = { viewModel.selectCashier(null) },
                        label = { Text("Semua Kasir") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                items(state.cashiers, key = { it.id }) { cashier ->
                    FilterChip(
                        selected = state.selectedCashierId == cashier.id,
                        onClick = { viewModel.selectCashier(cashier.id) },
                        label = { Text(cashier.name) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }

        state.dateValidationError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }

        if (isWideLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard("TOTAL OMZET", RupiahFormatter.format(state.summary.totalRevenue), Modifier.weight(1f))
                KpiCard("JUMLAH TRANSAKSI", state.summary.transactionCount.toString(), Modifier.weight(1f))
                KpiCard("RATA-RATA ORDER", RupiahFormatter.format(state.summary.averageOrderValue), Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("TOTAL OMZET", RupiahFormatter.format(state.summary.totalRevenue), Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiCard("JUMLAH TRANSAKSI", state.summary.transactionCount.toString(), Modifier.weight(1f))
                    KpiCard("RATA-RATA ORDER", RupiahFormatter.format(state.summary.averageOrderValue), Modifier.weight(1f))
                }
            }
        }

        if (state.summary.transactionCount == 0) {
            EmptyStateView(
                title = "Belum ada transaksi selesai",
                description = "Transaksi dengan status Lunas pada periode terpilih akan dihitung otomatis di sini.",
            )
        } else {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Distribusi omzet per metode pembayaran", style = MaterialTheme.typography.titleMedium)
                    PaymentDistributionChart(
                        breakdown = state.summary.paymentBreakdown,
                        totalRevenue = state.summary.totalRevenue,
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Menu terlaris", style = MaterialTheme.typography.titleMedium)
                    state.summary.topProducts.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${"%02d".format(idx + 1)}  ${item.productName}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "${item.totalQty} terjual",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = RupiahFormatter.format(item.totalRevenue),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        if (idx < state.summary.topProducts.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        Text(
            text = "Data dihitung dari transaksi lunas pada periode terpilih.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showCustomRangeDialog) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showCustomRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sMillis = pickerState.selectedStartDateMillis
                        val eMillis = pickerState.selectedEndDateMillis ?: sMillis
                        if (sMillis != null && eMillis != null) {
                            val start = Instant.ofEpochMilli(sMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            val end = Instant.ofEpochMilli(eMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            viewModel.applyCustomDates(start, end)
                        }
                        showCustomRangeDialog = false
                    },
                ) {
                    Text("Terapkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomRangeDialog = false }) {
                    Text("Batal")
                }
            },
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(480.dp))
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PaymentDistributionChart(
    breakdown: List<PaymentMethodSummary>,
    totalRevenue: Long,
) {
    val barTrackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryBarColor = MaterialTheme.colorScheme.primary
    val tertiaryBarColor = MaterialTheme.colorScheme.tertiary
    val secondaryBarColor = MaterialTheme.colorScheme.secondary

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        breakdown.forEachIndexed { idx, row ->
            val ratio = if (totalRevenue > 0L) (row.totalRevenue.toFloat() / totalRevenue.toFloat()).coerceIn(0f, 1f) else 0f
            val pct = (ratio * 100f).toInt()
            val barColor = when (idx % 3) {
                0 -> primaryBarColor
                1 -> secondaryBarColor
                else -> tertiaryBarColor
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${paymentMethodLabel(row.method)} (${row.transactionCount})",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "$pct% · ${RupiahFormatter.format(row.totalRevenue)}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp),
                ) {
                    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    drawRoundRect(
                        color = barTrackColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner,
                    )
                    if (ratio > 0f) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset.Zero,
                            size = Size(size.width * ratio, size.height),
                            cornerRadius = corner,
                        )
                    }
                }
            }
        }
    }
}
