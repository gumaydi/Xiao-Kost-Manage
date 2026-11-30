package id.xiaosystems.kostmanage.feature.leases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.time.InvoiceDisplayStatus
import id.xiaosystems.kostmanage.core.time.InvoiceStatusResolver
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.DatePickerField
import id.xiaosystems.kostmanage.core.ui.components.KeyValueRow
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.components.RupiahAmountField
import id.xiaosystems.kostmanage.core.ui.components.SecondaryButton
import id.xiaosystems.kostmanage.core.ui.components.StatusBadge
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import id.xiaosystems.kostmanage.domain.model.CheckoutPreview
import id.xiaosystems.kostmanage.domain.model.CheckoutType
import id.xiaosystems.kostmanage.domain.model.DiscountType
import id.xiaosystems.kostmanage.domain.model.PackagePricingCalculator
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import id.xiaosystems.kostmanage.domain.model.RoomFacilities
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

@Composable
fun NewLeaseScreen(
    container: AppContainer,
    preselectedRoomId: String?,
    initialMode: String = "ACTIVE",
    onBack: () -> Unit,
    onLeaseCreated: (String) -> Unit,
    onBookingWithDpCreated: (String) -> Unit,
    onOpenAddRoom: () -> Unit,
    onOpenAddTenant: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())
    val tenants by container.db.tenantDao().observeAllTenants().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeOrBooked by container.db.leaseDao().observeActiveOrBookedLeases().collectAsStateWithLifecycle(initialValue = emptyList())
    val allMembers by container.db.leaseDao().observeAllMembers().collectAsStateWithLifecycle(initialValue = emptyList())

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)

    val occupiedRoomIds = remember(activeOrBooked) { activeOrBooked.map { it.roomId }.toSet() }
    val activeTenantIds = remember(activeOrBooked, allMembers) {
        val activeIds = activeOrBooked.map { it.id }.toSet()
        allMembers.filter { it.leaseId in activeIds }.map { it.tenantId }.toSet()
    }

    val availableRooms = remember(rooms, occupiedRoomIds) {
        rooms.filter { it.archived == 0 && it.condition == RoomCondition.READY.code && it.id !in occupiedRoomIds }
    }
    val availableTenants = remember(tenants, activeTenantIds) {
        tenants.filter { it.archived == 0 && it.id !in activeTenantIds }
    }

    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    var leaseMode by rememberSaveable { mutableStateOf(if (initialMode == "BOOKED") "BOOKED" else "ACTIVE") }
    var selectedRoomId by rememberSaveable { mutableStateOf(preselectedRoomId ?: "") }
    var primaryTenantId by rememberSaveable { mutableStateOf("") }
    var memberIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var startDateIso by rememberSaveable {
        mutableStateOf(if (initialMode == "BOOKED") today.plusDays(1).toString() else today.toString())
    }
    var rateDigits by rememberSaveable { mutableStateOf("") }
    var packagePresetMonths by rememberSaveable { mutableIntStateOf(1) }
    var customMonthsText by rememberSaveable { mutableStateOf("2") }
    var useCustomMonths by rememberSaveable { mutableStateOf(false) }
    var trackPlannedEnd by rememberSaveable { mutableStateOf(true) }

    var discountTypeName by rememberSaveable { mutableStateOf(DiscountType.NONE.name) }
    var discountDigits by rememberSaveable { mutableStateOf("") }
    var discountNote by rememberSaveable { mutableStateOf("") }

    // DP Booking controls
    var dpDigits by rememberSaveable { mutableStateOf("0") }
    var dpMethodCode by rememberSaveable { mutableStateOf(PaymentMethod.CASH.code) }
    var dpDateIso by rememberSaveable { mutableStateOf(today.toString()) }
    var dpReference by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var rateInitializedForRoom by rememberSaveable { mutableStateOf("") }

    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val selectedRoom = availableRooms.firstOrNull { it.id == selectedRoomId }
    LaunchedEffect(selectedRoom) {
        if (selectedRoom != null && rateInitializedForRoom != selectedRoom.id) {
            rateDigits = selectedRoom.defaultRate.toString()
            rateInitializedForRoom = selectedRoom.id
        }
    }

    val startDate = LocalDate.parse(startDateIso)
    val effectiveMonths = if (useCustomMonths) {
        (customMonthsText.toIntOrNull() ?: 1).coerceIn(1, 24)
    } else {
        packagePresetMonths
    }
    val discountType = DiscountType.valueOf(discountTypeName)
    val parsedRate = RupiahMoney.parseRupiahInput(rateDigits)
    val parsedDiscountValue = discountDigits.toLongOrNull() ?: 0L
    val pricingResult = remember(parsedRate, effectiveMonths, discountType, parsedDiscountValue) {
        if (parsedRate == null) {
            null
        } else {
            runCatching {
                PackagePricingCalculator.compute(
                    monthlyRate = parsedRate,
                    months = effectiveMonths,
                    discountType = discountType,
                    discountValue = parsedDiscountValue
                )
            }
        }
    }
    val pricing = pricingResult?.getOrNull()
    val pricingError = pricingResult?.exceptionOrNull()?.message

    val firstStart = BillingCycle.boundary(startDate, 0)
    val firstEnd = BillingCycle.boundary(startDate, effectiveMonths)
    val parsedDpAmount = dpDigits.toLongOrNull() ?: 0L
    val dpExceedsTotal = pricing != null && parsedDpAmount > pricing.totalAmount

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = if (leaseMode == "BOOKED") "Booking DP Kamar" else "Mulai Sewa Baru",
            subtitle = if (leaseMode == "BOOKED") {
                "Kunci kamar lebih awal dengan uang muka (DP) & cetak nota PDF."
            } else {
                "Mendukung bulanan, multi-bulan, tahunan, serta potongan harga."
            },
            onBack = onBack
        )

        TabRow(selectedTabIndex = if (leaseMode == "ACTIVE") 0 else 1) {
            Tab(
                selected = leaseMode == "ACTIVE",
                onClick = {
                    leaseMode = "ACTIVE"
                    if (LocalDate.parse(startDateIso).isAfter(today)) {
                        startDateIso = today.toString()
                    }
                    errorText = null
                },
                text = { Text("Sewa Aktif") }
            )
            Tab(
                selected = leaseMode == "BOOKED",
                onClick = {
                    leaseMode = "BOOKED"
                    errorText = null
                },
                text = { Text("Booking / DP") }
            )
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("1. Pilih Kamar Tersedia", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenAddRoom) { Text("Tambah") }
                }
                if (availableRooms.isEmpty()) {
                    Text(
                        "Tidak ada kamar tersedia saat ini. Tambahkan kamar atau akhiri sewa/booking yang sudah selesai.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    availableRooms.forEach { room ->
                        val facSummary = RoomFacilities.formatSummary(room.facilities)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                                .clickable {
                                    selectedRoomId = room.id
                                    errorText = null
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedRoomId == room.id,
                                onClick = {
                                    selectedRoomId = room.id
                                    errorText = null
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Kamar ${room.code} (kapasitas ${room.capacity})",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    buildString {
                                        append("${RupiahMoney.formatRupiah(room.defaultRate)} / bulan")
                                        if (facSummary.isNotBlank()) append(" • $facSummary")
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            KostCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2. Penanggung Jawab & Anggota", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenAddTenant) { Text("Tambah") }
                }
                if (availableTenants.isEmpty()) {
                    Text(
                        "Tidak ada penghuni bebas sewa aktif. Tambahkan data penghuni baru terlebih dahulu.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        "Pilih penghuni yang menempati kamar (maksimal ${selectedRoom?.capacity ?: 1} orang):",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    availableTenants.forEach { tenant ->
                        val isMember = tenant.id in memberIds
                        val isPrimary = tenant.id == primaryTenantId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                                .clickable {
                                    if (isMember) {
                                        memberIds = memberIds - tenant.id
                                        if (isPrimary) primaryTenantId = memberIds.firstOrNull() ?: ""
                                    } else {
                                        memberIds = memberIds + tenant.id
                                        if (primaryTenantId.isEmpty()) primaryTenantId = tenant.id
                                    }
                                    errorText = null
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isMember,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        memberIds = (memberIds + tenant.id).distinct()
                                        if (primaryTenantId.isEmpty()) primaryTenantId = tenant.id
                                    } else {
                                        memberIds = memberIds - tenant.id
                                        if (isPrimary) primaryTenantId = memberIds.firstOrNull() ?: ""
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tenant.name, style = MaterialTheme.typography.bodyLarge)
                                if (tenant.phone.isNotBlank()) {
                                    Text(tenant.phone, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (isMember) {
                                TextButton(onClick = { primaryTenantId = tenant.id }) {
                                    Text(
                                        text = if (isPrimary) "Penanggung jawab" else "Jadikan utama",
                                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }

            KostCard {
                Text("3. Durasi / Masa Kost, Tarif & Diskon", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                DatePickerField(
                    label = if (leaseMode == "BOOKED") "Rencana tanggal masuk kamar" else "Tanggal mulai sewa",
                    selectedDate = startDate,
                    onDateSelected = {
                        startDateIso = it.toString()
                        errorText = null
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                RupiahAmountField(
                    label = "Tarif bulanan sewa (snapshot)",
                    digitsValue = rateDigits,
                    onDigitsChange = {
                        rateDigits = it
                        errorText = null
                    },
                    helperText = "Dapat disesuaikan dari tarif dasar kamar dan terkunci selama masa kontrak."
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Pilih durasi tagihan awal (paket bulan / tahun):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1 to "1 Bln", 3 to "3 Bln", 6 to "6 Bln", 12 to "1 Tahun (12 Bln)").forEach { (m, label) ->
                        FilterChip(
                            selected = !useCustomMonths && packagePresetMonths == m,
                            onClick = {
                                useCustomMonths = false
                                packagePresetMonths = m
                            },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = useCustomMonths,
                        onClick = { useCustomMonths = true },
                        label = { Text("Custom") }
                    )
                }

                if (useCustomMonths) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customMonthsText,
                        onValueChange = { raw ->
                            customMonthsText = raw.filter { it.isDigit() }.take(2)
                        },
                        label = { Text("Jumlah bulan (1–24)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { trackPlannedEnd = !trackPlannedEnd },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = trackPlannedEnd, onCheckedChange = { trackPlannedEnd = it })
                    Text(
                        text = if (trackPlannedEnd) {
                            "Catat perkiraan selesai masa kost ($firstEnd)"
                        } else {
                            "Sewa bulanan terbuka (tanpa tanggal selesai tetap)"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = KostColors.Divider)

                Text("Potongan Harga / Diskon Paket (opsional):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        DiscountType.NONE to "Tanpa Diskon",
                        DiscountType.AMOUNT to "Potongan Rp",
                        DiscountType.PERCENT to "Diskon %"
                    ).forEach { (t, lbl) ->
                        FilterChip(
                            selected = discountType == t,
                            onClick = {
                                discountTypeName = t.name
                                if (t == DiscountType.NONE) discountDigits = ""
                            },
                            label = { Text(lbl) }
                        )
                    }
                }

                if (discountType != DiscountType.NONE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = discountDigits,
                        onValueChange = { raw -> discountDigits = raw.filter { it.isDigit() }.take(12) },
                        label = { Text(if (discountType == DiscountType.PERCENT) "Persentase diskon (1–99%)" else "Nominal potongan (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = discountNote,
                        onValueChange = { discountNote = it },
                        label = { Text("Keterangan diskon (mis. Diskon bayar 1 tahun)") },
                        singleLine = true,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan sewa / booking (opsional)") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(KostDimens.FieldRadius),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (leaseMode == "BOOKED") {
                KostCard {
                    Text("4. Uang Muka (DP Booking)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Masukkan DP yang diterima (Rp0 jika baru booking tanpa setor uang, atau cicil DP di muka).",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = dpDigits,
                        onValueChange = { raw -> dpDigits = raw.filter { it.isDigit() }.take(13) },
                        label = { Text("Nominal DP diterima (Rp)") },
                        prefix = { Text("Rp ", fontWeight = FontWeight.SemiBold) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = dpExceedsTotal,
                        shape = RoundedCornerShape(KostDimens.FieldRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (dpExceedsTotal && pricing != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "DP melebihi total tagihan paket (${RupiahMoney.formatRupiah(pricing.totalAmount)}).",
                            color = KostColors.Danger,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (parsedDpAmount > 0L) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMethod.entries.forEach { m ->
                                FilterChip(
                                    selected = dpMethodCode == m.code,
                                    onClick = { dpMethodCode = m.code },
                                    label = { Text(m.label) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        DatePickerField(
                            label = "Tanggal DP diterima",
                            selectedDate = LocalDate.parse(dpDateIso),
                            onDateSelected = { dpDateIso = it.toString() }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = dpReference,
                            onValueChange = { dpReference = it },
                            label = { Text("Referensi transfer DP (opsional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(KostDimens.FieldRadius),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            KostCard {
                Text("Ringkasan Tagihan Awal", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("Tanggal tagih bulanan", "Tanggal ${startDate.dayOfMonth}")
                KeyValueRow("Periode awal", "${BillingCycle.formatPeriodRangeId(firstStart, firstEnd)} ($effectiveMonths bln)")
                if (pricing != null) {
                    if (pricing.discountAmount > 0L) {
                        KeyValueRow("Tarif normal", RupiahMoney.formatRupiah(pricing.baseAmount))
                        KeyValueRow("Potongan harga", "-${RupiahMoney.formatRupiah(pricing.discountAmount)}", valueColor = KostColors.Success)
                    }
                    KeyValueRow("Total tagihan awal", RupiahMoney.formatRupiah(pricing.totalAmount), bold = true)
                    if (leaseMode == "BOOKED") {
                        KeyValueRow("DP dibayar saat booking", RupiahMoney.formatRupiah(parsedDpAmount))
                        KeyValueRow("Sisa setelah DP", RupiahMoney.formatRupiah((pricing.totalAmount - parsedDpAmount).coerceAtLeast(0L)), bold = true)
                    }
                } else if (pricingError != null) {
                    Text(pricingError, color = KostColors.Danger, style = MaterialTheme.typography.labelMedium)
                }
            }

            if (errorText != null) {
                OfflineNoticeBanner(text = errorText!!, tone = BadgeTone.DANGER)
            }

            val plannedMonthsToSave = if (trackPlannedEnd) effectiveMonths else 0
            val canSubmit = !isSaving &&
                selectedRoom != null &&
                primaryTenantId.isNotEmpty() &&
                memberIds.isNotEmpty() &&
                pricing != null &&
                (leaseMode == "ACTIVE" || !dpExceedsTotal)
            PrimaryButton(
                text = when {
                    isSaving -> "Menyimpan..."
                    leaseMode == "BOOKED" -> if (parsedDpAmount > 0L) "Simpan Booking & Cetak Nota DP" else "Simpan Booking Kamar"
                    else -> "Aktifkan sewa"
                },
                enabled = canSubmit,
                disabledReason = when {
                    selectedRoom == null -> "Pilih kamar yang tersedia."
                    memberIds.isEmpty() -> "Pilih minimal satu penghuni."
                    pricingError != null -> pricingError
                    pricing == null -> "Masukkan tarif bulanan yang valid."
                    leaseMode == "BOOKED" && dpExceedsTotal -> "Nominal DP tidak boleh melebihi total tagihan."
                    else -> null
                },
                onClick = {
                    val room = selectedRoom ?: return@PrimaryButton
                    val validPricing = pricing ?: return@PrimaryButton
                    scope.launch {
                        isSaving = true
                        errorText = null
                        try {
                            if (leaseMode == "BOOKED") {
                                val res = container.createBooking(
                                    requestId = requestId,
                                    roomId = room.id,
                                    primaryTenantId = primaryTenantId,
                                    memberTenantIds = memberIds,
                                    plannedStartDate = startDate,
                                    monthlyRate = parsedRate!!,
                                    rawNotes = notes,
                                    plannedMonths = plannedMonthsToSave,
                                    initialPackageMonths = validPricing.months,
                                    discountAmount = validPricing.discountAmount,
                                    rawDiscountNote = discountNote,
                                    dpAmount = parsedDpAmount,
                                    dpMethod = PaymentMethod.fromCode(dpMethodCode),
                                    dpReceivedDate = LocalDate.parse(dpDateIso),
                                    rawDpReference = dpReference
                                )
                                onShowMessage("Booking kamar ${room.code} berhasil dicatat.")
                                if (res.dpPayment != null) {
                                    onBookingWithDpCreated(res.dpPayment.id)
                                } else {
                                    onLeaseCreated(res.lease.id)
                                }
                            } else {
                                val lease = container.createLease(
                                    requestId = requestId,
                                    roomId = room.id,
                                    primaryTenantId = primaryTenantId,
                                    memberTenantIds = memberIds,
                                    startDate = startDate,
                                    monthlyRate = parsedRate!!,
                                    rawNotes = notes,
                                    plannedMonths = plannedMonthsToSave,
                                    initialPackageMonths = validPricing.months,
                                    discountAmount = validPricing.discountAmount,
                                    rawDiscountNote = discountNote
                                )
                                onShowMessage("Sewa kamar ${room.code} berhasil diaktifkan.")
                                onLeaseCreated(lease.id)
                            }
                        } catch (e: Exception) {
                            errorText = e.message ?: "Gagal menyimpan sewa/booking."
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
fun LeaseDetailScreen(
    container: AppContainer,
    leaseId: String,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (String) -> Unit,
    onOpenRecordPayment: (String) -> Unit,
    onOpenBatchPayment: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val meta by container.db.appMetaDao().observeMeta().collectAsStateWithLifecycle(initialValue = null)
    val lease by container.db.leaseDao().observeLeaseById(leaseId).collectAsStateWithLifecycle(initialValue = null)
    val members by container.db.leaseDao().observeMembersForLease(leaseId).collectAsStateWithLifecycle(initialValue = emptyList())
    val invoices by container.db.invoiceDao().observeInvoiceBalancesForLease(leaseId).collectAsStateWithLifecycle(initialValue = emptyList())
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())

    val zoneId = remember(meta?.timezone) {
        runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }.getOrDefault(ZoneId.of("Asia/Jakarta"))
    }
    val today = container.clock.today(zoneId)

    var showPackageDialog by remember { mutableStateOf(false) }
    var pkgPresetMonths by remember { mutableIntStateOf(3) }
    var pkgCustomMonths by remember { mutableStateOf("2") }
    var pkgUseCustom by remember { mutableStateOf(false) }
    var pkgDiscountType by remember { mutableStateOf(DiscountType.NONE) }
    var pkgDiscountDigits by remember { mutableStateOf("") }
    var pkgDiscountNote by remember { mutableStateOf("") }
    var pkgError by remember { mutableStateOf<String?>(null) }

    var showCancelBookingDialog by remember { mutableStateOf(false) }
    var cancelBookingReason by remember { mutableStateOf("") }
    var cancelBookingError by remember { mutableStateOf<String?>(null) }

    var showCheckoutDialog by remember { mutableStateOf(false) }
    var checkoutDateIso by remember { mutableStateOf(today.toString()) }
    var checkoutType by remember { mutableStateOf(CheckoutType.NORMAL) }
    var checkoutReason by remember { mutableStateOf("") }
    var cancelUnpaidEmptyCurrent by remember { mutableStateOf(false) }
    var checkoutPreview by remember { mutableStateOf<CheckoutPreview?>(null) }
    var checkoutError by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val currentLease = lease

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        val room = rooms.firstOrNull { it.id == currentLease?.roomId }
        KostBlueHeader(
            title = room?.let { "Sewa Kamar ${it.code}" } ?: "Detail Sewa",
            subtitle = when (currentLease?.status) {
                "ACTIVE" -> "Sewa aktif"
                "BOOKED" -> "Booking DP (Menunggu check-in)"
                "CANCELLED" -> "Booking dibatalkan"
                else -> "Sewa berakhir"
            },
            onBack = onBack
        )

        if (currentLease == null) {
            Box(modifier = Modifier.padding(KostDimens.Space16)) {
                Text("Memuat data sewa...", style = MaterialTheme.typography.bodyMedium)
            }
            return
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kontrak & Masa Kost", style = MaterialTheme.typography.titleMedium)
                    val (statusLabel, statusTone) = when (currentLease.status) {
                        "ACTIVE" -> "Aktif" to BadgeTone.SUCCESS
                        "BOOKED" -> "Booking DP" to BadgeTone.WARNING
                        "CANCELLED" -> "Dibatalkan" to BadgeTone.DANGER
                        else -> "Berakhir" to BadgeTone.NEUTRAL
                    }
                    StatusBadge(label = statusLabel, tone = statusTone)
                }
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("Kamar", room?.code ?: "-")
                if (room != null && room.facilities.isNotBlank()) {
                    KeyValueRow("Fasilitas", RoomFacilities.formatSummary(room.facilities))
                }
                KeyValueRow(
                    if (currentLease.status == "BOOKED") "Rencana masuk" else "Tanggal mulai",
                    BillingCycle.formatDateId(LocalDate.parse(currentLease.startDate))
                )
                if (!currentLease.plannedEndDate.isNullOrBlank() && currentLease.status in setOf("ACTIVE", "BOOKED")) {
                    val plannedEnd = LocalDate.parse(currentLease.plannedEndDate)
                    val remDays = ChronoUnit.DAYS.between(today, plannedEnd)
                    val suffix = when {
                        remDays > 0 -> "($remDays hari lagi)"
                        remDays == 0L -> "(Hari ini berakhir)"
                        else -> "(Lewat ${-remDays} hari)"
                    }
                    KeyValueRow("Masa kost s.d.", "${BillingCycle.formatShortDateId(plannedEnd)} $suffix")
                }
                KeyValueRow("Tanggal akhir (checkout)", currentLease.endDate ?: "Masih berjalan")
                if (currentLease.status == "ENDED" && currentLease.checkoutType != null) {
                    KeyValueRow("Jenis berakhir", CheckoutType.fromCode(currentLease.checkoutType).label)
                    if (currentLease.checkoutReason.isNotBlank()) {
                        KeyValueRow("Keterangan keluar", currentLease.checkoutReason)
                    }
                }
                KeyValueRow("Tanggal tagih bulanan", "Tanggal ${currentLease.anchorDay}")
                KeyValueRow("Tarif bulanan kontrak", RupiahMoney.formatRupiah(currentLease.monthlyRate))
                if (currentLease.bookingDpAmount > 0L) {
                    KeyValueRow("DP Booking tercatat", RupiahMoney.formatRupiah(currentLease.bookingDpAmount))
                }
                if (currentLease.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Catatan: ${currentLease.notes}", style = MaterialTheme.typography.bodyMedium)
                }
            }

            KostCard {
                Text("Anggota Penghuni (${members.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                members.forEach { member ->
                    val role = if (member.id == currentLease.primaryTenantId) "Penanggung jawab" else "Anggota"
                    KeyValueRow(member.name, role)
                }
            }

            if (currentLease.status == "BOOKED") {
                PrimaryButton(
                    text = "Aktifkan Sewa (Check-in Penghuni)",
                    enabled = !isProcessing,
                    onClick = {
                        scope.launch {
                            isProcessing = true
                            try {
                                container.activateBooking(currentLease.id)
                                onShowMessage("Check-in berhasil. Status berubah menjadi Sewa Aktif.")
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal mengaktifkan booking.")
                            } finally {
                                isProcessing = false
                            }
                        }
                    }
                )
                SecondaryButton(
                    text = "Batalkan Booking DP",
                    enabled = !isProcessing,
                    onClick = {
                        cancelBookingReason = ""
                        cancelBookingError = null
                        showCancelBookingDialog = true
                    }
                )
            } else if (currentLease.status == "ACTIVE") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
                ) {
                    SecondaryButton(
                        text = "Paket Bulan/Tahun",
                        onClick = {
                            pkgError = null
                            showPackageDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = "Bayar sekaligus",
                        onClick = { onOpenBatchPayment(currentLease.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                    SecondaryButton(
                        text = "Akhiri sewa (Checkout)",
                        onClick = {
                            val leaseStart = LocalDate.parse(currentLease.startDate)
                            val initialDate = if (today.isBefore(leaseStart)) leaseStart else today
                            checkoutDateIso = initialDate.toString()
                            checkoutType = CheckoutType.NORMAL
                            checkoutReason = ""
                            cancelUnpaidEmptyCurrent = false
                            checkoutError = null
                            checkoutPreview = null
                            showCheckoutDialog = true
                            scope.launch {
                                runCatching { container.previewCheckout(currentLease.id, initialDate, CheckoutType.NORMAL) }
                                    .onSuccess { checkoutPreview = it }
                                    .onFailure { checkoutError = it.message }
                            }
                        }
                    )
            }

            Text("Daftar Tagihan (${invoices.size})", style = MaterialTheme.typography.titleMedium)
            invoices.forEach { inv ->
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
                    else -> BadgeTone.WARNING
                }
                KostCard(onClick = { onOpenInvoiceDetail(inv.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                buildString {
                                    append(
                                        BillingCycle.formatPeriodRangeId(
                                            LocalDate.parse(inv.periodStart),
                                            LocalDate.parse(inv.periodEnd)
                                        )
                                    )
                                    if (inv.periodMonths > 1) append(" (${inv.periodMonths} bln)")
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Jatuh tempo ${BillingCycle.formatDateId(LocalDate.parse(inv.dueDate))}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        StatusBadge(label = statusInfo.label, tone = tone)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (inv.discountAmount > 0L && inv.baseAmount > 0L) {
                        KeyValueRow("Tarif normal", RupiahMoney.formatRupiah(inv.baseAmount))
                        KeyValueRow("Potongan harga", "-${RupiahMoney.formatRupiah(inv.discountAmount)}", valueColor = KostColors.Success)
                    }
                    KeyValueRow("Total", RupiahMoney.formatRupiah(inv.totalAmount))
                    KeyValueRow("Sisa", RupiahMoney.formatRupiah(inv.outstanding), bold = true)
                    if (inv.lifecycle == "ISSUED" && inv.outstanding > 0L) {
                        Spacer(modifier = Modifier.height(8.dp))
                        SecondaryButton(
                            text = "Bayar tagihan ini",
                            onClick = { onOpenRecordPayment(inv.id) }
                        )
                    }
                }
            }
        }
    }

    if (showPackageDialog && currentLease != null) {
        val effMonths = if (pkgUseCustom) (pkgCustomMonths.toIntOrNull() ?: 1).coerceIn(1, 24) else pkgPresetMonths
        val discVal = pkgDiscountDigits.toLongOrNull() ?: 0L
        val pkgPreview = runCatching {
            PackagePricingCalculator.compute(currentLease.monthlyRate, effMonths, pkgDiscountType, discVal)
        }
        AlertDialog(
            onDismissRequest = { showPackageDialog = false },
            title = { Text("Tagihan Paket Multi-Bulan / Tahun") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pilih durasi periode mendatang:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1 to "1 Bln", 3 to "3 Bln", 6 to "6 Bln", 12 to "1 Tahun").forEach { (m, l) ->
                            FilterChip(
                                selected = !pkgUseCustom && pkgPresetMonths == m,
                                onClick = {
                                    pkgUseCustom = false
                                    pkgPresetMonths = m
                                },
                                label = { Text(l) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KostColors.PrimarySoft)
                            )
                        }
                        FilterChip(
                            selected = pkgUseCustom,
                            onClick = { pkgUseCustom = true },
                            label = { Text("Custom") }
                        )
                    }
                    if (pkgUseCustom) {
                        OutlinedTextField(
                            value = pkgCustomMonths,
                            onValueChange = { pkgCustomMonths = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Jumlah bulan (1–24)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text("Potongan harga:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            DiscountType.NONE to "Tanpa",
                            DiscountType.AMOUNT to "Rp",
                            DiscountType.PERCENT to "%"
                        ).forEach { (t, lbl) ->
                            FilterChip(
                                selected = pkgDiscountType == t,
                                onClick = {
                                    pkgDiscountType = t
                                    if (t == DiscountType.NONE) pkgDiscountDigits = ""
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    if (pkgDiscountType != DiscountType.NONE) {
                        OutlinedTextField(
                            value = pkgDiscountDigits,
                            onValueChange = { pkgDiscountDigits = it.filter { c -> c.isDigit() }.take(12) },
                            label = { Text(if (pkgDiscountType == DiscountType.PERCENT) "Persen (1–99)" else "Potongan Rp") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pkgDiscountNote,
                            onValueChange = { pkgDiscountNote = it },
                            label = { Text("Keterangan diskon (opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    val p = pkgPreview.getOrNull()
                    if (p != null) {
                        KeyValueRow("Tarif normal ($effMonths bln)", RupiahMoney.formatRupiah(p.baseAmount))
                        if (p.discountAmount > 0L) {
                            KeyValueRow("Diskon", "-${RupiahMoney.formatRupiah(p.discountAmount)}", valueColor = KostColors.Success)
                        }
                        KeyValueRow("Total tagihan paket", RupiahMoney.formatRupiah(p.totalAmount), bold = true)
                    } else {
                        Text(
                            pkgPreview.exceptionOrNull()?.message ?: "Input tidak valid",
                            color = KostColors.Danger,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (pkgError != null) {
                        Text(pkgError!!, color = KostColors.Danger, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isProcessing && pkgPreview.isSuccess,
                    onClick = {
                        scope.launch {
                            isProcessing = true
                            pkgError = null
                            try {
                                val inv = container.generatePackageInvoice(
                                    leaseId = currentLease.id,
                                    months = effMonths,
                                    discountType = pkgDiscountType,
                                    discountValue = discVal,
                                    rawDiscountNote = pkgDiscountNote
                                )
                                showPackageDialog = false
                                onShowMessage("Tagihan paket ${inv.periodMonths} bulan (${RupiahMoney.formatRupiah(inv.totalAmount)}) dibuat.")
                            } catch (e: Exception) {
                                pkgError = e.message ?: "Gagal membuat tagihan paket."
                            } finally {
                                isProcessing = false
                            }
                        }
                    }
                ) { Text("Buat tagihan paket") }
            },
            dismissButton = {
                TextButton(onClick = { showPackageDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showCancelBookingDialog && currentLease != null) {
        AlertDialog(
            onDismissRequest = { showCancelBookingDialog = false },
            title = { Text("Batalkan Booking DP?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Kamar akan kembali tersedia dan pembayaran DP (bila ada) dicatat pembatalannya.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = cancelBookingReason,
                        onValueChange = {
                            cancelBookingReason = it
                            cancelBookingError = null
                        },
                        label = { Text("Alasan pembatalan (wajib)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (cancelBookingError != null) {
                        Text(cancelBookingError!!, color = KostColors.Danger, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isProcessing && cancelBookingReason.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = KostColors.Danger),
                    onClick = {
                        scope.launch {
                            isProcessing = true
                            try {
                                container.cancelBooking(currentLease.id, cancelBookingReason)
                                showCancelBookingDialog = false
                                onShowMessage("Booking dibatalkan. Kamar kini tersedia.")
                            } catch (e: Exception) {
                                cancelBookingError = e.message ?: "Gagal membatalkan booking."
                            } finally {
                                isProcessing = false
                            }
                        }
                    }
                ) { Text("Batalkan Booking") }
            },
            dismissButton = {
                TextButton(onClick = { showCancelBookingDialog = false }) { Text("Kembali") }
            }
        )
    }

    if (showCheckoutDialog && currentLease != null) {
        val chosenDate = LocalDate.parse(checkoutDateIso)
        AlertDialog(
            onDismissRequest = { showCheckoutDialog = false },
            title = { Text("Akhiri Sewa (Checkout)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Jenis Pengakhiran Sewa", style = MaterialTheme.typography.labelMedium)
                    CheckoutType.entries.forEach { t ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    checkoutType = t
                                    checkoutError = null
                                    checkoutPreview = null
                                    if (t == CheckoutType.NORMAL) cancelUnpaidEmptyCurrent = false
                                    scope.launch {
                                        runCatching { container.previewCheckout(currentLease.id, chosenDate, t) }
                                            .onSuccess { checkoutPreview = it }
                                            .onFailure { checkoutError = it.message }
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = checkoutType == t,
                                onClick = {
                                    checkoutType = t
                                    checkoutError = null
                                    checkoutPreview = null
                                    if (t == CheckoutType.NORMAL) cancelUnpaidEmptyCurrent = false
                                    scope.launch {
                                        runCatching { container.previewCheckout(currentLease.id, chosenDate, t) }
                                            .onSuccess { checkoutPreview = it }
                                            .onFailure { checkoutError = it.message }
                                    }
                                }
                            )
                            Text(t.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    DatePickerField(
                        label = if (checkoutType == CheckoutType.SUDDEN) "Tanggal keluar mendadak" else "Tanggal checkout (eksklusif)",
                        selectedDate = chosenDate,
                        onDateSelected = { newDate ->
                            checkoutDateIso = newDate.toString()
                            checkoutError = null
                            checkoutPreview = null
                            scope.launch {
                                runCatching { container.previewCheckout(currentLease.id, newDate, checkoutType) }
                                    .onSuccess { checkoutPreview = it }
                                    .onFailure { checkoutError = it.message }
                            }
                        }
                    )
                    if (checkoutType == CheckoutType.SUDDEN) {
                        OutlinedTextField(
                            value = checkoutReason,
                            onValueChange = { checkoutReason = it },
                            label = { Text("Keterangan keluar mendadak (opsional)") },
                            placeholder = { Text("Mis. Pergi tanpa kabar / kunci ditinggal") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            "Tanggal akhir bersifat eksklusif: checkout $chosenDate berarti kamar dapat disewa penghuni baru mulai $chosenDate.",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    val prev = checkoutPreview
                    if (prev != null) {
                        KeyValueRow("Sisa tagihan berjalan/tunggakan", RupiahMoney.formatRupiah(prev.currentOrPastOutstanding))
                        KeyValueRow("Tagihan mendatang kosong dibatalkan", "${prev.futureInvoicesToCancel.size} tagihan")
                        if (checkoutType == CheckoutType.SUDDEN && prev.cancellableUnpaidCurrentInvoices.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { cancelUnpaidEmptyCurrent = !cancelUnpaidEmptyCurrent },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = cancelUnpaidEmptyCurrent,
                                    onCheckedChange = { cancelUnpaidEmptyCurrent = it }
                                )
                                Text(
                                    "Batalkan ${prev.cancellableUnpaidCurrentInvoices.size} tagihan berjalan yg belum dibayar sama sekali",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        if (prev.blockingPaidFutureInvoices.isNotEmpty()) {
                            OfflineNoticeBanner(
                                text = "Terdapat ${prev.blockingPaidFutureInvoices.size} tagihan mendatang yang sudah dibayar. Batalkan pembayaran yang keliru terlebih dahulu sebelum checkout.",
                                tone = BadgeTone.DANGER
                            )
                        }
                    }
                    if (checkoutError != null) {
                        OfflineNoticeBanner(text = checkoutError!!, tone = BadgeTone.DANGER)
                    }
                }
            },
            confirmButton = {
                val blocked = checkoutPreview?.blockingPaidFutureInvoices?.isNotEmpty() == true
                Button(
                    enabled = !isProcessing && checkoutError == null && checkoutPreview != null && !blocked,
                    colors = ButtonDefaults.buttonColors(containerColor = KostColors.Danger),
                    onClick = {
                        scope.launch {
                            isProcessing = true
                            try {
                                container.checkoutLease(
                                    leaseId = currentLease.id,
                                    checkoutDate = chosenDate,
                                    checkoutType = checkoutType,
                                    checkoutReason = checkoutReason,
                                    cancelUnpaidEmptyCurrentInvoices = cancelUnpaidEmptyCurrent
                                )
                                showCheckoutDialog = false
                                onShowMessage("${checkoutType.label} berhasil dicatat per $chosenDate.")
                            } catch (e: Exception) {
                                checkoutError = e.message ?: "Gagal melakukan checkout."
                            } finally {
                                isProcessing = false
                            }
                        }
                    }
                ) { Text("Konfirmasi Checkout") }
            },
            dismissButton = {
                TextButton(onClick = { showCheckoutDialog = false }) { Text("Batal") }
            }
        )
    }
}
