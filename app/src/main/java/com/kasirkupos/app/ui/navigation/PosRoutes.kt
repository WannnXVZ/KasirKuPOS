package com.kasirkupos.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object LoginRoute

@Serializable
data object PosRoute

@Serializable
data object CheckoutRoute

@Serializable
data class TransactionSuccessRoute(val orderId: Long)

@Serializable
data object HistoryRoute

@Serializable
data class OrderDetailRoute(val orderId: Long)

@Serializable
data object MenuManagementRoute

@Serializable
data object ReportsRoute

@Serializable
data object SettingsRoute
