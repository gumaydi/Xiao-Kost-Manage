package id.xiaosystems.kostmanage.feature.invoices

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.time.InvoiceDisplayStatus
import id.xiaosystems.kostmanage.core.time.InvoiceStatusResolver
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.CodeCircleAvatar
import id.xiaosystems.kostmanage.core.ui.components.EmptyStateCard
import id.xiaosystems.kostmanage.core.ui.components.KeyValueRow
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.MoneyHeroText
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.components.SecondaryButton
import id.xiaosystems.kostmanage.core.ui.components.StatusBadge
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.data.pdf.InvoicePdfData
import id.xiaosystems.kostmanage.data.pdf.PdfDownloadResult
import id.xiaosystems.kostmanage.data.pdf.ReceiptPdfGenerator
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.RoomFacilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

private enum class InvoiceFilter(val label: String) {
    UNPAID("Belum lunas"),
    OVERDUE("Terlambat"),
    PAID("Lunas"),
    ALL("Semua")
}

@Composable
fun InvoicesScreen(
    container: AppContainer,
    onOpenInvoiceDetail: (String) -> Unit,
    onOpenRecordPayment: (String) -> Unit,
    onOpenNewLease: () -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val invoices by container.db.invoiceDao().observeAllInvoiceBalances().collectAsStateWithLifecycle(initialValue = emptyList())

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(InvoiceFilter.UNPAID) }

    val overdueInvoices = remember(invoices, today) {
        invoices.filter {
            it.lifecycle == "ISSUED" && it.outstanding > 0L && LocalDate.parse(it.dueDate).isBefore(today)
        }
    }
    val overdueSum = remember(overdueInvoices) {
        overdueInvoices.fold(0L) { acc, inv -> RupiahMoney.safeAdd(acc, inv.outstanding) }
    }

    val filtered = remember(invoices, searchQuery, selectedFilter, today) {
        val q = searchQuery.trim().lowercase()
        invoices.filter { inv ->
            val matchesFilter = when (selectedFilter) {
                InvoiceFilter.UNPAID -> inv.lifecycle == "ISSUED" && inv.outstanding > 0L
                InvoiceFilter.OVERDUE -> inv.lifecycle == "ISSUED" && inv.outstanding > 0L && LocalDate.parse(inv.dueDate).isBefore(today)
                InvoiceFilter.PAID -> inv.lifecycle == "ISSUED" && inv.outstanding == 0L
                InvoiceFilter.ALL -> true
            }
            val matchesSearch = q.isEmpty() ||
                inv.roomCodeSnapshot.lowercase().contains(q) ||
                inv.tenantNameSnapshot.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            KostBlueHeader(
                title = "Tagihan",
                subtitle = "Per ${BillingCycle.formatDateId(today)}",
                extraBottomPadding = true
            )
        }

        item {
            Column(
                modifier = Modifier
                    .offset(y = (-22).dp)
                    .padding(horizontal = KostDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
            ) {
                KostCard {
                    Text("Tunggakan terlambat", style = MaterialTheme.typography.bodyMedium)
                    MoneyHeroText(
                        amount = overdueSum,
                        color = if (overdueSum > 0L) KostColors.Danger else KostColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (overdueInvoices.isEmpty()) {
                            "Tidak ada tagihan yang melewati jatuh tempo."
                        } else {
                            "${overdueInvoices.size} tagihan perlu ditindaklanjuti"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari kode kamar atau nama penghuni") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(KostDimens.FieldRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = KostColors.Surface,
                        unfocusedContainerColor = KostColors.Surface,
                        focusedBorderColor = KostColors.Primary,
                        unfocusedBorderColor = KostColors.Border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
                ) {
                    InvoiceFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = KostDimens.Space16)) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = if (invoices.isEmpty()) "Belum ada tagihan" else "Tidak ada tagihan pada filter ini",
                        message = if (invoices.isEmpty()) {
                            "Tagihan bulanan otomatis dibuat saat Anda mengaktifkan sewa kamar."
                        } else {
                            "Coba ubah filter atau kata kunci pencarian."
                        },
                        actionLabel = if (invoices.isEmpty()) "Mulai sewa baru" else null,
                        onAction = if (invoices.isEmpty()) onOpenNewLease else null
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { inv ->
                val statusInfo = InvoiceStatusResolver.resolve(
                    lifecycle = inv.lifecycle,
                    totalAmount = inv.totalAmount,
                    paidAmount = inv.paidAmount,
                    dueDate = LocalDate.parse(inv.dueDate),
                    today = today
                )
                val tone = when (statusInfo.status) {
                    InvoiceDisplayStatus.PAID -> BadgeTone.SUCCESS
                    InvoiceDisplayStatus.CANCELLED -> BadgeTone.NEUTRAL
                    InvoiceDisplayStatus.OVERDUE, InvoiceDisplayStatus.OVERDUE_PARTIAL -> BadgeTone.DANGER
                    InvoiceDisplayStatus.DUE_TODAY, InvoiceDisplayStatus.DUE_TODAY_PARTIAL, InvoiceDisplayStatus.PARTIAL -> BadgeTone.WARNING
                    InvoiceDisplayStatus.UNPAID -> BadgeTone.INFO
                }
                Box(
                    modifier = Modifier.padding(horizontal = KostDimens.Space16, vertical = 6.dp)
                ) {
                    KostCard(onClick = { onOpenInvoiceDetail(inv.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            CodeCircleAvatar(code = inv.roomCodeSnapshot, tone = tone)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${inv.roomCodeSnapshot} · ${inv.tenantNameSnapshot}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = buildString {
                                        append(
                                            BillingCycle.formatPeriodRangeId(
                                                LocalDate.parse(inv.periodStart),
                                                LocalDate.parse(inv.periodEnd)
                                            )
                                        )
                                        if (inv.periodMonths > 1) append(" (${inv.periodMonths} bln)")
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusBadge(label = statusInfo.label, tone = tone)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (inv.discountAmount > 0L && inv.baseAmount > 0L) {
                            KeyValueRow("Tarif normal (${inv.periodMonths} bln)", RupiahMoney.formatRupiah(inv.baseAmount))
                            KeyValueRow("Potongan harga", "-${RupiahMoney.formatRupiah(inv.discountAmount)}", valueColor = KostColors.Success)
                        }
                        KeyValueRow("Total tagihan", RupiahMoney.formatRupiah(inv.totalAmount))
                        KeyValueRow("Sudah dibayar", RupiahMoney.formatRupiah(inv.paidAmount))
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = KostColors.Border
                        )
                        KeyValueRow(
                            label = "Sisa",
                            value = RupiahMoney.formatRupiah(inv.outstanding),
                            bold = true
                        )
                        if (inv.lifecycle == "ISSUED" && inv.outstanding > 0L) {
                            Spacer(modifier = Modifier.height(12.dp))
                            PrimaryButton(
                                text = "Catat pembayaran",
                                onClick = { onOpenRecordPayment(inv.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InvoiceDetailScreen(
    container: AppContainer,
    invoiceId: String,
    onBack: () -> Unit,
    onOpenRecordPayment: (String) -> Unit,
    onOpenReceipt: (String) -> Unit,
    onOpenLeaseDetail: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val invoice by container.db.invoiceDao().observeInvoiceBalanceById(invoiceId).collectAsStateWithLifecycle(initialValue = null)
    val payments by container.db.paymentDao().observePaymentsForInvoice(invoiceId).collectAsStateWithLifecycle(initialValue = emptyList())
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())
    val lease by container.db.leaseDao().observeLeaseById(invoice?.leaseId ?: "").collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)

    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf("") }
    var cancelError by remember { mutableStateOf<String?>(null) }
    var isCancelling by remember { mutableStateOf(false) }
    var isPdfBusy by remember { mutableStateOf(false) }
    var pendingSafPdfData by remember { mutableStateOf<InvoicePdfData?>(null) }
    val scope = rememberCoroutineScope()

    val pdfSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val data = pendingSafPdfData
        pendingSafPdfData = null
        if (uri == null || data == null) return@rememberLauncherForActivityResult
        scope.launch {
            isPdfBusy = true
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        ReceiptPdfGenerator.writeInvoicePdfToStream(data, os)
                    } ?: error("Gagal membuka berkas tujuan PDF.")
                }
                onShowMessage("PDF Tagihan berhasil disimpan.")
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Gagal menyimpan PDF Tagihan.")
            } finally {
                isPdfBusy = false
            }
        }
    }

    val currentInv = invoice
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = currentInv?.let { "Tagihan ${it.roomCodeSnapshot}" } ?: "Detail Tagihan",
            subtitle = currentInv?.tenantNameSnapshot,
            onBack = onBack
        )

        if (currentInv == null) {
            Box(modifier = Modifier.padding(KostDimens.Space16)) {
                Text("Memuat detail tagihan...", style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        val statusInfo = InvoiceStatusResolver.resolve(
            lifecycle = currentInv.lifecycle,
            totalAmount = currentInv.totalAmount,
            paidAmount = currentInv.paidAmount,
            dueDate = LocalDate.parse(currentInv.dueDate),
            today = today
        )
        val tone = when (statusInfo.status) {
            InvoiceDisplayStatus.PAID -> BadgeTone.SUCCESS
            InvoiceDisplayStatus.CANCELLED -> BadgeTone.NEUTRAL
            InvoiceDisplayStatus.OVERDUE, InvoiceDisplayStatus.OVERDUE_PARTIAL -> BadgeTone.DANGER
            else -> BadgeTone.WARNING
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            KostCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${currentInv.roomCodeSnapshot} · ${currentInv.tenantNameSnapshot}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            BillingCycle.formatPeriodRangeId(
                                LocalDate.parse(currentInv.periodStart),
                                LocalDate.parse(currentInv.periodEnd)
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    StatusBadge(label = statusInfo.label, tone = tone)
                }
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Durasi tagihan", if (currentInv.periodMonths > 1) "${currentInv.periodMonths} bulan (Paket)" else "1 bulan")
                KeyValueRow("Jatuh tempo", BillingCycle.formatDateId(LocalDate.parse(currentInv.dueDate)))
                if (currentInv.discountAmount > 0L && currentInv.baseAmount > 0L) {
                    KeyValueRow("Tarif normal", RupiahMoney.formatRupiah(currentInv.baseAmount))
                    KeyValueRow(
                        if (currentInv.discountNote.isNotBlank()) "Potongan (${currentInv.discountNote})" else "Potongan harga",
                        "-${RupiahMoney.formatRupiah(currentInv.discountAmount)}",
                        valueColor = KostColors.Success
                    )
                }
                KeyValueRow("Total tagihan", RupiahMoney.formatRupiah(currentInv.totalAmount))
                KeyValueRow("Pembayaran bersih", RupiahMoney.formatRupiah(currentInv.paidAmount))
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = KostColors.Border)
                KeyValueRow("Sisa tagihan", RupiahMoney.formatRupiah(currentInv.outstanding), bold = true)
                if (currentInv.lifecycle == "CANCELLED") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OfflineNoticeBanner(
                        text = "Tagihan dibatalkan: ${currentInv.cancelReason}",
                        tone = BadgeTone.NEUTRAL
                    )
                }
            }

            val canPay = currentInv.lifecycle == "ISSUED" && currentInv.outstanding > 0L
            PrimaryButton(
                text = "Catat pembayaran",
                enabled = canPay,
                disabledReason = when {
                    currentInv.lifecycle == "CANCELLED" -> "Tagihan yang dibatalkan tidak dapat dibayar."
                    currentInv.outstanding <= 0L -> "Tagihan sudah lunas."
                    else -> null
                },
                onClick = { onOpenRecordPayment(currentInv.id) }
            )

            val roomObj = rooms.firstOrNull { it.id == lease?.roomId || it.code == currentInv.roomCodeSnapshot }
            val roomFacilities = roomObj?.let { RoomFacilities.formatSummary(it.facilities) }.orEmpty()
            val periodLabel = BillingCycle.formatPeriodRangeId(
                LocalDate.parse(currentInv.periodStart),
                LocalDate.parse(currentInv.periodEnd)
            )
            val leaseDurationInfo = lease?.let {
                if (!it.plannedEndDate.isNullOrBlank()) {
                    "Mulai ${it.startDate} s.d. ${it.plannedEndDate}"
                } else {
                    "Mulai ${it.startDate} (Bulanan)"
                }
            }.orEmpty()
            val bankSummary = meta?.let { m ->
                if (m.bankName.isNotBlank() && m.bankAccountNumber.isNotBlank()) {
                    val holder = if (m.bankAccountHolder.isNotBlank()) " a.n. ${m.bankAccountHolder}" else ""
                    "${m.bankName} ${m.bankAccountNumber}$holder"
                } else ""
            }.orEmpty()
            val invoicePdfData = remember(currentInv, meta, roomFacilities, leaseDurationInfo, today, statusInfo, bankSummary) {
                InvoicePdfData(
                    propertyName = meta?.propertyName ?: "Properti Kost",
                    propertyAddress = meta?.address.orEmpty(),
                    propertyPhone = meta?.phone.orEmpty(),
                    ownerName = meta?.ownerName.orEmpty(),
                    bankInfoSummary = bankSummary,
                    footerNote = meta?.invoiceFooterNote.orEmpty(),
                    invoiceNo = "INV-${currentInv.id.take(8).uppercase()}",
                    statusLabel = statusInfo.label.uppercase(),
                    isCancelled = currentInv.lifecycle == "CANCELLED",
                    isPaid = currentInv.outstanding <= 0L && currentInv.lifecycle == "ISSUED",
                    isOverdue = statusInfo.status == InvoiceDisplayStatus.OVERDUE || statusInfo.status == InvoiceDisplayStatus.OVERDUE_PARTIAL,
                    roomCode = currentInv.roomCodeSnapshot,
                    roomFacilitiesSummary = roomFacilities,
                    tenantName = currentInv.tenantNameSnapshot,
                    periodLabel = periodLabel,
                    periodMonths = currentInv.periodMonths,
                    dueDateLabel = BillingCycle.formatDateId(LocalDate.parse(currentInv.dueDate)),
                    leaseDurationInfo = leaseDurationInfo,
                    baseAmount = currentInv.baseAmount,
                    discountAmount = currentInv.discountAmount,
                    discountNote = currentInv.discountNote,
                    totalAmount = currentInv.totalAmount,
                    paidAmount = currentInv.paidAmount,
                    outstandingAmount = currentInv.outstanding,
                    cancelReason = currentInv.cancelReason,
                    printedDateLabel = BillingCycle.formatDateId(today)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
            ) {
                SecondaryButton(
                    text = if (isPdfBusy) "Memproses..." else "Simpan PDF",
                    enabled = !isPdfBusy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            isPdfBusy = true
                            try {
                                val res = withContext(Dispatchers.IO) {
                                    ReceiptPdfGenerator.saveInvoicePdfToDownloads(context, invoicePdfData)
                                }
                                when (res) {
                                    is PdfDownloadResult.SavedToDownloads -> {
                                        onShowMessage("PDF Tagihan tersimpan di ${res.displayPath}")
                                    }
                                    is PdfDownloadResult.RequiresSaf -> {
                                        pendingSafPdfData = invoicePdfData
                                        pdfSafLauncher.launch(res.suggestedFileName)
                                    }
                                }
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal menyimpan PDF Tagihan.")
                            } finally {
                                isPdfBusy = false
                            }
                        }
                    }
                )
                SecondaryButton(
                    text = "Bagikan PDF",
                    enabled = !isPdfBusy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            isPdfBusy = true
                            try {
                                val pdfUri = withContext(Dispatchers.IO) {
                                    ReceiptPdfGenerator.createShareableInvoicePdfUri(context, invoicePdfData)
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_SUBJECT, "Tagihan Sewa ${currentInv.roomCodeSnapshot} ($periodLabel)")
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Tagihan Sewa ${meta?.propertyName ?: "Properti Kost"} - Kamar ${currentInv.roomCodeSnapshot} a.n. ${currentInv.tenantNameSnapshot} (${RupiahMoney.formatRupiah(currentInv.outstanding)})"
                                    )
                                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Bagikan PDF Tagihan"))
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal membagikan PDF Tagihan.")
                            } finally {
                                isPdfBusy = false
                            }
                        }
                    }
                )
            }

            SecondaryButton(
                text = "Bagikan teks tagihan",
                onClick = {
                    val shareText = buildString {
                        appendLine("=== TAGIHAN ${meta?.propertyName ?: "Properti Kost"} ===")
                        appendLine("Kamar: ${currentInv.roomCodeSnapshot}")
                        if (roomFacilities.isNotBlank()) appendLine("Fasilitas: $roomFacilities")
                        appendLine("Penghuni: ${currentInv.tenantNameSnapshot}")
                        appendLine("Periode: $periodLabel")
                        appendLine("Jatuh tempo: ${BillingCycle.formatDateId(LocalDate.parse(currentInv.dueDate))}")
                        appendLine("Status: ${statusInfo.label}")
                        appendLine("Total Tagihan: ${RupiahMoney.formatRupiah(currentInv.totalAmount)}")
                        appendLine("Sudah Dibayar: ${RupiahMoney.formatRupiah(currentInv.paidAmount)}")
                        appendLine("Sisa Harus Dibayar: ${RupiahMoney.formatRupiah(currentInv.outstanding)}")
                        if (bankSummary.isNotBlank() && currentInv.outstanding > 0L) {
                            appendLine("Transfer ke: $bankSummary")
                        }
                    }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Tagihan Kamar ${currentInv.roomCodeSnapshot}")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Bagikan Teks Tagihan"))
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
            ) {
                SecondaryButton(
                    text = "Lihat sewa",
                    onClick = { onOpenLeaseDetail(currentInv.leaseId) },
                    modifier = Modifier.weight(1f)
                )
                if (currentInv.lifecycle == "ISSUED" && currentInv.paidAmount == 0L) {
                    SecondaryButton(
                        text = "Batalkan tagihan",
                        onClick = {
                            cancelReason = ""
                            cancelError = null
                            showCancelDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text("Riwayat Pembayaran Tagihan (${payments.size})", style = MaterialTheme.typography.titleMedium)
            if (payments.isEmpty()) {
                KostCard {
                    Text("Belum ada catatan pembayaran pada tagihan ini.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                payments.forEach { p ->
                    val isReversed = p.reversalId != null
                    KostCard(onClick = { onOpenReceipt(p.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    RupiahMoney.formatRupiah(p.amount),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "${PaymentMethod.fromCode(p.method).label} • ${p.receivedDate}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    p.receiptNo,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            StatusBadge(
                                label = if (isReversed) "Dibatalkan" else "Sah",
                                tone = if (isReversed) BadgeTone.DANGER else BadgeTone.SUCCESS
                            )
                        }
                        if (isReversed && !p.reversalReason.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Alasan pembatalan: ${p.reversalReason}",
                                style = MaterialTheme.typography.labelMedium,
                                color = KostColors.Danger
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCancelDialog && currentInv != null) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Batalkan Tagihan?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tagihan yang dibatalkan tidak masuk piutang dan tidak diterbitkan ulang otomatis oleh rekonsiliasi.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = {
                            cancelReason = it
                            cancelError = null
                        },
                        label = { Text("Alasan pembatalan (wajib)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (cancelError != null) {
                        Text(cancelError!!, color = KostColors.Danger, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isCancelling && cancelReason.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = KostColors.Danger),
                    onClick = {
                        scope.launch {
                            isCancelling = true
                            try {
                                container.cancelInvoice(currentInv.id, cancelReason)
                                showCancelDialog = false
                                onShowMessage("Tagihan dibatalkan.")
                            } catch (e: Exception) {
                                cancelError = e.message ?: "Gagal membatalkan tagihan."
                            } finally {
                                isCancelling = false
                            }
                        }
                    }
                ) { Text("Batalkan tagihan") }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text("Kembali") }
            }
        )
    }
}
