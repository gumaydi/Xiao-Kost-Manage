package id.xiaosystems.kostmanage.data.backup

import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.domain.BackupInvalidException
import java.time.LocalDate
import java.time.ZoneId

/**
 * Validates all relational, topological, and business invariants of a BackupTables snapshot
 * before it is permitted to replace production data.
 */
object BackupDomainValidator {

    /**
     * Topologically orders payments so every replacement payment appears after the source payment
     * it replaces. Rejects missing or cyclic references.
     */
    fun topologicallyOrderPayments(payments: List<PaymentEntity>): List<PaymentEntity> {
        val pending = payments.toMutableList()
        val ordered = ArrayList<PaymentEntity>(payments.size)
        val insertedIds = HashSet<String>(payments.size)
        while (pending.isNotEmpty()) {
            val ready = pending.filter { p ->
                p.replacesPaymentId == null || p.replacesPaymentId in insertedIds
            }
            if (ready.isEmpty()) {
                throw BackupInvalidException("Referensi koreksi pembayaran (replaces_payment_id) hilang atau membentuk siklus.")
            }
            ordered.addAll(ready)
            ready.forEach { insertedIds.add(it.id) }
            val readyIds = ready.map { it.id }.toSet()
            pending.removeAll { it.id in readyIds }
        }
        return ordered
    }

    fun validate(tables: BackupTables): List<PaymentEntity> {
        if (tables.appMeta.size != 1) {
            throw BackupInvalidException("Data app_meta harus tepat satu baris.")
        }
        val meta = tables.appMeta.first()
        if (meta.propertyName.trim().isEmpty()) {
            throw BackupInvalidException("Nama properti pada cadangan kosong.")
        }
        runCatching { ZoneId.of(meta.timezone) }.getOrElse {
            throw BackupInvalidException("Zona waktu pada cadangan tidak valid: ${meta.timezone}.")
        }

        // Rooms
        val roomsById = HashMap<String, id.xiaosystems.kostmanage.data.local.entity.RoomEntity>()
        val roomCodes = HashSet<String>()
        for (room in tables.rooms) {
            if (roomsById.put(room.id, room) != null) {
                throw BackupInvalidException("ID kamar duplikat dalam cadangan.")
            }
            if (room.code.isEmpty() || room.code != room.code.trim().uppercase()) {
                throw BackupInvalidException("Kode kamar tidak valid: '${room.code}'.")
            }
            if (!roomCodes.add(room.code)) {
                throw BackupInvalidException("Kode kamar duplikat: ${room.code}.")
            }
            if (room.genderPolicy !in setOf("MIXED", "FEMALE_ONLY", "MALE_ONLY")) {
                throw BackupInvalidException("Kategori kamar tidak valid pada ${room.code}.")
            }
        }

        // Tenants
        val tenantsById = HashMap<String, id.xiaosystems.kostmanage.data.local.entity.TenantEntity>()
        for (tenant in tables.tenants) {
            if (tenantsById.put(tenant.id, tenant) != null) {
                throw BackupInvalidException("ID penghuni duplikat dalam cadangan.")
            }
            if (tenant.name.trim().isEmpty()) {
                throw BackupInvalidException("Nama penghuni tidak boleh kosong.")
            }
        }

        // Leases
        val leasesById = HashMap<String, id.xiaosystems.kostmanage.data.local.entity.LeaseEntity>()
        val leaseRequestIds = HashSet<String>()
        val activeRoomIds = HashSet<String>()
        val leasesByRoom = HashMap<String, MutableList<id.xiaosystems.kostmanage.data.local.entity.LeaseEntity>>()

        for (lease in tables.leases) {
            if (leasesById.put(lease.id, lease) != null) {
                throw BackupInvalidException("ID sewa duplikat dalam cadangan.")
            }
            if (!leaseRequestIds.add(lease.requestId)) {
                throw BackupInvalidException("request_id sewa duplikat dalam cadangan.")
            }
            val room = roomsById[lease.roomId]
                ?: throw BackupInvalidException("Sewa merujuk kamar yang tidak ada.")
            if (tenantsById[lease.primaryTenantId] == null) {
                throw BackupInvalidException("Sewa merujuk penanggung jawab yang tidak ada.")
            }
            val start = LocalDate.parse(lease.startDate)
            if (start.dayOfMonth != lease.anchorDay) {
                throw BackupInvalidException("anchor_day tidak sesuai dengan tanggal mulai sewa.")
            }
            if (lease.status in setOf("ACTIVE", "BOOKED")) {
                if (lease.endDate != null) {
                    throw BackupInvalidException("Sewa ACTIVE/BOOKED tidak boleh memiliki end_date.")
                }
                if (!activeRoomIds.add(lease.roomId)) {
                    throw BackupInvalidException("Terdapat lebih dari satu sewa aktif/booking pada kamar ${room.code}.")
                }
                if (room.archived != 0 || room.condition != "READY") {
                    throw BackupInvalidException("Sewa aktif/booking berada pada kamar arsip/perawatan (${room.code}).")
                }
            } else if (lease.status == "CANCELLED") {
                if (lease.endDate != null) {
                    throw BackupInvalidException("Booking CANCELLED tidak boleh memiliki end_date.")
                }
            } else {
                val endStr = lease.endDate
                    ?: throw BackupInvalidException("Sewa ENDED wajib memiliki end_date.")
                if (endStr < lease.startDate) {
                    throw BackupInvalidException("end_date sewa tidak boleh sebelum start_date.")
                }
            }
            if (lease.status != "CANCELLED") {
                leasesByRoom.getOrPut(lease.roomId) { mutableListOf() }.add(lease)
            }
        }

        // Non-overlapping historical intervals [start_date, end_date) per room
        for ((_, roomLeases) in leasesByRoom) {
            for (i in roomLeases.indices) {
                val a = roomLeases[i]
                val aEnd = a.endDate ?: "9999-12-31"
                for (j in (i + 1) until roomLeases.size) {
                    val b = roomLeases[j]
                    val bEnd = b.endDate ?: "9999-12-31"
                    if (a.startDate < bEnd && b.startDate < aEnd) {
                        throw BackupInvalidException("Interval sewa historis bertabrakan pada kamar ${roomsById[a.roomId]?.code}.")
                    }
                }
            }
        }

        // Lease members
        val memberKeys = HashSet<Pair<String, String>>()
        val membersByLease = HashMap<String, MutableList<String>>()
        val activeTenants = HashSet<String>()
        for (m in tables.leaseMembers) {
            val lease = leasesById[m.leaseId]
                ?: throw BackupInvalidException("Anggota sewa merujuk sewa yang tidak ada.")
            val tenant = tenantsById[m.tenantId]
                ?: throw BackupInvalidException("Anggota sewa merujuk penghuni yang tidak ada.")
            if (!memberKeys.add(m.leaseId to m.tenantId)) {
                throw BackupInvalidException("Anggota sewa duplikat.")
            }
            membersByLease.getOrPut(m.leaseId) { mutableListOf() }.add(m.tenantId)
            if (lease.status in setOf("ACTIVE", "BOOKED")) {
                if (tenant.archived != 0) {
                    throw BackupInvalidException("Penghuni arsip tergabung di sewa aktif atau booking.")
                }
                if (!activeTenants.add(m.tenantId)) {
                    throw BackupInvalidException("Penghuni ${tenant.name} tergabung di lebih dari satu sewa aktif/booking.")
                }
            }
        }

        for (lease in tables.leases) {
            val ownMembers = membersByLease[lease.id].orEmpty()
            if (lease.primaryTenantId !in ownMembers) {
                throw BackupInvalidException("Penanggung jawab tidak termasuk anggota sewa.")
            }
            val room = roomsById[lease.roomId]!!
            if (ownMembers.size > room.capacity) {
                throw BackupInvalidException("Jumlah anggota sewa melebihi kapasitas kamar ${room.code}.")
            }
        }

        // Invoices
        val invoicesById = HashMap<String, id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity>()
        val invoiceUniquePeriod = HashSet<Pair<String, String>>()
        for (inv in tables.invoices) {
            if (invoicesById.put(inv.id, inv) != null) {
                throw BackupInvalidException("ID tagihan duplikat.")
            }
            val lease = leasesById[inv.leaseId]
                ?: throw BackupInvalidException("Tagihan merujuk sewa yang tidak ada.")
            if (!invoiceUniquePeriod.add(inv.leaseId to inv.periodStart)) {
                throw BackupInvalidException("Tagihan duplikat pada sewa dan periode yang sama.")
            }
            if (inv.dueDate != inv.periodStart || inv.periodEnd <= inv.periodStart) {
                throw BackupInvalidException("Tanggal periode/jatuh tempo tagihan tidak valid.")
            }
            val leaseStart = LocalDate.parse(lease.startDate)
            val periodStart = LocalDate.parse(inv.periodStart)
            val periodEnd = LocalDate.parse(inv.periodEnd)
            val idx = BillingCycle.periodIndexFor(leaseStart, periodStart)
                ?: throw BackupInvalidException("Periode tagihan (${inv.periodStart}) tidak cocok dengan anchor sewa.")
            if (BillingCycle.boundary(leaseStart, idx + inv.periodMonths) != periodEnd) {
                throw BackupInvalidException("Akhir periode tagihan (${inv.periodEnd}) tidak cocok dengan siklus ${inv.periodMonths} bulan.")
            }
            val effectiveBase = if (inv.baseAmount == 0L) inv.totalAmount else inv.baseAmount
            if (effectiveBase != lease.monthlyRate * inv.periodMonths.toLong()) {
                throw BackupInvalidException("Tarif dasar tagihan tidak cocok dengan tarif snapshot sewa.")
            }
            if (inv.discountAmount < 0L || inv.totalAmount != effectiveBase - inv.discountAmount) {
                throw BackupInvalidException("Nominal bersih dan potongan harga tagihan tidak konsisten.")
            }
            if (inv.lifecycle == "CANCELLED" && inv.cancelReason.trim().isEmpty()) {
                throw BackupInvalidException("Tagihan dibatalkan wajib memiliki alasan pembatalan.")
            }
            if (inv.roomCodeSnapshot.trim().isEmpty() || inv.tenantNameSnapshot.trim().isEmpty()) {
                throw BackupInvalidException("Snapshot kamar/penghuni pada tagihan tidak boleh kosong.")
            }
            val leaseEnd = lease.endDate
            if (leaseEnd != null && inv.periodStart >= leaseEnd && inv.lifecycle != "CANCELLED") {
                throw BackupInvalidException("Terdapat tagihan aktif setelah tanggal akhir sewa.")
            }
        }

        // Payments & Reversals
        val orderedPayments = topologicallyOrderPayments(tables.payments)
        val paymentsById = HashMap<String, PaymentEntity>()
        val paymentReqIds = HashSet<String>()
        val receiptNos = HashSet<String>()
        for (p in orderedPayments) {
            if (paymentsById.put(p.id, p) != null) {
                throw BackupInvalidException("ID pembayaran duplikat.")
            }
            if (!paymentReqIds.add(p.requestId)) {
                throw BackupInvalidException("request_id pembayaran duplikat.")
            }
            if (p.receiptNo.isEmpty() || !receiptNos.add(p.receiptNo)) {
                throw BackupInvalidException("Nomor kuitansi kosong atau duplikat.")
            }
            if (invoicesById[p.invoiceId] == null) {
                throw BackupInvalidException("Pembayaran merujuk tagihan yang tidak ada.")
            }
        }

        val reversalIds = HashSet<String>()
        val reversedPaymentIds = HashSet<String>()
        for (r in tables.paymentReversals) {
            if (!reversalIds.add(r.id)) {
                throw BackupInvalidException("ID pembatalan duplikat.")
            }
            if (!reversedPaymentIds.add(r.paymentId)) {
                throw BackupInvalidException("Satu pembayaran memiliki lebih dari satu pembatalan.")
            }
            val p = paymentsById[r.paymentId]
                ?: throw BackupInvalidException("Pembatalan merujuk pembayaran yang tidak ada.")
            if (r.reversalDate < p.receivedDate) {
                throw BackupInvalidException("Tanggal pembatalan lebih awal dari tanggal pembayaran diterima.")
            }
            if (r.reason.trim().isEmpty()) {
                throw BackupInvalidException("Alasan pembatalan pembayaran kosong.")
            }
        }

        // Verify replacement references point to reversed payment on the same invoice
        for (p in orderedPayments) {
            val replacedId = p.replacesPaymentId ?: continue
            val old = paymentsById[replacedId]
                ?: throw BackupInvalidException("Pembayaran pengganti merujuk pembayaran lama yang tidak ada.")
            if (old.invoiceId != p.invoiceId || old.id !in reversedPaymentIds) {
                throw BackupInvalidException("Referensi koreksi pembayaran tidak sah.")
            }
        }

        // Net paid per invoice check (gross may exceed total after reversals, net must be 0..total_amount)
        val netPaidByInvoice = HashMap<String, Long>()
        for (p in orderedPayments) {
            if (p.id !in reversedPaymentIds) {
                val cur = netPaidByInvoice[p.invoiceId] ?: 0L
                netPaidByInvoice[p.invoiceId] = RupiahMoney.safeAdd(cur, p.amount)
            }
        }
        for (inv in tables.invoices) {
            val netPaid = netPaidByInvoice[inv.id] ?: 0L
            if (netPaid < 0L || netPaid > inv.totalAmount) {
                throw BackupInvalidException("Total pembayaran bersih melebihi nominal tagihan.")
            }
            if (inv.lifecycle == "CANCELLED" && netPaid != 0L) {
                throw BackupInvalidException("Tagihan yang dibatalkan memiliki pembayaran aktif.")
            }
        }

        // Cash outflows
        val outflowIds = HashSet<String>()
        val outflowReqIds = HashSet<String>()
        for (out in tables.cashOutflows) {
            if (!outflowIds.add(out.id)) {
                throw BackupInvalidException("ID saldo keluar duplikat.")
            }
            if (!outflowReqIds.add(out.requestId)) {
                throw BackupInvalidException("request_id saldo keluar duplikat.")
            }
            if (out.amount !in 1L..RupiahMoney.MAX_RUPIAH) {
                throw BackupInvalidException("Nominal saldo keluar tidak valid.")
            }
        }

        // Audit events
        val auditIds = HashSet<String>()
        for (ev in tables.auditEvents) {
            if (!auditIds.add(ev.id)) {
                throw BackupInvalidException("ID audit event duplikat.")
            }
            if (ev.eventType.trim().isEmpty()) {
                throw BackupInvalidException("Tipe audit event kosong.")
            }
        }

        return orderedPayments
    }
}
