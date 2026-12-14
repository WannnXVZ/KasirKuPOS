package com.kasirkupos.app.ui.checkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.format.RupiahFormatter
import com.kasirkupos.app.core.ui.EmptyStateView
import com.kasirkupos.app.core.ui.LoadingStateView
import com.kasirkupos.app.core.ui.PosNumpad
import com.kasirkupos.app.core.ui.StatusBadge
import com.kasirkupos.app.domain.model.OrderType
import com.kasirkupos.app.domain.model.PaymentMethod
import com.kasirkupos.app.ui.theme.KasirKuTheme
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckoutScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onCheckoutSuccess: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: CheckoutViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Pembayaran") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke kasir")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        if (state.cart.isEmpty) {
            EmptyStateView(
                title = "Keranjang kosong",
                description = "Tambahkan minimal satu menu sebelum melakukan pembayaran.",
                ctaLabel = "Kembali ke Kasir",
                onCtaClick = onBack,
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "TOTAL TAGIHAN",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            val typeLabel = if (state.cart.orderType == OrderType.DINE_IN) "Dine-in" else "Takeaway"
                            val customerSuffix = state.cart.customerName.trim()
                                .takeIf { it.isNotEmpty() }
                                ?.let { " · $it" }
                                .orEmpty()
                            Text(
                                text = "${state.cart.totalQuantity} item · $typeLabel$customerSuffix",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = RupiahFormatter.format(state.cart.totalAmount),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val methods = listOf(
                        PaymentMethod.CASH to "Tunai",
                        PaymentMethod.TRANSFER to "Transfer",
                        PaymentMethod.QRIS_STATIC to "QRIS",
                    )
                    methods.forEach { (method, label) ->
                        val selected = state.selectedMethod == method
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { viewModel.selectMethod(method) },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                when (state.selectedMethod) {
                    PaymentMethod.CASH -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "JUMLAH UANG DITERIMA",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = RupiahFormatter.format(state.cashAmountPaid),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val quickAmounts = listOf(
                                    "Uang Pas" to state.cart.totalAmount,
                                    "Rp 10.000" to 10_000L,
                                    "Rp 20.000" to 20_000L,
                                    "Rp 50.000" to 50_000L,
                                    "Rp 100.000" to 100_000L,
                                )
                                quickAmounts.forEach { (label, amount) ->
                                    OutlinedButton(
                                        onClick = { viewModel.setCashAmount(amount) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = MaterialTheme.shapes.small,
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }

                            PosNumpad(
                                onDigit = viewModel::appendCashDigit,
                                onBackspace = viewModel::backspaceCash,
                                onSecondaryAction = { viewModel.appendCashDigit("000") },
                                secondaryLabel = "000",
                                secondaryOnLeft = true,
                            )

                            val sufficient = state.isCashSufficient
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (sufficient) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = if (sufficient) "KEMBALIAN" else "UANG BELUM CUKUP",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (sufficient) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                        Text(
                                            text = if (sufficient) {
                                                "Pembayaran mencukupi"
                                            } else {
                                                "Kurang ${RupiahFormatter.format(state.cart.totalAmount - state.cashAmountPaid)}"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (sufficient) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                    if (sufficient) {
                                        Text(
                                            text = RupiahFormatter.format(state.cashChange),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.confirmCheckout(onCheckoutSuccess) },
                                enabled = sufficient && !state.isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = "Konfirmasi Pembayaran · ${RupiahFormatter.format(state.cart.totalAmount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }

                    PaymentMethod.TRANSFER -> {
                        if (!state.storeSettings.isBankConfigured) {
                            UnconfiguredPaymentCard(
                                title = "Rekening bank belum diatur",
                                description = if (state.isOwner) {
                                    "Lengkapi nama bank, nomor rekening, dan atas nama di Pengaturan Toko."
                                } else {
                                    "Minta Owner mengatur informasi rekening bank di Pengaturan Toko."
                                },
                                showSettingsCta = state.isOwner,
                                onOpenSettings = onOpenSettings,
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = state.storeSettings.bankName,
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        StatusBadge(
                                            text = "TRANSFER BANK",
                                            containerColor = KasirKuTheme.extendedColors.infoContainer,
                                            contentColor = KasirKuTheme.extendedColors.onInfoContainer,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(
                                                text = "Nomor rekening",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = state.storeSettings.bankAccountNumber,
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            Text(
                                                text = "Atas nama ${state.storeSettings.bankAccountHolder}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(state.storeSettings.bankAccountNumber))
                                                onShowMessage("Nomor rekening disalin.")
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            shape = MaterialTheme.shapes.small,
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text("Salin")
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = "Nominal transfer: ${RupiahFormatter.format(state.cart.totalAmount)}",
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                }
                            }

                            Surface(
                                color = KasirKuTheme.extendedColors.infoContainer,
                                contentColor = KasirKuTheme.extendedColors.onInfoContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Pastikan dana sudah diterima pada rekening gerai sebelum konfirmasi. Aplikasi berjalan offline tanpa cek mutasi otomatis.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }

                            Button(
                                onClick = { viewModel.confirmCheckout(onCheckoutSuccess) },
                                enabled = !state.isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text("Konfirmasi Transfer Diterima", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    PaymentMethod.QRIS_STATIC, PaymentMethod.QRIS_DYNAMIC -> {
                        val qrisFile = remember(state.storeSettings.qrisImagePath) {
                            state.storeSettings.qrisImagePath?.let { File(context.filesDir, it) }
                        }
                        if (!state.storeSettings.isQrisConfigured || qrisFile == null || !qrisFile.exists()) {
                            UnconfiguredPaymentCard(
                                title = "QRIS belum diunggah",
                                description = if (state.isOwner) {
                                    "Unggah gambar QRIS statis gerai di Pengaturan Toko agar pelanggan dapat memindai."
                                } else {
                                    "Minta Owner mengunggah gambar QRIS gerai di Pengaturan Toko."
                                },
                                showSettingsCta = state.isOwner,
                                onOpenSettings = onOpenSettings,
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
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "Tampilkan QRIS layar penuh agar pelanggan mudah memindai.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(200.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .background(Color.White)
                                            .padding(12.dp),
                                    ) {
                                        AsyncImage(
                                            model = qrisFile,
                                            contentDescription = "Kode QRIS Gerai",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Button(
                                        onClick = viewModel::openQrisDialog,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 54.dp),
                                        shape = MaterialTheme.shapes.small,
                                    ) {
                                        Text("Tampilkan QRIS Layar Penuh")
                                    }
                                }
                            }
                        }
                    }
                }

                state.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (state.showQrisFullScreen) {
        val qrisFile = state.storeSettings.qrisImagePath?.let { File(context.filesDir, it) }
        if (qrisFile != null && qrisFile.exists()) {
            QrisFullScreenDialog(
                storeName = state.storeSettings.storeName,
                totalAmount = state.cart.totalAmount,
                qrisFile = qrisFile,
                isSubmitting = state.isSubmitting,
                onConfirmPaid = { viewModel.confirmCheckout(onCheckoutSuccess) },
                onDismiss = viewModel::closeQrisDialog,
            )
        }
    }
}

@Composable
private fun UnconfiguredPaymentCard(
    title: String,
    description: String,
    showSettingsCta: Boolean,
    onOpenSettings: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (showSettingsCta) {
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Buka Pengaturan")
                }
            }
        }
    }
}

@Composable
private fun QrisFullScreenDialog(
    storeName: String,
    totalAmount: Long,
    qrisFile: File,
    isSubmitting: Boolean,
    onConfirmPaid: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Pure white quiet-zone guarantees scanner legibility in both Light and Dark themes
        Surface(
            color = Color.White,
            contentColor = Color(0xFF3E2522),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text("Kembali", color = Color(0xFF3E2522))
                    }
                    StatusBadge(
                        text = "QRIS STATIS",
                        containerColor = Color(0xFFFFE0B2),
                        contentColor = Color(0xFF3E2522),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = storeName.ifBlank { "KasirKuPOS" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFF3E2522),
                    )
                    Text(
                        text = "TOTAL TAGIHAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF6E5248),
                    )
                    Text(
                        text = RupiahFormatter.format(totalAmount),
                        style = MaterialTheme.typography.displayMedium,
                        color = Color(0xFF3E2522),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE5D2BF)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth(0.85f)
                            .aspectRatio(1f),
                    ) {
                        AsyncImage(
                            model = qrisFile,
                            contentDescription = "QRIS Statis untuk dipindai pelanggan",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                        )
                    }
                    Text(
                        text = "Arahkan kamera ke kode QR dan pastikan nominal sesuai.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF6E5248),
                        textAlign = TextAlign.Center,
                    )
                }

                Button(
                    onClick = onConfirmPaid,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Pembayaran Diterima", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun TransactionSuccessScreen(
    orderId: Long,
    onNewOrder: () -> Unit,
    viewModel: CheckoutViewModel = hiltViewModel(),
) {
    val order by viewModel.completedOrder.collectAsStateWithLifecycle()
    val orderNotFound by viewModel.orderNotFound.collectAsStateWithLifecycle()

    LaunchedEffect(orderId) {
        viewModel.loadCompletedOrder(orderId)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        val record = order
        if (orderNotFound) {
            EmptyStateView(
                title = "Transaksi tidak ditemukan",
                description = "Data transaksi tidak dapat dimuat.",
                ctaLabel = "Kembali ke Kasir",
                onCtaClick = onNewOrder,
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }
        if (record == null) {
            LoadingStateView(
                label = "Menyiapkan ringkasan transaksi...",
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        val paymentLabel = when (record.payment?.method) {
            PaymentMethod.CASH -> "TUNAI"
            PaymentMethod.TRANSFER -> "TRANSFER"
            PaymentMethod.QRIS_STATIC -> "QRIS STATIS"
            PaymentMethod.QRIS_DYNAMIC -> "QRIS DINAMIS"
            null -> "-"
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Transaksi berhasil",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Text(
                    text = "Pembayaran berhasil!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Transaksi tersimpan lokal pada ${DateRangeHelper.formatDateTime(record.createdAt)}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                StatusBadge(
                    text = "LUNAS · $paymentLabel",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                )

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
                        SummaryRow("Nomor transaksi", record.orderNumber)
                        if (record.customerName.isNotBlank()) {
                            SummaryRow("Nama pembeli", record.customerName)
                        }
                        SummaryRow("Kasir", record.cashierName)
                        SummaryRow("Total belanja", RupiahFormatter.format(record.totalAmount))
                        SummaryRow(
                            "Nominal dibayar",
                            RupiahFormatter.format(record.payment?.amountPaid ?: record.totalAmount),
                        )
                        if ((record.payment?.changeAmount ?: 0L) > 0L || record.payment?.method == PaymentMethod.CASH) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Kembalian", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = RupiahFormatter.format(record.payment?.changeAmount ?: 0L),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onNewOrder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Pesanan Baru", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
