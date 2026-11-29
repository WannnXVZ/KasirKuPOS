package com.kasirkupos.app.domain.model

enum class UserRole {
    OWNER,
    CASHIER,
}

enum class OrderType {
    DINE_IN,
    TAKEAWAY,
}

enum class OrderStatus {
    COMPLETED,
    VOID,
}

enum class PaymentMethod {
    CASH,
    TRANSFER,
    QRIS_STATIC,
    QRIS_DYNAMIC,
}

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
}
