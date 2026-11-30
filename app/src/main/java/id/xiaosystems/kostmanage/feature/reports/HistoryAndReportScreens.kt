package id.xiaosystems.kostmanage.feature.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.DatePickerField
import id.xiaosystems.kostmanage.core.ui.components.EmptyStateCard
import id.xiaosystems.kostmanage.core.ui.components.KeyValueRow
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.MoneyHeroText
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.core.ui.theme.KostMonoFontFamily
import id.xiaosystems.kostmanage.core.files.LocalImageStore
import id.xiaosystems.kostmanage.core.ui.components.StoredPhotoThumbnail
import id.xiaosystems.kostmanage.data.backup.CsvExporter
import id.xiaosystems.kostmanage.data.local.dao.ReceiptEventRow
import id.xiaosystems.kostmanage.data.local.entity.CashOutflowEntity
import id.xiaosystems.kostmanage.domain.model.OutflowCategory
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.ReportSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private data class ActivityEntryUi(
    val key: String,
    val paymentId: String?,
    val outflow: CashOutflowEntity? = null,
    val eventDate: String,
    val title: String,
    val subtitle: String,
    val receiptNo: String,
    val method: String,
    val signedAmount: Long,
    val isReversal: Boolean,
    val isOutflow: Boolean = false
)

@Composable
fun HistoryScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenReceipt: (String) -> Unit,
    onOpenReports: () -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val payments by container.db.paymentDao().observeAllPaymentHistory().collectAsStateWithLifecycle(initialValue = emptyList())
    val reversals by container.db.paymentDao().observeAllReversalHistory().collectAsStateWithLifecycle(initialValue = emptyList())
    val outflows by container.db.cashOutflowDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)
    val currentMonth = YearMonth.from(today)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterMode by rememberSaveable { mutableStateOf("ALL") }
    var selectedOutflow by remember { mutableStateOf<CashOutflowEntity?>(null) }

    val allEntries = remember(payments, reversals, outflows) {
        val payEntries = payments.map { p ->
            ActivityEntryUi(
                key = "P_${p.id}",
                paymentId = p.id,
                eventDate = p.receivedDate,
                title = "Kamar ${p.roomCodeSnapshot} · ${p.tenantNameSnapshot}",
                subtitle = "${BillingCycle.formatShortDateId(LocalDate.parse(p.receivedDate))} • ${PaymentMethod.fromCode(p.method).label}",
                receiptNo = p.receiptNo,
                method = p.method,
                signedAmount = p.amount,
                isReversal = false
            )
        }
        val revEntries = reversals.map { r ->
            ActivityEntryUi(
                key = "R_${r.id}",
                paymentId = r.paymentId,
                eventDate = r.reversalDate,
                title = "Koreksi ${r.roomCodeSnapshot} · ${r.tenantNameSnapshot}",
                subtitle = "${BillingCycle.formatShortDateId(LocalDate.parse(r.reversalDate))} • ${r.reason.take(40)}",
                receiptNo = r.receiptNo,
                method = r.method,
                signedAmount = -r.amount,
                isReversal = true
            )
        }
        val outEntries = outflows.map { o ->
            val cat = OutflowCategory.fromCode(o.category).label
            val toPart = if (o.recipient.isNotBlank()) " → ${o.recipient}" else ""
            ActivityEntryUi(
                key = "O_${o.id}",
                paymentId = null,
                outflow = o,
                eventDate = o.outflowDate,
                title = "$cat$toPart",
                subtitle = "${BillingCycle.formatShortDateId(LocalDate.parse(o.outflowDate))} • ${PaymentMethod.fromCode(o.method).label}",
                receiptNo = o.reference.ifBlank { "KAS-KELUAR" },
                method = o.method,
                signedAmount = -o.amount,
                isReversal = false,
                isOutflow = true
            )
        }
        (payEntries + revEntries + outEntries).sortedWith(
            compareByDescending<ActivityEntryUi> { it.eventDate }.thenByDescending { it.key }
        )
    }

    val filtered = remember(allEntries, searchQuery, filterMode) {
        val q = searchQuery.trim().lowercase()
        allEntries.filter { entry ->
            val matchesFilter = when (filterMode) {
                "ALL" -> true
                "REVERSAL" -> entry.isReversal
                "OUTFLOW" -> entry.isOutflow
                else -> !entry.isReversal && !entry.isOutflow && entry.method == filterMode
            }
            val matchesSearch = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.receiptNo.lowercase().contains(q) ||
                entry.subtitle.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    val groupedByMonth = remember(filtered) {
        filtered.groupBy { YearMonth.from(LocalDate.parse(it.eventDate)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        // Activity header with integrated search bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(KostColors.HeaderGradient)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = KostDimens.Space16, end = KostDimens.Space16, top = 8.dp, bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(KostDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Aktivitas",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
                IconButton(
                    onClick = onOpenReports,
                    modifier = Modifier.size(KostDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Assessment,
                        contentDescription = "Laporan & Statement",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari penghuni, kamar, atau nomor nota") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = KostColors.TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = KostDimens.Space16, vertical = KostDimens.Space8),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to "Semua",
                PaymentMethod.CASH.code to "Tunai",
                PaymentMethod.BANK_TRANSFER.code to "Transfer",
                "OUTFLOW" to "Saldo Keluar",
                "REVERSAL" to "Pembatalan"
            ).forEach { (code, label) ->
                FilterChip(
                    selected = filterMode == code,
                    onClick = { filterMode = code },
                    label = { Text(label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            if (groupedByMonth.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "Belum ada aktivitas pembayaran",
                        message = "Pembayaran sewa, DP booking, dan pembatalan akan tercatat berurutan per bulan di sini."
                    )
                }
            } else {
                groupedByMonth.forEach { (month, entries) ->
                    val monthNet = entries.sumOf { it.signedAmount }
                    item(key = "header_$month") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (month == currentMonth) "Bulan Ini" else BillingCycle.formatMonthYearId(month),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.clickable(onClick = onOpenReports)
                            ) {
                                Text(
                                    text = if (monthNet >= 0) "+${RupiahMoney.formatRupiah(monthNet)}" else RupiahMoney.formatRupiah(monthNet),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (monthNet >= 0) KostColors.Success else KostColors.Danger
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(KostColors.PrimaryBright),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Buka laporan",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "card_$month") {
                        KostCard(contentPadding = PaddingValues(0.dp)) {
                            entries.forEachIndexed { idx, entry ->
                                val iconVec = when {
                                    entry.isReversal -> Icons.AutoMirrored.Rounded.Undo
                                    entry.isOutflow -> Icons.Rounded.ArrowUpward
                                    entry.method == PaymentMethod.BANK_TRANSFER.code -> Icons.Rounded.AccountBalance
                                    else -> Icons.Rounded.Payments
                                }
                                val iconTint = when {
                                    entry.isReversal -> KostColors.Danger
                                    entry.isOutflow -> KostColors.Warning
                                    else -> KostColors.PrimaryDark
                                }
                                val iconBg = when {
                                    entry.isReversal -> KostColors.DangerBg
                                    entry.isOutflow -> KostColors.AccentAmberBg
                                    else -> KostColors.PrimarySoft
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (entry.paymentId != null) {
                                                onOpenReceipt(entry.paymentId)
                                            } else if (entry.outflow != null) {
                                                selectedOutflow = entry.outflow
                                            }
                                        }
                                        .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                                        .padding(horizontal = KostDimens.Space16, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(iconBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(iconVec, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                        Text(entry.subtitle, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                        Text(
                                            text = entry.receiptNo.take(18),
                                            fontFamily = KostMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = KostColors.TextSecondary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (entry.signedAmount >= 0) {
                                                "+${RupiahMoney.formatRupiah(entry.signedAmount)}"
                                            } else {
                                                RupiahMoney.formatRupiah(entry.signedAmount)
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (entry.isReversal || entry.isOutflow) KostColors.Danger else KostColors.TextPrimary
                                        )
                                        Surface(
                                            color = when {
                                                entry.isReversal -> KostColors.DangerBg
                                                entry.isOutflow -> KostColors.AccentAmberBg
                                                else -> KostColors.PrimarySoft
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (entry.isOutflow) Icons.Rounded.ArrowUpward else Icons.AutoMirrored.Rounded.ReceiptLong,
                                                contentDescription = null,
                                                tint = when {
                                                    entry.isReversal -> KostColors.Danger
                                                    entry.isOutflow -> KostColors.Warning
                                                    else -> KostColors.PrimaryDark
                                                },
                                                modifier = Modifier
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .size(13.dp)
                                            )
                                        }
                                    }
                                }
                                if (idx < entries.lastIndex) {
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
    }

    val detailOut = selectedOutflow
    if (detailOut != null) {
        AlertDialog(
            onDismissRequest = { selectedOutflow = null },
            title = { Text("Detail Saldo Keluar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValueRow("Kategori", OutflowCategory.fromCode(detailOut.category).label)
                    KeyValueRow("Nominal", "-${RupiahMoney.formatRupiah(detailOut.amount)}", valueColor = KostColors.Danger, bold = true)
                    KeyValueRow("Tanggal", BillingCycle.formatDateId(LocalDate.parse(detailOut.outflowDate)))
                    if (detailOut.recipient.isNotBlank()) KeyValueRow("Penerima", detailOut.recipient)
                    KeyValueRow("Metode", PaymentMethod.fromCode(detailOut.method).label)
                    if (detailOut.reference.isNotBlank()) KeyValueRow("Referensi", detailOut.reference)
                    if (detailOut.notes.isNotBlank()) KeyValueRow("Catatan", detailOut.notes)
                    if (detailOut.proofImagePath.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        StoredPhotoThumbnail(
                            storedPath = detailOut.proofImagePath,
                            contentDescription = "Bukti penyerahan atau transfer",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedOutflow = null }) { Text("Tutup") }
            }
        )
    }
}

@Composable
fun ReportsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)
    val thisMonth = YearMonth.from(today)

    var startDateIso by rememberSaveable { mutableStateOf(thisMonth.atDay(1).toString()) }
    var endDateIso by rememberSaveable { mutableStateOf(thisMonth.atEndOfMonth().toString()) }
    var summary by remember { mutableStateOf<ReportSummary?>(null) }
    var events by remember { mutableStateOf<List<ReceiptEventRow>>(emptyList()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showCsvPrivacyDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val csvText = CsvExporter.buildPaymentEventsCsv(events)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(csvText.toByteArray(StandardCharsets.UTF_8))
                        os.flush()
                    } ?: error("Gagal membuka berkas tujuan CSV.")
                }
                onShowMessage("Laporan CSV berhasil diekspor (${events.size} baris).")
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Gagal mengekspor laporan CSV.")
            }
        }
    }

    LaunchedEffect(startDateIso, endDateIso) {
        errorText = null
        try {
            val (s, ev) = container.generateReport(LocalDate.parse(startDateIso), LocalDate.parse(endDateIso))
            summary = s
            events = ev
        } catch (e: Exception) {
            errorText = e.message
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Laporan Penerimaan",
            subtitle = "Rentang $startDateIso s.d. $endDateIso",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            item {
                KostCard {
                    Text("Pilih Rentang Tanggal", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = startDateIso == thisMonth.atDay(1).toString() && endDateIso == thisMonth.atEndOfMonth().toString(),
                            onClick = {
                                startDateIso = thisMonth.atDay(1).toString()
                                endDateIso = thisMonth.atEndOfMonth().toString()
                            },
                            label = { Text("Bulan ini") }
                        )
                        val prevMonth = thisMonth.minusMonths(1)
                        FilterChip(
                            selected = startDateIso == prevMonth.atDay(1).toString() && endDateIso == prevMonth.atEndOfMonth().toString(),
                            onClick = {
                                startDateIso = prevMonth.atDay(1).toString()
                                endDateIso = prevMonth.atEndOfMonth().toString()
                            },
                            label = { Text("Bulan lalu") }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DatePickerField(
                        label = "Dari tanggal",
                        selectedDate = LocalDate.parse(startDateIso),
                        onDateSelected = { startDateIso = it.toString() }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DatePickerField(
                        label = "Sampai tanggal",
                        selectedDate = LocalDate.parse(endDateIso),
                        onDateSelected = { endDateIso = it.toString() }
                    )
                }
            }

            if (errorText != null) {
                item {
                    OfflineNoticeBanner(text = errorText!!, tone = BadgeTone.DANGER)
                }
            }

            val rep = summary
            if (rep != null) {
                item {
                    KostCard {
                        Text("Penerimaan Bersih Rentang Terpilih", style = MaterialTheme.typography.bodyMedium)
                        MoneyHeroText(
                            amount = rep.netReceipts,
                            color = if (rep.netReceipts < 0) KostColors.Danger else KostColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        KeyValueRow("Penerimaan bruto", RupiahMoney.formatRupiah(rep.grossReceipts))
                        KeyValueRow("Koreksi / pembatalan", "-${RupiahMoney.formatRupiah(rep.totalReversals)}", valueColor = KostColors.Danger)
                        KeyValueRow("Penerimaan bersih", RupiahMoney.formatRupiah(rep.netReceipts), bold = true)
                        if (rep.totalOutflows > 0L) {
                            KeyValueRow("Saldo keluar / setor pemilik", "-${RupiahMoney.formatRupiah(rep.totalOutflows)}", valueColor = KostColors.Warning)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = KostColors.Border)
                            KeyValueRow("Sisa kas rentang terpilih", RupiahMoney.formatRupiah(rep.netCashFlow), bold = true)
                        }
                    }
                }

                item {
                    KostCard {
                        Text("Piutang Berjalan Terkini (Per Hari Ini)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        KeyValueRow("Piutang jatuh tempo s.d. hari ini", RupiahMoney.formatRupiah(rep.currentReceivablesAsOfToday))
                        KeyValueRow(
                            "Tunggakan melewati jatuh tempo",
                            RupiahMoney.formatRupiah(rep.currentOverdueAsOfToday),
                            valueColor = if (rep.currentOverdueAsOfToday > 0) KostColors.Danger else KostColors.TextPrimary
                        )
                    }
                }

                item {
                    OfflineNoticeBanner(
                        text = "Ekspor CSV berisi pergerakan pembayaran/pembatalan untuk laporan saja, BUKAN cadangan lengkap untuk pemulihan data."
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PrimaryButton(
                        text = "Ekspor CSV Laporan (${events.size} baris)",
                        onClick = { showCsvPrivacyDialog = true }
                    )
                }

                item {
                    Text("Arus Penerimaan & Koreksi (${events.size})", style = MaterialTheme.typography.titleMedium)
                }

                items(events, key = { "${it.eventType}_${it.eventId}" }) { ev ->
                    KostCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ev.roomCode} · ${ev.tenantName}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${ev.eventDate} • ${if (ev.eventType == "PAYMENT") "Pembayaran" else "Pembatalan"} • ${PaymentMethod.fromCode(ev.method).label}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Text(
                                text = RupiahMoney.formatRupiah(ev.signedAmount),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (ev.signedAmount < 0) KostColors.Danger else KostColors.Success
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCsvPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showCsvPrivacyDialog = false },
            title = { Text("Perhatian Privasi Ekspor CSV") },
            text = {
                Text(
                    "File CSV berisi nama penghuni dan catatan pembayaran dalam teks biasa (tidak terenkripsi). Pastikan Anda memilih folder dan penerima yang tepat.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCsvPrivacyDialog = false
                        csvLauncher.launch("kost-bahagia-laporan-$startDateIso-$endDateIso.csv")
                    }
                ) { Text("Pilih lokasi simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCsvPrivacyDialog = false }) { Text("Batal") }
            }
        )
    }
}
