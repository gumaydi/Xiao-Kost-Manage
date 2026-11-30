package id.xiaosystems.kostmanage.feature.payments

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.CashierAmountCard
import id.xiaosystems.kostmanage.core.ui.components.DatePickerField
import id.xiaosystems.kostmanage.core.ui.components.FullscreenPhotoDialog
import id.xiaosystems.kostmanage.core.ui.components.KeyValueRow
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.components.ProofPhotoPickerCard
import id.xiaosystems.kostmanage.core.ui.components.RupiahAmountField
import id.xiaosystems.kostmanage.core.ui.components.SecondaryButton
import id.xiaosystems.kostmanage.core.ui.components.StatusBadge
import id.xiaosystems.kostmanage.core.ui.components.StoredPhotoThumbnail
import id.xiaosystems.kostmanage.core.ui.components.TicketDashedDivider
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.core.ui.theme.KostMonoFontFamily
import id.xiaosystems.kostmanage.core.ui.theme.KostOpenSansFontFamily
import id.xiaosystems.kostmanage.data.pdf.PdfDownloadResult
import id.xiaosystems.kostmanage.data.pdf.ReceiptPdfData
import id.xiaosystems.kostmanage.data.pdf.ReceiptPdfGenerator
import id.xiaosystems.kostmanage.domain.model.PaymentAllocationInput
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.RecordPaymentBatchRequest
import id.xiaosystems.kostmanage.domain.model.RoomFacilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentScreen(
    container: AppContainer,
    initialInvoiceId: String?,
    replacesPaymentId: String?,
    onBack: () -> Unit,
    onPaymentSaved: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val allInvoices by container.db.invoiceDao().observeAllInvoiceBalances().collectAsStateWithLifecycle(initialValue = emptyList())

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)

    val payableInvoices = remember(allInvoices) {
        allInvoices.filter { it.lifecycle == "ISSUED" && it.outstanding > 0L }
    }

    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    val batchId = rememberSaveable { UUID.randomUUID().toString() }
    var selectedInvoiceId by rememberSaveable { mutableStateOf(initialInvoiceId ?: "") }
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var amountInitializedFor by rememberSaveable { mutableStateOf("") }
    var methodCode by rememberSaveable { mutableStateOf(PaymentMethod.CASH.code) }
    var receivedDateIso by rememberSaveable { mutableStateOf(today.toString()) }
    var reference by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var proofImagePath by rememberSaveable { mutableStateOf("") }
    var invoiceSearchQuery by rememberSaveable { mutableStateOf("") }

    var showMethodSheet by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val filteredPayableInvoices = remember(payableInvoices, invoiceSearchQuery) {
        val q = invoiceSearchQuery.trim().lowercase()
        if (q.isEmpty()) payableInvoices else payableInvoices.filter { inv ->
            inv.tenantNameSnapshot.lowercase().contains(q) ||
                inv.roomCodeSnapshot.lowercase().contains(q) ||
                inv.periodStart.lowercase().contains(q)
        }
    }

    val selectedInvoice = payableInvoices.firstOrNull { it.id == selectedInvoiceId }
        ?: payableInvoices.firstOrNull()

    LaunchedEffect(selectedInvoice?.id) {
        if (selectedInvoice != null) {
            selectedInvoiceId = selectedInvoice.id
            if (amountInitializedFor != selectedInvoice.id) {
                amountDigits = selectedInvoice.outstanding.toString()
                amountInitializedFor = selectedInvoice.id
            }
        }
    }

    val method = PaymentMethod.fromCode(methodCode)
    val receivedDate = LocalDate.parse(receivedDateIso)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = if (replacesPaymentId != null) "Catat Pembayaran Pengganti" else "Catat Pembayaran",
            subtitle = "Penerimaan dicatat manual oleh pengelola.",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            if (selectedInvoice == null) {
                OfflineNoticeBanner(
                    text = "Tidak ada tagihan yang masih memiliki sisa untuk dibayar saat ini.",
                    tone = BadgeTone.WARNING
                )
                return@Column
            }

            if (initialInvoiceId == null && payableInvoices.isNotEmpty()) {
                KostCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pilih Tagihan", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${payableInvoices.size} tagihan",
                            style = MaterialTheme.typography.labelMedium,
                            color = KostColors.PrimaryDark
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = invoiceSearchQuery,
                        onValueChange = { invoiceSearchQuery = it },
                        placeholder = { Text("Cari nama penghuni atau kamar...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (filteredPayableInvoices.isEmpty()) {
                        Text(
                            "Tidak ada tagihan yang cocok dengan '$invoiceSearchQuery'.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KostColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        val visibleRows = filteredPayableInvoices.size.coerceAtMost(4)
                        val listHeight = (visibleRows * 68).dp
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(listHeight)
                        ) {
                            items(filteredPayableInvoices, key = { it.id }) { inv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp)
                                        .clickable {
                                            selectedInvoiceId = inv.id
                                            amountDigits = inv.outstanding.toString()
                                            amountInitializedFor = inv.id
                                            errorText = null
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedInvoice.id == inv.id,
                                        onClick = {
                                            selectedInvoiceId = inv.id
                                            amountDigits = inv.outstanding.toString()
                                            amountInitializedFor = inv.id
                                            errorText = null
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${inv.roomCodeSnapshot} · ${inv.tenantNameSnapshot}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                        Text(
                                            "${inv.periodStart} • Sisa ${RupiahMoney.formatRupiah(inv.outstanding)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        if (filteredPayableInvoices.size > 4) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Menampilkan 4 teratas dari ${filteredPayableInvoices.size} tagihan — gulir daftar ke bawah atau gunakan pencarian.",
                                style = MaterialTheme.typography.labelMedium,
                                color = KostColors.TextSecondary
                            )
                        }
                    }
                }
            }

            KostCard {
                Text(
                    "${selectedInvoice.roomCodeSnapshot} · ${selectedInvoice.tenantNameSnapshot}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Periode ${BillingCycle.formatPeriodRangeId(LocalDate.parse(selectedInvoice.periodStart), LocalDate.parse(selectedInvoice.periodEnd))}",
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Total tagihan", RupiahMoney.formatRupiah(selectedInvoice.totalAmount))
                KeyValueRow("Sisa tagihan", RupiahMoney.formatRupiah(selectedInvoice.outstanding), bold = true)
            }

            val parsedAmount = RupiahMoney.parseRupiahInput(amountDigits)
            val amountError = when {
                amountDigits.isEmpty() -> null
                parsedAmount == null -> "Masukkan nominal rupiah yang valid."
                parsedAmount > selectedInvoice.outstanding -> "Nominal melebihi sisa tagihan (${RupiahMoney.formatRupiah(selectedInvoice.outstanding)})."
                else -> null
            }

            CashierAmountCard(
                label = "Nominal diterima (dapat dicicil)",
                digitsValue = amountDigits,
                onDigitsChange = {
                    amountDigits = it
                    errorText = null
                },
                maxAmount = selectedInvoice.outstanding,
                errorText = amountError,
                helperText = "Maksimal ${RupiahMoney.formatRupiah(selectedInvoice.outstanding)}"
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                    .clip(RoundedCornerShape(KostDimens.FieldRadius))
                    .clickable { showMethodSheet = true },
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                color = KostColors.Surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, KostColors.Border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Metode pembayaran", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(method.label, style = MaterialTheme.typography.bodyLarge)
                    }
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Pilih metode pembayaran")
                }
            }

            DatePickerField(
                label = "Tanggal diterima",
                selectedDate = receivedDate,
                onDateSelected = {
                    receivedDateIso = it.toString()
                    errorText = null
                }
            )

            OutlinedTextField(
                value = reference,
                onValueChange = { reference = it },
                label = { Text("Referensi transfer / catatan ringkas (opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = KostColors.Surface,
                    unfocusedContainerColor = KostColors.Surface
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan tambahan (opsional)") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = KostColors.Surface,
                    unfocusedContainerColor = KostColors.Surface
                ),
                modifier = Modifier.fillMaxWidth()
            )

            ProofPhotoPickerCard(
                title = "Bukti Pembayaran / Foto Penyerahan (Opsional)",
                subtitle = "Foto uang/serah terima langsung atau pilih screenshot bukti transfer.",
                storedPath = proofImagePath,
                category = "payments",
                onPathChanged = { proofImagePath = it },
                onShowMessage = onShowMessage
            )

            OfflineNoticeBanner(
                text = "Pastikan uang telah diterima atau transfer telah dikonfirmasi sebelum menyimpan pembayaran ini."
            )

            if (errorText != null) {
                OfflineNoticeBanner(text = errorText!!, tone = BadgeTone.DANGER)
            }

            val canSave = !isSaving && parsedAmount != null && parsedAmount <= selectedInvoice.outstanding
            PrimaryButton(
                text = if (isSaving) "Menyimpan pembayaran..." else "Simpan pembayaran",
                enabled = canSave,
                disabledReason = when {
                    parsedAmount == null -> "Masukkan nominal pembayaran yang valid."
                    parsedAmount > selectedInvoice.outstanding -> "Nominal tidak boleh melebihi sisa tagihan."
                    else -> null
                },
                onClick = {
                    val amount = parsedAmount ?: return@PrimaryButton
                    scope.launch {
                        isSaving = true
                        errorText = null
                        try {
                            val result = container.recordPaymentBatch(
                                RecordPaymentBatchRequest(
                                    batchId = batchId,
                                    allocations = listOf(
                                        PaymentAllocationInput(
                                            requestId = requestId,
                                            invoiceId = selectedInvoice.id,
                                            amount = amount,
                                            replacesPaymentId = replacesPaymentId
                                        )
                                    ),
                                    receivedDate = receivedDate,
                                    method = method,
                                    reference = reference,
                                    notes = notes,
                                    proofImagePath = proofImagePath
                                )
                            )
                            onShowMessage("Pembayaran berhasil dicatat.")
                            onPaymentSaved(result.payments.first().id)
                        } catch (e: Exception) {
                            errorText = e.message ?: "Gagal menyimpan pembayaran."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
        }
    }

    if (showMethodSheet) {
        ModalBottomSheet(onDismissRequest = { showMethodSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KostDimens.Space16, vertical = KostDimens.Space12)
            ) {
                Text("Pilih Metode Pembayaran", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                PaymentMethod.entries.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                            .clickable {
                                methodCode = m.code
                                showMethodSheet = false
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = methodCode == m.code,
                            onClick = {
                                methodCode = m.code
                                showMethodSheet = false
                            }
                        )
                        Text(m.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun BatchPaymentScreen(
    container: AppContainer,
    leaseId: String,
    onBack: () -> Unit,
    onBatchSaved: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val invoices by container.db.invoiceDao().observeInvoiceBalancesForLease(leaseId).collectAsStateWithLifecycle(initialValue = emptyList())

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)

    val unpaidInvoices = remember(invoices) {
        invoices.filter { it.lifecycle == "ISSUED" && it.outstanding > 0L }
    }

    val batchId = rememberSaveable { UUID.randomUUID().toString() }
    val selectedIds = remember { mutableStateMapOf<String, Boolean>() }
    val requestIdsByInvoice = remember { mutableStateMapOf<String, String>() }
    val amountsByInvoice = remember { mutableStateMapOf<String, String>() }

    var methodCode by rememberSaveable { mutableStateOf(PaymentMethod.CASH.code) }
    var receivedDateIso by rememberSaveable { mutableStateOf(today.toString()) }
    var reference by rememberSaveable { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(unpaidInvoices) {
        unpaidInvoices.forEach { inv ->
            if (!requestIdsByInvoice.containsKey(inv.id)) {
                requestIdsByInvoice[inv.id] = UUID.randomUUID().toString()
            }
            if (!amountsByInvoice.containsKey(inv.id)) {
                amountsByInvoice[inv.id] = inv.outstanding.toString()
            }
        }
    }

    val chosenAllocations = unpaidInvoices.filter { selectedIds[it.id] == true }
    val totalBatch = chosenAllocations.sumOf { inv ->
        RupiahMoney.parseRupiahInput(amountsByInvoice[inv.id].orEmpty()) ?: 0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Bayar Beberapa Bulan",
            subtitle = "Seluruh alokasi disimpan dalam satu transaksi atomik.",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            if (unpaidInvoices.isEmpty()) {
                OfflineNoticeBanner("Tidak ada tagihan belum lunas pada sewa ini.")
                return@Column
            }

            unpaidInvoices.forEach { inv ->
                val checked = selectedIds[inv.id] == true
                KostCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                            .clickable { selectedIds[inv.id] = !checked },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selectedIds[inv.id] = it }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                BillingCycle.formatPeriodRangeId(
                                    LocalDate.parse(inv.periodStart),
                                    LocalDate.parse(inv.periodEnd)
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Jatuh tempo ${inv.dueDate} • Sisa ${RupiahMoney.formatRupiah(inv.outstanding)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    if (checked) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val digits = amountsByInvoice[inv.id].orEmpty()
                        val parsed = RupiahMoney.parseRupiahInput(digits)
                        RupiahAmountField(
                            label = "Nominal untuk periode ini",
                            digitsValue = digits,
                            onDigitsChange = {
                                amountsByInvoice[inv.id] = it
                                errorText = null
                            },
                            errorText = if (parsed != null && parsed > inv.outstanding) {
                                "Melebihi sisa tagihan."
                            } else null
                        )
                    }
                }
            }

            KostCard {
                Text("Detail Penerimaan Batch", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        androidx.compose.material3.FilterChip(
                            selected = methodCode == m.code,
                            onClick = { methodCode = m.code },
                            label = { Text(m.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                DatePickerField(
                    label = "Tanggal diterima",
                    selectedDate = LocalDate.parse(receivedDateIso),
                    onDateSelected = { receivedDateIso = it.toString() }
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("Referensi (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(KostDimens.FieldRadius),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("Jumlah tagihan dipilih", "${chosenAllocations.size} periode")
                KeyValueRow("Total dibayar", RupiahMoney.formatRupiah(totalBatch), bold = true)
            }

            if (errorText != null) {
                OfflineNoticeBanner(text = errorText!!, tone = BadgeTone.DANGER)
            }

            val allAmountsValid = chosenAllocations.isNotEmpty() && chosenAllocations.all { inv ->
                val p = RupiahMoney.parseRupiahInput(amountsByInvoice[inv.id].orEmpty())
                p != null && p <= inv.outstanding
            }

            PrimaryButton(
                text = if (isSaving) "Menyimpan batch..." else "Simpan ${chosenAllocations.size} pembayaran",
                enabled = !isSaving && allAmountsValid,
                disabledReason = if (chosenAllocations.isEmpty()) "Pilih minimal satu periode tagihan." else null,
                onClick = {
                    scope.launch {
                        isSaving = true
                        errorText = null
                        try {
                            val allocations = chosenAllocations.map { inv ->
                                PaymentAllocationInput(
                                    requestId = requestIdsByInvoice.getValue(inv.id),
                                    invoiceId = inv.id,
                                    amount = RupiahMoney.parseRupiahInput(amountsByInvoice.getValue(inv.id))!!
                                )
                            }
                            val result = container.recordPaymentBatch(
                                RecordPaymentBatchRequest(
                                    batchId = batchId,
                                    allocations = allocations,
                                    receivedDate = LocalDate.parse(receivedDateIso),
                                    method = PaymentMethod.fromCode(methodCode),
                                    reference = reference
                                )
                            )
                            onShowMessage("${result.payments.size} pembayaran berhasil dicatat.")
                            onBatchSaved(result.payments.first().id)
                        } catch (e: Exception) {
                            errorText = e.message ?: "Gagal menyimpan batch pembayaran."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun ReceiptScreen(
    container: AppContainer,
    paymentId: String,
    onBack: () -> Unit,
    onOpenReplacementPayment: (invoiceId: String, replacesPaymentId: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val detail by container.db.paymentDao().observePaymentDetailById(paymentId).collectAsStateWithLifecycle(initialValue = null)
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())
    val allInvoices by container.db.invoiceDao().observeAllInvoiceBalances().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeOrBookedLeases by container.db.leaseDao().observeActiveOrBookedLeases().collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current

    var showReverseDialog by remember { mutableStateOf(false) }
    var reverseReason by remember { mutableStateOf("") }
    var reverseError by remember { mutableStateOf<String?>(null) }
    var isReversing by remember { mutableStateOf(false) }
    var isPdfBusy by remember { mutableStateOf(false) }
    var showProofFullscreen by remember { mutableStateOf(false) }
    var pendingSafPdfData by remember { mutableStateOf<ReceiptPdfData?>(null) }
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
                        ReceiptPdfGenerator.writePdfToStream(data, os)
                    } ?: error("Gagal membuka berkas tujuan PDF.")
                }
                onShowMessage("Nota PDF berhasil disimpan.")
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Gagal menyimpan PDF.")
            } finally {
                isPdfBusy = false
            }
        }
    }

    val current = detail
    if (current == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KostColors.Background)
        ) {
            KostBlueHeader(
                title = "Kuitansi Pembayaran",
                subtitle = null,
                onBack = onBack
            )
            Box(modifier = Modifier.padding(KostDimens.Space16)) {
                Text("Memuat kuitansi...", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    val isReversed = current.reversalId != null
    val methodLabel = PaymentMethod.fromCode(current.method).label
    val invBalance = allInvoices.firstOrNull { it.id == current.invoiceId }
    val lease = activeOrBookedLeases.firstOrNull { it.id == current.leaseId }
    val room = rooms.firstOrNull { it.id == lease?.roomId || it.code == current.roomCodeSnapshot }
    val roomFacilities = room?.let { RoomFacilities.formatSummary(it.facilities) }.orEmpty()
    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)
    val periodLabel = BillingCycle.formatPeriodRangeId(
        LocalDate.parse(current.periodStart),
        LocalDate.parse(current.periodEnd)
    )
    val leaseDurationInfo = lease?.let {
        if (!it.plannedEndDate.isNullOrBlank()) {
            "Mulai ${it.startDate} s.d. ${it.plannedEndDate}"
        } else {
            "Mulai ${it.startDate} (Bulanan)"
        }
    }.orEmpty()
    val paidAmount = invBalance?.paidAmount ?: if (isReversed) 0L else current.amount
    val outstandingAmount = invBalance?.outstanding ?: (current.invoiceTotalAmount - paidAmount).coerceAtLeast(0L)
    val pdfStatusLabel = when {
        isReversed -> "DIBATALKAN"
        outstandingAmount <= 0L -> "LUNAS"
        else -> "SAH (CICILAN)"
    }

    val bankSummary = remember(meta) {
        meta?.let { m ->
            if (m.bankName.isNotBlank() && m.bankAccountNumber.isNotBlank()) {
                val holder = if (m.bankAccountHolder.isNotBlank()) " a.n. ${m.bankAccountHolder}" else ""
                "${m.bankName} ${m.bankAccountNumber}$holder"
            } else ""
        }.orEmpty()
    }

    val pdfData = remember(current, meta, roomFacilities, leaseDurationInfo, paidAmount, outstandingAmount, today, bankSummary) {
        ReceiptPdfData(
            propertyName = meta?.propertyName ?: "Properti Kost",
            receiptNo = current.receiptNo,
            statusLabel = pdfStatusLabel,
            roomCode = current.roomCodeSnapshot,
            roomFacilitiesSummary = roomFacilities,
            tenantName = current.tenantNameSnapshot,
            periodLabel = periodLabel,
            periodMonths = current.periodMonths,
            leaseDurationInfo = leaseDurationInfo,
            baseAmount = current.baseAmount,
            discountAmount = current.discountAmount,
            discountNote = current.discountNote,
            invoiceTotalAmount = current.invoiceTotalAmount,
            paymentAmount = current.amount,
            totalPaidAmount = paidAmount,
            outstandingAmount = outstandingAmount,
            methodLabel = methodLabel,
            receivedDateLabel = BillingCycle.formatDateId(LocalDate.parse(current.receivedDate)),
            reference = current.reference,
            notes = current.notes,
            isReversed = isReversed,
            reversalDate = current.reversalDate,
            reversalReason = current.reversalReason,
            printedDateLabel = BillingCycle.formatDateId(today),
            propertyAddress = meta?.address.orEmpty(),
            propertyPhone = meta?.phone.orEmpty(),
            ownerName = meta?.ownerName.orEmpty(),
            bankInfoSummary = bankSummary,
            footerNote = meta?.invoiceFooterNote.orEmpty()
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isReversed) KostColors.DangerHeaderGradient else KostColors.HeaderGradient)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = KostDimens.Space16, end = KostDimens.Space16, top = 8.dp, bottom = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                    text = "Kuitansi Pembayaran",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isReversed) Icons.Rounded.Cancel else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (isReversed) KostColors.Danger else KostColors.Success,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isReversed) "Pembayaran Dibatalkan" else "Pembayaran Tercatat",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = RupiahMoney.formatRupiah(current.amount),
                fontFamily = KostOpenSansFontFamily,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${current.roomCodeSnapshot} · ${current.tenantNameSnapshot}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier
                .offset(y = (-24).dp)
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
                            text = "Nomor Kuitansi",
                            style = MaterialTheme.typography.labelMedium,
                            color = KostColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = current.receiptNo,
                            fontFamily = KostMonoFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            color = KostColors.TextPrimary
                        )
                    }
                    StatusBadge(
                        label = if (isReversed) "Dibatalkan" else if (outstandingAmount <= 0L) "Lunas" else "Sah",
                        tone = if (isReversed) BadgeTone.DANGER else BadgeTone.SUCCESS
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                TicketDashedDivider()
                Spacer(modifier = Modifier.height(12.dp))

                KeyValueRow("Properti", meta?.propertyName ?: "Properti Kost")
                KeyValueRow("Kamar", current.roomCodeSnapshot)
                if (roomFacilities.isNotBlank()) KeyValueRow("Fasilitas", roomFacilities)
                KeyValueRow("Penghuni", current.tenantNameSnapshot)
                KeyValueRow(
                    "Periode tagihan",
                    if (current.periodMonths > 1) "$periodLabel (${current.periodMonths} bln)" else periodLabel
                )
                if (leaseDurationInfo.isNotBlank()) KeyValueRow("Masa kost", leaseDurationInfo)
                if (current.discountAmount > 0L && current.baseAmount > 0L) {
                    KeyValueRow("Tarif normal", RupiahMoney.formatRupiah(current.baseAmount))
                    KeyValueRow(
                        if (current.discountNote.isNotBlank()) "Potongan (${current.discountNote})" else "Potongan harga",
                        "-${RupiahMoney.formatRupiah(current.discountAmount)}",
                        valueColor = KostColors.Success
                    )
                }
                KeyValueRow("Total tagihan", RupiahMoney.formatRupiah(current.invoiceTotalAmount))
                KeyValueRow("Sisa tagihan", RupiahMoney.formatRupiah(outstandingAmount), bold = true)
                KeyValueRow("Metode", methodLabel)
                KeyValueRow("Tanggal diterima", BillingCycle.formatDateId(LocalDate.parse(current.receivedDate)))
                if (current.reference.isNotBlank()) KeyValueRow("Referensi", current.reference)
                if (current.notes.isNotBlank()) KeyValueRow("Catatan", current.notes)
                if (current.replacesPaymentId != null) {
                    KeyValueRow("Pengganti ID", current.replacesPaymentId.take(8) + "...")
                }

                if (isReversed) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OfflineNoticeBanner(
                        text = "Pembayaran ini telah dibatalkan pada ${current.reversalDate}. Alasan: ${current.reversalReason}",
                        tone = BadgeTone.DANGER
                    )
                }
            }

            if (current.proofImagePath.isNotBlank()) {
                KostCard {
                    Text("Bukti Pembayaran / Penyerahan", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    StoredPhotoThumbnail(
                        storedPath = current.proofImagePath,
                        contentDescription = "Bukti pembayaran ${current.receiptNo}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showProofFullscreen = true }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
            ) {
                PrimaryButton(
                    text = if (isPdfBusy) "Memproses PDF..." else "Simpan PDF",
                    enabled = !isPdfBusy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            isPdfBusy = true
                            try {
                                val res = withContext(Dispatchers.IO) {
                                    ReceiptPdfGenerator.savePdfToDownloads(context, pdfData)
                                }
                                when (res) {
                                    is PdfDownloadResult.SavedToDownloads -> {
                                        onShowMessage("Nota PDF tersimpan di ${res.displayPath}")
                                    }
                                    is PdfDownloadResult.RequiresSaf -> {
                                        pendingSafPdfData = pdfData
                                        pdfSafLauncher.launch(res.suggestedFileName)
                                    }
                                }
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal menyimpan PDF.")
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
                                    ReceiptPdfGenerator.createShareablePdfUri(context, pdfData)
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_SUBJECT, "Nota Pembayaran ${current.receiptNo}")
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Nota Pembayaran ${meta?.propertyName ?: "Properti Kost"} - Kamar ${current.roomCodeSnapshot} (${RupiahMoney.formatRupiah(current.amount)})"
                                    )
                                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Bagikan Nota PDF"))
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal membagikan PDF.")
                            } finally {
                                isPdfBusy = false
                            }
                        }
                    }
                )
            }

            SecondaryButton(
                text = "Bagikan teks kuitansi",
                onClick = {
                    val receiptText = buildString {
                        appendLine("=== NOTA ${meta?.propertyName ?: "Properti Kost"} ===")
                        appendLine("No: ${current.receiptNo}")
                        appendLine("Status: $pdfStatusLabel")
                        appendLine("Kamar: ${current.roomCodeSnapshot}")
                        if (roomFacilities.isNotBlank()) appendLine("Fasilitas: $roomFacilities")
                        appendLine("Penghuni: ${current.tenantNameSnapshot}")
                        appendLine("Periode: $periodLabel")
                        appendLine("Nominal Dibayar: ${RupiahMoney.formatRupiah(current.amount)}")
                        appendLine("Sisa Tagihan: ${RupiahMoney.formatRupiah(outstandingAmount)}")
                        appendLine("Metode: $methodLabel")
                        appendLine("Tanggal diterima: ${current.receivedDate}")
                        if (current.reference.isNotBlank()) appendLine("Referensi: ${current.reference}")
                    }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Kuitansi ${current.receiptNo}")
                        putExtra(Intent.EXTRA_TEXT, receiptText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Bagikan teks kuitansi"))
                }
            )

            if (!isReversed) {
                SecondaryButton(
                    text = "Batalkan pembayaran (Koreksi)",
                    onClick = {
                        reverseReason = ""
                        reverseError = null
                        showReverseDialog = true
                    }
                )
            } else {
                SecondaryButton(
                    text = "Catat pembayaran pengganti",
                    onClick = { onOpenReplacementPayment(current.invoiceId, current.id) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showReverseDialog) {
        AlertDialog(
            onDismissRequest = { showReverseDialog = false },
            title = { Text("Batalkan Pembayaran?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Catatan pembayaran lama tetap tersimpan dengan status Dibatalkan. Saldo sisa tagihan akan terbuka kembali sebesar ${RupiahMoney.formatRupiah(current.amount)}.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = reverseReason,
                        onValueChange = {
                            reverseReason = it
                            reverseError = null
                        },
                        label = { Text("Alasan pembatalan (wajib)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (reverseError != null) {
                        Text(reverseError!!, color = KostColors.Danger, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isReversing && reverseReason.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = KostColors.Danger),
                    onClick = {
                        scope.launch {
                            isReversing = true
                            try {
                                container.reversePayment(current.id, reverseReason)
                                showReverseDialog = false
                                onShowMessage("Pembayaran dibatalkan dan saldo tagihan diperbarui.")
                            } catch (e: Exception) {
                                reverseError = e.message ?: "Gagal membatalkan pembayaran."
                            } finally {
                                isReversing = false
                            }
                        }
                    }
                ) { Text("Batalkan pembayaran") }
            },
            dismissButton = {
                TextButton(onClick = { showReverseDialog = false }) { Text("Kembali") }
            }
        )
    }

    if (showProofFullscreen && current.proofImagePath.isNotBlank()) {
        FullscreenPhotoDialog(
            storedPath = current.proofImagePath,
            title = "Bukti Pembayaran ${current.receiptNo}",
            onDismiss = { showProofFullscreen = false }
        )
    }
}
