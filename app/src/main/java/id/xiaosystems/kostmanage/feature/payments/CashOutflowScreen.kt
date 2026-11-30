package id.xiaosystems.kostmanage.feature.payments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.CashierAmountCard
import id.xiaosystems.kostmanage.core.ui.components.DatePickerField
import id.xiaosystems.kostmanage.core.ui.components.KeyValueRow
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.components.ProofPhotoPickerCard
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.domain.model.OutflowCategory
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashOutflowScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val totalIn by container.db.paymentDao().observeTotalNetReceipts().collectAsStateWithLifecycle(initialValue = 0L)
    val totalOut by container.db.cashOutflowDao().observeTotalOutflows().collectAsStateWithLifecycle(initialValue = 0L)
    val availableCash = RupiahMoney.safeSubtract(totalIn, totalOut).coerceAtLeast(0L)

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)

    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    var categoryCode by rememberSaveable { mutableStateOf(OutflowCategory.OWNER_REMITTANCE.code) }
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var recipient by rememberSaveable { mutableStateOf(meta?.ownerName ?: "") }
    var recipientInit by rememberSaveable { mutableStateOf(false) }
    var methodCode by rememberSaveable { mutableStateOf(PaymentMethod.BANK_TRANSFER.code) }
    var outflowDateIso by rememberSaveable { mutableStateOf(today.toString()) }
    var reference by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var proofImagePath by rememberSaveable { mutableStateOf("") }
    var showMethodSheet by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (!recipientInit && meta != null) {
        if (recipient.isBlank() && meta!!.ownerName.isNotBlank()) {
            recipient = meta!!.ownerName
        }
        recipientInit = true
    }

    val category = OutflowCategory.fromCode(categoryCode)
    val method = PaymentMethod.fromCode(methodCode)
    val parsedAmount = RupiahMoney.parseRupiahInput(amountDigits)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Catat Saldo Keluar",
            subtitle = "Setor uang ke pemilik kost atau catat pengeluaran kas",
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
                KeyValueRow("Total penerimaan kas", RupiahMoney.formatRupiah(totalIn))
                KeyValueRow("Total saldo sudah keluar", RupiahMoney.formatRupiah(totalOut))
                KeyValueRow(
                    label = "Saldo kas tersedia saat ini",
                    value = RupiahMoney.formatRupiah(availableCash),
                    valueColor = if (availableCash > 0L) KostColors.Success else KostColors.Danger,
                    bold = true
                )
            }

            if (availableCash <= 0L) {
                OfflineNoticeBanner(
                    text = "Saldo kas saat ini Rp0. Catat pembayaran sewa terlebih dahulu sebelum mengeluarkan saldo.",
                    tone = BadgeTone.WARNING
                )
            }

            KostCard {
                Text("Jenis Saldo Keluar", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutflowCategory.entries.forEach { item ->
                        FilterChip(
                            selected = categoryCode == item.code,
                            onClick = { categoryCode = item.code },
                            label = { Text(item.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                }
            }

            val amountError = when {
                amountDigits.isEmpty() -> null
                parsedAmount == null -> "Masukkan nominal rupiah yang valid."
                parsedAmount > availableCash -> "Melebihi saldo kas tersedia (${RupiahMoney.formatRupiah(availableCash)})."
                else -> null
            }

            CashierAmountCard(
                label = "Nominal saldo keluar / disetor",
                digitsValue = amountDigits,
                onDigitsChange = {
                    amountDigits = it
                    errorText = null
                },
                maxAmount = availableCash,
                errorText = amountError,
                helperText = if (availableCash > 0L) "Maksimal ${RupiahMoney.formatRupiah(availableCash)}" else null
            )

            OutlinedTextField(
                value = recipient,
                onValueChange = { recipient = it },
                label = {
                    Text(
                        if (category == OutflowCategory.OWNER_REMITTANCE) "Nama pemilik penerima"
                        else "Tujuan / penerima dana"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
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
                        Text("Metode penyerahan / transfer", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(method.label, style = MaterialTheme.typography.bodyLarge)
                    }
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Pilih metode")
                }
            }

            DatePickerField(
                label = "Tanggal pengiriman / pengeluaran",
                selectedDate = LocalDate.parse(outflowDateIso),
                onDateSelected = {
                    outflowDateIso = it.toString()
                    errorText = null
                }
            )

            OutlinedTextField(
                value = reference,
                onValueChange = { reference = it },
                label = { Text("Nomor referensi / rekening tujuan (opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan (opsional)") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )

            ProofPhotoPickerCard(
                title = "Bukti Penyerahan / Transfer (Opsional)",
                subtitle = "Foto bukti serah terima tunai atau unggah screenshot transfer ke pemilik.",
                storedPath = proofImagePath,
                category = "outflows",
                onPathChanged = { proofImagePath = it },
                onShowMessage = onShowMessage
            )

            if (errorText != null) {
                OfflineNoticeBanner(text = errorText!!, tone = BadgeTone.DANGER)
            }

            val canSave = !isSaving && parsedAmount != null && parsedAmount <= availableCash
            PrimaryButton(
                text = if (isSaving) "Menyimpan..." else "Simpan saldo keluar",
                enabled = canSave,
                disabledReason = when {
                    availableCash <= 0L -> "Saldo kas tersedia belum mencukupi."
                    parsedAmount == null -> "Masukkan nominal yang valid."
                    parsedAmount > availableCash -> "Nominal melebihi saldo kas tersedia."
                    else -> null
                },
                onClick = {
                    val amt = parsedAmount ?: return@PrimaryButton
                    scope.launch {
                        isSaving = true
                        errorText = null
                        try {
                            container.recordCashOutflow(
                                requestId = requestId,
                                amount = amt,
                                outflowDate = LocalDate.parse(outflowDateIso),
                                category = category,
                                rawRecipient = recipient,
                                method = method,
                                rawReference = reference,
                                rawNotes = notes,
                                rawProofImagePath = proofImagePath
                            )
                            onShowMessage("Saldo keluar ${RupiahMoney.formatRupiah(amt)} tercatat & saldo kas diperbarui.")
                            onSaved()
                        } catch (e: Exception) {
                            errorText = e.message ?: "Gagal mencatat saldo keluar."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showMethodSheet) {
        ModalBottomSheet(onDismissRequest = { showMethodSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KostDimens.Space16, vertical = KostDimens.Space12)
            ) {
                Text("Pilih Metode", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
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
