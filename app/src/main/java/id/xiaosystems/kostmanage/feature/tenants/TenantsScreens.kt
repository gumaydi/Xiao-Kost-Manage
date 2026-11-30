package id.xiaosystems.kostmanage.feature.tenants

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.ui.components.BadgeTone
import id.xiaosystems.kostmanage.core.ui.components.ConfirmDestructiveDialog
import id.xiaosystems.kostmanage.core.ui.components.EmptyStateCard
import id.xiaosystems.kostmanage.core.ui.components.FullscreenPhotoDialog
import id.xiaosystems.kostmanage.core.ui.components.KeyValueRow
import id.xiaosystems.kostmanage.core.ui.components.KostBlueHeader
import id.xiaosystems.kostmanage.core.ui.components.KostCard
import id.xiaosystems.kostmanage.core.ui.components.OfflineNoticeBanner
import id.xiaosystems.kostmanage.core.ui.components.PrimaryButton
import id.xiaosystems.kostmanage.core.ui.components.ProofPhotoPickerCard
import id.xiaosystems.kostmanage.core.ui.components.SecondaryButton
import id.xiaosystems.kostmanage.core.ui.components.StatusBadge
import id.xiaosystems.kostmanage.core.ui.components.StoredPhotoThumbnail
import id.xiaosystems.kostmanage.core.ui.theme.KostColors
import id.xiaosystems.kostmanage.core.ui.theme.KostDimens
import kotlinx.coroutines.launch

@Composable
fun TenantsScreen(
    container: AppContainer,
    onBack: (() -> Unit)? = null,
    onOpenTenantDetail: (String) -> Unit,
    onOpenAddTenant: () -> Unit
) {
    val tenants by container.db.tenantDao().observeAllTenants().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeLeases by container.db.leaseDao().observeActiveLeases().collectAsStateWithLifecycle(initialValue = emptyList())
    val leaseMembers by container.db.leaseDao().observeAllMembers().collectAsStateWithLifecycle(initialValue = emptyList())
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())

    val roomCodeById = remember(rooms) { rooms.associate { it.id to it.code } }
    val activeRoomByTenant = remember(activeLeases, leaseMembers, roomCodeById) {
        val activeLeaseMap = activeLeases.associateBy { it.id }
        val result = mutableMapOf<String, String>()
        for (m in leaseMembers) {
            val lease = activeLeaseMap[m.leaseId] ?: continue
            val code = roomCodeById[lease.roomId] ?: continue
            result[m.tenantId] = code
        }
        result
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showArchived by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(tenants, activeRoomByTenant, searchQuery, showArchived) {
        val q = searchQuery.trim().lowercase()
        tenants.filter { t ->
            if (!showArchived && t.archived == 1) return@filter false
            val roomCode = activeRoomByTenant[t.id].orEmpty().lowercase()
            q.isEmpty() ||
                t.name.lowercase().contains(q) ||
                t.phone.lowercase().contains(q) ||
                t.address.lowercase().contains(q) ||
                roomCode.contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = "Penghuni",
            subtitle = "${tenants.count { it.archived == 0 }} penghuni terdaftar",
            onBack = onBack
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
                    placeholder = { Text("Cari nama, nomor HP, alamat, atau kamar") },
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
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = !showArchived },
                    label = { Text("Tampilkan arsip") }
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Group,
                        title = if (tenants.isEmpty()) "Belum ada penghuni" else "Penghuni tidak ditemukan",
                        message = "Tambahkan data penghuni minimal nama untuk dapat memulai penyewaan kamar.",
                        actionLabel = "Tambah penghuni",
                        onAction = onOpenAddTenant
                    )
                }
            } else {
                items(filtered, key = { it.id }) { tenant ->
                    val roomCode = activeRoomByTenant[tenant.id]
                    KostCard(onClick = { onOpenTenantDetail(tenant.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (tenant.photoPath.isNotBlank()) {
                                StoredPhotoThumbnail(
                                    storedPath = tenant.photoPath,
                                    contentDescription = tenant.name,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(KostColors.PrimarySoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = KostColors.PrimaryDark,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tenant.name, style = MaterialTheme.typography.titleMedium)
                                if (tenant.phone.isNotBlank()) {
                                    Text(tenant.phone, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            when {
                                tenant.archived == 1 -> StatusBadge("Diarsipkan", BadgeTone.NEUTRAL)
                                roomCode != null -> StatusBadge("Kamar $roomCode", BadgeTone.INFO)
                                else -> StatusBadge("Belum menyewa", BadgeTone.NEUTRAL)
                            }
                        }
                    }
                }
            }

            item {
                PrimaryButton(
                    text = "＋ Tambah penghuni",
                    onClick = onOpenAddTenant
                )
            }
        }
    }
}

@Composable
fun TenantDetailScreen(
    container: AppContainer,
    tenantId: String,
    onBack: () -> Unit,
    onEditTenant: (String) -> Unit,
    onOpenLeaseDetail: (String) -> Unit,
    onOpenInvoiceDetail: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tenant by container.db.tenantDao().observeTenantById(tenantId).collectAsStateWithLifecycle(initialValue = null)
    val leases by container.db.leaseDao().observeLeasesForTenant(tenantId).collectAsStateWithLifecycle(initialValue = emptyList())
    val invoices by container.db.invoiceDao().observeInvoiceBalancesForTenant(tenantId).collectAsStateWithLifecycle(initialValue = emptyList())
    val rooms by container.db.roomDao().observeAllRooms().collectAsStateWithLifecycle(initialValue = emptyList())
    val roomCodeById = remember(rooms) { rooms.associate { it.id to it.code } }

    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showPhotoPreview by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentTenant = tenant
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KostColors.Background)
    ) {
        KostBlueHeader(
            title = currentTenant?.name ?: "Detail Penghuni",
            subtitle = currentTenant?.phone?.takeIf { it.isNotBlank() },
            onBack = onBack
        )

        if (currentTenant == null) {
            Box(modifier = Modifier.padding(KostDimens.Space16)) {
                Text("Memuat data penghuni...", style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        val activeLease = leases.firstOrNull { it.status == "ACTIVE" }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(KostDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(KostDimens.Space12)
        ) {
            if (currentTenant.photoPath.isNotBlank()) {
                KostCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StoredPhotoThumbnail(
                            storedPath = currentTenant.photoPath,
                            contentDescription = "Foto ${currentTenant.name}",
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showPhotoPreview = true }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Foto Penghuni", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("Ketuk foto untuk memperbesar.", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (currentTenant.phone.isNotBlank()) {
                KostCard {
                    Text("Hubungi & Kontak Penghuni", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val waNum = formatWhatsAppNumber(currentTenant.phone)
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waNum"))
                                runCatching { context.startActivity(intent) }
                                    .onFailure { onShowMessage("Aplikasi WhatsApp atau browser tidak ditemukan.") }
                            },
                            shape = RoundedCornerShape(KostDimens.ButtonRadius),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = KostColors.Success)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("WhatsApp", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                                    type = ContactsContract.RawContacts.CONTENT_TYPE
                                    putExtra(ContactsContract.Intents.Insert.NAME, currentTenant.name)
                                    putExtra(ContactsContract.Intents.Insert.PHONE, currentTenant.phone)
                                    if (currentTenant.address.isNotBlank()) {
                                        putExtra(ContactsContract.Intents.Insert.POSTAL, currentTenant.address)
                                    }
                                }
                                runCatching { context.startActivity(intent) }
                                    .onFailure { onShowMessage("Aplikasi Kontak tidak tersedia di perangkat.") }
                            },
                            shape = RoundedCornerShape(KostDimens.ButtonRadius),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                        ) {
                            Icon(Icons.Rounded.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kontak", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${currentTenant.phone.trim()}"))
                                runCatching { context.startActivity(intent) }
                                    .onFailure { onShowMessage("Aplikasi telepon tidak tersedia.") }
                            },
                            shape = RoundedCornerShape(KostDimens.ButtonRadius),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = KostDimens.MinTouchTarget)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Telepon", style = MaterialTheme.typography.labelLarge)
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
                    Text("Identitas Penghuni", style = MaterialTheme.typography.titleMedium)
                    when {
                        currentTenant.archived == 1 -> StatusBadge("Diarsipkan", BadgeTone.NEUTRAL)
                        activeLease != null -> StatusBadge("Sewa aktif", BadgeTone.SUCCESS)
                        else -> StatusBadge("Tidak aktif menyewa", BadgeTone.NEUTRAL)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("Nama", currentTenant.name)
                KeyValueRow("Telepon", currentTenant.phone.ifBlank { "-" })
                KeyValueRow("Alamat", currentTenant.address.ifBlank { "-" })
                KeyValueRow("Kontak darurat", currentTenant.emergencyName.ifBlank { "-" })
                KeyValueRow("Telp. darurat", currentTenant.emergencyPhone.ifBlank { "-" })
                if (currentTenant.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Catatan: ${currentTenant.notes}", style = MaterialTheme.typography.bodyMedium)
                }
            }

            SecondaryButton(
                text = "Ubah data penghuni",
                onClick = { onEditTenant(currentTenant.id) }
            )

            if (currentTenant.archived == 0) {
                SecondaryButton(
                    text = "Arsipkan penghuni",
                    enabled = activeLease == null,
                    onClick = { showArchiveConfirm = true }
                )
                if (activeLease != null) {
                    Text(
                        text = "Penghuni sedang tergabung dalam sewa aktif dan tidak dapat diarsipkan.",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else {
                SecondaryButton(
                    text = "Pulihkan dari arsip",
                    onClick = {
                        scope.launch {
                            try {
                                container.archiveTenant(currentTenant.id, archive = false)
                                onShowMessage("Penghuni ${currentTenant.name} dipulihkan.")
                            } catch (e: Exception) {
                                onShowMessage(e.message ?: "Gagal memulihkan penghuni.")
                            }
                        }
                    }
                )
            }

            Text("Riwayat Sewa (${leases.size})", style = MaterialTheme.typography.titleMedium)
            if (leases.isEmpty()) {
                KostCard {
                    Text("Belum ada riwayat penyewaan.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                leases.forEach { lease ->
                    val roomCode = roomCodeById[lease.roomId] ?: "-"
                    KostCard(onClick = { onOpenLeaseDetail(lease.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Kamar $roomCode", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            StatusBadge(
                                label = if (lease.status == "ACTIVE") "Aktif" else "Berakhir",
                                tone = if (lease.status == "ACTIVE") BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        KeyValueRow("Periode", "${lease.startDate} s.d. ${lease.endDate ?: "Sekarang"}")
                        KeyValueRow("Tarif snapshot", RupiahMoney.formatRupiah(lease.monthlyRate))
                    }
                }
            }

            if (invoices.isNotEmpty()) {
                Text("Tagihan Terkait (${invoices.size})", style = MaterialTheme.typography.titleMedium)
                invoices.take(10).forEach { inv ->
                    KostCard(onClick = { onOpenInvoiceDetail(inv.id) }) {
                        KeyValueRow(
                            "${inv.roomCodeSnapshot} · ${BillingCycle.formatShortDateId(java.time.LocalDate.parse(inv.periodStart))}",
                            if (inv.lifecycle == "CANCELLED") "Dibatalkan" else "Sisa ${RupiahMoney.formatRupiah(inv.outstanding)}"
                        )
                    }
                }
            }
        }
    }

    if (showArchiveConfirm && currentTenant != null) {
        ConfirmDestructiveDialog(
            title = "Arsipkan ${currentTenant.name}?",
            message = "Riwayat sewa dan tagihan tetap tersimpan. Penghuni arsip tidak dapat dipilih untuk sewa baru.",
            confirmText = "Arsipkan",
            onConfirm = {
                showArchiveConfirm = false
                scope.launch {
                    try {
                        container.archiveTenant(currentTenant.id, archive = true)
                        onShowMessage("${currentTenant.name} diarsipkan.")
                    } catch (e: Exception) {
                        onShowMessage(e.message ?: "Gagal mengarsipkan penghuni.")
                    }
                }
            },
            onDismiss = { showArchiveConfirm = false }
        )
    }

    if (showPhotoPreview && currentTenant != null && currentTenant.photoPath.isNotBlank()) {
        FullscreenPhotoDialog(
            storedPath = currentTenant.photoPath,
            title = "Foto ${currentTenant.name}",
            onDismiss = { showPhotoPreview = false }
        )
    }
}

@Composable
fun TenantFormScreen(
    container: AppContainer,
    tenantId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var emergencyName by rememberSaveable { mutableStateOf("") }
    var emergencyPhone by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var photoPath by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(tenantId == null) }

    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(tenantId) {
        if (tenantId != null && !loaded) {
            val t = container.db.tenantDao().getById(tenantId)
            if (t != null) {
                name = t.name
                phone = t.phone
                address = t.address
                emergencyName = t.emergencyName
                emergencyPhone = t.emergencyPhone
                notes = t.notes
                photoPath = t.photoPath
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
            title = if (tenantId == null) "Tambah Penghuni" else "Ubah Penghuni",
            subtitle = "Cukup nama wajib; kontak dan catatan bersifat opsional.",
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
                value = name,
                onValueChange = {
                    name = it
                    errorText = null
                },
                label = { Text("Nama lengkap penghuni (wajib)") },
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Nomor telepon / WhatsApp (opsional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Alamat asal (opsional)") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = emergencyName,
                onValueChange = { emergencyName = it },
                label = { Text("Nama kontak darurat (opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = emergencyPhone,
                onValueChange = { emergencyPhone = it },
                label = { Text("Nomor kontak darurat (opsional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan (opsional)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(KostDimens.FieldRadius),
                modifier = Modifier.fillMaxWidth()
            )

            ProofPhotoPickerCard(
                title = "Foto Penghuni / KTP (Opsional)",
                subtitle = "Foto langsung menggunakan kamera atau pilih foto dari galeri HP.",
                storedPath = photoPath,
                category = "tenants",
                onPathChanged = { photoPath = it },
                onShowMessage = onShowMessage
            )

            if (errorText != null) {
                OfflineNoticeBanner(text = errorText!!, tone = BadgeTone.DANGER)
            }

            PrimaryButton(
                text = if (isSaving) "Menyimpan..." else "Simpan penghuni",
                enabled = !isSaving && name.trim().isNotEmpty(),
                disabledReason = if (name.trim().isEmpty()) "Nama penghuni wajib diisi." else null,
                onClick = {
                    scope.launch {
                        isSaving = true
                        errorText = null
                        try {
                            val saved = container.saveTenant(
                                tenantId = tenantId,
                                rawName = name,
                                rawPhone = phone,
                                rawAddress = address,
                                rawEmergencyName = emergencyName,
                                rawEmergencyPhone = emergencyPhone,
                                rawNotes = notes,
                                rawPhotoPath = photoPath
                            )
                            onShowMessage("Penghuni ${saved.name} berhasil disimpan.")
                            onSaved(saved.id)
                        } catch (e: Exception) {
                            errorText = e.message ?: "Gagal menyimpan data penghuni."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
        }
    }
}

private fun formatWhatsAppNumber(rawPhone: String): String {
    val digits = rawPhone.filter { it.isDigit() }
    return when {
        digits.startsWith("0") && digits.length > 1 -> "62" + digits.drop(1)
        digits.startsWith("8") -> "62$digits"
        else -> digits
    }
}
