package com.kasirkupos.app.ui.menu

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasirkupos.app.core.storage.LocalImageStorage
import com.kasirkupos.app.data.repository.CatalogRepository
import com.kasirkupos.app.data.repository.VariantGroupDraft
import com.kasirkupos.app.domain.model.Category
import com.kasirkupos.app.domain.model.Product
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.session.SessionStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MenuAvailabilityFilter {
    ALL,
    AVAILABLE,
    OUT_OF_STOCK,
}

data class MenuManagementUiState(
    val isLoading: Boolean = true,
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    val searchQuery: String = "",
    val selectedCategoryId: Long? = null,
    val availabilityFilter: MenuAvailabilityFilter = MenuAvailabilityFilter.ALL,
) {
    val filteredProducts: List<Product>
        get() = products.filter { product ->
            val matchQuery = searchQuery.isBlank() ||
                product.name.contains(searchQuery.trim(), ignoreCase = true)
            val matchCategory = selectedCategoryId == null || product.categoryId == selectedCategoryId
            val matchAvail = when (availabilityFilter) {
                MenuAvailabilityFilter.ALL -> true
                MenuAvailabilityFilter.AVAILABLE -> product.isAvailable
                MenuAvailabilityFilter.OUT_OF_STOCK -> !product.isAvailable
            }
            matchQuery && matchCategory && matchAvail
        }
}

@HiltViewModel
class MenuManagementViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val imageStorage: LocalImageStorage,
    private val sessionStateHolder: SessionStateHolder,
) : ViewModel() {
    private fun ensureOwner(onDenied: (String) -> Unit): Boolean {
        if (sessionStateHolder.state.value.currentUser?.role == UserRole.OWNER) return true
        onDenied("Akses ditolak. Kelola Menu hanya untuk Owner.")
        return false
    }
    private val filter = MutableStateFlow(LocalMenuFilter())

    val uiState: StateFlow<MenuManagementUiState> = combine(
        catalogRepository.observeCategories(),
        catalogRepository.observeActiveProducts(),
        filter,
    ) { categories, products, f ->
        MenuManagementUiState(
            isLoading = false,
            categories = categories,
            products = products,
            searchQuery = f.searchQuery,
            selectedCategoryId = f.selectedCategoryId,
            availabilityFilter = f.availabilityFilter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MenuManagementUiState(),
    )

    fun onSearchChange(q: String) = filter.update { it.copy(searchQuery = q) }
    fun onCategoryFilterChange(id: Long?) = filter.update { it.copy(selectedCategoryId = id) }
    fun onAvailabilityFilterChange(f: MenuAvailabilityFilter) = filter.update { it.copy(availabilityFilter = f) }

    fun toggleProductAvailability(product: Product, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            val next = !product.isAvailable
            runCatching { catalogRepository.toggleAvailability(product.id, next) }
                .onSuccess { onMessage("${product.name} ditandai ${if (next) "Tersedia" else "Habis"}.") }
                .onFailure { onMessage(it.message ?: "Gagal memperbarui status menu.") }
        }
    }

    fun saveCategory(id: Long?, name: String, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            runCatching { catalogRepository.saveCategory(id, name) }
                .onSuccess { onMessage("Kategori berhasil disimpan.") }
                .onFailure { onMessage(it.message ?: "Gagal menyimpan kategori.") }
        }
    }

    fun deleteCategory(category: Category, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            runCatching { catalogRepository.deleteCategory(category.id) }
                .onSuccess { onMessage("Kategori ${category.name} dihapus. Produk dipindahkan ke Tanpa Kategori.") }
                .onFailure { onMessage(it.message ?: "Gagal menghapus kategori.") }
        }
    }

    fun importProductPhoto(uri: Uri, onResult: (String?) -> Unit, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            imageStorage.importFromUri(uri)
                .onSuccess { path ->
                    onResult(path)
                    onMessage("Foto menu berhasil disimpan.")
                }
                .onFailure {
                    onResult(null)
                    onMessage(it.message ?: "Gagal memproses foto.")
                }
        }
    }

    fun saveProduct(
        id: Long?,
        name: String,
        categoryId: Long?,
        basePrice: Long,
        imagePath: String?,
        isAvailable: Boolean,
        variantGroups: List<VariantGroupDraft>,
        onSuccess: () -> Unit,
        onMessage: (String) -> Unit,
    ) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            runCatching {
                catalogRepository.saveProduct(
                    id = id,
                    name = name,
                    categoryId = categoryId,
                    basePrice = basePrice,
                    imagePath = imagePath,
                    isAvailable = isAvailable,
                    variantGroups = variantGroups,
                )
            }
                .onSuccess {
                    onMessage("Menu berhasil disimpan.")
                    onSuccess()
                }
                .onFailure { onMessage(it.message ?: "Gagal menyimpan menu.") }
        }
    }

    fun archiveProduct(product: Product, onSuccess: () -> Unit, onMessage: (String) -> Unit) {
        if (!ensureOwner(onMessage)) return
        viewModelScope.launch {
            runCatching { catalogRepository.archiveProduct(product.id) }
                .onSuccess {
                    onMessage("Menu ${product.name} diarsipkan dari katalog.")
                    onSuccess()
                }
                .onFailure { onMessage(it.message ?: "Gagal menghapus menu.") }
        }
    }

    private data class LocalMenuFilter(
        val searchQuery: String = "",
        val selectedCategoryId: Long? = null,
        val availabilityFilter: MenuAvailabilityFilter = MenuAvailabilityFilter.ALL,
    )
}
