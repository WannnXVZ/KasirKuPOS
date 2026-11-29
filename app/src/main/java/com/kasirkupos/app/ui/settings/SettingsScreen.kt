package com.kasirkupos.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.security.PinHasher
import com.kasirkupos.app.core.ui.ConfirmActionDialog
import com.kasirkupos.app.core.ui.LoadingStateView
import com.kasirkupos.app.domain.model.ThemeMode
import com.kasirkupos.app.domain.model.User
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.ui.theme.KasirKuTheme
import java.io.File

@Composable
fun SettingsScreen(
    isExpandedLayout: Boolean,
    onRestoreCompleted: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var storeName by remember { mutableStateOf("") }
    var storeAddress by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var bankNumber by remember { mutableStateOf("") }
    var bankHolder by remember { mutableStateOf("") }
    var syncedTimestamp by remember { mutableStateOf(-1L) }

    var showAddCashierDialog by remember { mutableStateOf(false) }
    var changePinUser by remember { mutableStateOf<User?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(state.settings.updatedAt, state.isLoading) {
        if (!state.isLoading && state.settings.updatedAt != syncedTimestamp) {
            storeName = state.settings.storeName
            storeAddress = state.settings.storeAddress
            bankName = state.settings.bankName
            bankNumber = state.settings.bankAccountNumber
            bankHolder = state.settings.bankAccountHolder
            syncedTimestamp = state.settings.updatedAt
        }
    }

    val qrisPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.uploadQrisImage(uri, onShowMessage)
    }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) viewModel.createBackup(uri, onShowMessage)
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    if (state.isLoading) {
        LoadingStateView(label = "Memuat pengaturan toko...")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text("Pengaturan toko", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Profil gerai, metode pembayaran, akses kasir, tema, dan backup lokal.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.isBusyBackupRestore) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = state.busyMessage ?: "Memproses...",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Profil Gerai & Rekening Bank
        val profileAndBankSection: @Composable () -> Unit = {
            SettingsCard(title = "Profil gerai dan rekening bank") {
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Nama toko") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = storeAddress,
                    onValueChange = { storeAddress = it },
                    label = { Text("Alamat toko") },
                    maxLines = 2,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Nama bank") },
                    placeholder = { Text("Masukkan nama bank") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bankNumber,
                    onValueChange = { bankNumber = it },
                    label = { Text("Nomor rekening") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bankHolder,
                    onValueChange = { bankHolder = it },
                    label = { Text("Nama pemilik rekening") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        viewModel.saveStoreProfileAndBank(
                            storeName = storeName,
                            storeAddress = storeAddress,
                            bankName = bankName,
                            bankAccountNumber = bankNumber,
                            bankAccountHolder = bankHolder,
                            onMessage = onShowMessage,
                        )
                    },
                    enabled = storeName.trim().isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Simpan Profil dan Rekening")
                }
            }
        }

        val qrisSection: @Composable () -> Unit = {
            SettingsCard(title = "QRIS statis gerai") {
                val qrisFile = state.settings.qrisImagePath?.let { File(context.filesDir, it) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qrisFile != null && qrisFile.exists()) {
                            AsyncImage(
                                model = qrisFile,
                                contentDescription = "Preview QRIS statis",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp),
                            )
                        } else {
                            Text(
                                text = "Belum ada",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF4B6350),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (qrisFile != null && qrisFile.exists()) {
                                "QRIS tersimpan di penyimpanan internal dan ikut dalam backup ZIP."
                            } else {
                                "Unggah gambar QRIS agar metode bayar QRIS aktif di layar kasir."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { qrisPicker.launch("image/*") },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(if (qrisFile != null && qrisFile.exists()) "Ganti Gambar QRIS" else "Unggah Gambar QRIS")
                        }
                    }
                }
            }
        }

        val usersSection: @Composable () -> Unit = {
            SettingsCard(title = "Pengguna dan PIN kasir") {
                state.users.forEach { user ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.name, style = MaterialTheme.typography.titleSmall)
                            val roleText = if (user.role == UserRole.OWNER) "Owner" else "Kasir"
                            val statusText = if (user.isActive) "Aktif" else "Nonaktif"
                            Text(
                                text = "$roleText · $statusText",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { changePinUser = user },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text("Ubah PIN")
                            }
                            if (user.role == UserRole.CASHIER) {
                                Switch(
                                    checked = user.isActive,
                                    onCheckedChange = { viewModel.toggleUserActive(user, onShowMessage) },
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                OutlinedButton(
                    onClick = { showAddCashierDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("+ Tambah Kasir")
                }
            }
        }

        val themeSection: @Composable () -> Unit = {
            SettingsCard(title = "Tampilan aplikasi") {
                val modes = listOf(
                    ThemeMode.LIGHT to "Terang",
                    ThemeMode.DARK to "Gelap",
                    ThemeMode.SYSTEM to "Sistem",
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = state.settings.themeMode == mode,
                            onClick = { viewModel.updateThemeMode(mode, onShowMessage) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(label)
                        }
                    }
                }
            }
        }

        val backupSection: @Composable () -> Unit = {
            SettingsCard(title = "Backup dan restore lintas perangkat") {
                Text(
                    text = "Simpan seluruh data transaksi, menu, pengaturan, dan gambar ke satu file backup ZIP.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    color = KasirKuTheme.extendedColors.warningContainer,
                    contentColor = KasirKuTheme.extendedColors.onWarningContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Restore akan menimpa seluruh data lokal pada perangkat ini. Pastikan Anda sudah membuat backup terbaru.",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { backupLauncher.launch(DateRangeHelper.backupFileName()) },
                        enabled = !state.isBusyBackupRestore,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text("Buat Backup (.zip)")
                    }
                    Button(
                        onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                        enabled = !state.isBusyBackupRestore,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text("Restore ZIP")
                    }
                }
            }
        }

        val versionSection: @Composable () -> Unit = {
            SettingsCard(title = "Informasi aplikasi") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Versi aplikasi", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("v${state.appVersion}", style = MaterialTheme.typography.titleSmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Versi database", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("v${state.dbVersion}", style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        if (isExpandedLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    profileAndBankSection()
                    usersSection()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    qrisSection()
                    themeSection()
                    backupSection()
                    versionSection()
                }
            }
        } else {
            profileAndBankSection()
            qrisSection()
            usersSection()
            themeSection()
            backupSection()
            versionSection()
        }
    }

    if (showAddCashierDialog) {
        AddCashierDialog(
            onConfirm = { name, pin ->
                viewModel.addCashier(name, pin, onShowMessage)
                showAddCashierDialog = false
            },
            onDismiss = { showAddCashierDialog = false },
        )
    }

    changePinUser?.let { target ->
        ChangePinDialog(
            userName = target.name,
            onConfirm = { newPin ->
                viewModel.changeUserPin(target.id, newPin, onShowMessage)
                changePinUser = null
            },
            onDismiss = { changePinUser = null },
        )
    }

    pendingRestoreUri?.let { uri ->
        ConfirmActionDialog(
            title = "Timpa data lokal?",
            message = "Seluruh transaksi, menu, pengaturan, dan foto saat ini akan diganti dengan isi arsip backup ZIP yang dipilih.",
            confirmLabel = "Lanjutkan Restore",
            onConfirm = {
                pendingRestoreUri = null
                viewModel.restoreBackup(uri, onRestoreCompleted, onShowMessage)
            },
            onDismiss = { pendingRestoreUri = null },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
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
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun AddCashierDialog(
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text("Tambah Kasir Baru", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama kasir") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input -> pin = input.filter { it.isDigit() }.take(4) },
                    label = { Text("PIN (4 digit)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, pin) },
                enabled = name.trim().isNotEmpty() && PinHasher.isValidPinFormat(pin),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Simpan")
            }
        },
    )
}

@Composable
private fun ChangePinDialog(
    userName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text("Ubah PIN $userName", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = pin,
                onValueChange = { input -> pin = input.filter { it.isDigit() }.take(4) },
                label = { Text("PIN baru (4 digit)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pin) },
                enabled = PinHasher.isValidPinFormat(pin),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Simpan PIN")
            }
        },
    )
}
