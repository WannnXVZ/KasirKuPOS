package com.kasirkupos.app.data.repository

import com.kasirkupos.app.data.local.PosDatabaseProvider
import com.kasirkupos.app.data.local.entity.CategoryEntity
import com.kasirkupos.app.data.local.entity.ProductEntity
import com.kasirkupos.app.data.local.entity.ProductWithDetails
import com.kasirkupos.app.data.local.entity.VariantGroupEntity
import com.kasirkupos.app.data.local.entity.VariantOptionEntity
import com.kasirkupos.app.domain.model.Category
import com.kasirkupos.app.domain.model.Product
import com.kasirkupos.app.domain.model.VariantGroup
import com.kasirkupos.app.domain.model.VariantOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class VariantGroupDraft(
    val name: String,
    val isRequired: Boolean,
    val isMultiSelect: Boolean,
    val options: List<VariantOptionDraft>,
)

data class VariantOptionDraft(
    val name: String,
    val additionalPrice: Long,
)

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class CatalogRepository @Inject constructor(
    private val databaseProvider: PosDatabaseProvider,
) {
    fun observeCategories(): Flow<List<Category>> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().categoryDao().observeAll().map { list ->
                list.map { Category(id = it.id, name = it.name, sortOrder = it.sortOrder) }
            }
        }

    fun observeActiveProducts(): Flow<List<Product>> =
        databaseProvider.generation.flatMapLatest {
            databaseProvider.get().productDao().observeActiveProductsWithDetails().map { list ->
                list.map { it.toDomain() }
            }
        }

    suspend fun getProductById(productId: Long): Product? =
        databaseProvider.get().productDao().getProductWithDetails(productId)?.toDomain()

    suspend fun saveCategory(id: Long?, name: String): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Nama kategori wajib diisi." }
        val now = System.currentTimeMillis()
        val dao = databaseProvider.get().categoryDao()
        return if (id == null || id == 0L) {
            val nextSort = dao.getAll().size
            dao.insert(CategoryEntity(name = trimmed, sortOrder = nextSort, createdAt = now, updatedAt = now))
        } else {
            val existing = dao.getAll().firstOrNull { it.id == id }
            dao.update(
                CategoryEntity(
                    id = id,
                    name = trimmed,
                    sortOrder = existing?.sortOrder ?: 0,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                ),
            )
            id
        }
    }

    suspend fun deleteCategory(categoryId: Long) {
        // ON DELETE SET NULL moves linked products to "Tanpa Kategori" without touching order history
        databaseProvider.get().categoryDao().deleteById(categoryId)
    }

    suspend fun saveProduct(
        id: Long?,
        name: String,
        categoryId: Long?,
        basePrice: Long,
        imagePath: String?,
        isAvailable: Boolean,
        variantGroups: List<VariantGroupDraft>,
    ): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Nama menu wajib diisi." }
        require(basePrice >= 0L) { "Harga dasar tidak boleh negatif." }
        val now = System.currentTimeMillis()
        val dao = databaseProvider.get().productDao()
        val productId = if (id == null || id == 0L) {
            dao.insertProduct(
                ProductEntity(
                    categoryId = categoryId,
                    name = trimmed,
                    basePrice = basePrice,
                    imagePath = imagePath,
                    isAvailable = isAvailable,
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        } else {
            val existing = dao.getProductWithDetails(id)?.product
            dao.updateProduct(
                ProductEntity(
                    id = id,
                    categoryId = categoryId,
                    name = trimmed,
                    basePrice = basePrice,
                    imagePath = imagePath,
                    isAvailable = isAvailable,
                    isArchived = existing?.isArchived ?: false,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                ),
            )
            id
        }

        val mappedGroups = variantGroups
            .filter { it.name.isNotBlank() && it.options.any { opt -> opt.name.isNotBlank() } }
            .mapIndexed { gIdx, g ->
                val groupEntity = VariantGroupEntity(
                    productId = productId,
                    name = g.name.trim(),
                    isRequired = g.isRequired,
                    isMultiSelect = g.isMultiSelect,
                    sortOrder = gIdx,
                )
                val optionEntities = g.options
                    .filter { it.name.isNotBlank() }
                    .mapIndexed { oIdx, o ->
                        VariantOptionEntity(
                            groupId = 0,
                            name = o.name.trim(),
                            additionalPrice = o.additionalPrice.coerceAtLeast(0L),
                            sortOrder = oIdx,
                        )
                    }
                groupEntity to optionEntities
            }
        dao.replaceVariantsForProduct(productId, mappedGroups)
        return productId
    }

    suspend fun toggleAvailability(productId: Long, isAvailable: Boolean) {
        databaseProvider.get().productDao().updateAvailability(productId, isAvailable, System.currentTimeMillis())
    }

    suspend fun archiveProduct(productId: Long) {
        databaseProvider.get().productDao().archiveProduct(productId, System.currentTimeMillis())
    }

    private fun ProductWithDetails.toDomain() = Product(
        id = product.id,
        categoryId = product.categoryId,
        categoryName = category?.name,
        name = product.name,
        basePrice = product.basePrice,
        imagePath = product.imagePath,
        isAvailable = product.isAvailable,
        isArchived = product.isArchived,
        variantGroups = variantGroups
            .sortedBy { it.group.sortOrder }
            .map { g ->
                VariantGroup(
                    id = g.group.id,
                    productId = g.group.productId,
                    name = g.group.name,
                    isRequired = g.group.isRequired,
                    isMultiSelect = g.group.isMultiSelect,
                    sortOrder = g.group.sortOrder,
                    options = g.options
                        .sortedBy { it.sortOrder }
                        .map { o ->
                            VariantOption(
                                id = o.id,
                                groupId = o.groupId,
                                name = o.name,
                                additionalPrice = o.additionalPrice,
                                sortOrder = o.sortOrder,
                            )
                        },
                )
            },
    )
}
