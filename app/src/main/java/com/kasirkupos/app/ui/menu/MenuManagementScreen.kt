package com.kasirkupos.app.ui.menu

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kasirkupos.app.core.format.RupiahFormatter
import com.kasirkupos.app.core.ui.ConfirmActionDialog
import com.kasirkupos.app.core.ui.EmptyStateView
import com.kasirkupos.app.core.ui.LoadingStateView
import com.kasirkupos.app.data.repository.VariantGroupDraft
import com.kasirkupos.app.data.repository.VariantOptionDraft
import com.kasirkupos.app.domain.model.Category
import com.kasirkupos.app.domain.model.Product
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuManagementScreen(
    isCompact: Boolean,
    onShowMessage: (String) -> Unit,
    viewModel: MenuManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var isCreatingNewProduct by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var deleteProductTarget by remember { mutableStateOf<Product?>(null) }

    if (state.isLoading) {
        LoadingStateView(label = "Memuat daftar menu...")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val headerActions: @Composable (Boolean) -> Unit = { fillRow ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = if (fillRow) Modifier.fillMaxWidth() else Modifier,
            ) {
                OutlinedButton(
                    onClick = { showCategorySheet = true },
                    modifier = (if (fillRow) Modifier.weight(1f) else Modifier).heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Kategori")
                }
                Button(
                    onClick = {
                        editingProduct = null
                        isCreatingNewProduct = true
                    },
                    modifier = (if (fillRow) Modifier.weight(1f) else Modifier).heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Tambah Menu")
                }
            }
        }

        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Menu dan kategori", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Kelola produk, harga dasar, ketersediaan, dan varian.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                headerActions(true)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Menu dan kategori", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Kelola produk, harga dasar, ketersediaan, dan varian.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                headerActions(false)
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::onSearchChange,
            placeholder = { Text("Cari nama menu...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = state.availabilityFilter == MenuAvailabilityFilter.ALL,
                    onClick = { viewModel.onAvailabilityFilterChange(MenuAvailabilityFilter.ALL) },
                    label = { Text("Semua (${state.products.size})") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                val availCount = state.products.count { it.isAvailable }
                FilterChip(
                    selected = state.availabilityFilter == MenuAvailabilityFilter.AVAILABLE,
                    onClick = { viewModel.onAvailabilityFilterChange(MenuAvailabilityFilter.AVAILABLE) },
                    label = { Text("Tersedia ($availCount)") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            item {
                val emptyCount = state.products.count { !it.isAvailable }
                FilterChip(
                    selected = state.availabilityFilter == MenuAvailabilityFilter.OUT_OF_STOCK,
                    onClick = { viewModel.onAvailabilityFilterChange(MenuAvailabilityFilter.OUT_OF_STOCK) },
                    label = { Text("Habis ($emptyCount)") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        val list = state.filteredProducts
        if (list.isEmpty()) {
            if (state.products.isEmpty()) {
                EmptyStateView(
                    title = "Belum ada menu",
                    description = "Tambahkan menu F&B pertama untuk mulai berjualan di kasir.",
                    ctaLabel = "Tambah Menu",
                    onCtaClick = {
                        editingProduct = null
                        isCreatingNewProduct = true
                    },
                )
            } else {
                EmptyStateView(
                    title = "Menu tidak ditemukan",
                    description = "Ubah kata kunci pencarian atau filter kategori/stok.",
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.id }) { product ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingProduct = product
                                isCreatingNewProduct = false
                            },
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
                                Text(product.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${product.categoryName ?: "Tanpa Kategori"} · ${RupiahFormatter.format(product.basePrice)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (product.variantGroups.isEmpty()) {
                                        "Tanpa varian"
                                    } else {
                                        "${product.variantGroups.size} grup varian"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (product.isAvailable) "Tersedia" else "Habis",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (product.isAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                                Switch(
                                    checked = product.isAvailable,
                                    onCheckedChange = { viewModel.toggleProductAvailability(product, onShowMessage) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (isCreatingNewProduct || editingProduct != null) {
        ProductEditorSheet(
            initialProduct = editingProduct,
            categories = state.categories,
            onImportPhoto = { uri, onPath -> viewModel.importProductPhoto(uri, onPath, onShowMessage) },
            onSave = { name, categoryId, basePrice, imagePath, isAvailable, groups ->
                viewModel.saveProduct(
                    id = editingProduct?.id,
                    name = name,
                    categoryId = categoryId,
                    basePrice = basePrice,
                    imagePath = imagePath,
                    isAvailable = isAvailable,
                    variantGroups = groups,
                    onSuccess = {
                        editingProduct = null
                        isCreatingNewProduct = false
                    },
                    onMessage = onShowMessage,
                )
            },
            onRequestArchive = editingProduct?.let { prod ->
                { deleteProductTarget = prod }
            },
            onDismiss = {
                editingProduct = null
                isCreatingNewProduct = false
            },
        )
    }

    if (showCategorySheet) {
        CategoryManagerSheet(
            categories = state.categories,
            onSaveCategory = { id, name -> viewModel.saveCategory(id, name, onShowMessage) },
            onDeleteCategory = { cat -> viewModel.deleteCategory(cat, onShowMessage) },
            onDismiss = { showCategorySheet = false },
        )
    }

    deleteProductTarget?.let { target ->
        ConfirmActionDialog(
            title = "Hapus menu?",
            message = "Menu ${target.name} akan diarsipkan dari katalog. Riwayat transaksi lama tetap tersimpan.",
            confirmLabel = "Hapus",
            onConfirm = {
                viewModel.archiveProduct(
                    product = target,
                    onSuccess = {
                        deleteProductTarget = null
                        editingProduct = null
                        isCreatingNewProduct = false
                    },
                    onMessage = onShowMessage,
                )
            },
            onDismiss = { deleteProductTarget = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheet(
    initialProduct: Product?,
    categories: List<Category>,
    onImportPhoto: (android.net.Uri, (String?) -> Unit) -> Unit,
    onSave: (String, Long?, Long, String?, Boolean, List<VariantGroupDraft>) -> Unit,
    onRequestArchive: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember(initialProduct?.id) { mutableStateOf(initialProduct?.name ?: "") }
    var selectedCategoryId by remember(initialProduct?.id) { mutableStateOf(initialProduct?.categoryId) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var priceText by remember(initialProduct?.id) {
        mutableStateOf(initialProduct?.basePrice?.toString() ?: "")
    }
    var imagePath by remember(initialProduct?.id) { mutableStateOf(initialProduct?.imagePath) }
    var isAvailable by remember(initialProduct?.id) { mutableStateOf(initialProduct?.isAvailable ?: true) }
    val groups = remember(initialProduct?.id) {
        mutableStateListOf<VariantGroupDraft>().apply {
            initialProduct?.variantGroups?.forEach { g ->
                add(
                    VariantGroupDraft(
                        name = g.name,
                        isRequired = g.isRequired,
                        isMultiSelect = g.isMultiSelect,
                        options = g.options.map { VariantOptionDraft(it.name, it.additionalPrice) },
                    ),
                )
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onImportPhoto(uri) { relative ->
                if (relative != null) imagePath = relative
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (initialProduct == null) "Tambah Menu Baru" else "Edit Menu",
                style = MaterialTheme.typography.titleLarge,
            )

            val previewFile = imagePath?.let { File(context.filesDir, it) }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clickable { photoPicker.launch("image/*") },
            ) {
                if (previewFile != null && previewFile.exists()) {
                    AsyncImage(
                        model = previewFile,
                        contentDescription = "Foto menu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "Ketuk untuk pilih foto dari galeri",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama menu") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            ExposedDropdownMenuBox(
                expanded = categoryExpanded,
                onExpandedChange = { categoryExpanded = it },
            ) {
                val currentCatName = categories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Tanpa Kategori"
                OutlinedTextField(
                    value = currentCatName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kategori") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Tanpa Kategori") },
                        onClick = {
                            selectedCategoryId = null
                            categoryExpanded = false
                        },
                    )
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.name) },
                            onClick = {
                                selectedCategoryId = cat.id
                                categoryExpanded = false
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = priceText,
                onValueChange = { input -> priceText = input.filter { it.isDigit() } },
                label = { Text("Harga dasar (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Status tersedia di kasir", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = isAvailable, onCheckedChange = { isAvailable = it })
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Grup Varian (${groups.size})", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(
                    onClick = {
                        groups.add(
                            VariantGroupDraft(
                                name = "",
                                isRequired = false,
                                isMultiSelect = false,
                                options = listOf(VariantOptionDraft("", 0L)),
                            ),
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("+ Tambah Grup")
                }
            }

            groups.forEachIndexed { gIdx, group ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = group.name,
                                onValueChange = { groups[gIdx] = group.copy(name = it) },
                                label = { Text("Nama grup (mis. Ukuran)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { groups.removeAt(gIdx) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Hapus grup varian",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = group.isRequired,
                                    onCheckedChange = { groups[gIdx] = group.copy(isRequired = it) },
                                )
                                Text("Wajib", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = group.isMultiSelect,
                                    onCheckedChange = { groups[gIdx] = group.copy(isMultiSelect = it) },
                                )
                                Text("Multi-pilih", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        group.options.forEachIndexed { oIdx, opt ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = opt.name,
                                    onValueChange = { newName ->
                                        val updatedOpts = group.options.toMutableList()
                                        updatedOpts[oIdx] = opt.copy(name = newName)
                                        groups[gIdx] = group.copy(options = updatedOpts)
                                    },
                                    label = { Text("Opsi") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = if (opt.additionalPrice == 0L) "" else opt.additionalPrice.toString(),
                                    onValueChange = { raw ->
                                        val parsed = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                                        val updatedOpts = group.options.toMutableList()
                                        updatedOpts[oIdx] = opt.copy(additionalPrice = parsed)
                                        groups[gIdx] = group.copy(options = updatedOpts)
                                    },
                                    label = { Text("+Rp") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(0.7f),
                                )
                                if (group.options.size > 1) {
                                    IconButton(
                                        onClick = {
                                            val updatedOpts = group.options.toMutableList().apply { removeAt(oIdx) }
                                            groups[gIdx] = group.copy(options = updatedOpts)
                                        },
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus opsi")
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                groups[gIdx] = group.copy(options = group.options + VariantOptionDraft("", 0L))
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text("+ Tambah Opsi")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val parsedPrice = priceText.toLongOrNull() ?: 0L
                        onSave(name, selectedCategoryId, parsedPrice, imagePath, isAvailable, groups.toList())
                    },
                    enabled = name.trim().isNotEmpty() && priceText.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("Simpan Menu")
                }
                if (onRequestArchive != null) {
                    Button(
                        onClick = onRequestArchive,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text("Hapus")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryManagerSheet(
    categories: List<Category>,
    onSaveCategory: (Long?, String) -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingId by remember { mutableStateOf<Long?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Category?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Kelola Kategori", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text(if (editingId == null) "Nama kategori baru" else "Ubah nama kategori") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onSaveCategory(editingId, nameInput)
                        editingId = null
                        nameInput = ""
                    },
                    enabled = nameInput.trim().isNotEmpty(),
                    modifier = Modifier.heightIn(min = 54.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(if (editingId == null) "Tambah" else "Simpan")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            categories.forEach { cat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(cat.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Row {
                        IconButton(
                            onClick = {
                                editingId = cat.id
                                nameInput = cat.name
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Ubah kategori ${cat.name}")
                        }
                        IconButton(
                            onClick = { deleteTarget = cat },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Hapus kategori ${cat.name}",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmActionDialog(
            title = "Hapus kategori?",
            message = "Produk dalam kategori ${target.name} akan dipindahkan ke Tanpa Kategori. Transaksi lama tidak berubah.",
            confirmLabel = "Hapus",
            onConfirm = {
                onDeleteCategory(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
