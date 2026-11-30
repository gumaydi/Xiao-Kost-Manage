package id.xiaosystems.kostmanage.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.BuildConfig
import id.xiaosystems.kostmanage.R
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.GroupedMenuCard
import id.xiaosystems.kostmanage.core.ui.components.GroupedMenuItemData
import id.xiaosystems.kostmanage.core.ui.components.KeyValueRow
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.MetricSplitRow
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.components.QuickActionGrid
import id.xiaosystems.kostmanage.core.ui.components.QuickActionItem
import id.xiaosystems.kostmanage.core.ui.components.SecondaryButton
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.data.local.BackupPreferencesState
import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import id.xiaosystems.kostmanage.domain.model.RestorePreview
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import id.xiaosystems.kostmanage.domain.model.RoomFacilities
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun MoreScreen(
    container: AppContainer,
    meta: AppMetaEntity,
    onOpenRoomsTab: () -> Unit,
    onOpenInvoicesTab: () -> Unit,
    onOpenTenants: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenCredits: () -> Unit
) {
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())
    val tenants by container.db.tenantDao().observeAllTenants().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeOrBooked by container.db.leaseDao().observeActiveOrBookedLeases().collectAsStateWithLifecycle(initialValue = emptyList())
    val invoices by container.db.invoiceDao().observeAllInvoiceBalances().collectAsStateWithLifecycle(initialValue = emptyList())

    val zoneId = remember(meta.timezone) {
        runCatching { ZoneId.of(meta.timezone) }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)
    val month = YearMonth.from(today)
    val monthEvents by container.db.paymentDao()
        .observeReceiptEventsInRange(month.atDay(1).toString(), month.atEndOfMonth().toString())
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val netMonth = monthEvents.sumOf { it.signedAmount }
    val unpaidInvoices = invoices.filter { it.lifecycle == "ISSUED" && it.outstanding > 0L }
    val totalOutstanding = unpaidInvoices
        .filter { !LocalDate.parse(it.dueDate).isAfter(today) }
        .fold(0L) { acc, inv -> RupiahMoney.safeAdd(acc, inv.outstanding) }

    val activeCount = activeOrBooked.count { it.status == "ACTIVE" }
    val bookedCount = activeOrBooked.count { it.status == "BOOKED" }
    val activeRooms = rooms.filter { it.archived == 0 }
    val acRoomCount = activeRooms.count { RoomFacilities.hasAc(it.facilities) }
    val occupiedOrBookedRoomIds = activeOrBooked.map { it.roomId }.toSet()
    val availableRoomsCount = activeRooms.count {
        it.condition == RoomCondition.READY.code && it.id !in occupiedOrBookedRoomIds
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Profile header with quick status pills
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KostColors.HeaderGradient)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = KostDimens.Space16, end = KostDimens.Space16, top = 16.dp, bottom = 38.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = KostColors.Primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.clickable(onClick = onOpenSettings),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = meta.propertyName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Pengaturan",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = "Zona waktu ${meta.timezone}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("Buku Kas & Sewa", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onOpenBackupRestore)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("Backup .kbbak", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlapping 3x2 colorful summary card + 2-col cashflow + grouped menu cards
        item {
            Column(
                modifier = Modifier
                    .offset(y = (-22).dp)
                    .padding(horizontal = KostDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
            ) {
                KostCard {
                    QuickActionGrid(
                        items = listOf(
                            QuickActionItem(
                                label = "$activeCount Sewa Aktif",
                                icon = Icons.Rounded.HomeWork,
                                iconTint = KostColors.PrimaryDark,
                                iconBg = KostColors.PrimarySoft,
                                onClick = onOpenRoomsTab
                            ),
                            QuickActionItem(
                                label = "$bookedCount Booking DP",
                                icon = Icons.Rounded.BookmarkAdded,
                                iconTint = KostColors.AccentIndigo,
                                iconBg = KostColors.AccentIndigoBg,
                                onClick = onOpenRoomsTab
                            ),
                            QuickActionItem(
                                label = "$acRoomCount Kamar AC",
                                icon = Icons.Rounded.AcUnit,
                                iconTint = KostColors.AccentTeal,
                                iconBg = KostColors.AccentTealBg,
                                onClick = onOpenRoomsTab
                            )
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    QuickActionGrid(
                        items = listOf(
                            QuickActionItem(
                                label = "${tenants.count { it.archived == 0 }} Penghuni",
                                icon = Icons.Rounded.Group,
                                iconTint = KostColors.Success,
                                iconBg = KostColors.SuccessBg,
                                onClick = onOpenTenants
                            ),
                            QuickActionItem(
                                label = "${unpaidInvoices.size} Tagihan",
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                iconTint = KostColors.AccentAmber,
                                iconBg = KostColors.AccentAmberBg,
                                onClick = onOpenInvoicesTab
                            ),
                            QuickActionItem(
                                label = "$availableRoomsCount Tersedia",
                                icon = Icons.Rounded.MeetingRoom,
                                iconTint = KostColors.PrimaryDark,
                                iconBg = KostColors.PrimarySoft,
                                onClick = onOpenRoomsTab
                            )
                        )
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = KostColors.Divider
                    )
                    MetricSplitRow(
                        leftLabel = "Penerimaan Bulan Ini",
                        leftValue = RupiahMoney.formatRupiah(netMonth),
                        rightLabel = "Piutang Jatuh Tempo",
                        rightValue = RupiahMoney.formatRupiah(totalOutstanding)
                    )
                }

                Text("Operasional & Laporan", style = MaterialTheme.typography.labelMedium)
                GroupedMenuCard(
                    items = listOf(
                        GroupedMenuItemData(
                            icon = Icons.Rounded.Group,
                            title = "Penghuni",
                            subtitle = "Daftar penghuni aktif, kontak, dan arsip",
                            trailingBadge = "${tenants.count { it.archived == 0 }} Aktif",
                            iconTint = KostColors.AccentTeal,
                            iconBg = KostColors.AccentTealBg,
                            onClick = onOpenTenants
                        ),
                        GroupedMenuItemData(
                            icon = Icons.Rounded.History,
                            title = "Aktivitas & Riwayat",
                            subtitle = "Catatan pembayaran sah & pembatalan",
                            iconTint = KostColors.PrimaryDark,
                            iconBg = KostColors.PrimarySoft,
                            onClick = onOpenHistory
                        ),
                        GroupedMenuItemData(
                            icon = Icons.Rounded.Assessment,
                            title = "Laporan & Ekspor CSV",
                            subtitle = "Rekap penerimaan bersih dan piutang berjalan",
                            trailingBadge = if (unpaidInvoices.isNotEmpty()) "${unpaidInvoices.size} Tagihan" else null,
                            iconTint = KostColors.Success,
                            iconBg = KostColors.SuccessBg,
                            onClick = onOpenReports
                        )
                    )
                )

                Text("Data & Aplikasi", style = MaterialTheme.typography.labelMedium)
                GroupedMenuCard(
                    items = listOf(
                        GroupedMenuItemData(
                            icon = Icons.Rounded.Backup,
                            title = "Cadangkan & Pulihkan",
                            subtitle = "Ekspor–impor penuh (.kbbak) untuk pindah HP",
                            iconTint = KostColors.AccentIndigo,
                            iconBg = KostColors.AccentIndigoBg,
                            onClick = onOpenBackupRestore
                        ),
                        GroupedMenuItemData(
                            icon = Icons.Rounded.Settings,
                            title = "Pengaturan Kost",
                            subtitle = "Profil kost, pemilik, rekening bank, dan catatan nota",
                            iconTint = KostColors.AccentAmber,
                            iconBg = KostColors.AccentAmberBg,
                            onClick = onOpenSettings
                        ),
                        GroupedMenuItemData(
                            icon = Icons.AutoMirrored.Rounded.HelpOutline,
                            title = "Pusat Bantuan",
                            subtitle = "Aturan siklus tagihan, DP booking, dan backup",
                            iconTint = KostColors.TextPrimary,
                            iconBg = KostColors.Background,
                            onClick = onOpenHelp
                        ),
                        GroupedMenuItemData(
                            icon = Icons.Rounded.Info,
                            title = "Tentang & Kredit",
                            subtitle = "Xiao Systems • Tim Pengembang",
                            iconTint = KostColors.PrimaryDark,
                            iconBg = KostColors.PrimarySoft,
                            onClick = onOpenCredits
                        )
                    )
                )

                Text(
                    text = "Xiao Kost Manage v${BuildConfig.VERSION_NAME} • by Xiao Systems",
                    style = MaterialTheme.typography.labelMedium,
                    color = KostColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenCredits)
                        .padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun BackupRestoreScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onRestoreCompleted: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val backupPrefs by container.preferencesStore.backupState.collectAsStateWithLifecycle(
        initialValue = BackupPreferencesState()
    )

    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var restorePreview by remember { mutableStateOf<RestorePreview?>(null) }
    var preBackupCompletedAt by remember { mutableStateOf<String?>(null) }
    var preBackupFileName by remember { mutableStateOf<String?>(null) }
    var showExportPrivacyDialog by remember { mutableStateOf(false) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            errorMessage = null
            try {
                container.exportBackup(uri)
                onShowMessage("Cadangan berhasil disimpan.")
            } catch (e: Exception) {
                errorMessage = e.message ?: "Gagal menyimpan cadangan."
            } finally {
                isBusy = false
            }
        }
    }

    val preBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) {
            onShowMessage("Cadangan kondisi saat ini dibatalkan. Pemulihan belum dilanjutkan.")
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            isBusy = true
            errorMessage = null
            try {
                val manifest = container.exportBackup(uri)
                preBackupCompletedAt = manifest.exportedAt
                preBackupFileName = "Cadangan pra-pulih tersimpan (${manifest.exportedAt})"
                onShowMessage("Cadangan kondisi saat ini berhasil disimpan.")
            } catch (e: Exception) {
                errorMessage = "Cadangan kondisi saat ini gagal: ${e.message}. Data saat ini tetap aman."
            } finally {
                isBusy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            errorMessage = null
            restorePreview = null
            preBackupCompletedAt = null
            preBackupFileName = null
            try {
                restorePreview = container.previewRestore(uri)
            } catch (e: Exception) {
                errorMessage = "File cadangan tidak dapat dibaca. Data saat ini tetap aman. (${e.message})"
            } finally {
                isBusy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Cadangkan & Pulihkan",
            subtitle = "Cadangan penuh .kbbak dengan verifikasi checksum SHA-256.",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            KostCard {
                Text("Status Cadangan Terakhir", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                if (backupPrefs.lastBackupAtIso != null) {
                    KeyValueRow("Waktu berhasil", backupPrefs.lastBackupAtIso!!)
                    KeyValueRow("Nama berkas", backupPrefs.lastBackupFileName ?: "-")
                } else {
                    Text(
                        "Belum ada cadangan penuh yang tercatat di perangkat ini.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            OfflineNoticeBanner(
                text = "File cadangan .kbbak berisi data penghuni dan riwayat pembayaran dalam teks biasa (tidak terenkripsi). Simpan di folder yang aman atau salin ke perangkat lain."
            )

            PrimaryButton(
                text = if (isBusy) "Memproses..." else "Ekspor cadangan penuh (.kbbak)",
                enabled = !isBusy,
                onClick = { showExportPrivacyDialog = true }
            )

            SecondaryButton(
                text = "Pilih cadangan untuk dipulihkan (.kbbak)",
                enabled = !isBusy,
                onClick = {
                    importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                }
            )

            if (errorMessage != null) {
                OfflineNoticeBanner(text = errorMessage!!, tone = BadgeTone.DANGER)
            }

            val preview = restorePreview
            if (preview != null) {
                KostCard {
                    Text("Pratinjau Pemulihan: ${preview.fileName}", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    OfflineNoticeBanner(
                        text = "Pulihkan cadangan akan mengganti seluruh data di perangkat ini (bukan penggabungan otomatis).",
                        tone = BadgeTone.WARNING
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Data dalam file cadangan:", style = MaterialTheme.typography.bodyLarge)
                    KeyValueRow("Properti", preview.backupSummary.propertyName)
                    KeyValueRow("Tanggal ekspor", preview.backupSummary.exportedAt ?: "-")
                    KeyValueRow("Kamar / Penghuni", "${preview.backupSummary.roomCount} / ${preview.backupSummary.tenantCount}")
                    KeyValueRow("Sewa (Aktif)", "${preview.backupSummary.totalLeaseCount} (${preview.backupSummary.activeLeaseCount})")
                    KeyValueRow("Tagihan / Pembayaran", "${preview.backupSummary.invoiceCount} / ${preview.backupSummary.paymentCount}")
                    KeyValueRow("Sisa tagihan aktif", RupiahMoney.formatRupiah(preview.backupSummary.outstandingTotal))

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Data perangkat saat ini:", style = MaterialTheme.typography.bodyLarge)
                    KeyValueRow("Kamar / Penghuni", "${preview.currentSummary.roomCount} / ${preview.currentSummary.tenantCount}")
                    KeyValueRow("Tagihan / Pembayaran", "${preview.currentSummary.invoiceCount} / ${preview.currentSummary.paymentCount}")
                    KeyValueRow("Sisa tagihan saat ini", RupiahMoney.formatRupiah(preview.currentSummary.outstandingTotal))

                    if (preview.requiresPreBackup) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OfflineNoticeBanner(
                            text = "Perangkat ini memiliki data transaksi. Anda wajib menyimpan cadangan kondisi sekarang terlebih dahulu sebelum menimpa data.",
                            tone = BadgeTone.WARNING
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SecondaryButton(
                            text = if (preBackupCompletedAt != null) "Cadangan saat ini sudah tersimpan ✓" else "1. Cadangkan data saat ini dulu",
                            enabled = !isBusy,
                            onClick = {
                                preBackupLauncher.launch("kost-bahagia-sebelum-pulih.kbbak")
                            }
                        )
                        if (preBackupFileName != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(preBackupFileName!!, style = MaterialTheme.typography.labelMedium, color = KostColors.Success)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    val readyToRestore = !isBusy && (!preview.requiresPreBackup || preBackupCompletedAt != null)
                    PrimaryButton(
                        text = "Ganti data dan pulihkan",
                        enabled = readyToRestore,
                        disabledReason = if (preview.requiresPreBackup && preBackupCompletedAt == null) {
                            "Simpan cadangan data saat ini terlebih dahulu."
                        } else null,
                        onClick = { showRestoreConfirmDialog = true }
                    )
                }
            }
        }
    }

    if (showExportPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showExportPrivacyDialog = false },
            title = { Text("Simpan Cadangan Penuh (.kbbak)") },
            text = {
                Text(
                    "Cadangan ini berisi seluruh data kost dalam teks yang dapat dibaca (tidak terenkripsi). Disarankan menyimpan di folder lokal atau media cadangan pribadi Anda.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportPrivacyDialog = false
                        exportLauncher.launch("kost-bahagia-backup.kbbak")
                    }
                ) { Text("Pilih lokasi simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showExportPrivacyDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showRestoreConfirmDialog && restorePreview != null) {
        val preview = restorePreview!!
        AlertDialog(
            onDismissRequest = { showRestoreConfirmDialog = false },
            title = { Text("Ganti Seluruh Data Perangkat?") },
            text = {
                Text(
                    "Seluruh data di perangkat ini akan diganti dengan isi file ${preview.fileName}. Tindakan ini dijalankan atomik.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = KostColors.Danger),
                    onClick = {
                        showRestoreConfirmDialog = false
                        scope.launch {
                            isBusy = true
                            errorMessage = null
                            try {
                                container.restoreBackup(preview.tempBackupDataJsonPath, preview.fileName)
                                restorePreview = null
                                onShowMessage("Data berhasil dipulihkan dari cadangan.")
                                onRestoreCompleted()
                            } catch (e: Exception) {
                                errorMessage = "Pemulihan gagal: ${e.message}. Data sebelumnya tetap utuh."
                            } finally {
                                isBusy = false
                            }
                        }
                    }
                ) { Text("Ganti data dan pulihkan") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmDialog = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)

    var propertyName by rememberSaveable { mutableStateOf("") }
    var ownerName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var timezone by rememberSaveable { mutableStateOf("Asia/Jakarta") }
    var bankName by rememberSaveable { mutableStateOf("") }
    var bankAccountNumber by rememberSaveable { mutableStateOf("") }
    var bankAccountHolder by rememberSaveable { mutableStateOf("") }
    var invoiceFooterNote by rememberSaveable { mutableStateOf("") }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var tzExpanded by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetConfirmed by remember { mutableStateOf(false) }
    var isResetting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(meta) {
        if (meta != null && !initialized) {
            propertyName = meta!!.propertyName
            ownerName = meta!!.ownerName
            phone = meta!!.phone
            address = meta!!.address
            timezone = meta!!.timezone
            bankName = meta!!.bankName
            bankAccountNumber = meta!!.bankAccountNumber
            bankAccountHolder = meta!!.bankAccountHolder
            invoiceFooterNote = meta!!.invoiceFooterNote
            initialized = true
        }
    }

    val zones = listOf("Asia/Jakarta", "Asia/Makassar", "Asia/Jayapura")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Pengaturan Kost",
            subtitle = "Informasi kost, pemilik, dan rekening untuk PDF tagihan & nota",
            onBack = onBack
        )

        if (!initialized) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(KostDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
            ) {
            item {
                KostCard {
                    Text("Identitas & Kontak Kost", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = propertyName,
                        onValueChange = { propertyName = it },
                        label = { Text("Nama kost") },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("Nama pemilik / pengelola") },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Nomor HP / WhatsApp kost") },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Alamat lengkap kost") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ExposedDropdownMenuBox(
                        expanded = tzExpanded,
                        onExpandedChange = { tzExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = timezone,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Zona waktu") },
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
                            zones.forEach { z ->
                                DropdownMenuItem(
                                    text = { Text(z) },
                                    onClick = {
                                        timezone = z
                                        tzExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                KostCard {
                    Text("Rekening & Catatan PDF Tagihan / Nota", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Informasi di bawah ini otomatis ditampilkan pada PDF Tagihan Sewa & Nota Pembayaran.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KostColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Nama Bank / E-Wallet (mis. BCA, BRI, Mandiri)") },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = bankAccountNumber,
                        onValueChange = { bankAccountNumber = it },
                        label = { Text("Nomor Rekening") },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = bankAccountHolder,
                        onValueChange = { bankAccountHolder = it },
                        label = { Text("Atas Nama Rekening") },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = invoiceFooterNote,
                        onValueChange = { invoiceFooterNote = it },
                        label = { Text("Catatan / aturan tambahan di bawah PDF (opsional)") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    PrimaryButton(
                        text = if (isSaving) "Menyimpan..." else "Simpan pengaturan kost",
                        enabled = !isSaving && propertyName.isNotBlank(),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                try {
                                    container.updatePropertySettings(
                                        propertyName = propertyName,
                                        timezone = timezone,
                                        ownerName = ownerName,
                                        phone = phone,
                                        address = address,
                                        bankName = bankName,
                                        bankAccountNumber = bankAccountNumber,
                                        bankAccountHolder = bankAccountHolder,
                                        invoiceFooterNote = invoiceFooterNote
                                    )
                                    onShowMessage("Pengaturan kost diperbarui & terhubung ke PDF.")
                                } catch (e: Exception) {
                                    onShowMessage(e.message ?: "Gagal memperbarui pengaturan.")
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    )
                }
            }

            item {
                KostCard {
                    Text("Mulai dari Awal", style = MaterialTheme.typography.titleMedium, color = KostColors.Danger)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Menghapus seluruh kamar, penghuni, sewa, tagihan, pembayaran, saldo keluar, foto tersimpan, dan pengaturan kost sehingga aplikasi kembali seperti baru dipasang. Buat cadangan .kbbak terlebih dahulu bila data masih dibutuhkan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KostColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            resetConfirmed = false
                            showResetDialog = true
                        },
                        enabled = !isSaving && !isResetting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KostColors.Danger,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(KostDimens.ButtonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                    ) {
                        Text(
                            text = if (isResetting) "Menghapus semua data..." else "Mulai dari Awal",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (BuildConfig.ENABLE_DEMO_SEED) {
                item {
                    KostCard {
                        Text("Data Simulasi Kost", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        SecondaryButton(
                            text = "Muat contoh kamar & penghuni",
                            onClick = {
                                scope.launch {
                                    container.demoSeed()
                                    onShowMessage("Data contoh diisi (jika kamar masih kosong).")
                                }
                            }
                        )
                    }
                }
            }
        }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { if (!isResetting) showResetDialog = false },
            title = { Text("Mulai dari Awal?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Semua data kost di perangkat ini (kamar, penghuni, sewa, tagihan, pembayaran, saldo keluar, foto, dan profil kost) akan dihapus permanen.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isResetting) { resetConfirmed = !resetConfirmed },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = resetConfirmed,
                            onCheckedChange = { if (!isResetting) resetConfirmed = it }
                        )
                        Text(
                            "Saya paham seluruh data kost akan dihapus dan aplikasi kembali ke tampilan awal.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = resetConfirmed && !isResetting,
                    colors = ButtonDefaults.buttonColors(containerColor = KostColors.Danger),
                    onClick = {
                        scope.launch {
                            isResetting = true
                            try {
                                container.resetAllData()
                                showResetDialog = false
                                onShowMessage("Seluruh data berhasil dihapus. Aplikasi kembali ke awal.")
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal mereset data aplikasi.")
                            } finally {
                                isResetting = false
                            }
                        }
                    }
                ) { Text(if (isResetting) "Menghapus..." else "Hapus & Mulai dari Awal") }
            },
            dismissButton = {
                TextButton(
                    enabled = !isResetting,
                    onClick = { showResetDialog = false }
                ) { Text("Batal") }
            }
        )
    }
}

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val faqItems = remember {
        listOf(
            "Bagaimana siklus tagihan bulanan & tanggal 31 bekerja?" to
                "Tanggal mulai sewa menentukan tanggal tagih setiap bulan (anchor day) secara konsisten. Jika mulai tanggal 31, tagihan bulan pendek menyesuaikan akhir bulan (28/29/30) lalu kembali ke 31 pada bulan berikutnya. Tidak ada perhitungan prorata otomatis.",
            "Apakah penghuni bisa mencicil atau membayar beberapa bulan sekaligus?" to
                "Ya. Semua pembayaran dicatat manual setelah uang diterima. Tagihan dapat dicicil berkali-kali selama tidak melebihi sisa tagihan. Untuk beberapa bulan sekaligus, gunakan menu 'Bayar beberapa bulan' pada detail sewa.",
            "Bagaimana cara memperbaiki catatan pembayaran yang salah input?" to
                "Catatan pembayaran bersifat permanen agar pembukuan tetap akurat. Buka kuitansi terkait lalu pilih 'Batalkan pembayaran (Koreksi)' dengan menyertakan alasan. Saldo tagihan akan terbuka kembali dan Anda dapat mencatat pembayaran pengganti.",
            "Bagaimana aturan Checkout (sesuai waktu & keluar mendadak)?" to
                "Checkout normal dipakai saat penghuni selesai sesuai tanggal rencana atau harian setelah masuk. Jika penghuni pergi tiba-tiba tanpa kabar, pilih opsi 'Keluar Mendadak / Tanpa Kabar' untuk menghentikan sewa segera serta membatalkan tagihan kosong bila diperlukan.",
            "Apa bedanya Cadangan .kbbak dengan Ekspor CSV Laporan?" to
                "Gunakan 'Cadangkan & Pulihkan' (.kbbak) untuk mencadangkan seluruh database atau memindahkan data ke HP lain. File CSV dari menu Laporan hanya berisi catatan arus kas untuk spreadsheet dan tidak dapat diimpor kembali.",
            "Apakah data hilang jika aplikasi dihapus?" to
                "Ya. Seluruh data tersimpan langsung di perangkat Anda tanpa pencadangan cloud otomatis. Selalu simpan cadangan .kbbak ke lokasi eksternal secara berkala sebelum mengganti atau mereset HP."
        )
    }
    var expandedIndex by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        KostBlueHeader(
            title = "Pusat Bantuan",
            subtitle = "Panduan operasional pengelola kost",
            onBack = onBack,
            extraBottomPadding = true
        )

        Column(
            modifier = Modifier
                .offset(y = (-20).dp)
                .padding(horizontal = KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            // Help topic grid
            KostCard {
                Text("Topik Panduan Cepat", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                QuickActionGrid(
                    items = listOf(
                        QuickActionItem(
                            label = "Siklus Bulanan",
                            icon = Icons.Rounded.CalendarMonth,
                            iconTint = KostColors.PrimaryDark,
                            iconBg = KostColors.PrimarySoft,
                            onClick = { expandedIndex = 0 }
                        ),
                        QuickActionItem(
                            label = "Cicilan",
                            icon = Icons.Rounded.Payments,
                            iconTint = KostColors.Success,
                            iconBg = KostColors.SuccessBg,
                            onClick = { expandedIndex = 1 }
                        ),
                        QuickActionItem(
                            label = "Koreksi",
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            iconTint = KostColors.Danger,
                            iconBg = KostColors.DangerBg,
                            onClick = { expandedIndex = 2 }
                        )
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                QuickActionGrid(
                    items = listOf(
                        QuickActionItem(
                            label = "Checkout",
                            icon = Icons.Rounded.EventBusy,
                            iconTint = KostColors.AccentAmber,
                            iconBg = KostColors.AccentAmberBg,
                            onClick = { expandedIndex = 3 }
                        ),
                        QuickActionItem(
                            label = "Backup .kbbak",
                            icon = Icons.Rounded.Backup,
                            iconTint = KostColors.AccentIndigo,
                            iconBg = KostColors.AccentIndigoBg,
                            onClick = { expandedIndex = 4 }
                        ),
                        QuickActionItem(
                            label = "Ekspor CSV",
                            icon = Icons.Rounded.Description,
                            iconTint = KostColors.AccentTeal,
                            iconBg = KostColors.AccentTealBg,
                            onClick = { expandedIndex = 5 }
                        )
                    )
                )
            }

            // Expandable FAQ accordion list
            KostCard(contentPadding = PaddingValues(0.dp)) {
                Text(
                    text = "Pertanyaan Umum",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = KostDimens.Space16, vertical = 14.dp)
                )
                HorizontalDivider(color = KostColors.Divider)
                faqItems.forEachIndexed { idx, (question, answer) ->
                    val expanded = expandedIndex == idx
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedIndex = if (expanded) -1 else idx }
                            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                            .padding(horizontal = KostDimens.Space16, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = question,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (expanded) "Tutup jawaban" else "Buka jawaban",
                                tint = KostColors.PrimaryDark
                            )
                        }
                        AnimatedVisibility(visible = expanded) {
                            Text(
                                text = answer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = KostColors.TextSecondary,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                    if (idx < faqItems.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = KostDimens.Space16),
                            color = KostColors.Divider
                        )
                    }
                }
            }

            OfflineNoticeBanner(
                text = "Seluruh data kost tersimpan aman di perangkat Anda. Simpan cadangan .kbbak secara berkala agar mudah dipulihkan."
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun CreditsScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val developers = remember {
        listOf(
            "Ahmad Ghumaydi",
            "Yeni Natalia",
            "Dwi Margaretta Manihuruk",
            "Zalwanda Vadissa Arla",
            "Rivina Kayla Nazeva"
        )
    }

    fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            onShowMessage("Tidak ditemukan browser untuk membuka $url")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Tentang & Kredit",
            subtitle = "Xiao Kost Manage • by Xiao Systems",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            item {
                KostCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF0678B6),
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_xiao_systems),
                                contentDescription = "Logo Xiao Systems",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Xiao Kost Manage",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "by Xiao Systems",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = KostColors.PrimaryDark
                            )
                            Text(
                                text = "xiaosystems.id • Versi ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelMedium,
                                color = KostColors.TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Aplikasi manajemen operasional properti kost umum untuk pengelolaan kamar, penghuni, booking DP, kontrak sewa, tagihan bulanan/paket, kuitansi & laporan PDF, serta pencadangan penuh perangkat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KostColors.TextSecondary
                    )
                }
            }

            item {
                KostCard {
                    Text("Afiliasi & Institusi", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, KostColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_univ_bina_darma),
                                contentDescription = "Logo Universitas Bina Darma",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(86.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Universitas Bina Darma",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = KostColors.TextPrimary
                            )
                        }
                    }
                }
            }

            item {
                KostCard {
                    Text("Tim Pengembang", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Dikembangkan oleh tim Xiao Systems:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KostColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    developers.forEachIndexed { idx, devName ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(KostColors.PrimarySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = KostColors.PrimaryDark
                                )
                            }
                            Text(
                                text = devName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = KostColors.TextPrimary
                            )
                        }
                        if (idx < developers.lastIndex) {
                            HorizontalDivider(color = KostColors.Divider)
                        }
                    }
                }
            }

            item {
                KostCard {
                    Text("Tautan Pengembang", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ikuti dan kunjungi profil pengembang melalui tautan resmi berikut:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KostColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { openExternalUrl("https://github.com/gumaydi") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF181717),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(KostDimens.ButtonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_brand_github),
                                contentDescription = "Logo GitHub",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("GitHub", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "https://github.com/gumaydi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { openExternalUrl("https://instagram.com/gumaydi") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE1306C),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(KostDimens.ButtonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_brand_instagram),
                                contentDescription = "Logo Instagram",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Instagram", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "https://instagram.com/gumaydi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
