package com.kasirkupos.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.window.core.layout.WindowSizeClass
import com.kasirkupos.app.core.ui.StatusBadge
import com.kasirkupos.app.data.repository.StoreSettingsRepository
import com.kasirkupos.app.data.repository.UserRepository
import com.kasirkupos.app.domain.model.ThemeMode
import com.kasirkupos.app.domain.model.UserRole
import com.kasirkupos.app.domain.session.CartStateHolder
import com.kasirkupos.app.domain.session.SessionState
import com.kasirkupos.app.domain.session.SessionStateHolder
import com.kasirkupos.app.domain.usecase.AuthResult
import com.kasirkupos.app.domain.usecase.PinAuthUseCase
import com.kasirkupos.app.ui.checkout.CheckoutScreen
import com.kasirkupos.app.ui.checkout.TransactionSuccessScreen
import com.kasirkupos.app.ui.history.HistoryScreen
import com.kasirkupos.app.ui.login.LoginScreen
import com.kasirkupos.app.ui.login.QuickRoleSwitchDialog
import com.kasirkupos.app.ui.menu.MenuManagementScreen
import com.kasirkupos.app.ui.pos.PosScreen
import com.kasirkupos.app.ui.report.ReportsScreen
import com.kasirkupos.app.ui.settings.SettingsScreen
import com.kasirkupos.app.ui.theme.KasirKuPOSTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppShellState(
    val session: SessionState = SessionState(),
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val storeName: String = "KasirKuPOS",
    val switchError: String? = null,
)

@HiltViewModel
class AppShellViewModel @Inject constructor(
    private val sessionStateHolder: SessionStateHolder,
    private val cartStateHolder: CartStateHolder,
    storeSettingsRepository: StoreSettingsRepository,
    private val userRepository: UserRepository,
    private val pinAuthUseCase: PinAuthUseCase,
) : ViewModel() {
    private val switchError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AppShellState> = combine(
        sessionStateHolder.state,
        storeSettingsRepository.observeSettings(),
        switchError,
    ) { session, settings, err ->
        AppShellState(
            session = session,
            themeMode = settings.themeMode,
            storeName = settings.storeName,
            switchError = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppShellState(),
    )

    fun switchToOwner(ownerPin: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = pinAuthUseCase.quickSwitchToOwner(ownerPin)) {
                is AuthResult.Success -> {
                    switchError.value = null
                    onSuccess()
                }
                is AuthResult.Error -> switchError.value = res.message
            }
        }
    }

    fun clearSwitchError() {
        switchError.value = null
    }

    fun returnToCashierOrLogout(
        onPrepareCashierRoute: () -> Unit,
        onSwitchedToCashier: () -> Unit,
        onRequireLogin: () -> Unit,
    ) {
        viewModelScope.launch {
            val prevCashier = sessionStateHolder.state.value.previousCashier
            val liveCashier = prevCashier?.let { userRepository.getEntityById(it.id) }
            if (prevCashier != null && liveCashier != null && liveCashier.isActive) {
                onPrepareCashierRoute()
                sessionStateHolder.switchBackToCashier(
                    prevCashier.copy(name = liveCashier.name, isActive = liveCashier.isActive),
                )
                onSwitchedToCashier()
            } else {
                cartStateHolder.clear()
                sessionStateHolder.logout()
                onRequireLogin()
            }
        }
    }

    fun logout() {
        cartStateHolder.clear()
        sessionStateHolder.logout()
    }
}

private data class NavDestinationItem(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val ownerOnly: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosAppRoot(
    viewModel: AppShellViewModel = hiltViewModel(),
) {
    val shellState by viewModel.uiState.collectAsStateWithLifecycle()
    val darkTheme = when (shellState.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    KasirKuPOSTheme(darkTheme = darkTheme) {
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        val coroutineScope = rememberCoroutineScope()
        var showQuickSwitchDialog by remember { mutableStateOf(false) }

        val showMessage: (String) -> Unit = { msg ->
            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
        }

        val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
        val isMediumOrWider = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
        val isExpanded = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
        val isCompact = !isMediumOrWider
        val posGridColumns = if (isExpanded) 3 else 2

        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val isOnAuthOrCheckout = currentDestination == null ||
            currentDestination.hasRoute<LoginRoute>() ||
            currentDestination.hasRoute<CheckoutRoute>() ||
            currentDestination.hasRoute<TransactionSuccessRoute>()

        val currentUser = shellState.session.currentUser
        val isOwner = currentUser?.role == UserRole.OWNER

        LaunchedEffect(currentUser, currentDestination) {
            if (currentUser == null && currentDestination != null && !currentDestination.hasRoute<LoginRoute>()) {
                navController.navigate(LoginRoute) {
                    popUpTo(0) { inclusive = true }
                }
            }
        }

        val navItems = remember(isOwner) {
            if (isOwner) {
                listOf(
                    NavDestinationItem(PosRoute, "Kasir", Icons.Default.PointOfSale, ownerOnly = false),
                    NavDestinationItem(HistoryRoute, "Riwayat", Icons.Default.History, ownerOnly = false),
                    NavDestinationItem(ReportsRoute, "Laporan", Icons.Default.Assessment, ownerOnly = true),
                    NavDestinationItem(MenuManagementRoute, "Menu", Icons.Default.RestaurantMenu, ownerOnly = true),
                    NavDestinationItem(SettingsRoute, "Pengaturan", Icons.Default.Settings, ownerOnly = true),
                )
            } else {
                listOf(
                    NavDestinationItem(PosRoute, "Kasir", Icons.Default.PointOfSale, ownerOnly = false),
                    NavDestinationItem(HistoryRoute, "Riwayat", Icons.Default.History, ownerOnly = false),
                )
            }
        }

        val navigateTopLevel: (Any) -> Unit = { destination ->
            navController.navigate(destination) {
                popUpTo(PosRoute) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        val screenTitle = when {
            currentDestination?.hasRoute<PosRoute>() == true -> shellState.storeName.ifBlank { "Kasir" }
            currentDestination?.hasRoute<HistoryRoute>() == true -> "Riwayat Transaksi"
            currentDestination?.hasRoute<ReportsRoute>() == true -> "Laporan Omzet"
            currentDestination?.hasRoute<MenuManagementRoute>() == true -> "Kelola Menu"
            currentDestination?.hasRoute<SettingsRoute>() == true -> "Pengaturan Toko"
            else -> "KasirKuPOS"
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!isOnAuthOrCheckout && currentUser != null) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = screenTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusBadge(
                                    text = if (isOwner) "OWNER" else "KASIR",
                                    containerColor = if (isOwner) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (isOwner) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        },
                        actions = {
                            if (isOwner) {
                                IconButton(
                                    onClick = {
                                        viewModel.returnToCashierOrLogout(
                                            onPrepareCashierRoute = {
                                                if (currentDestination?.hasRoute<MenuManagementRoute>() == true ||
                                                    currentDestination?.hasRoute<ReportsRoute>() == true ||
                                                    currentDestination?.hasRoute<SettingsRoute>() == true
                                                ) {
                                                    navigateTopLevel(PosRoute)
                                                }
                                            },
                                            onSwitchedToCashier = {
                                                showMessage("Beralih ke mode Kasir.")
                                            },
                                            onRequireLogin = {
                                                navController.navigate(LoginRoute) {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            },
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = "Kembali ke mode Kasir")
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        viewModel.clearSwitchError()
                                        showQuickSwitchDialog = true
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Ganti ke mode Owner")
                                }
                            }
                            IconButton(
                                onClick = {
                                    viewModel.logout()
                                    navController.navigate(LoginRoute) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar akun")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                }
            },
            bottomBar = {
                if (!isOnAuthOrCheckout && isCompact && currentUser != null) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                            )
                        }
                        if (!isOwner) {
                            NavigationBarItem(
                                selected = false,
                                onClick = {
                                    viewModel.clearSwitchError()
                                    showQuickSwitchDialog = true
                                },
                                icon = { Icon(Icons.Default.SwapHoriz, contentDescription = "Ganti ke Owner") },
                                label = { Text("Owner", maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (!isOnAuthOrCheckout && !isCompact && currentUser != null) {
                    PosSidebar(
                        storeName = shellState.storeName.ifBlank { "KasirKuPOS" },
                        userName = currentUser.name,
                        isOwner = isOwner,
                        navItems = navItems,
                        isRouteSelected = { route -> currentDestination?.hasRoute(route::class) == true },
                        onNavigate = navigateTopLevel,
                        onQuickSwitchOwner = {
                            viewModel.clearSwitchError()
                            showQuickSwitchDialog = true
                        },
                        onReturnCashierOrLogout = {
                            viewModel.returnToCashierOrLogout(
                                onPrepareCashierRoute = {
                                    if (currentDestination?.hasRoute<MenuManagementRoute>() == true ||
                                        currentDestination?.hasRoute<ReportsRoute>() == true ||
                                        currentDestination?.hasRoute<SettingsRoute>() == true
                                    ) {
                                        navigateTopLevel(PosRoute)
                                    }
                                },
                                onSwitchedToCashier = {
                                    showMessage("Beralih ke mode Kasir.")
                                },
                                onRequireLogin = {
                                    navController.navigate(LoginRoute) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                            )
                        },
                        onLogout = {
                            viewModel.logout()
                            navController.navigate(LoginRoute) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = LoginRoute,
                    ) {
                        composable<LoginRoute> {
                            LoginScreen(
                                onLoginSuccess = {
                                    navController.navigate(PosRoute) {
                                        popUpTo<LoginRoute> { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable<PosRoute> {
                            PosScreen(
                                isSplitScreen = !isCompact,
                                gridColumns = posGridColumns,
                                onProceedToCheckout = { navController.navigate(CheckoutRoute) },
                                onShowMessage = showMessage,
                            )
                        }
                        composable<CheckoutRoute> {
                            CheckoutScreen(
                                onBack = { navController.popBackStack() },
                                onOpenSettings = {
                                    if (isOwner) {
                                        navigateTopLevel(SettingsRoute)
                                    } else {
                                        showMessage("Pengaturan hanya dapat dibuka oleh Owner.")
                                    }
                                },
                                onCheckoutSuccess = { orderId ->
                                    navController.navigate(TransactionSuccessRoute(orderId)) {
                                        popUpTo<PosRoute> { inclusive = false }
                                    }
                                },
                                onShowMessage = showMessage,
                            )
                        }
                        composable<TransactionSuccessRoute> { entry ->
                            val args = entry.toRoute<TransactionSuccessRoute>()
                            TransactionSuccessScreen(
                                orderId = args.orderId,
                                onNewOrder = {
                                    navController.navigate(PosRoute) {
                                        popUpTo<PosRoute> { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable<HistoryRoute> {
                            HistoryScreen(
                                isSplitScreen = isExpanded,
                                onShowMessage = showMessage,
                            )
                        }
                        composable<MenuManagementRoute> {
                            OwnerOnlyGuard(
                                isOwner = isOwner,
                                onDenied = {
                                    showMessage("Akses ditolak. Kelola Menu khusus untuk Owner.")
                                    navigateTopLevel(PosRoute)
                                },
                            ) {
                                MenuManagementScreen(
                                    isCompact = isCompact,
                                    onShowMessage = showMessage,
                                )
                            }
                        }
                        composable<ReportsRoute> {
                            OwnerOnlyGuard(
                                isOwner = isOwner,
                                onDenied = {
                                    showMessage("Akses ditolak. Laporan Omzet khusus untuk Owner.")
                                    navigateTopLevel(PosRoute)
                                },
                            ) {
                                ReportsScreen(
                                    isWideLayout = !isCompact,
                                    onShowMessage = showMessage,
                                )
                            }
                        }
                        composable<SettingsRoute> {
                            OwnerOnlyGuard(
                                isOwner = isOwner,
                                onDenied = {
                                    showMessage("Akses ditolak. Pengaturan Toko khusus untuk Owner.")
                                    navigateTopLevel(PosRoute)
                                },
                            ) {
                                SettingsScreen(
                                    isExpandedLayout = isExpanded,
                                    onRestoreCompleted = {
                                        navController.navigate(LoginRoute) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onShowMessage = showMessage,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showQuickSwitchDialog) {
            QuickRoleSwitchDialog(
                errorMessage = shellState.switchError,
                onConfirmOwnerPin = { pin ->
                    viewModel.switchToOwner(pin) {
                        showQuickSwitchDialog = false
                        showMessage("Mode Owner aktif. Keranjang pesanan tetap tersimpan.")
                    }
                },
                onDismiss = {
                    showQuickSwitchDialog = false
                    viewModel.clearSwitchError()
                },
            )
        }
    }
}

@Composable
private fun PosSidebar(
    storeName: String,
    userName: String,
    isOwner: Boolean,
    navItems: List<NavDestinationItem>,
    isRouteSelected: (Any) -> Boolean,
    onNavigate: (Any) -> Unit,
    onQuickSwitchOwner: () -> Unit,
    onReturnCashierOrLogout: () -> Unit,
    onLogout: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(208.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = storeName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = storeName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "POINT OF SALE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.size(6.dp))

                navItems.forEach { item ->
                    val selected = isRouteSelected(item.route)
                    SidebarNavPill(
                        label = item.label,
                        icon = item.icon,
                        selected = selected,
                        onClick = { onNavigate(item.route) },
                    )
                }

                if (!isOwner) {
                    SidebarNavPill(
                        label = "Mode Owner",
                        icon = Icons.Default.SwapHoriz,
                        selected = false,
                        onClick = onQuickSwitchOwner,
                    )
                } else {
                    SidebarNavPill(
                        label = "Mode Kasir",
                        icon = Icons.Default.Lock,
                        selected = false,
                        onClick = onReturnCashierOrLogout,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = userName.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isOwner) "Owner" else "Kasir",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable(onClick = onLogout)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Keluar akun",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Keluar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarNavPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OwnerOnlyGuard(
    isOwner: Boolean,
    onDenied: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (isOwner) {
        content()
    } else {
        LaunchedEffect(Unit) {
            onDenied()
        }
    }
}
