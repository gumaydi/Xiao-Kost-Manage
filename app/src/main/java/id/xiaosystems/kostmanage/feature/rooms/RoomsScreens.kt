package id.xiaosystems.kostmanage.feature.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.CodeCircleAvatar
import id.xiaosystems.kostmanage.core.ui.components.ConfirmDestructiveDialog
import id.xiaosystems.kostmanage.core.ui.components.EmptyStateCard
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
import id.xiaosystems.kostmanage.data.local.PreferencesStore
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import id.xiaosystems.kostmanage.domain.model.RoomFacilities
import id.xiaosystems.kostmanage.domain.model.RoomFacilityOption
import id.xiaosystems.kostmanage.domain.model.RoomGenderPolicy
import kotlinx.coroutines.launch

private enum class RoomFilter(val label: String) {
    ALL("Semua"),
    AVAILABLE("Tersedia"),
    OCCUPIED("Terisi"),
    BOOKED("Booking DP"),
    AC("Kamar AC"),
    MAINTENANCE("Perawatan")
}

private fun normalizeFloorKey(raw: String): String {
    val trimmed = raw.trim().lowercase()
    return trimmed.removePrefix("lantai").trim()
}

private fun formatFloorChipLabel(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return trimmed
    return if (trimmed.all { it.isDigit() }) "Lantai $trimmed" else trimmed
}

@Composable
fun RoomsScreen(
    container: AppContainer,
    onOpenRoomDetail: (String) -> Unit,
    onOpenAddRoom: () -> Unit
) {
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeOrBooked by container.db.leaseDao().observeActiveOrBookedLeases().collectAsStateWithLifecycle(initialValue = emptyList())
    val tenants by container.db.tenantDao().observeAllTenants().collectAsStateWithLifecycle(initialValue = emptyList())
    val savedFloors by container.preferencesStore.customFloors.collectAsStateWithLifecycle(
        initialValue = PreferencesStore.DEFAULT_FLOORS
    )

    val activeByRoom = remember(activeOrBooked) { activeOrBooked.associateBy { it.roomId } }
    val tenantNames = remember(tenants) { tenants.associate { it.id to it.name } }
    val floorOptions = remember(savedFloors, rooms) {
        val roomFloors = rooms.map { it.floor.trim() }.filter { it.isNotEmpty() }
        (savedFloors + roomFloors.map { formatFloorChipLabel(it) })
            .distinctBy { normalizeFloorKey(it) }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(RoomFilter.ALL) }
    var selectedGenderCode by rememberSaveable { mutableStateOf("ALL") }
    var selectedFloorFilter by rememberSaveable { mutableStateOf("ALL") }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showAddFloorDialog by remember { mutableStateOf(false) }
    var newFloorInput by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val filtered = remember(rooms, activeByRoom, searchQuery, selectedFilter, selectedGenderCode, selectedFloorFilter, showArchived) {
        val q = searchQuery.trim().lowercase()
        val floorKeyFilter = if (selectedFloorFilter == "ALL") "" else normalizeFloorKey(selectedFloorFilter)
        rooms.filter { r ->
            if (!showArchived && r.archived == 1) return@filter false
            val lease = activeByRoom[r.id]
            val isOccupied = lease?.status == "ACTIVE"
            val isBooked = lease?.status == "BOOKED"
            val matchesFilter = when (selectedFilter) {
                RoomFilter.ALL -> true
                RoomFilter.AVAILABLE -> r.archived == 0 && lease == null && r.condition == RoomCondition.READY.code
                RoomFilter.OCCUPIED -> isOccupied
                RoomFilter.BOOKED -> isBooked
                RoomFilter.AC -> r.archived == 0 && RoomFacilities.hasAc(r.facilities)
                RoomFilter.MAINTENANCE -> r.condition == RoomCondition.MAINTENANCE.code
            }
            val matchesGender = selectedGenderCode == "ALL" || r.genderPolicy == selectedGenderCode
            val matchesFloor = floorKeyFilter.isEmpty() || normalizeFloorKey(r.floor) == floorKeyFilter
            val facLabel = RoomFacilities.formatSummary(r.facilities).lowercase()
            val matchesSearch = q.isEmpty() ||
                r.code.lowercase().contains(q) ||
                r.name.lowercase().contains(q) ||
                r.floor.lowercase().contains(q) ||
                facLabel.contains(q)
            matchesFilter && matchesGender && matchesFloor && matchesSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Kamar",
            subtitle = "${rooms.count { it.archived == 0 }} kamar aktif • tarif berbeda sesuai fasilitas"
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari kode atau nama kamar") },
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
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoomFilter.entries.forEach { filter ->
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
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = !showArchived },
                        label = { Text("Tampilkan arsip") }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "ALL" to "Semua Penghuni",
                        RoomGenderPolicy.FEMALE_ONLY.code to "Khusus Putri",
                        RoomGenderPolicy.MALE_ONLY.code to "Khusus Putra",
                        RoomGenderPolicy.MIXED.code to "Campur"
                    ).forEach { (code, lbl) ->
                        FilterChip(
                            selected = selectedGenderCode == code,
                            onClick = { selectedGenderCode = code },
                            label = { Text(lbl) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedFloorFilter == "ALL",
                        onClick = { selectedFloorFilter = "ALL" },
                        label = { Text("Semua Lantai") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KostColors.PrimarySoft,
                            selectedLabelColor = KostColors.PrimaryDark
                        )
                    )
                    floorOptions.forEach { fl ->
                        val active = selectedFloorFilter != "ALL" && normalizeFloorKey(selectedFloorFilter) == normalizeFloorKey(fl)
                        FilterChip(
                            selected = active,
                            onClick = { selectedFloorFilter = if (active) "ALL" else fl },
                            label = { Text(fl) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            newFloorInput = ""
                            showAddFloorDialog = true
                        },
                        label = { Text("＋ Tambah Lantai") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.MeetingRoom,
                        title = if (rooms.isEmpty()) "Belum ada kamar" else "Kamar tidak ditemukan",
                        message = if (rooms.isEmpty()) {
                            "Tambahkan kamar untuk mulai mencatat penyewaan."
                        } else {
                            "Ubah filter atau kata kunci pencarian."
                        },
                        actionLabel = "Tambah kamar",
                        onAction = onOpenAddRoom
                    )
                }
            } else {
                items(filtered, key = { it.id }) { room ->
                    val currentLease = activeByRoom[room.id]
                    val tenantName = currentLease?.let { tenantNames[it.primaryTenantId] }
                    val facSummary = RoomFacilities.formatSummary(room.facilities)
                    val (badgeText, badgeTone) = when {
                        room.archived == 1 -> "Diarsipkan" to BadgeTone.NEUTRAL
                        currentLease?.status == "ACTIVE" -> "Terisi" to BadgeTone.INFO
                        currentLease?.status == "BOOKED" -> "Booking DP" to BadgeTone.WARNING
                        room.condition == RoomCondition.MAINTENANCE.code -> "Perawatan" to BadgeTone.WARNING
                        else -> "Tersedia" to BadgeTone.SUCCESS
                    }

                    KostCard(onClick = { onOpenRoomDetail(room.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            CodeCircleAvatar(code = room.code, tone = badgeTone)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (room.name.isNotBlank()) "Kamar ${room.code} · ${room.name}" else "Kamar ${room.code}",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusBadge(label = badgeText, tone = badgeTone)
                                }
                                Text(
                                    text = buildString {
                                        if (room.floor.isNotBlank()) append("${formatFloorChipLabel(room.floor)} · ")
                                        append(RoomGenderPolicy.fromCode(room.genderPolicy).label)
                                        append(" · Kapasitas ${room.capacity} org")
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                                if (facSummary.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Fasilitas: $facSummary",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = KostColors.PrimaryDark
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                if (tenantName != null) {
                                    Text(
                                        text = if (currentLease?.status == "BOOKED") {
                                            "Booking: $tenantName (Masuk ${currentLease.startDate} • DP ${RupiahMoney.formatRupiah(currentLease.bookingDpAmount)})"
                                        } else if (!currentLease.plannedEndDate.isNullOrBlank()) {
                                            "Penghuni: $tenantName (Masa s.d. ${currentLease.plannedEndDate})"
                                        } else {
                                            "Penghuni: $tenantName"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = KostColors.TextPrimary
                                    )
                                }
                                Text(
                                    text = "${RupiahMoney.formatRupiah(room.defaultRate)} / bulan",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = KostColors.PrimaryDark
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                PrimaryButton(
                    text = "＋ Tambah kamar",
                    onClick = onOpenAddRoom
                )
            }
        }
    }

    if (showAddFloorDialog) {
        AlertDialog(
            onDismissRequest = { showAddFloorDialog = false },
            title = { Text("Tambah Lantai Baru") },
            text = {
                OutlinedTextField(
                    value = newFloorInput,
                    onValueChange = { newFloorInput = it },
                    label = { Text("Nama lantai (mis. Lantai 4 atau Rooftop)") },
                    singleLine = true,
                    shape = RoundedCornerShape(KostDimens.FieldRadius),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newFloorInput.trim().isNotEmpty(),
                    onClick = {
                        val cleaned = formatFloorChipLabel(newFloorInput)
                        scope.launch {
                            container.preferencesStore.addCustomFloor(cleaned)
                            selectedFloorFilter = cleaned
                            showAddFloorDialog = false
                        }
                    }
                ) { Text("Tambah") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFloorDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun RoomDetailScreen(
    container: AppContainer,
    roomId: String,
    onBack: () -> Unit,
    onEditRoom: (String) -> Unit,
    onStartLease: (String, String) -> Unit,
    onOpenLeaseDetail: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val room by container.db.roomDao().observeRoomById(roomId).collectAsStateWithLifecycle(initialValue = null)
    val leases by container.db.leaseDao().observeLeasesForRoom(roomId).collectAsStateWithLifecycle(initialValue = emptyList())
    val tenants by container.db.tenantDao().observeAllTenants().collectAsStateWithLifecycle(initialValue = emptyList())
    val tenantMap = remember(tenants) { tenants.associateBy { it.id } }

    var showArchiveConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val currentRoom = room
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = currentRoom?.let { "Kamar ${it.code}" } ?: "Detail Kamar",
            subtitle = currentRoom?.name?.takeIf { it.isNotBlank() },
            onBack = onBack
        )

        if (currentRoom == null) {
            Box(modifier = Modifier.padding(KostDimens.Space16)) {
                Text("Memuat data kamar...", style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        val currentLease = leases.firstOrNull { it.status == "ACTIVE" || it.status == "BOOKED" }
        val facSummary = RoomFacilities.formatSummary(currentRoom.facilities)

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
                    Text("Informasi Kamar", style = MaterialTheme.typography.titleMedium)
                    val (label, tone) = when {
                        currentRoom.archived == 1 -> "Diarsipkan" to BadgeTone.NEUTRAL
                        currentLease?.status == "ACTIVE" -> "Terisi" to BadgeTone.INFO
                        currentLease?.status == "BOOKED" -> "Booking DP" to BadgeTone.WARNING
                        currentRoom.condition == RoomCondition.MAINTENANCE.code -> "Perawatan" to BadgeTone.WARNING
                        else -> "Tersedia" to BadgeTone.SUCCESS
                    }
                    StatusBadge(label = label, tone = tone)
                }
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Kode", currentRoom.code)
                if (currentRoom.name.isNotBlank()) KeyValueRow("Nama / Tipe", currentRoom.name)
                if (currentRoom.floor.isNotBlank()) KeyValueRow("Lantai", formatFloorChipLabel(currentRoom.floor))
                KeyValueRow("Kategori Kamar", RoomGenderPolicy.fromCode(currentRoom.genderPolicy).label)
                KeyValueRow("Kapasitas", "${currentRoom.capacity} orang")
                KeyValueRow("Fasilitas", facSummary.ifBlank { "Standar (Non-AC / belum diatur)" })
                KeyValueRow("Tarif default", "${RupiahMoney.formatRupiah(currentRoom.defaultRate)} / bulan")
                KeyValueRow("Kondisi", RoomCondition.fromCode(currentRoom.condition).label)
                if (currentRoom.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Catatan: ${currentRoom.notes}", style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (currentLease != null) {
                val primaryName = tenantMap[currentLease.primaryTenantId]?.name ?: "-"
                val isBooked = currentLease.status == "BOOKED"
                KostCard {
                    Text(
                        if (isBooked) "Booking DP Aktif" else "Sewa Aktif Saat Ini",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Penanggung jawab", primaryName)
                    KeyValueRow(if (isBooked) "Rencana masuk" else "Mulai sewa", currentLease.startDate)
                    if (!currentLease.plannedEndDate.isNullOrBlank()) {
                        KeyValueRow("Masa kost s.d.", currentLease.plannedEndDate)
                    }
                    if (isBooked) {
                        KeyValueRow("DP Booking", RupiahMoney.formatRupiah(currentLease.bookingDpAmount))
                    }
                    KeyValueRow("Tarif sewa kontrak", RupiahMoney.formatRupiah(currentLease.monthlyRate))
                    Spacer(modifier = Modifier.height(12.dp))
                    PrimaryButton(
                        text = if (isBooked) "Buka detail booking & check-in" else "Buka detail sewa",
                        onClick = { onOpenLeaseDetail(currentLease.id) }
                    )
                }
            } else if (currentRoom.archived == 0 && currentRoom.condition == RoomCondition.READY.code) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KostDimens.Space8)
                ) {
                    PrimaryButton(
                        text = "Mulai sewa aktif",
                        onClick = { onStartLease(currentRoom.id, "ACTIVE") },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Booking DP",
                        onClick = { onStartLease(currentRoom.id, "BOOKED") },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                OfflineNoticeBanner(
                    text = if (currentRoom.archived == 1) {
                        "Kamar berstatus arsip. Pulihkan arsip jika ingin menyewakan kembali."
                    } else {
                        "Kamar dalam kondisi Perawatan. Ubah ke Siap huni untuk memulai sewa."
                    },
                    tone = BadgeTone.WARNING
                )
            }

            SecondaryButton(
                text = "Ubah data & fasilitas kamar",
                onClick = { onEditRoom(currentRoom.id) }
            )

            if (currentRoom.archived == 0) {
                SecondaryButton(
                    text = "Arsipkan kamar",
                    enabled = currentLease == null,
                    onClick = { showArchiveConfirm = true }
                )
                if (currentLease != null) {
                    Text(
                        text = "Kamar tidak dapat diarsipkan selama masih ada sewa aktif atau booking DP.",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else {
                SecondaryButton(
                    text = "Pulihkan dari arsip",
                    onClick = {
                        scope.launch {
                            try {
                                container.archiveRoom(currentRoom.id, archive = false)
                                onShowMessage("Kamar ${currentRoom.code} dipulihkan.")
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal memulihkan kamar.")
                            }
                        }
                    }
                )
            }

            val endedLeases = leases.filter { it.status == "ENDED" }
            if (endedLeases.isNotEmpty()) {
                Text("Riwayat Sewa Terdahulu (${endedLeases.size})", style = MaterialTheme.typography.titleMedium)
                endedLeases.forEach { lease ->
                    val primaryName = tenantMap[lease.primaryTenantId]?.name ?: "-"
                    KostCard(onClick = { onOpenLeaseDetail(lease.id) }) {
                        KeyValueRow(primaryName, "${lease.startDate} s.d. ${lease.endDate ?: "-"}")
                        KeyValueRow("Tarif snapshot", RupiahMoney.formatRupiah(lease.monthlyRate))
                    }
                }
            }
        }
    }

    if (showArchiveConfirm && currentRoom != null) {
        ConfirmDestructiveDialog(
            title = "Arsipkan kamar ${currentRoom.code}?",
            message = "Kamar arsip tetap menyimpan riwayat sewa & tagihan, tetapi tidak dapat dipakai untuk sewa baru dan kodenya tidak dapat dipakai ulang.",
            confirmText = "Arsipkan",
            onConfirm = {
                showArchiveConfirm = false
                scope.launch {
                    try {
                        container.archiveRoom(currentRoom.id, archive = true)
                        onShowMessage("Kamar ${currentRoom.code} diarsipkan.")
                    } catch (e: Exception) {
                        onShowMessage(e.message ?: "Gagal mengarsipkan kamar.")
                    }
                }
            },
            onDismiss = { showArchiveConfirm = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomFormScreen(
    container: AppContainer,
    roomId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var floor by rememberSaveable { mutableStateOf("") }
    var capacity by rememberSaveable { mutableIntStateOf(1) }
    var rateDigits by rememberSaveable { mutableStateOf("") }
    var condition by rememberSaveable { mutableStateOf(RoomCondition.READY) }
    var genderPolicy by rememberSaveable { mutableStateOf(RoomGenderPolicy.MIXED) }
    var selectedFacilities by rememberSaveable { mutableStateOf(listOf<String>()) }
    var customFacilities by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(roomId == null) }

    val savedFloors by container.preferencesStore.customFloors.collectAsStateWithLifecycle(
        initialValue = PreferencesStore.DEFAULT_FLOORS
    )
    val savedCustomFacilities by container.preferencesStore.customFacilities.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    var showAddFloorDialog by remember { mutableStateOf(false) }
    var newFloorInput by remember { mutableStateOf("") }
    var showAddFacilityDialog by remember { mutableStateOf(false) }
    var newFacilityInput by remember { mutableStateOf("") }

    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(roomId) {
        if (roomId != null && !loaded) {
            val r = container.db.roomDao().getById(roomId)
            if (r != null) {
                code = r.code
                name = r.name
                floor = r.floor
                capacity = r.capacity
                rateDigits = r.defaultRate.toString()
                condition = RoomCondition.fromCode(r.condition)
                genderPolicy = RoomGenderPolicy.fromCode(r.genderPolicy)
                notes = r.notes
                val parsed = RoomFacilities.parse(r.facilities)
                selectedFacilities = parsed.map {
                    RoomFacilityOption.fromCode(it)?.code ?: it
                }
                customFacilities = ""
            }
            loaded = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = if (roomId == null) "Tambah Kamar" else "Ubah Kamar",
            subtitle = if (roomId != null) "Perubahan tarif tidak memengaruhi sewa aktif." else "Kode disimpan dalam huruf kapital.",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = it
                    errorText = null
                },
                label = { Text("Kode kamar wajib (mis. A01)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama kamar (opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )

            KostCard {
                Text("Lantai Kamar", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    savedFloors.forEach { fl ->
                        val selected = floor.isNotBlank() && normalizeFloorKey(floor) == normalizeFloorKey(fl)
                        FilterChip(
                            selected = selected,
                            onClick = { floor = if (selected) "" else fl },
                            label = { Text(fl) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            newFloorInput = ""
                            showAddFloorDialog = true
                        },
                        label = { Text("＋ Lantai") }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = floor,
                    onValueChange = { floor = it },
                    label = { Text("Atau tulis lantai secara manual (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(KostDimens.FieldRadius),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            KostCard {
                Text("Kategori Penghuni Kamar", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoomGenderPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = genderPolicy == policy,
                            onClick = { genderPolicy = policy },
                            label = { Text(policy.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                }
            }

            KostCard {
                Text("Kapasitas Penghuni (1–10)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SecondaryButton(
                        text = "−",
                        enabled = capacity > 1,
                        onClick = { if (capacity > 1) capacity-- },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$capacity orang",
                        style = MaterialTheme.typography.titleMedium
                    )
                    SecondaryButton(
                        text = "+",
                        enabled = capacity < 10,
                        onClick = { if (capacity < 10) capacity++ },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            RupiahAmountField(
                label = "Tarif bulanan kamar ini (sesuai fasilitas)",
                digitsValue = rateDigits,
                onDigitsChange = {
                    rateDigits = it
                    errorText = null
                },
                helperText = "Setiap kamar dapat memiliki tarif berbeda (mis. kamar AC lebih tinggi)."
            )

            KostCard {
                Text("Fasilitas Kamar (AC / Non-AC & Lainnya)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                val customTokens = remember(savedCustomFacilities, selectedFacilities) {
                    val existingCustom = selectedFacilities.filter { RoomFacilityOption.fromCode(it) == null }
                    (savedCustomFacilities + existingCustom).distinctBy { it.lowercase() }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RoomFacilityOption.entries.forEach { option ->
                        val checked = selectedFacilities.any { it.equals(option.code, ignoreCase = true) }
                        FilterChip(
                            selected = checked,
                            onClick = {
                                selectedFacilities = if (checked) {
                                    selectedFacilities.filterNot { it.equals(option.code, ignoreCase = true) }
                                } else {
                                    selectedFacilities + option.code
                                }
                            },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                    customTokens.forEach { customLabel ->
                        val checked = selectedFacilities.any { it.equals(customLabel, ignoreCase = true) }
                        FilterChip(
                            selected = checked,
                            onClick = {
                                selectedFacilities = if (checked) {
                                    selectedFacilities.filterNot { it.equals(customLabel, ignoreCase = true) }
                                } else {
                                    selectedFacilities + customLabel
                                }
                            },
                            label = { Text(customLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KostColors.PrimarySoft,
                                selectedLabelColor = KostColors.PrimaryDark
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            newFacilityInput = ""
                            showAddFacilityDialog = true
                        },
                        label = { Text("＋ Tambah Fasilitas") }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = customFacilities,
                    onValueChange = { customFacilities = it },
                    label = { Text("Fasilitas tambahan lain (opsional, pisah koma)") },
                    placeholder = { Text("Mis. Kulkas mini, Water heater") },
                    singleLine = true,
                    shape = RoundedCornerShape(KostDimens.FieldRadius),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            KostCard {
                Text("Kondisi Kamar", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                RoomCondition.entries.forEach { cond ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                            .clickable { condition = cond },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = condition == cond,
                            onClick = { condition = cond }
                        )
                        Text(cond.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan kamar (opsional)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                OfflineNoticeBanner(text = errorText!!, tone = BadgeTone.DANGER)
            }

            val parsedRate = RupiahMoney.parseRupiahInput(rateDigits)
            val canSubmit = !isSaving && code.trim().isNotEmpty() && parsedRate != null
            PrimaryButton(
                text = if (isSaving) "Menyimpan..." else "Simpan kamar",
                enabled = canSubmit,
                disabledReason = when {
                    code.trim().isEmpty() -> "Kode kamar wajib diisi."
                    parsedRate == null -> "Masukkan tarif bulanan yang valid."
                    else -> null
                },
                onClick = {
                    val rate = parsedRate ?: return@PrimaryButton
                    scope.launch {
                        isSaving = true
                        errorText = null
                        try {
                            val normalizedFacilities = RoomFacilities.normalize(selectedFacilities, customFacilities)
                            val saved = container.saveRoom(
                                roomId = roomId,
                                rawCode = code,
                                rawName = name,
                                rawFloor = floor,
                                capacity = capacity,
                                defaultRate = rate,
                                condition = condition,
                                rawNotes = notes,
                                rawFacilities = normalizedFacilities,
                                genderPolicy = genderPolicy
                            )
                            onShowMessage("Kamar ${saved.code} berhasil disimpan.")
                            onSaved(saved.id)
                        } catch (e: Exception) {
                            errorText = e.message ?: "Gagal menyimpan kamar."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
        }
    }

    if (showAddFloorDialog) {
        AlertDialog(
            onDismissRequest = { showAddFloorDialog = false },
            title = { Text("Tambah Lantai") },
            text = {
                OutlinedTextField(
                    value = newFloorInput,
                    onValueChange = { newFloorInput = it },
                    label = { Text("Nama lantai (mis. Lantai 4)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newFloorInput.trim().isNotEmpty(),
                    onClick = {
                        val cleaned = formatFloorChipLabel(newFloorInput)
                        scope.launch {
                            container.preferencesStore.addCustomFloor(cleaned)
                            floor = cleaned
                            showAddFloorDialog = false
                        }
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFloorDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showAddFacilityDialog) {
        AlertDialog(
            onDismissRequest = { showAddFacilityDialog = false },
            title = { Text("Tambah Fasilitas Manual") },
            text = {
                OutlinedTextField(
                    value = newFacilityInput,
                    onValueChange = { newFacilityInput = it },
                    label = { Text("Nama fasilitas (mis. Water Heater)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newFacilityInput.trim().isNotEmpty(),
                    onClick = {
                        val cleaned = newFacilityInput.trim().replace(",", " ")
                        scope.launch {
                            container.preferencesStore.addCustomFacility(cleaned)
                            if (selectedFacilities.none { it.equals(cleaned, ignoreCase = true) }) {
                                selectedFacilities = selectedFacilities + cleaned
                            }
                            showAddFacilityDialog = false
                        }
                    }
                ) { Text("Tambah & Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFacilityDialog = false }) { Text("Batal") }
            }
        )
    }
}
