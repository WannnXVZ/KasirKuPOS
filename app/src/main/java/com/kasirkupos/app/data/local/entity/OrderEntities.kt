package com.kasirkupos.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "orders",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["cashier_id"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["voided_by_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["order_number"], unique = true),
        Index(value = ["status", "created_at"]),
        Index(value = ["cashier_id"]),
        Index(value = ["voided_by_id"]),
    ],
)
data class OrderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "order_number")
    val orderNumber: String,
    @ColumnInfo(name = "order_type")
    val orderType: String,
    val status: String,
    val subtotal: Long,
    @ColumnInfo(name = "total_amount")
    val totalAmount: Long,
    @ColumnInfo(name = "cashier_id")
    val cashierId: Long,
    @ColumnInfo(name = "cashier_name_snapshot")
    val cashierNameSnapshot: String,
    @ColumnInfo(name = "customer_name", defaultValue = "")
    val customerName: String = "",
    @ColumnInfo(name = "void_reason")
    val voidReason: String? = null,
    @ColumnInfo(name = "voided_by_id")
    val voidedById: Long? = null,
    @ColumnInfo(name = "voided_at")
    val voidedAt: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["order_id"]),
        Index(value = ["product_id"]),
    ],
)
data class OrderItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "order_id")
    val orderId: Long,
    @ColumnInfo(name = "product_id")
    val productId: Long? = null,
    @ColumnInfo(name = "product_name_snapshot")
    val productNameSnapshot: String,
    @ColumnInfo(name = "base_price_snapshot")
    val basePriceSnapshot: Long,
    @ColumnInfo(name = "unit_price_snapshot")
    val unitPriceSnapshot: Long,
    val quantity: Int,
    @ColumnInfo(name = "line_total")
    val lineTotal: Long,
    val note: String = "",
)

@Entity(
    tableName = "order_item_variants",
    foreignKeys = [
        ForeignKey(
            entity = OrderItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_item_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["order_item_id"])],
)
data class OrderItemVariantEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "order_item_id")
    val orderItemId: Long,
    @ColumnInfo(name = "group_name_snapshot")
    val groupNameSnapshot: String,
    @ColumnInfo(name = "option_name_snapshot")
    val optionNameSnapshot: String,
    @ColumnInfo(name = "additional_price_snapshot")
    val additionalPriceSnapshot: Long,
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["order_id"], unique = true)],
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "order_id")
    val orderId: Long,
    val method: String,
    @ColumnInfo(name = "amount_due")
    val amountDue: Long,
    @ColumnInfo(name = "amount_paid")
    val amountPaid: Long,
    @ColumnInfo(name = "change_amount")
    val changeAmount: Long,
    @ColumnInfo(name = "external_ref")
    val externalRef: String? = null,
    @ColumnInfo(name = "metadata_json")
    val metadataJson: String? = null,
    @ColumnInfo(name = "paid_at")
    val paidAt: Long,
)

data class VariantGroupWithOptions(
    @Embedded val group: VariantGroupEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "group_id",
    )
    val options: List<VariantOptionEntity>,
)

data class ProductWithDetails(
    @Embedded val product: ProductEntity,
    @Relation(
        parentColumn = "category_id",
        entityColumn = "id",
    )
    val category: CategoryEntity?,
    @Relation(
        entity = VariantGroupEntity::class,
        parentColumn = "id",
        entityColumn = "product_id",
    )
    val variantGroups: List<VariantGroupWithOptions>,
)

data class OrderItemWithVariants(
    @Embedded val item: OrderItemEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "order_item_id",
    )
    val variants: List<OrderItemVariantEntity>,
)

data class OrderWithDetails(
    @Embedded val order: OrderEntity,
    @Relation(
        entity = OrderItemEntity::class,
        parentColumn = "id",
        entityColumn = "order_id",
    )
    val items: List<OrderItemWithVariants>,
    @Relation(
        parentColumn = "id",
        entityColumn = "order_id",
    )
    val payment: PaymentEntity?,
)
