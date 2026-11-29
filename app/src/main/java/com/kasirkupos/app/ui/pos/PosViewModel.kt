package com.kasirkupos.app.ui.pos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasirkupos.app.data.repository.CatalogRepository
import com.kasirkupos.app.data.repository.StoreSettingsRepository
import com.kasirkupos.app.domain.model.Category
import com.kasirkupos.app.domain.model.OrderType
import com.kasirkupos.app.domain.model.Product
import com.kasirkupos.app.domain.model.SelectedVariant
import com.kasirkupos.app.domain.session.CartState
import com.kasirkupos.app.domain.session.CartStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PosUiState(
    val isLoading: Boolean = true,
    val storeName: String = "",
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    val searchQuery: String = "",
    val selectedCategoryId: Long? = null,
    val cart: CartState = CartState(),
    val activeVariantProduct: Product? = null,
) {
    val filteredProducts: List<Product>
        get() = products.filter { product ->
            val matchCategory = selectedCategoryId == null || product.categoryId == selectedCategoryId
            val matchQuery = searchQuery.isBlank() ||
                product.name.contains(searchQuery.trim(), ignoreCase = true)
            matchCategory && matchQuery
        }
}

@HiltViewModel
class PosViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    storeSettingsRepository: StoreSettingsRepository,
    private val cartStateHolder: CartStateHolder,
) : ViewModel() {
    private val filterState = MutableStateFlow(FilterState())

    val uiState: StateFlow<PosUiState> = combine(
        catalogRepository.observeCategories(),
        catalogRepository.observeActiveProducts(),
        storeSettingsRepository.observeSettings(),
        cartStateHolder.state,
        filterState,
    ) { categories, products, settings, cart, filter ->
        PosUiState(
            isLoading = false,
            storeName = settings.storeName,
            categories = categories,
            products = products,
            searchQuery = filter.searchQuery,
            selectedCategoryId = filter.selectedCategoryId,
            cart = cart,
            activeVariantProduct = filter.activeVariantProduct,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PosUiState(),
    )

    fun onSearchChange(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun onSelectCategory(categoryId: Long?) {
        filterState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun onClearSearch() {
        filterState.update { it.copy(searchQuery = "", selectedCategoryId = null) }
    }

    fun onOrderTypeChange(orderType: OrderType) {
        cartStateHolder.setOrderType(orderType)
    }

    fun onCustomerNameChange(name: String) {
        cartStateHolder.setCustomerName(name)
    }

    fun onProductClicked(product: Product): Boolean {
        if (!product.isAvailable || product.isArchived) return false
        if (product.variantGroups.isNotEmpty()) {
            filterState.update { it.copy(activeVariantProduct = product) }
        } else {
            cartStateHolder.addItem(product, emptyList(), "", 1)
        }
        return true
    }

    fun onDismissVariantSheet() {
        filterState.update { it.copy(activeVariantProduct = null) }
    }

    fun onAddConfiguredProduct(
        product: Product,
        selectedVariants: List<SelectedVariant>,
        note: String,
        quantity: Int,
    ) {
        cartStateHolder.addItem(product, selectedVariants, note, quantity)
        filterState.update { it.copy(activeVariantProduct = null) }
    }

    fun onUpdateCartQuantity(lineId: String, delta: Int) {
        cartStateHolder.updateQuantity(lineId, delta)
    }

    fun onRemoveCartItem(lineId: String) {
        cartStateHolder.removeItem(lineId)
    }

    fun onClearCart() {
        cartStateHolder.clear()
    }

    fun toggleProductAvailability(product: Product, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val nextAvailable = !product.isAvailable
            runCatching { catalogRepository.toggleAvailability(product.id, nextAvailable) }
                .onSuccess {
                    val label = if (nextAvailable) "Tersedia" else "Habis"
                    onMessage("${product.name} ditandai $label.")
                }
                .onFailure {
                    onMessage(it.message ?: "Gagal memperbarui ketersediaan menu.")
                }
        }
    }

    private data class FilterState(
        val searchQuery: String = "",
        val selectedCategoryId: Long? = null,
        val activeVariantProduct: Product? = null,
    )
}
