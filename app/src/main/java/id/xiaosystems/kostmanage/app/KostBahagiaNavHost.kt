package id.xiaosystems.kostmanage.app

import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.xiaosystems.kostmanage.R
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.core.ui.theme.KostOpenSansFontFamily
import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import id.xiaosystems.kostmanage.feature.home.HomeScreen
import id.xiaosystems.kostmanage.feature.home.SetupScreen
import id.xiaosystems.kostmanage.feature.invoices.InvoiceDetailScreen
import id.xiaosystems.kostmanage.feature.invoices.InvoicesScreen
import id.xiaosystems.kostmanage.feature.leases.LeaseDetailScreen
import id.xiaosystems.kostmanage.feature.leases.NewLeaseScreen
import id.xiaosystems.kostmanage.feature.payments.BatchPaymentScreen
import id.xiaosystems.kostmanage.feature.payments.CashOutflowScreen
import id.xiaosystems.kostmanage.feature.payments.ReceiptScreen
import id.xiaosystems.kostmanage.feature.payments.RecordPaymentScreen
import id.xiaosystems.kostmanage.feature.reports.HistoryScreen
import id.xiaosystems.kostmanage.feature.reports.ReportsScreen
import id.xiaosystems.kostmanage.feature.rooms.RoomDetailScreen
import id.xiaosystems.kostmanage.feature.rooms.RoomFormScreen
import id.xiaosystems.kostmanage.feature.rooms.RoomsScreen
import id.xiaosystems.kostmanage.feature.settings.BackupRestoreScreen
import id.xiaosystems.kostmanage.feature.settings.CreditsScreen
import id.xiaosystems.kostmanage.feature.settings.HelpScreen
import id.xiaosystems.kostmanage.feature.settings.MoreScreen
import id.xiaosystems.kostmanage.feature.settings.SettingsScreen
import id.xiaosystems.kostmanage.feature.tenants.TenantDetailScreen
import id.xiaosystems.kostmanage.feature.tenants.TenantFormScreen
import id.xiaosystems.kostmanage.feature.tenants.TenantsScreen
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private sealed interface MetaLoadState {
    data object Loading : MetaLoadState
    data object Missing : MetaLoadState
    data class Ready(val meta: AppMetaEntity) : MetaLoadState
}

private enum class TopTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Beranda", Icons.Rounded.Home),
    ROOMS("rooms", "Kamar", Icons.Rounded.MeetingRoom),
    INVOICES("invoices", "Tagihan", Icons.AutoMirrored.Rounded.ReceiptLong),
    MORE("more", "Lainnya", Icons.Rounded.MoreHoriz)
}

@Composable
fun KostBahagiaRoot(
    container: AppContainer,
    splashDurationMillis: Long = 1350L
) {
    val metaState by remember(container) {
        container.db.appMetaDao().observeMeta().map { meta ->
            if (meta == null) MetaLoadState.Missing else MetaLoadState.Ready(meta)
        }
    }.collectAsStateWithLifecycle(initialValue = MetaLoadState.Loading)

    var splashElapsed by remember { mutableStateOf(splashDurationMillis <= 0L) }
    LaunchedEffect(splashDurationMillis) {
        if (splashDurationMillis > 0L) {
            delay(splashDurationMillis)
            splashElapsed = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val uiPhase: Any = if (!splashElapsed || metaState == MetaLoadState.Loading) {
        MetaLoadState.Loading
    } else {
        metaState
    }

    Crossfade(targetState = uiPhase, label = "root_transition") { phase ->
        when (phase) {
            MetaLoadState.Loading -> {
                XiaoSplashScreen()
            }
            MetaLoadState.Missing -> {
                Scaffold(
                    containerColor = KostColors.Background,
                    snackbarHost = { KostSnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding).imePadding()) {
                        SetupScreen(
                            container = container,
                            onSetupComplete = {},
                            onShowMessage = showMessage
                        )
                    }
                }
            }
            is MetaLoadState.Ready -> {
                MainAppNavigation(
                    container = container,
                    meta = phase.meta,
                    snackbarHostState = snackbarHostState,
                    onShowMessage = showMessage
                )
            }
        }
    }
}

@Composable
private fun XiaoSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0678B6), Color(0xFF045D91))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                shadowElevation = 10.dp,
                color = Color(0xFF0678B6),
                modifier = Modifier.size(136.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_xiao_systems),
                    contentDescription = "Logo Xiao Systems",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "Xiao Kost Manage",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Aplikasi Manajemen Kost Terpadu",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(26.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
                color = Color.White.copy(alpha = 0.9f)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "by Xiao Systems",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "xiaosystems.id",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun MainAppNavigation(
    container: AppContainer,
    meta: AppMetaEntity,
    snackbarHostState: SnackbarHostState,
    onShowMessage: (String) -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val topRoutes = remember { TopTab.entries.map { it.route }.toSet() }
    val scope = rememberCoroutineScope()

    val navigateToTab: (TopTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            runCatching { container.reconcileInvoices() }
        }
    }

    Scaffold(
        containerColor = KostColors.Background,
        contentWindowInsets = WindowInsets.navigationBars,
        snackbarHost = { KostSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute in topRoutes) {
                KostBottomNavigationBar(
                    currentRoute = currentRoute,
                    onSelectTab = navigateToTab,
                    onOpenPay = {
                        navController.navigate("record_payment?invoiceId=&replacesId=")
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopTab.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            composable(TopTab.HOME.route) {
                HomeScreen(
                    container = container,
                    meta = meta,
                    onOpenRecordPayment = { invoiceId ->
                        val encoded = Uri.encode(invoiceId ?: "")
                        navController.navigate("record_payment?invoiceId=$encoded&replacesId=")
                    },
                    onOpenNewLease = { roomId, mode ->
                        navController.navigate("new_lease?roomId=${Uri.encode(roomId ?: "")}&mode=${Uri.encode(mode)}")
                    },
                    onOpenLeaseDetail = { leaseId -> navController.navigate("lease_detail/$leaseId") },
                    onOpenTenants = { navController.navigate("tenants") },
                    onOpenBackup = { navController.navigate("backup_restore") },
                    onOpenRoomsTab = { navigateToTab(TopTab.ROOMS) },
                    onOpenInvoicesTab = { navigateToTab(TopTab.INVOICES) },
                    onOpenHistory = { navController.navigate("history") },
                    onOpenReports = { navController.navigate("reports") },
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenHelp = { navController.navigate("help") },
                    onOpenInvoiceDetail = { invId -> navController.navigate("invoice_detail/$invId") },
                    onOpenAddRoom = { navController.navigate("room_form?roomId=") },
                    onOpenCashOutflow = { navController.navigate("cash_outflow") },
                    onShowMessage = onShowMessage
                )
            }

            composable(TopTab.ROOMS.route) {
                RoomsScreen(
                    container = container,
                    onOpenRoomDetail = { roomId -> navController.navigate("room_detail/$roomId") },
                    onOpenAddRoom = { navController.navigate("room_form?roomId=") }
                )
            }

            composable(TopTab.INVOICES.route) {
                InvoicesScreen(
                    container = container,
                    onOpenInvoiceDetail = { invId -> navController.navigate("invoice_detail/$invId") },
                    onOpenRecordPayment = { invId ->
                        navController.navigate("record_payment?invoiceId=${Uri.encode(invId)}&replacesId=")
                    },
                    onOpenNewLease = { navController.navigate("new_lease?roomId=&mode=ACTIVE") }
                )
            }

            composable(TopTab.MORE.route) {
                MoreScreen(
                    container = container,
                    meta = meta,
                    onOpenRoomsTab = { navigateToTab(TopTab.ROOMS) },
                    onOpenInvoicesTab = { navigateToTab(TopTab.INVOICES) },
                    onOpenTenants = { navController.navigate("tenants") },
                    onOpenHistory = { navController.navigate("history") },
                    onOpenReports = { navController.navigate("reports") },
                    onOpenBackupRestore = { navController.navigate("backup_restore") },
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenHelp = { navController.navigate("help") },
                    onOpenCredits = { navController.navigate("credits") }
                )
            }

            composable("room_detail/{roomId}") { backStack ->
                val roomId = backStack.arguments?.getString("roomId") ?: return@composable
                RoomDetailScreen(
                    container = container,
                    roomId = roomId,
                    onBack = { navController.popBackStack() },
                    onEditRoom = { id -> navController.navigate("room_form?roomId=${Uri.encode(id)}") },
                    onStartLease = { id, mode ->
                        navController.navigate("new_lease?roomId=${Uri.encode(id)}&mode=${Uri.encode(mode)}")
                    },
                    onOpenLeaseDetail = { leaseId -> navController.navigate("lease_detail/$leaseId") },
                    onShowMessage = onShowMessage
                )
            }

            composable(
                route = "room_form?roomId={roomId}",
                arguments = listOf(navArgument("roomId") { type = NavType.StringType; defaultValue = "" })
            ) { backStack ->
                val raw = backStack.arguments?.getString("roomId").orEmpty()
                RoomFormScreen(
                    container = container,
                    roomId = raw.ifBlank { null },
                    onBack = { navController.popBackStack() },
                    onSaved = { savedId ->
                        navController.popBackStack()
                        if (raw.isBlank()) {
                            navController.navigate("room_detail/$savedId")
                        }
                    },
                    onShowMessage = onShowMessage
                )
            }

            composable("tenants") {
                TenantsScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenTenantDetail = { id -> navController.navigate("tenant_detail/$id") },
                    onOpenAddTenant = { navController.navigate("tenant_form?tenantId=") }
                )
            }

            composable("tenant_detail/{tenantId}") { backStack ->
                val tenantId = backStack.arguments?.getString("tenantId") ?: return@composable
                TenantDetailScreen(
                    container = container,
                    tenantId = tenantId,
                    onBack = { navController.popBackStack() },
                    onEditTenant = { id -> navController.navigate("tenant_form?tenantId=${Uri.encode(id)}") },
                    onOpenLeaseDetail = { leaseId -> navController.navigate("lease_detail/$leaseId") },
                    onOpenInvoiceDetail = { invId -> navController.navigate("invoice_detail/$invId") },
                    onShowMessage = onShowMessage
                )
            }

            composable(
                route = "tenant_form?tenantId={tenantId}",
                arguments = listOf(navArgument("tenantId") { type = NavType.StringType; defaultValue = "" })
            ) { backStack ->
                val raw = backStack.arguments?.getString("tenantId").orEmpty()
                TenantFormScreen(
                    container = container,
                    tenantId = raw.ifBlank { null },
                    onBack = { navController.popBackStack() },
                    onSaved = { savedId ->
                        navController.popBackStack()
                        if (raw.isBlank()) {
                            navController.navigate("tenant_detail/$savedId")
                        }
                    },
                    onShowMessage = onShowMessage
                )
            }

            composable(
                route = "new_lease?roomId={roomId}&mode={mode}",
                arguments = listOf(
                    navArgument("roomId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("mode") { type = NavType.StringType; defaultValue = "ACTIVE" }
                )
            ) { backStack ->
                val rawRoom = backStack.arguments?.getString("roomId").orEmpty()
                val rawMode = backStack.arguments?.getString("mode").orEmpty().ifBlank { "ACTIVE" }
                NewLeaseScreen(
                    container = container,
                    preselectedRoomId = rawRoom.ifBlank { null },
                    initialMode = rawMode,
                    onBack = { navController.popBackStack() },
                    onLeaseCreated = { leaseId ->
                        navController.popBackStack()
                        navController.navigate("lease_detail/$leaseId")
                    },
                    onBookingWithDpCreated = { paymentId ->
                        navController.popBackStack()
                        navController.navigate("receipt/$paymentId")
                    },
                    onOpenAddRoom = { navController.navigate("room_form?roomId=") },
                    onOpenAddTenant = { navController.navigate("tenant_form?tenantId=") },
                    onShowMessage = onShowMessage
                )
            }

            composable("lease_detail/{leaseId}") { backStack ->
                val leaseId = backStack.arguments?.getString("leaseId") ?: return@composable
                LeaseDetailScreen(
                    container = container,
                    leaseId = leaseId,
                    onBack = { navController.popBackStack() },
                    onOpenInvoiceDetail = { invId -> navController.navigate("invoice_detail/$invId") },
                    onOpenRecordPayment = { invId ->
                        navController.navigate("record_payment?invoiceId=${Uri.encode(invId)}&replacesId=")
                    },
                    onOpenBatchPayment = { id -> navController.navigate("batch_payment/$id") },
                    onShowMessage = onShowMessage
                )
            }

            composable("invoice_detail/{invoiceId}") { backStack ->
                val invoiceId = backStack.arguments?.getString("invoiceId") ?: return@composable
                InvoiceDetailScreen(
                    container = container,
                    invoiceId = invoiceId,
                    onBack = { navController.popBackStack() },
                    onOpenRecordPayment = { invId ->
                        navController.navigate("record_payment?invoiceId=${Uri.encode(invId)}&replacesId=")
                    },
                    onOpenReceipt = { payId -> navController.navigate("receipt/$payId") },
                    onOpenLeaseDetail = { leaseId -> navController.navigate("lease_detail/$leaseId") },
                    onShowMessage = onShowMessage
                )
            }

            composable(
                route = "record_payment?invoiceId={invoiceId}&replacesId={replacesId}",
                arguments = listOf(
                    navArgument("invoiceId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("replacesId") { type = NavType.StringType; defaultValue = "" }
                )
            ) { backStack ->
                val invId = backStack.arguments?.getString("invoiceId").orEmpty().ifBlank { null }
                val repId = backStack.arguments?.getString("replacesId").orEmpty().ifBlank { null }
                RecordPaymentScreen(
                    container = container,
                    initialInvoiceId = invId,
                    replacesPaymentId = repId,
                    onBack = { navController.popBackStack() },
                    onPaymentSaved = { paymentId ->
                        navController.popBackStack()
                        navController.navigate("receipt/$paymentId")
                    },
                    onShowMessage = onShowMessage
                )
            }

            composable("batch_payment/{leaseId}") { backStack ->
                val leaseId = backStack.arguments?.getString("leaseId") ?: return@composable
                BatchPaymentScreen(
                    container = container,
                    leaseId = leaseId,
                    onBack = { navController.popBackStack() },
                    onBatchSaved = { firstPaymentId ->
                        navController.popBackStack()
                        navController.navigate("receipt/$firstPaymentId")
                    },
                    onShowMessage = onShowMessage
                )
            }

            composable("receipt/{paymentId}") { backStack ->
                val paymentId = backStack.arguments?.getString("paymentId") ?: return@composable
                ReceiptScreen(
                    container = container,
                    paymentId = paymentId,
                    onBack = { navController.popBackStack() },
                    onOpenReplacementPayment = { invId, oldPayId ->
                        navController.navigate("record_payment?invoiceId=${Uri.encode(invId)}&replacesId=${Uri.encode(oldPayId)}")
                    },
                    onShowMessage = onShowMessage
                )
            }

            composable("history") {
                HistoryScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenReceipt = { paymentId -> navController.navigate("receipt/$paymentId") },
                    onOpenReports = { navController.navigate("reports") }
                )
            }

            composable("reports") {
                ReportsScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onShowMessage = onShowMessage
                )
            }

            composable("backup_restore") {
                BackupRestoreScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onRestoreCompleted = {
                        navController.navigate(TopTab.HOME.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onShowMessage = onShowMessage
                )
            }

            composable("settings") {
                SettingsScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onShowMessage = onShowMessage
                )
            }

            composable("help") {
                HelpScreen(onBack = { navController.popBackStack() })
            }

            composable("credits") {
                CreditsScreen(
                    onBack = { navController.popBackStack() },
                    onShowMessage = onShowMessage
                )
            }

            composable("cash_outflow") {
                CashOutflowScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@Composable
private fun KostBottomNavigationBar(
    currentRoute: String?,
    onSelectTab: (TopTab) -> Unit,
    onOpenPay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        Surface(
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .align(Alignment.BottomCenter)
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = KostColors.Border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomNavTabSlot(
                        tab = TopTab.HOME,
                        selected = currentRoute == TopTab.HOME.route,
                        onClick = { onSelectTab(TopTab.HOME) }
                    )
                    BottomNavTabSlot(
                        tab = TopTab.ROOMS,
                        selected = currentRoute == TopTab.ROOMS.route,
                        onClick = { onSelectTab(TopTab.ROOMS) }
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    BottomNavTabSlot(
                        tab = TopTab.INVOICES,
                        selected = currentRoute == TopTab.INVOICES.route,
                        onClick = { onSelectTab(TopTab.INVOICES) }
                    )
                    BottomNavTabSlot(
                        tab = TopTab.MORE,
                        selected = currentRoute == TopTab.MORE.route,
                        onClick = { onSelectTab(TopTab.MORE) }
                    )
                }
            }
        }

        // Central floating payment action button
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp)
                .size(66.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(KostColors.ActionButtonGradient)
                .border(3.dp, Color.White, CircleShape)
                .clickable(onClick = onOpenPay)
                .testTag("nav_pay")
                .semantics { contentDescription = "Catat pembayaran" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AddCard,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = "BAYAR",
                fontFamily = KostOpenSansFontFamily,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RowScope.BottomNavTabSlot(
    tab: TopTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) KostColors.PrimaryDark else KostColors.TextSecondary
    Column(
        modifier = Modifier
            .weight(1f)
            .testTag("nav_${tab.route}")
            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) KostColors.PrimarySoft else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KostSnackbarHost(snackbarHostState: SnackbarHostState) {
    SnackbarHost(hostState = snackbarHostState) { data ->
        Snackbar(
            containerColor = KostColors.TextPrimary,
            contentColor = Color.White,
            actionContentColor = KostColors.PrimarySoft
        ) {
            Text(
                text = data.visuals.message,
                color = Color.White
            )
        }
    }
}
