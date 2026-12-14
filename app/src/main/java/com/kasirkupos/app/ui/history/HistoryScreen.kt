package com.kasirkupos.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.format.RupiahFormatter
import com.kasirkupos.app.core.ui.EmptyStateView
import com.kasirkupos.app.core.ui.LoadingStateView
import com.kasirkupos.app.core.ui.StatusBadge
import com.kasirkupos.app.domain.model.OrderRecord
import com.kasirkupos.app.domain.model.OrderStatus
import com.kasirkupos.app.domain.model.OrderType
import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.ui.theme.KasirKuTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    isSplitScreen: Boolean,
    onShowMessage: (String) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var compactDetailOrder by remember { mutableStateOf<OrderRecord?>(null) }

    if (state.isLoading) {
        LoadingStateView(label = "Memuat riwayat transaksi...")
        return
    }

    if (isSplitScreen) {
        Row(modifier = Modifier.fillMaxSize()) {
            HistoryListPane(
                state = state,
                selectedOrderId = state.selectedOrder?.id,
                onSearchChange = viewModel::onSearchChange,
                onDateFilterChange = viewModel::onDateFilterChange,
                onStatusFilterChange = viewModel::onStatusFilterChange,
                onMethodFilterChange = viewModel::onMethodFilterChange,
                onCashierFilterChange = viewModel::onCashierFilterChange,
                onClearFilters = viewModel::onClearFilters,
                onOrderClick = { viewModel.onSelectOrder(it.id) },
                modifier = Modifier
                    .weight(0.60f)
                    .fillMaxHeight(),
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val detail = state.selectedOrder
            if (detail != null) {
                OrderDetailPane(
                    storeName = state.storeName,
                    order = detail,
                    isOwner = state.isOwner,
                    onRequestVoid = { viewModel.onRequestVoid(detail) },
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface),
                )
            } else {
                EmptyStateView(
                    title = "Pilih transaksi",
                    description = "Ketuk salah satu transaksi untuk melihat rincian struk digital.",
                    modifier = Modifier.weight(0.40f),
                )
            }
        }
    } else {
        HistoryListPane(
            state = state,
            selectedOrderId = null,
            onSearchChange = viewModel::onSearchChange,
            onDateFilterChange = viewModel::onDateFilterChange,
            onStatusFilterChange = viewModel::onStatusFilterChange,
            onMethodFilterChange = viewModel::onMethodFilterChange,
            onCashierFilterChange = viewModel::onCashierFilterChange,
            onClearFilters = viewModel::onClearFilters,
            onOrderClick = { compactDetailOrder = it },
            modifier = Modifier.fillMaxSize(),
        )

        compactDetailOrder?.let { selected ->
            val liveOrder = state.orders.firstOrNull { it.id == selected.id } ?: selected
            ModalBottomSheet(
                onDismissRequest = { compactDetailOrder = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                OrderDetailPane(
                    storeName = state.storeName,
                    order = liveOrder,
                    isOwner = state.isOwner,
                    onRequestVoid = { viewModel.onRequestVoid(liveOrder) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp),
                )
            }
        }
    }

    state.voidTargetOrder?.let { target ->
        VoidOrderDialog(
            order = target,
            onConfirm = { reason ->
                viewModel.onConfirmVoid(target.id, reason, onShowMessage)
            },
            onDismiss = viewModel::onDismissVoid,
        )
    }
}

@Composable
private fun HistoryListPane(
    state: HistoryUiState,
    selectedOrderId: Long?,
    onSearchChange: (String) -> Unit,
    onDateFilterChange: (HistoryDateFilter) -> Unit,
    onStatusFilterChange: (OrderStatus?) -> Unit,
    onMethodFilterChange: (PaymentMethod?) -> Unit,
    onCashierFilterChange: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    onOrderClick: (OrderRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!state.isOwner && state.currentCashierName.isNotBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Menampilkan riwayat transaksi milik ${state.currentCashierName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    if (state.isOwner) "Cari nomor transaksi, pembeli, atau kasir..."
                    else "Cari nomor transaksi atau nama pembeli...",
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.isOwner && state.cashiers.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.cashierFilterId == null,
                        onClick = { onCashierFilterChange(null) },
                        label = { Text("Semua Kasir") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                items(state.cashiers, key = { it.id }) { cashier ->
                    FilterChip(
                        selected = state.cashierFilterId == cashier.id,
                        onClick = { onCashierFilterChange(cashier.id) },
                        label = { Text(cashier.name) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(HistoryDateFilter.entries) { filter ->
                FilterChip(
                    selected = state.dateFilter == filter,
                    onClick = { onDateFilterChange(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = state.statusFilter == null,
                    onClick = { onStatusFilterChange(null) },
                    label = { Text("Semua Status") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.statusFilter == OrderStatus.COMPLETED,
                    onClick = { onStatusFilterChange(OrderStatus.COMPLETED) },
                    label = { Text("Lunas") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.statusFilter == OrderStatus.VOID,
                    onClick = { onStatusFilterChange(OrderStatus.VOID) },
                    label = { Text("Void") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.methodFilter == PaymentMethod.CASH,
                    onClick = {
                        onMethodFilterChange(if (state.methodFilter == PaymentMethod.CASH) null else PaymentMethod.CASH)
                    },
                    label = { Text("Tunai") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.methodFilter == PaymentMethod.TRANSFER,
                    onClick = {
                        onMethodFilterChange(if (state.methodFilter == PaymentMethod.TRANSFER) null else PaymentMethod.TRANSFER)
                    },
                    label = { Text("Transfer") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.methodFilter == PaymentMethod.QRIS_STATIC,
                    onClick = {
                        onMethodFilterChange(if (state.methodFilter == PaymentMethod.QRIS_STATIC) null else PaymentMethod.QRIS_STATIC)
                    },
                    label = { Text("QRIS Statis") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                FilterChip(
                    selected = state.methodFilter == PaymentMethod.QRIS_DYNAMIC,
                    onClick = {
                        onMethodFilterChange(if (state.methodFilter == PaymentMethod.QRIS_DYNAMIC) null else PaymentMethod.QRIS_DYNAMIC)
                    },
                    label = { Text("QRIS Dinamis") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        val filtered = state.filteredOrders
        if (filtered.isEmpty()) {
            val hasFilters = state.searchQuery.isNotBlank() ||
                state.dateFilter != HistoryDateFilter.ALL ||
                state.statusFilter != null ||
                state.methodFilter != null ||
                state.cashierFilterId != null
            EmptyStateView(
                title = "Belum ada transaksi",
                description = if (hasFilters) {
                    "Tidak ada transaksi yang cocok dengan filter saat ini."
                } else {
                    "Pesanan yang selesai dibayar akan muncul di sini."
                },
                ctaLabel = if (hasFilters) "Reset filter" else null,
                onCtaClick = if (hasFilters) onClearFilters else null,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { order ->
                    val isSelected = selectedOrderId == order.id
                    val isVoid = order.status == OrderStatus.VOID
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOrderClick(order) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = order.orderNumber,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val buyerSuffix = order.customerName.takeIf { it.isNotBlank() }?.let { " · Pembeli: $it" }.orEmpty()
                                Text(
                                    text = "${DateRangeHelper.formatDateTime(order.createdAt)} · ${order.cashierName}$buyerSuffix",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(
                                        text = paymentMethodLabel(order.payment?.method),
                                        containerColor = KasirKuTheme.extendedColors.infoContainer,
                                        contentColor = KasirKuTheme.extendedColors.onInfoContainer,
                                    )
                                    StatusBadge(
                                        text = if (isVoid) "Void" else "Lunas",
                                        containerColor = if (isVoid) MaterialTheme.colorScheme.errorContainer
                                        else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (isVoid) MaterialTheme.colorScheme.onErrorContainer
                                        else MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Text(
                                text = RupiahFormatter.format(order.totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isVoid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (isVoid) TextDecoration.LineThrough else TextDecoration.None,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderDetailPane(
    storeName: String,
    order: OrderRecord,
    isOwner: Boolean,
    onRequestVoid: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isVoid = order.status == OrderStatus.VOID
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "DETAIL TRANSAKSI",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = order.orderNumber,
                style = MaterialTheme.typography.titleLarge,
            )
            StatusBadge(
                text = if (isVoid) "VOID" else "LUNAS",
                containerColor = if (isVoid) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (isVoid) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
            )
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = storeName.ifBlank { "KasirKuPOS" },
                    style = MaterialTheme.typography.titleMedium,
                )
                val orderTypeText = if (order.orderType == OrderType.DINE_IN) "Dine-in" else "Takeaway"
                Text(
                    text = "${DateRangeHelper.formatDateTime(order.createdAt)} · $orderTypeText",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                order.items.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${item.productName} x${item.quantity}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = RupiahFormatter.format(item.lineTotal),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        if (item.variants.isNotEmpty()) {
                            Text(
                                text = item.variants.joinToString(" · ") { v ->
                                    if (v.additionalPrice > 0) "${v.optionName} (+${RupiahFormatter.format(v.additionalPrice)})"
                                    else v.optionName
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.note.isNotBlank()) {
                            Text(
                                text = "Catatan: ${item.note}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                DetailLine("Metode bayar", paymentMethodLabel(order.payment?.method))
                DetailLine("Total", RupiahFormatter.format(order.totalAmount))
                DetailLine("Nominal dibayar", RupiahFormatter.format(order.payment?.amountPaid ?: order.totalAmount))
                if ((order.payment?.changeAmount ?: 0L) > 0L) {
                    DetailLine("Kembalian", RupiahFormatter.format(order.payment?.changeAmount ?: 0L))
                }
                if (order.customerName.isNotBlank()) {
                    DetailLine("Nama pembeli", order.customerName)
                }
                DetailLine("Kasir", order.cashierName)
            }
        }

        if (isVoid && !order.voidReason.isNullOrBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Transaksi dibatalkan (VOID)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = "Alasan: ${order.voidReason}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        if (isOwner && !isVoid) {
            Button(
                onClick = onRequestVoid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Text("Void Transaksi", style = MaterialTheme.typography.labelLarge)
            }
            Text(
                text = "Transaksi yang dibatalkan tidak dihitung dalam laporan omzet.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun VoidOrderDialog(
    order: OrderRecord,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text("Void transaksi?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${order.orderNumber} · ${RupiahFormatter.format(order.totalAmount)}",
                    style = MaterialTheme.typography.titleSmall,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan pembatalan wajib diisi") },
                    placeholder = { Text("Tulis alasan pembatalan") },
                    singleLine = false,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Text("Kembali")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                enabled = reason.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Text("Konfirmasi Void")
            }
        },
    )
}

fun paymentMethodLabel(method: PaymentMethod?): String = when (method) {
    PaymentMethod.CASH -> "Tunai"
    PaymentMethod.TRANSFER -> "Transfer"
    PaymentMethod.QRIS_STATIC -> "QRIS Statis"
    PaymentMethod.QRIS_DYNAMIC -> "QRIS Dinamis"
    null -> "-"
}
