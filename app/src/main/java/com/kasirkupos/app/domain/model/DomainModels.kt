package com.kasirkupos.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class User(
    val id: Long,
    val name: String,
    val role: UserRole,
    val isDefaultPin: Boolean,
    val isActive: Boolean,
)

data class StoreSettings(
    val storeName: String,
    val storeAddress: String,
    val qrisImagePath: String?,
    val bankName: String,
    val bankAccountNumber: String,
    val bankAccountHolder: String,
    val themeMode: ThemeMode,
    val updatedAt: Long,
) {
    val isBankConfigured: Boolean
        get() = bankName.isNotBlank() && bankAccountNumber.isNotBlank() && bankAccountHolder.isNotBlank()

    val isQrisConfigured: Boolean
        get() = !qrisImagePath.isNullOrBlank()
}

data class Category(
    val id: Long,
    val name: String,
    val sortOrder: Int,
)

data class VariantOption(
    val id: Long,
    val groupId: Long,
    val name: String,
    val additionalPrice: Long,
    val sortOrder: Int,
)

data class VariantGroup(
    val id: Long,
    val productId: Long,
    val name: String,
    val isRequired: Boolean,
    val isMultiSelect: Boolean,
    val sortOrder: Int,
    val options: List<VariantOption>,
)

data class Product(
    val id: Long,
    val categoryId: Long?,
    val categoryName: String?,
    val name: String,
    val basePrice: Long,
    val imagePath: String?,
    val isAvailable: Boolean,
    val isArchived: Boolean,
    val variantGroups: List<VariantGroup>,
)

data class SelectedVariant(
    val groupId: Long,
    val groupName: String,
    val optionId: Long,
    val optionName: String,
    val additionalPrice: Long,
)

data class CartItem(
    val lineId: String,
    val productId: Long,
    val productName: String,
    val basePrice: Long,
    val selectedVariants: List<SelectedVariant>,
    val note: String,
    val quantity: Int,
) {
    val unitPrice: Long
        get() = basePrice + selectedVariants.sumOf { it.additionalPrice }

    val lineTotal: Long
        get() = unitPrice * quantity
}

data class OrderItemVariantSnapshot(
    val groupName: String,
    val optionName: String,
    val additionalPrice: Long,
)

data class OrderItemSnapshot(
    val id: Long,
    val productId: Long?,
    val productName: String,
    val basePrice: Long,
    val unitPrice: Long,
    val quantity: Int,
    val lineTotal: Long,
    val note: String,
    val variants: List<OrderItemVariantSnapshot>,
)

data class PaymentRecord(
    val method: PaymentMethod,
    val amountDue: Long,
    val amountPaid: Long,
    val changeAmount: Long,
    val externalRef: String?,
    val metadataJson: String?,
    val paidAt: Long,
)

data class OrderRecord(
    val id: Long,
    val orderNumber: String,
    val orderType: OrderType,
    val status: OrderStatus,
    val subtotal: Long,
    val totalAmount: Long,
    val cashierId: Long,
    val cashierName: String,
    val customerName: String = "",
    val voidReason: String?,
    val voidedById: Long?,
    val voidedAt: Long?,
    val createdAt: Long,
    val items: List<OrderItemSnapshot>,
    val payment: PaymentRecord?,
)

data class PaymentMethodSummary(
    val method: PaymentMethod,
    val totalRevenue: Long,
    val transactionCount: Int,
)

data class TopProductSummary(
    val productName: String,
    val totalQty: Int,
    val totalRevenue: Long,
)

data class ReportSummary(
    val totalRevenue: Long,
    val transactionCount: Int,
    val averageOrderValue: Long,
    val paymentBreakdown: List<PaymentMethodSummary>,
    val topProducts: List<TopProductSummary>,
)

@Serializable
data class BackupManifest(
    @SerialName("app_version") val appVersion: String,
    @SerialName("db_version") val dbVersion: Int,
    @SerialName("created_at") val createdAt: Long,
)
