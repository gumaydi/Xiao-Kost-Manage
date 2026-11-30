package id.xiaosystems.kostmanage.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.BuildConfig
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.time.InvoiceDisplayStatus
import id.xiaosystems.kostmanage.core.time.InvoiceStatusResolver
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.CodeCircleAvatar
import id.xiaosystems.kostmanage.core.ui.components.EmptyStateCard
import id.xiaosystems.kostmanage.core.ui.components.HeaderOutlineActionButton
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.MetricSplitRow
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.OutlinedPillButton
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.components.QuickActionGrid
import id.xiaosystems.kostmanage.core.ui.components.QuickActionItem
import id.xiaosystems.kostmanage.core.ui.components.SecondaryButton
import id.xiaosystems.kostmanage.core.ui.components.StatusBadge
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.core.ui.theme.KostOpenSansFontFamily
import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private val COMMON_TIMEZONES = listOf(
    "Asia/Jakarta" to "WIB (Asia/Jakarta)",
    "Asia/Makassar" to "WITA (Asia/Makassar)",
    "Asia/Jayapura" to "WIT (Asia/Jayapura)"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    container: AppContainer,
    onSetupComplete: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var propertyName by rememberSaveable { mutableStateOf("") }
    var timezone by rememberSaveable { mutableStateOf("Asia/Jakarta") }
    var tzExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        KostBlueHeader(
            title = "Selamat datang",
            subtitle = "Pengelolaan kamar, penghuni, sewa, dan tagihan dalam satu aplikasi.",
            extraBottomPadding = true
        )

        Column(
            modifier = Modifier
                .offset(y = (-20).dp)
                .padding(horizontal = KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space16)
        ) {
            KostCard {
                Text("Profil Awal Properti", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Lengkapi nama kost dan zona waktu untuk mulai mengelola kamar, penghuni, dan tagihan.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(KostDimens.Space16))

                OutlinedTextField(
                    value = propertyName,
                    onValueChange = {
                        propertyName = it
                        errorMsg = null
                    },
                    label = { Text("Nama properti kost") },
                    placeholder = { Text("Contoh: Kost Melati / Kost Putra 01") },
                    singleLine = true,
                    shape = RoundedCornerShape(KostDimens.FieldRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KostColors.Primary,
                        unfocusedBorderColor = KostColors.Border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(KostDimens.Space12))

                ExposedDropdownMenuBox(
                    expanded = tzExpanded,
                    onExpandedChange = { tzExpanded = it }
                ) {
                    val selectedLabel = COMMON_TIMEZONES.firstOrNull { it.first == timezone }?.second ?: timezone
                    OutlinedTextField(
                        value = selectedLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Zona waktu operasional") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tzExpanded) },
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = tzExpanded,
                        onDismissRequest = { tzExpanded = false }
                    ) {
                        COMMON_TIMEZONES.forEach { (id, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    timezone = id
                                    tzExpanded = false
                                }
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KostColors.Danger
                    )
                }

                Spacer(modifier = Modifier.height(KostDimens.Space16))

                PrimaryButton(
                    text = if (isSaving) "Menyiapkan..." else "Mulai kelola",
                    enabled = !isSaving && propertyName.isNotBlank(),
                    disabledReason = if (propertyName.isBlank()) "Isi nama kost terlebih dahulu." else null,
                    onClick = {
                        scope.launch {
                            isSaving = true
                            errorMsg = null
                            try {
                                container.setupProperty(propertyName, timezone)
                                onShowMessage("Properti kost siap dikelola.")
                                onSetupComplete()
                            } catch (e: Exception) {
                                errorMsg = e.message ?: "Gagal menyimpan pengaturan."
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                )
            }

            OfflineNoticeBanner(
                text = "Gunakan menu Cadangkan & Pulihkan secara berkala untuk menyimpan salinan data kost Anda."
            )

            if (BuildConfig.ENABLE_DEMO_SEED) {
                KostCard {
                    Text("Contoh Data Awal", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Isi data contoh sementara untuk meninjau alur kamar, penghuni, dan tagihan.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SecondaryButton(
                        text = "Muat contoh kamar & penghuni",
                        enabled = !isSaving,
                        onClick = {
                            scope.launch {
                                isSaving = true
                                try {
                                    container.demoSeed()
                                    onShowMessage("Data contoh berhasil dimuat.")
                                    onSetupComplete()
                                } catch (e: Exception) {
                                    errorMsg = e.message ?: "Gagal memuat data contoh."
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    meta: AppMetaEntity,
    onOpenRecordPayment: (String?) -> Unit,
    onOpenNewLease: (roomId: String?, mode: String) -> Unit,
    onOpenLeaseDetail: (String) -> Unit,
    onOpenTenants: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenRoomsTab: () -> Unit,
    onOpenInvoicesTab: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenInvoiceDetail: (String) -> Unit,
    onOpenAddRoom: () -> Unit,
    onOpenCashOutflow: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())
    val tenants by container.db.tenantDao().observeAllTenants().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeOrBookedLeases by container.db.leaseDao().observeActiveOrBookedLeases().collectAsStateWithLifecycle(initialValue = emptyList())
    val invoiceBalances by container.db.invoiceDao().observeAllInvoiceBalances().collectAsStateWithLifecycle(initialValue = emptyList())
    val totalNetIn by container.db.paymentDao().observeTotalNetReceipts().collectAsStateWithLifecycle(initialValue = 0L)
    val totalOutflows by container.db.cashOutflowDao().observeTotalOutflows().collectAsStateWithLifecycle(initialValue = 0L)
    val availableCashBalance = RupiahMoney.safeSubtract(totalNetIn, totalOutflows).coerceAtLeast(0L)

    val roomMap = remember(rooms) { rooms.associateBy { it.id } }
    val tenantMap = remember(tenants) { tenants.associateBy { it.id } }
    val activeLeases = remember(activeOrBookedLeases) { activeOrBookedLeases.filter { it.status == "ACTIVE" } }
    val bookedLeases = remember(activeOrBookedLeases) { activeOrBookedLeases.filter { it.status == "BOOKED" } }

    val zoneId = remember(meta.timezone) {
        runCatching { ZoneId.of(meta.timezone) }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)
    val currentMonth = YearMonth.from(today)
    val monthStart = currentMonth.atDay(1).toString()
    val monthEnd = currentMonth.atEndOfMonth().toString()

    val monthEvents by container.db.paymentDao()
        .observeReceiptEventsInRange(monthStart, monthEnd)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val grossMonth = monthEvents.filter { it.signedAmount > 0 }.sumOf { it.signedAmount }
    val reversalsMonth = monthEvents.filter { it.signedAmount < 0 }.sumOf { -it.signedAmount }
    val netMonth = grossMonth - reversalsMonth

    val occupiedRoomIds = remember(activeLeases) { activeLeases.map { it.roomId }.toSet() }
    val bookedRoomIds = remember(bookedLeases) { bookedLeases.map { it.roomId }.toSet() }
    val nonArchivedRooms = remember(rooms) { rooms.filter { it.archived == 0 } }
    val occupiedCount = nonArchivedRooms.count { it.id in occupiedRoomIds }
    val bookedCount = nonArchivedRooms.count { it.id in bookedRoomIds }
    val maintenanceCount = nonArchivedRooms.count { it.condition == RoomCondition.MAINTENANCE.code }
    val availableCount = nonArchivedRooms.count {
        it.condition == RoomCondition.READY.code && it.id !in occupiedRoomIds && it.id !in bookedRoomIds
    }

    val actionableInvoices = remember(invoiceBalances, today) {
        invoiceBalances
            .filter { it.lifecycle == "ISSUED" && it.outstanding > 0L && !LocalDate.parse(it.dueDate).isAfter(today) }
            .sortedWith(compareBy<id.xiaosystems.kostmanage.data.local.view.InvoiceBalanceView> { it.dueDate }.thenBy { it.roomCodeSnapshot })
    }
    val totalOutstandingDue = remember(actionableInvoices) {
        actionableInvoices.fold(0L) { acc, inv -> RupiahMoney.safeAdd(acc, inv.outstanding) }
    }
    val topOverdueOrDue = actionableInvoices.take(5)

    var isReconciling by remember { mutableStateOf(false) }
    var hideNominal by rememberSaveable { mutableStateOf(false) }
    var showLeasePickerSheet by remember { mutableStateOf(false) }
    var showBookingSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val runReconcile: () -> Unit = {
        scope.launch {
            isReconciling = true
            try {
                val res = container.reconcileInvoices()
                val msg = if (res.createdCount > 0) {
                    "${res.createdCount} tagihan baru diterbitkan."
                } else {
                    "Seluruh tagihan sudah mutakhir."
                }
                onShowMessage(msg)
            } finally {
                isReconciling = false
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = isReconciling,
        onRefresh = runReconcile,
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(KostColors.Background),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Header with balance privacy toggle and quick-entry buttons
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KostColors.HeaderGradient)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(start = KostDimens.Space16, end = KostDimens.Space16, top = 12.dp, bottom = 38.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = null,
                                    tint = KostColors.Primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = meta.propertyName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenCashOutflow)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Setor Pemilik",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Saldo Kas Tersedia",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (hideNominal) "Rp ••••••" else RupiahMoney.formatRupiah(availableCashBalance),
                                fontFamily = KostOpenSansFontFamily,
                                fontSize = 28.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            IconButton(
                                onClick = { hideNominal = !hideNominal },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (hideNominal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (hideNominal) "Tampilkan nominal" else "Sembunyikan nominal",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "${BillingCycle.formatMonthYearId(currentMonth)} • Masuk ${if (hideNominal) "Rp •••" else RupiahMoney.formatRupiah(netMonth)} • Keluar ${if (hideNominal) "Rp •••" else RupiahMoney.formatRupiah(totalOutflows)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 4 Unique Actions (zero duplication with 4x2 grid or bottom bar)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeaderOutlineActionButton(
                            label = "Booking DP",
                            icon = Icons.Rounded.BookmarkAdded,
                            onClick = { onOpenNewLease(null, "BOOKED") },
                            modifier = Modifier.weight(1f)
                        )
                        HeaderOutlineActionButton(
                            label = "Sewa Baru",
                            icon = Icons.Rounded.HomeWork,
                            onClick = { onOpenNewLease(null, "ACTIVE") },
                            modifier = Modifier.weight(1f)
                        )
                        HeaderOutlineActionButton(
                            label = "Penghuni",
                            icon = Icons.Rounded.Group,
                            onClick = onOpenTenants,
                            modifier = Modifier.weight(1f)
                        )
                        HeaderOutlineActionButton(
                            label = "Aktivitas",
                            icon = Icons.Rounded.History,
                            onClick = onOpenHistory,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Overlapping white card with compact status banner + 4x2 unique service grid
            item {
                Column(
                    modifier = Modifier
                        .offset(y = (-22).dp)
                        .padding(horizontal = KostDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
                ) {
                    KostCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (actionableInvoices.isNotEmpty()) {
                                        "${actionableInvoices.size} tagihan jatuh tempo perlu ditagih"
                                    } else {
                                        "Semua tagihan hari ini lunas"
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = BillingCycle.formatDateId(today),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            if (bookedCount > 0) {
                                StatusBadge(label = "$bookedCount Booking", tone = BadgeTone.INFO)
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = KostColors.Divider
                        )

                        QuickActionGrid(
                            items = listOf(
                                QuickActionItem(
                                    label = "Tambah Kamar",
                                    icon = Icons.Rounded.AddBusiness,
                                    iconTint = KostColors.PrimaryDark,
                                    iconBg = KostColors.PrimarySoft,
                                    onClick = onOpenAddRoom
                                ),
                                QuickActionItem(
                                    label = "Bayar Paket",
                                    icon = Icons.Rounded.CalendarMonth,
                                    iconTint = KostColors.AccentTeal,
                                    iconBg = KostColors.AccentTealBg,
                                    onClick = {
                                        when {
                                            activeLeases.size == 1 -> onOpenLeaseDetail(activeLeases.first().id)
                                            activeLeases.isEmpty() -> {
                                                onShowMessage("Belum ada sewa aktif. Mulai sewa atau booking dahulu.")
                                            }
                                            else -> showLeasePickerSheet = true
                                        }
                                    }
                                ),
                                QuickActionItem(
                                    label = "Kirim Saldo",
                                    icon = Icons.Rounded.ArrowUpward,
                                    iconTint = KostColors.Warning,
                                    iconBg = KostColors.AccentAmberBg,
                                    onClick = onOpenCashOutflow
                                ),
                                QuickActionItem(
                                    label = "Backup",
                                    icon = Icons.Rounded.Backup,
                                    iconTint = KostColors.AccentIndigo,
                                    iconBg = KostColors.AccentIndigoBg,
                                    onClick = onOpenBackup
                                )
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        QuickActionGrid(
                            items = listOf(
                                QuickActionItem(
                                    label = "Cek Booking",
                                    icon = Icons.Rounded.EventAvailable,
                                    iconTint = KostColors.AccentAmber,
                                    iconBg = KostColors.AccentAmberBg,
                                    onClick = { showBookingSheet = true }
                                ),
                                QuickActionItem(
                                    label = "Laporan",
                                    icon = Icons.Rounded.Assessment,
                                    iconTint = KostColors.Success,
                                    iconBg = KostColors.SuccessBg,
                                    onClick = onOpenReports
                                ),
                                QuickActionItem(
                                    label = "Pengaturan",
                                    icon = Icons.Rounded.Settings,
                                    iconTint = KostColors.PrimaryDark,
                                    iconBg = KostColors.PrimarySoft,
                                    onClick = onOpenSettings
                                ),
                                QuickActionItem(
                                    label = "Bantuan",
                                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                                    iconTint = KostColors.TextPrimary,
                                    iconBg = KostColors.Background,
                                    onClick = onOpenHelp
                                )
                            )
                        )
                    }

                    // Occupancy & Cashflow split card
                    KostCard {
                        Text("Ringkasan Okupansi Kamar", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(KostDimens.Space12))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            OccupancyStat("Terisi", occupiedCount, KostColors.PrimaryDark, Modifier.weight(1f))
                            OccupancyStat("Booking DP", bookedCount, KostColors.AccentIndigo, Modifier.weight(1f))
                            OccupancyStat("Tersedia", availableCount, KostColors.Success, Modifier.weight(1f))
                            OccupancyStat("Rawat", maintenanceCount, KostColors.Warning, Modifier.weight(1f))
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = KostColors.Divider
                        )
                        MetricSplitRow(
                            leftLabel = "Penerimaan Bulan Ini",
                            leftValue = if (hideNominal) "Rp ••••••" else RupiahMoney.formatRupiah(netMonth),
                            rightLabel = "Tunggakan Jatuh Tempo",
                            rightValue = if (hideNominal) "Rp ••••••" else RupiahMoney.formatRupiah(totalOutstandingDue)
                        )
                    }
                }
            }

            // Active Bookings / Lease Duration Watchlist (zero overlap, sits smoothly in LazyColumn flow)
            if (bookedLeases.isNotEmpty()) {
                item {
                    Box(modifier = Modifier.padding(start = KostDimens.Space16, end = KostDimens.Space16, bottom = KostDimens.Space12)) {
                        KostCard(contentPadding = PaddingValues(0.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KostDimens.Space16, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Booking DP Menunggu Check-in (${bookedLeases.size})", style = MaterialTheme.typography.titleMedium)
                            }
                            HorizontalDivider(color = KostColors.Divider)
                            bookedLeases.forEachIndexed { idx, lease ->
                                val room = roomMap[lease.roomId]
                                val tenant = tenantMap[lease.primaryTenantId]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenLeaseDetail(lease.id) }
                                        .padding(horizontal = KostDimens.Space16, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CodeCircleAvatar(code = room?.code ?: "-", tone = BadgeTone.INFO)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tenant?.name ?: "-", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Rencana masuk ${BillingCycle.formatShortDateId(LocalDate.parse(lease.startDate))}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("DP Masuk", style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            RupiahMoney.formatRupiah(lease.bookingDpAmount),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = KostColors.PrimaryDark
                                        )
                                    }
                                }
                                if (idx < bookedLeases.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = KostDimens.Space16),
                                        color = KostColors.Divider
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (nonArchivedRooms.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = KostDimens.Space16)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.MeetingRoom,
                            title = "Belum ada kamar terdaftar",
                            message = "Mulai dengan menambahkan kamar pertama lengkap dengan fasilitas & tarifnya.",
                            actionLabel = "Tambah kamar pertama",
                            onAction = onOpenAddRoom
                        )
                    }
                }
            } else {
                item {
                    Box(modifier = Modifier.padding(horizontal = KostDimens.Space16)) {
                        KostCard(contentPadding = PaddingValues(0.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KostDimens.Space16, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Perlu ditindaklanjuti (${actionableInvoices.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedPillButton(
                                    text = "LIHAT SEMUA",
                                    onClick = onOpenInvoicesTab
                                )
                            }

                            HorizontalDivider(color = KostColors.Divider)

                            if (topOverdueOrDue.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(KostDimens.Space16),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bed,
                                        contentDescription = null,
                                        tint = KostColors.Success
                                    )
                                    Column {
                                        Text(
                                            "Tidak ada tunggakan jatuh tempo",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Semua tagihan sampai hari ini sudah lunas.",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            } else {
                                topOverdueOrDue.forEachIndexed { idx, inv ->
                                    val statusInfo = InvoiceStatusResolver.resolve(
                                        lifecycle = inv.lifecycle,
                                        totalAmount = inv.totalAmount,
                                        paidAmount = inv.paidAmount,
                                        dueDate = LocalDate.parse(inv.dueDate),
                                        today = today
                                    )
                                    val tone = when (statusInfo.status) {
                                        InvoiceDisplayStatus.OVERDUE, InvoiceDisplayStatus.OVERDUE_PARTIAL -> BadgeTone.DANGER
                                        InvoiceDisplayStatus.DUE_TODAY, InvoiceDisplayStatus.DUE_TODAY_PARTIAL -> BadgeTone.WARNING
                                        else -> BadgeTone.INFO
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenInvoiceDetail(inv.id) }
                                            .padding(horizontal = KostDimens.Space16, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CodeCircleAvatar(code = inv.roomCodeSnapshot, tone = tone)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = inv.tenantNameSnapshot,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Jatuh tempo ${BillingCycle.formatShortDateId(LocalDate.parse(inv.dueDate))}",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            StatusBadge(label = statusInfo.label, tone = tone)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Sisa", style = MaterialTheme.typography.labelMedium)
                                            Text(
                                                text = RupiahMoney.formatRupiah(inv.outstanding),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = KostColors.TextPrimary
                                            )
                                        }
                                    }
                                    if (idx < topOverdueOrDue.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = KostDimens.Space16),
                                            color = KostColors.Divider
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                Box(modifier = Modifier.padding(horizontal = KostDimens.Space16)) {
                    OfflineNoticeBanner(
                        text = "Data tersimpan di perangkat ini. Menghapus aplikasi akan menghapus database privat bila belum dicadangkan ke file .kbbak."
                    )
                }
            }
        }
    }

    if (showLeasePickerSheet) {
        ModalBottomSheet(onDismissRequest = { showLeasePickerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KostDimens.Space16, vertical = KostDimens.Space12),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Pilih Sewa untuk Paket Multi-Bulan / Tahunan", style = MaterialTheme.typography.titleMedium)
                activeLeases.forEach { lease ->
                    val room = roomMap[lease.roomId]
                    val tenant = tenantMap[lease.primaryTenantId]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                            .clickable {
                                showLeasePickerSheet = false
                                onOpenLeaseDetail(lease.id)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CodeCircleAvatar(code = room?.code ?: "-", tone = BadgeTone.INFO)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tenant?.name ?: "-", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text("Tarif ${RupiahMoney.formatRupiah(lease.monthlyRate)}/bln", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showBookingSheet) {
        ModalBottomSheet(onDismissRequest = { showBookingSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KostDimens.Space16, vertical = KostDimens.Space12),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Daftar Booking DP Kamar (${bookedLeases.size})", style = MaterialTheme.typography.titleMedium)
                if (bookedLeases.isEmpty()) {
                    Text(
                        "Belum ada penghuni yang booking DP kamar saat ini.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    bookedLeases.forEach { lease ->
                        val room = roomMap[lease.roomId]
                        val tenant = tenantMap[lease.primaryTenantId]
                        KostCard(
                            onClick = {
                                showBookingSheet = false
                                onOpenLeaseDetail(lease.id)
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${room?.code ?: "-"} · ${tenant?.name ?: "-"}", fontWeight = FontWeight.Bold)
                                    Text("Rencana masuk ${lease.startDate}", style = MaterialTheme.typography.labelMedium)
                                }
                                Text(
                                    "DP ${RupiahMoney.formatRupiah(lease.bookingDpAmount)}",
                                    fontWeight = FontWeight.Bold,
                                    color = KostColors.PrimaryDark
                                )
                            }
                        }
                    }
                }
                PrimaryButton(
                    text = "＋ Buat Booking DP Baru",
                    onClick = {
                        showBookingSheet = false
                        onOpenNewLease(null, "BOOKED")
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun OccupancyStat(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineMedium,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center
        )
    }
}
