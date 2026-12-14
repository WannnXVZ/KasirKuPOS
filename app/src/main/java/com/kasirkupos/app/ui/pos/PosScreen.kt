package com.kasirkupos.app.ui.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kasirkupos.app.core.format.RupiahFormatter
import com.kasirkupos.app.core.ui.ConfirmActionDialog
import com.kasirkupos.app.core.ui.EmptyStateView
import com.kasirkupos.app.core.ui.LoadingStateView
import com.kasirkupos.app.core.ui.StatusBadge
import com.kasirkupos.app.domain.model.CartItem
import com.kasirkupos.app.domain.model.OrderType
import com.kasirkupos.app.domain.model.Product
import com.kasirkupos.app.domain.session.CartState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    isSplitScreen: Boolean,
    gridColumns: Int,
    onProceedToCheckout: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: PosViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCompactCartSheet by remember { mutableStateOf(false) }
    var showStockSheet by remember { mutableStateOf(false) }
    var availabilityToggleTarget by remember { mutableStateOf<Product?>(null) }

    if (state.isLoading) {
        LoadingStateView(label = "Memuat katalog menu...")
        return
    }

    val productImages = remember(state.products) {
        state.products.associate { it.id to it.imagePath }
    }
    val decrementSimpleProduct: (Product) -> Unit = { product ->
        state.cart.items
            .firstOrNull { it.productId == product.id && it.selectedVariants.isEmpty() && it.note.isBlank() }
            ?.let { viewModel.onUpdateCartQuantity(it.lineId, -1) }
    }

    if (isSplitScreen) {
        Row(modifier = Modifier.fillMaxSize()) {
            CatalogPane(
                state = state,
                gridColumns = gridColumns,
                showOrderTypeToggle = false,
                bottomExtraPadding = 16.dp,
                onSearchChange = viewModel::onSearchChange,
                onSelectCategory = viewModel::onSelectCategory,
                onClearSearch = viewModel::onClearSearch,
                onOrderTypeChange = viewModel::onOrderTypeChange,
                onOpenStockSheet = { showStockSheet = true },
                onProductClick = { product ->
                    if (!viewModel.onProductClicked(product)) {
                        availabilityToggleTarget = product
                    }
                },
                onProductLongClick = { product ->
                    availabilityToggleTarget = product
                },
                onDecrementProduct = decrementSimpleProduct,
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight(),
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CartPanel(
                cart = state.cart,
                productImages = productImages,
                onOrderTypeChange = viewModel::onOrderTypeChange,
                onCustomerNameChange = viewModel::onCustomerNameChange,
                onUpdateQuantity = viewModel::onUpdateCartQuantity,
                onRemoveItem = viewModel::onRemoveCartItem,
                onClearCart = viewModel::onClearCart,
                onProceedToCheckout = onProceedToCheckout,
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface),
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            CatalogPane(
                state = state,
                gridColumns = gridColumns,
                showOrderTypeToggle = true,
                bottomExtraPadding = if (state.cart.isEmpty) 16.dp else 96.dp,
                onSearchChange = viewModel::onSearchChange,
                onSelectCategory = viewModel::onSelectCategory,
                onClearSearch = viewModel::onClearSearch,
                onOrderTypeChange = viewModel::onOrderTypeChange,
                onOpenStockSheet = { showStockSheet = true },
                onProductClick = { product ->
                    if (!viewModel.onProductClicked(product)) {
                        availabilityToggleTarget = product
                    }
                },
                onProductLongClick = { product ->
                    availabilityToggleTarget = product
                },
                onDecrementProduct = decrementSimpleProduct,
                modifier = Modifier.fillMaxSize(),
            )

            if (!state.cart.isEmpty) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .heightIn(min = 60.dp)
                        .clickable { showCompactCartSheet = true },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${state.cart.items.size} item · ${state.cart.totalQuantity} qty",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                            Text(
                                text = RupiahFormatter.format(state.cart.totalAmount),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Text(
                            text = "Lihat Keranjang",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        if (showCompactCartSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCompactCartSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                CartPanel(
                    cart = state.cart,
                    productImages = productImages,
                    onOrderTypeChange = viewModel::onOrderTypeChange,
                    onCustomerNameChange = viewModel::onCustomerNameChange,
                    onUpdateQuantity = viewModel::onUpdateCartQuantity,
                    onRemoveItem = viewModel::onRemoveCartItem,
                    onClearCart = {
                        viewModel.onClearCart()
                        showCompactCartSheet = false
                    },
                    onProceedToCheckout = {
                        showCompactCartSheet = false
                        onProceedToCheckout()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 600.dp),
                )
            }
        }
    }

    state.activeVariantProduct?.let { product ->
        VariantSelectorSheet(
            product = product,
            onConfirm = { variants, note, qty ->
                viewModel.onAddConfiguredProduct(product, variants, note, qty)
                onShowMessage("${product.name} ditambahkan ke keranjang.")
            },
            onDismiss = viewModel::onDismissVariantSheet,
        )
    }

    availabilityToggleTarget?.let { target ->
        val makeAvailable = !target.isAvailable
        ConfirmActionDialog(
            title = if (makeAvailable) "Tandai menu tersedia?" else "Tandai menu habis?",
            message = if (makeAvailable) {
                "Menu ${target.name} saat ini berstatus Habis dan belum bisa dipesan. Jika stok fisik masih tersedia, ubah status menjadi Tersedia?"
            } else {
                "Menu ${target.name} akan ditandai Habis dan tidak dapat ditambahkan ke pesanan baru sampai diaktifkan kembali."
            },
            confirmLabel = if (makeAvailable) "Tandai Tersedia" else "Tandai Habis",
            isDestructive = !makeAvailable,
            onConfirm = {
                viewModel.toggleProductAvailability(target, onShowMessage)
                availabilityToggleTarget = null
            },
            onDismiss = { availabilityToggleTarget = null },
        )
    }

    if (showStockSheet) {
        StockAvailabilitySheet(
            products = state.products,
            onToggleAvailability = { product ->
                viewModel.toggleProductAvailability(product, onShowMessage)
            },
            onDismiss = { showStockSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StockAvailabilitySheet(
    products: List<Product>,
    onToggleAvailability: (Product) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(products, query) {
        if (query.isBlank()) products
        else products.filter { it.name.contains(query.trim(), ignoreCase = true) }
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
                .heightIn(max = 600.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Ketersediaan Menu", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Ubah status Tersedia atau Habis sesuai stok fisik di gerai.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari menu...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(filtered, key = { it.id }) { product ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(product.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${product.categoryName ?: "Tanpa Kategori"} · ${RupiahFormatter.format(product.basePrice)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    onCheckedChange = { onToggleAvailability(product) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogPane(
    state: PosUiState,
    gridColumns: Int,
    showOrderTypeToggle: Boolean,
    bottomExtraPadding: androidx.compose.ui.unit.Dp,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onClearSearch: () -> Unit,
    onOrderTypeChange: (OrderType) -> Unit,
    onOpenStockSheet: () -> Unit,
    onProductClick: (Product) -> Unit,
    onProductLongClick: (Product) -> Unit,
    onDecrementProduct: (Product) -> Unit,
    modifier: Modifier = Modifier,
) {
    val categoryCounts = remember(state.products) {
        state.products.groupingBy { it.categoryId }.eachCount()
    }
    val cartQtyByProduct = remember(state.cart.items) {
        state.cart.items.groupBy { it.productId }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showOrderTypeToggle) {
            OrderTypeSelector(
                orderType = state.cart.orderType,
                onOrderTypeChange = onOrderTypeChange,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari nama menu...") },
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
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onOpenStockSheet,
                modifier = Modifier.heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Stok", style = MaterialTheme.typography.labelLarge)
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item {
                CategoryCardChip(
                    title = "Semua",
                    count = state.products.size,
                    selected = state.selectedCategoryId == null,
                    onClick = { onSelectCategory(null) },
                )
            }
            items(state.categories, key = { it.id }) { category ->
                CategoryCardChip(
                    title = category.name,
                    count = categoryCounts[category.id] ?: 0,
                    selected = state.selectedCategoryId == category.id,
                    onClick = { onSelectCategory(category.id) },
                )
            }
        }

        val filtered = state.filteredProducts
        if (filtered.isEmpty()) {
            EmptyStateView(
                title = if (state.products.isEmpty()) "Belum ada menu" else "Menu tidak ditemukan",
                description = if (state.products.isEmpty()) {
                    "Owner dapat menambahkan menu dan kategori melalui halaman Kelola Menu."
                } else {
                    "Coba kata kunci atau kategori lain."
                },
                ctaLabel = if (state.searchQuery.isNotBlank() || state.selectedCategoryId != null) {
                    "Hapus pencarian"
                } else {
                    null
                },
                onCtaClick = if (state.searchQuery.isNotBlank() || state.selectedCategoryId != null) {
                    onClearSearch
                } else {
                    null
                },
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = bottomExtraPadding),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { product ->
                    val qtyInCart = cartQtyByProduct[product.id] ?: 0
                    ProductCatalogCard(
                        product = product,
                        qtyInCart = qtyInCart,
                        onClick = { onProductClick(product) },
                        onLongClick = { onProductLongClick(product) },
                        onDecrement = { onDecrementProduct(product) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryCardChip(
    title: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .widthIn(min = 104.dp)
            .heightIn(min = 54.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$count menu",
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProductCatalogCard(
    product: Product,
    qtyInCart: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDecrement: () -> Unit,
) {
    val context = LocalContext.current
    val imageFile = remember(product.imagePath) {
        product.imagePath?.takeIf { it.isNotBlank() }?.let { File(context.filesDir, it) }
    }
    val inCart = qtyInCart > 0 && product.isAvailable

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (inCart) 1.5.dp else 1.dp,
            color = if (inCart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (product.isAvailable) 1f else 0.6f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                if (imageFile != null && imageFile.exists()) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = (product.categoryName ?: "MENU").uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = RupiahFormatter.format(product.basePrice),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    when {
                        !product.isAvailable -> StatusBadge(
                            text = "HABIS",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        product.variantGroups.isNotEmpty() -> StatusBadge(
                            text = "VARIAN",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                if (product.isAvailable) {
                    if (inCart && product.variantGroups.isEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = onDecrement,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Kurangi ${product.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = qtyInCart.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                IconButton(
                                    onClick = onClick,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Tambah ${product.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = onClick,
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (inCart) "+ Tambah ($qtyInCart)" else "+ Tambah",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrderTypeSelector(
    orderType: OrderType,
    onOrderTypeChange: (OrderType) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = orderType == OrderType.DINE_IN,
            onClick = { onOrderTypeChange(OrderType.DINE_IN) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text("Dine-in")
        }
        SegmentedButton(
            selected = orderType == OrderType.TAKEAWAY,
            onClick = { onOrderTypeChange(OrderType.TAKEAWAY) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text("Takeaway")
        }
    }
}

@Composable
private fun CartPanel(
    cart: CartState,
    productImages: Map<Long, String?>,
    onOrderTypeChange: (OrderType) -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onUpdateQuantity: (String, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onProceedToCheckout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "PESANAN AKTIF",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Keranjang (${cart.totalQuantity} qty)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (!cart.isEmpty) {
                TextButton(
                    onClick = onClearCart,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Kosongkan", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        OrderTypeSelector(
            orderType = cart.orderType,
            onOrderTypeChange = onOrderTypeChange,
        )

        OutlinedTextField(
            value = cart.customerName,
            onValueChange = onCustomerNameChange,
            label = { Text("Nama pembeli (opsional)") },
            placeholder = { Text("Tulis nama pembeli") },
            trailingIcon = {
                if (cart.customerName.isNotEmpty()) {
                    IconButton(onClick = { onCustomerNameChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Hapus nama pembeli")
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )

        if (cart.isEmpty) {
            EmptyStateView(
                title = "Belum ada pesanan",
                description = "Pilih menu di katalog untuk mulai transaksi.",
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(cart.items, key = { it.lineId }) { item ->
                    CartItemRow(
                        item = item,
                        imagePath = productImages[item.productId],
                        onIncrement = { onUpdateQuantity(item.lineId, +1) },
                        onDecrement = { onUpdateQuantity(item.lineId, -1) },
                        onRemove = { onRemoveItem(item.lineId) },
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "TOTAL PEMBAYARAN",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = RupiahFormatter.format(cart.totalAmount),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Button(
                onClick = onProceedToCheckout,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = "Bayar · ${RupiahFormatter.format(cart.totalAmount)}",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    imagePath: String?,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val imageFile = remember(imagePath) {
        imagePath?.takeIf { it.isNotBlank() }?.let { File(context.filesDir, it) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                if (imageFile != null && imageFile.exists()) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = item.productName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = item.productName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (item.selectedVariants.isNotEmpty()) {
                    Text(
                        text = item.selectedVariants.joinToString(" · ") { it.optionName },
                        style = MaterialTheme.typography.bodyMedium,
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
            Text(
                text = RupiahFormatter.format(item.lineTotal),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedIconButton(
                    onClick = onDecrement,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Kurangi ${item.productName}")
                }
                Text(
                    text = item.quantity.toString(),
                    style = MaterialTheme.typography.titleSmall,
                )
                OutlinedIconButton(
                    onClick = onIncrement,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah ${item.productName}")
                }
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Hapus ${item.productName}",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
