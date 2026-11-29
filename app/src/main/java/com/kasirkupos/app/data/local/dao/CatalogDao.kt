package com.kasirkupos.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.kasirkupos.app.data.local.entity.CategoryEntity
import com.kasirkupos.app.data.local.entity.ProductEntity
import com.kasirkupos.app.data.local.entity.ProductWithDetails
import com.kasirkupos.app.data.local.entity.VariantGroupEntity
import com.kasirkupos.app.data.local.entity.VariantOptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sort_order ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sort_order ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteById(categoryId: Long)
}

@Dao
interface ProductDao {
    @Transaction
    @Query("SELECT * FROM products WHERE is_archived = 0 ORDER BY name ASC")
    fun observeActiveProductsWithDetails(): Flow<List<ProductWithDetails>>

    @Transaction
    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductWithDetails(productId: Long): ProductWithDetails?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET is_available = :isAvailable, updated_at = :updatedAt WHERE id = :productId")
    suspend fun updateAvailability(productId: Long, isAvailable: Boolean, updatedAt: Long)

    @Query("UPDATE products SET is_archived = 1, is_available = 0, updated_at = :updatedAt WHERE id = :productId")
    suspend fun archiveProduct(productId: Long, updatedAt: Long)

    @Query("UPDATE products SET image_path = :imagePath WHERE name = :productName AND (image_path IS NULL OR image_path = '')")
    suspend fun assignSeedImageIfMissing(productName: String, imagePath: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVariantGroup(group: VariantGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVariantOptions(options: List<VariantOptionEntity>)

    @Query("DELETE FROM variant_groups WHERE product_id = :productId")
    suspend fun deleteVariantGroupsByProduct(productId: Long)

    @Transaction
    suspend fun replaceVariantsForProduct(
        productId: Long,
        groupsWithOptions: List<Pair<VariantGroupEntity, List<VariantOptionEntity>>>,
    ) {
        deleteVariantGroupsByProduct(productId)
        groupsWithOptions.forEachIndexed { groupIdx, (group, options) ->
            val groupId = insertVariantGroup(
                group.copy(id = 0, productId = productId, sortOrder = groupIdx),
            )
            if (options.isNotEmpty()) {
                insertVariantOptions(
                    options.mapIndexed { optIdx, opt ->
                        opt.copy(id = 0, groupId = groupId, sortOrder = optIdx)
                    },
                )
            }
        }
    }
}
