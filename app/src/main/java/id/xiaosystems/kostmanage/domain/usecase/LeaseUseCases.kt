package id.xiaosystems.kostmanage.domain.usecase

import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseMemberEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentReversalEntity
import id.xiaosystems.kostmanage.domain.CheckoutBlockedException
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.IdempotencyConflictException
import id.xiaosystems.kostmanage.domain.NotFoundException
import id.xiaosystems.kostmanage.domain.ValidationException
import id.xiaosystems.kostmanage.domain.model.CheckoutPreview
import id.xiaosystems.kostmanage.domain.model.CheckoutType
import id.xiaosystems.kostmanage.domain.model.CreateBookingResult
import id.xiaosystems.kostmanage.domain.model.DiscountType
import id.xiaosystems.kostmanage.domain.model.PackagePricingCalculator
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class CreateLeaseUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        requestId: String,
        roomId: String,
        primaryTenantId: String,
        memberTenantIds: List<String>,
        startDate: LocalDate,
        monthlyRate: Long,
        rawNotes: String,
        plannedMonths: Int = 0,
        initialPackageMonths: Int = 1,
        discountAmount: Long = 0L,
        rawDiscountNote: String = ""
    ): LeaseEntity {
        val distinctMembers = memberTenantIds.distinct()
        if (distinctMembers.isEmpty()) {
            throw ValidationException("Pilih minimal satu penghuni.")
        }
        if (primaryTenantId !in distinctMembers) {
            throw ValidationException("Penanggung jawab wajib termasuk dalam anggota penghuni kamar.")
        }
        if (!RupiahMoney.isValidAmount(monthlyRate)) {
            throw ValidationException("Tarif bulanan harus antara Rp1 dan Rp9.000.000.000.000.")
        }
        if (plannedMonths !in 0..120) {
            throw ValidationException("Rencana masa kost harus antara 0 (terbuka) hingga 120 bulan.")
        }
        if (initialPackageMonths !in 1..24) {
            throw ValidationException("Tagihan awal harus antara 1 sampai 24 bulan.")
        }
        val notes = rawNotes.trim()
        if (notes.length > 1000) {
            throw ValidationException("Catatan sewa maksimal 1.000 karakter.")
        }
        val discountNote = rawDiscountNote.trim()
        if (discountNote.length > 200) {
            throw ValidationException("Catatan potongan harga maksimal 200 karakter.")
        }
        val pricing = PackagePricingCalculator.compute(
            monthlyRate = monthlyRate,
            months = initialPackageMonths,
            discountType = if (discountAmount > 0L) DiscountType.AMOUNT else DiscountType.NONE,
            discountValue = discountAmount
        )

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val zoneId = ZoneId.of(meta.timezone)
                val today = clock.today(zoneId)

                val leaseDao = db.leaseDao()
                val existingByReq = leaseDao.getByRequestId(requestId)
                if (existingByReq != null) {
                    val existingMembers = leaseDao.getMemberIdsForLease(existingByReq.id).sorted()
                    val payloadMatches = existingByReq.roomId == roomId &&
                        existingByReq.primaryTenantId == primaryTenantId &&
                        existingByReq.startDate == startDate.toString() &&
                        existingByReq.monthlyRate == monthlyRate &&
                        existingByReq.notes == notes &&
                        existingMembers == distinctMembers.sorted()
                    if (!payloadMatches) {
                        throw IdempotencyConflictException("Permintaan sewa dengan ID yang sama memiliki data berbeda.")
                    }
                    return@withTransaction existingByReq
                }

                if (startDate.isAfter(today)) {
                    throw ValidationException("Tanggal mulai sewa aktif tidak boleh di masa depan. Gunakan mode Booking DP jika masuk nanti.")
                }

                val room = db.roomDao().getById(roomId)
                    ?: throw NotFoundException("Kamar tidak ditemukan.")
                if (room.archived != 0) {
                    throw ConflictException("Kamar ${room.code} sudah diarsipkan.")
                }
                if (room.condition != RoomCondition.READY.code) {
                    throw ConflictException("Kamar ${room.code} sedang dalam perawatan.")
                }
                if (leaseDao.getActiveOrBookedLeaseForRoom(roomId) != null) {
                    throw ConflictException("Kamar ${room.code} masih memiliki sewa aktif atau booking DP.")
                }
                if (distinctMembers.size > room.capacity) {
                    throw ValidationException("Jumlah anggota (${distinctMembers.size}) melebihi kapasitas kamar (${room.capacity}).")
                }

                val startIso = startDate.toString()
                val historicalLeases = leaseDao.getLeasesForRoom(roomId).filter { it.status != "CANCELLED" }
                for (other in historicalLeases) {
                    val otherEnd = other.endDate ?: "9999-12-31"
                    if (startIso < otherEnd) {
                        throw ConflictException("Tanggal mulai bertabrakan dengan riwayat sewa kamar ${room.code} (${other.startDate} s.d. ${other.endDate ?: "aktif"}).")
                    }
                }

                var primaryTenantName = ""
                for (tenantId in distinctMembers) {
                    val tenant = db.tenantDao().getById(tenantId)
                        ?: throw NotFoundException("Penghuni tidak ditemukan.")
                    if (tenant.archived != 0) {
                        throw ConflictException("Penghuni ${tenant.name} sudah diarsipkan.")
                    }
                    if (leaseDao.getActiveLeaseIdForTenant(tenantId) != null) {
                        throw ConflictException("Penghuni ${tenant.name} sudah terdaftar di sewa aktif atau booking lain.")
                    }
                    if (tenant.id == primaryTenantId) {
                        primaryTenantName = tenant.name
                    }
                }

                val plannedEndDate = if (plannedMonths > 0) {
                    BillingCycle.boundary(startDate, plannedMonths).toString()
                } else {
                    null
                }

                val lease = LeaseEntity(
                    id = UUID.randomUUID().toString(),
                    requestId = requestId,
                    roomId = roomId,
                    primaryTenantId = primaryTenantId,
                    startDate = startIso,
                    endDate = null,
                    anchorDay = startDate.dayOfMonth,
                    monthlyRate = monthlyRate,
                    status = "ACTIVE",
                    notes = notes,
                    plannedMonths = plannedMonths,
                    plannedEndDate = plannedEndDate,
                    bookingDpAmount = 0L,
                    bookingDate = null
                )
                leaseDao.insertLease(lease)
                leaseDao.insertMembers(
                    distinctMembers.map { LeaseMemberEntity(leaseId = lease.id, tenantId = it) }
                )

                val firstStart = BillingCycle.boundary(startDate, 0)
                val firstEnd = BillingCycle.boundary(startDate, pricing.months)
                val firstInvoice = InvoiceEntity(
                    id = UUID.randomUUID().toString(),
                    leaseId = lease.id,
                    periodStart = firstStart.toString(),
                    periodEnd = firstEnd.toString(),
                    dueDate = firstStart.toString(),
                    totalAmount = pricing.totalAmount,
                    lifecycle = "ISSUED",
                    cancelReason = "",
                    roomCodeSnapshot = room.code,
                    tenantNameSnapshot = primaryTenantName,
                    periodMonths = pricing.months,
                    baseAmount = pricing.baseAmount,
                    discountAmount = pricing.discountAmount,
                    discountNote = discountNote
                )
                db.invoiceDao().insert(firstInvoice)

                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "LEASE_CREATED",
                        entityId = lease.id,
                        occurredAt = clock.now().toString(),
                        summary = "Sewa aktif dimulai untuk kamar ${room.code} ($primaryTenantName) mulai $startIso" +
                            if (pricing.months > 1) " • paket ${pricing.months} bulan" else ""
                    )
                )

                lease
            }
        }
    }
}

class CreateBookingUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        requestId: String,
        roomId: String,
        primaryTenantId: String,
        memberTenantIds: List<String>,
        plannedStartDate: LocalDate,
        monthlyRate: Long,
        rawNotes: String,
        plannedMonths: Int = 0,
        initialPackageMonths: Int = 1,
        discountAmount: Long = 0L,
        rawDiscountNote: String = "",
        dpAmount: Long = 0L,
        dpMethod: PaymentMethod = PaymentMethod.CASH,
        dpReceivedDate: LocalDate? = null,
        rawDpReference: String = ""
    ): CreateBookingResult {
        val distinctMembers = memberTenantIds.distinct()
        if (distinctMembers.isEmpty()) throw ValidationException("Pilih minimal satu penghuni.")
        if (primaryTenantId !in distinctMembers) {
            throw ValidationException("Penanggung jawab wajib termasuk dalam anggota penghuni.")
        }
        if (!RupiahMoney.isValidAmount(monthlyRate)) {
            throw ValidationException("Tarif bulanan harus antara Rp1 dan Rp9.000.000.000.000.")
        }
        if (plannedMonths !in 0..120) {
            throw ValidationException("Rencana masa kost harus 0 sampai 120 bulan.")
        }
        if (initialPackageMonths !in 1..24) {
            throw ValidationException("Durasi tagihan awal harus 1 sampai 24 bulan.")
        }
        val notes = rawNotes.trim()
        if (notes.length > 1000) throw ValidationException("Catatan booking maksimal 1.000 karakter.")
        val discountNote = rawDiscountNote.trim()
        if (discountNote.length > 200) throw ValidationException("Catatan potongan maksimal 200 karakter.")
        val dpReference = rawDpReference.trim()
        if (dpReference.length > 100) throw ValidationException("Referensi DP maksimal 100 karakter.")

        val pricing = PackagePricingCalculator.compute(
            monthlyRate = monthlyRate,
            months = initialPackageMonths,
            discountType = if (discountAmount > 0L) DiscountType.AMOUNT else DiscountType.NONE,
            discountValue = discountAmount
        )
        if (dpAmount < 0L || dpAmount > pricing.totalAmount) {
            throw ValidationException("Nominal DP harus antara Rp0 dan ${RupiahMoney.formatRupiah(pricing.totalAmount)}.")
        }

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val today = clock.today(ZoneId.of(meta.timezone))
                val actualDpDate = dpReceivedDate ?: today
                if (dpAmount > 0L && actualDpDate.isAfter(today)) {
                    throw ValidationException("Tanggal terima DP tidak boleh di masa depan.")
                }

                val leaseDao = db.leaseDao()
                if (leaseDao.getByRequestId(requestId) != null) {
                    throw IdempotencyConflictException("Permintaan booking dengan ID ini sudah diproses.")
                }

                val room = db.roomDao().getById(roomId) ?: throw NotFoundException("Kamar tidak ditemukan.")
                if (room.archived != 0) throw ConflictException("Kamar ${room.code} sudah diarsipkan.")
                if (room.condition != RoomCondition.READY.code) {
                    throw ConflictException("Kamar ${room.code} sedang dalam perawatan.")
                }
                if (leaseDao.getActiveOrBookedLeaseForRoom(roomId) != null) {
                    throw ConflictException("Kamar ${room.code} sudah terisi atau dibooking penghuni lain.")
                }
                if (distinctMembers.size > room.capacity) {
                    throw ValidationException("Jumlah anggota (${distinctMembers.size}) melebihi kapasitas kamar (${room.capacity}).")
                }

                val startIso = plannedStartDate.toString()
                val historicalLeases = leaseDao.getLeasesForRoom(roomId).filter { it.status != "CANCELLED" }
                for (other in historicalLeases) {
                    val otherEnd = other.endDate ?: "9999-12-31"
                    if (startIso < otherEnd) {
                        throw ConflictException("Tanggal rencana masuk bertabrakan dengan riwayat sewa kamar ${room.code}.")
                    }
                }

                var primaryTenantName = ""
                for (tenantId in distinctMembers) {
                    val tenant = db.tenantDao().getById(tenantId)
                        ?: throw NotFoundException("Penghuni tidak ditemukan.")
                    if (tenant.archived != 0) {
                        throw ConflictException("Penghuni ${tenant.name} sudah diarsipkan.")
                    }
                    if (leaseDao.getActiveLeaseIdForTenant(tenantId) != null) {
                        throw ConflictException("Penghuni ${tenant.name} masih memiliki sewa atau booking aktif.")
                    }
                    if (tenant.id == primaryTenantId) {
                        primaryTenantName = tenant.name
                    }
                }

                val plannedEndDate = if (plannedMonths > 0) {
                    BillingCycle.boundary(plannedStartDate, plannedMonths).toString()
                } else {
                    null
                }

                val lease = LeaseEntity(
                    id = UUID.randomUUID().toString(),
                    requestId = requestId,
                    roomId = roomId,
                    primaryTenantId = primaryTenantId,
                    startDate = startIso,
                    endDate = null,
                    anchorDay = plannedStartDate.dayOfMonth,
                    monthlyRate = monthlyRate,
                    status = "BOOKED",
                    notes = notes,
                    plannedMonths = plannedMonths,
                    plannedEndDate = plannedEndDate,
                    bookingDpAmount = dpAmount,
                    bookingDate = today.toString()
                )
                leaseDao.insertLease(lease)
                leaseDao.insertMembers(distinctMembers.map { LeaseMemberEntity(lease.id, it) })

                val firstStart = BillingCycle.boundary(plannedStartDate, 0)
                val firstEnd = BillingCycle.boundary(plannedStartDate, pricing.months)
                val firstInvoice = InvoiceEntity(
                    id = UUID.randomUUID().toString(),
                    leaseId = lease.id,
                    periodStart = firstStart.toString(),
                    periodEnd = firstEnd.toString(),
                    dueDate = firstStart.toString(),
                    totalAmount = pricing.totalAmount,
                    lifecycle = "ISSUED",
                    cancelReason = "",
                    roomCodeSnapshot = room.code,
                    tenantNameSnapshot = primaryTenantName,
                    periodMonths = pricing.months,
                    baseAmount = pricing.baseAmount,
                    discountAmount = pricing.discountAmount,
                    discountNote = discountNote
                )
                db.invoiceDao().insert(firstInvoice)

                val dpPayment = if (dpAmount > 0L) {
                    val paymentId = UUID.randomUUID().toString()
                    val nowIso = clock.now().toString()
                    val p = PaymentEntity(
                        id = paymentId,
                        requestId = UUID.randomUUID().toString(),
                        batchId = UUID.randomUUID().toString(),
                        invoiceId = firstInvoice.id,
                        amount = dpAmount,
                        receivedDate = actualDpDate.toString(),
                        recordedAt = nowIso,
                        method = dpMethod.code,
                        reference = dpReference,
                        notes = "DP Booking Kamar ${room.code}",
                        receiptNo = "KB-$paymentId",
                        replacesPaymentId = null
                    )
                    db.paymentDao().insertPayment(p)
                    p
                } else {
                    null
                }

                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "BOOKING_CREATED",
                        entityId = lease.id,
                        occurredAt = clock.now().toString(),
                        summary = "Booking kamar ${room.code} ($primaryTenantName) masuk $startIso • DP ${RupiahMoney.formatRupiah(dpAmount)}"
                    )
                )

                CreateBookingResult(lease = lease, invoice = firstInvoice, dpPayment = dpPayment)
            }
        }
    }
}

class ActivateBookingUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(leaseId: String): LeaseEntity {
        return writeGate.withBusinessWrite {
            db.withTransaction {
                val lease = db.leaseDao().getById(leaseId)
                    ?: throw NotFoundException("Data booking tidak ditemukan.")
                if (lease.status != "BOOKED") {
                    throw ConflictException("Hanya booking berstatus Menunggu Check-in yang dapat diaktifkan.")
                }
                val updated = lease.copy(status = "ACTIVE")
                db.leaseDao().updateLease(updated)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "BOOKING_ACTIVATED",
                        entityId = lease.id,
                        occurredAt = clock.now().toString(),
                        summary = "Booking kamar dikonfirmasi check-in menjadi sewa aktif"
                    )
                )
                updated
            }
        }
    }
}

class CancelBookingUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(leaseId: String, rawReason: String): LeaseEntity {
        val reason = rawReason.trim()
        if (reason.isEmpty() || reason.length > 500) {
            throw ValidationException("Alasan pembatalan booking wajib diisi (maksimal 500 karakter).")
        }
        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val today = clock.today(ZoneId.of(meta.timezone))
                val lease = db.leaseDao().getById(leaseId)
                    ?: throw NotFoundException("Data booking tidak ditemukan.")
                if (lease.status != "BOOKED") {
                    throw ConflictException("Hanya booking DP yang dapat dibatalkan melalui menu ini.")
                }

                val nowIso = clock.now().toString()
                val invoices = db.invoiceDao().getInvoiceBalancesForLease(leaseId)
                for (inv in invoices) {
                    val paidPayments = db.paymentDao().getAllPaymentsSnapshot()
                        .filter { it.invoiceId == inv.id && db.paymentDao().getReversalByPaymentId(it.id) == null }
                    for (p in paidPayments) {
                        val recDate = LocalDate.parse(p.receivedDate)
                        val revDate = if (today.isBefore(recDate)) recDate else today
                        db.paymentDao().insertReversal(
                            PaymentReversalEntity(
                                id = UUID.randomUUID().toString(),
                                paymentId = p.id,
                                reversalDate = revDate.toString(),
                                recordedAt = nowIso,
                                reason = "Pembatalan booking: $reason"
                            )
                        )
                    }
                    if (inv.lifecycle == "ISSUED") {
                        db.invoiceDao().cancelInvoice(inv.id, "Pembatalan booking: $reason")
                    }
                }

                val cancelled = lease.copy(status = "CANCELLED")
                db.leaseDao().updateLease(cancelled)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "BOOKING_CANCELLED",
                        entityId = lease.id,
                        occurredAt = nowIso,
                        summary = "Booking dibatalkan: $reason"
                    )
                )
                cancelled
            }
        }
    }
}

class PreviewCheckoutUseCase(
    private val db: KostBahagiaDatabase,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        leaseId: String,
        checkoutDate: LocalDate,
        checkoutType: CheckoutType = CheckoutType.NORMAL
    ): CheckoutPreview {
        val meta = db.appMetaDao().getMeta()
            ?: throw ValidationException("Pengaturan properti belum dibuat.")
        val today = clock.today(ZoneId.of(meta.timezone))
        val lease = db.leaseDao().getById(leaseId)
            ?: throw NotFoundException("Sewa tidak ditemukan.")
        if (lease.status != "ACTIVE") {
            throw ConflictException("Sewa ini sudah berakhir.")
        }
        val startDate = LocalDate.parse(lease.startDate)
        if (checkoutType == CheckoutType.NORMAL && !checkoutDate.isAfter(startDate)) {
            throw ValidationException("Tanggal checkout harus sesudah tanggal mulai sewa (${lease.startDate}).")
        }
        if (checkoutType == CheckoutType.SUDDEN && checkoutDate.isBefore(startDate)) {
            throw ValidationException("Tanggal keluar mendadak tidak boleh sebelum tanggal mulai sewa (${lease.startDate}).")
        }
        if (checkoutDate.isAfter(today)) {
            throw ValidationException("Tanggal checkout tidak boleh di masa depan.")
        }

        val checkoutIso = checkoutDate.toString()
        val invoices = db.invoiceDao().getInvoiceBalancesForLease(leaseId)
            .filter { it.lifecycle == "ISSUED" }

        val currentOrPastOutstanding = invoices
            .filter { it.periodStart < checkoutIso }
            .fold(0L) { acc, inv -> RupiahMoney.safeAdd(acc, inv.outstanding) }

        val futureIssued = invoices.filter { it.periodStart >= checkoutIso }
        val blocking = futureIssued.filter { it.paidAmount > 0L }
        val toCancel = futureIssued.filter { it.paidAmount == 0L }
        val unpaidCurrent = invoices.filter { it.periodStart < checkoutIso && it.paidAmount == 0L }

        return CheckoutPreview(
            lease = lease,
            checkoutDate = checkoutDate,
            checkoutType = checkoutType,
            currentOrPastOutstanding = currentOrPastOutstanding,
            futureInvoicesToCancel = toCancel,
            blockingPaidFutureInvoices = blocking,
            cancellableUnpaidCurrentInvoices = unpaidCurrent
        )
    }
}

class CheckoutLeaseUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        leaseId: String,
        checkoutDate: LocalDate,
        checkoutType: CheckoutType = CheckoutType.NORMAL,
        checkoutReason: String = "",
        cancelUnpaidEmptyCurrentInvoices: Boolean = false
    ): LeaseEntity {
        val cleanReason = checkoutReason.trim()
        if (cleanReason.length > 500) {
            throw ValidationException("Keterangan keluar maksimal 500 karakter.")
        }
        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val today = clock.today(ZoneId.of(meta.timezone))
                val lease = db.leaseDao().getById(leaseId)
                    ?: throw NotFoundException("Sewa tidak ditemukan.")
                if (lease.status != "ACTIVE") {
                    throw ConflictException("Sewa ini sudah berakhir.")
                }
                val startDate = LocalDate.parse(lease.startDate)
                if (checkoutType == CheckoutType.NORMAL && !checkoutDate.isAfter(startDate)) {
                    throw ValidationException("Tanggal checkout harus sesudah tanggal mulai sewa (${lease.startDate}).")
                }
                if (checkoutType == CheckoutType.SUDDEN && checkoutDate.isBefore(startDate)) {
                    throw ValidationException("Tanggal keluar mendadak tidak boleh sebelum tanggal mulai sewa (${lease.startDate}).")
                }
                if (checkoutDate.isAfter(today)) {
                    throw ValidationException("Tanggal checkout tidak boleh di masa depan.")
                }

                val checkoutIso = checkoutDate.toString()
                val futureIssued = db.invoiceDao().getIssuedInvoicesFromDate(leaseId, checkoutIso)
                val blocking = futureIssued.filter { it.paidAmount > 0L }
                if (blocking.isNotEmpty()) {
                    throw CheckoutBlockedException(
                        message = "Terdapat ${blocking.size} tagihan periode mendatang yang sudah memiliki pembayaran. Batalkan catatan pembayaran yang keliru terlebih dahulu sebelum checkout.",
                        blockingInvoices = blocking.map { it.id }
                    )
                }

                val prefixLabel = if (checkoutType == CheckoutType.SUDDEN) {
                    "Penghuni keluar mendadak / tanpa kabar per $checkoutIso"
                } else {
                    "Sewa berakhir per $checkoutIso"
                }
                val cancelReason = if (cleanReason.isNotBlank()) "$prefixLabel ($cleanReason)" else prefixLabel
                for (inv in futureIssued) {
                    db.invoiceDao().cancelInvoice(inv.id, cancelReason)
                }

                var extraCancelledCount = 0
                if (checkoutType == CheckoutType.SUDDEN && cancelUnpaidEmptyCurrentInvoices) {
                    val pastOrCurrentUnpaid = db.invoiceDao().getInvoiceBalancesForLease(leaseId)
                        .filter { it.lifecycle == "ISSUED" && it.periodStart < checkoutIso && it.paidAmount == 0L }
                    for (inv in pastOrCurrentUnpaid) {
                        db.invoiceDao().cancelInvoice(inv.id, cancelReason)
                        extraCancelledCount++
                    }
                }

                val finalReason = if (cleanReason.isNotBlank()) {
                    cleanReason
                } else if (checkoutType == CheckoutType.SUDDEN) {
                    "Keluar mendadak / tanpa kabar"
                } else {
                    ""
                }

                val endedLease = lease.copy(
                    endDate = checkoutIso,
                    status = "ENDED",
                    checkoutType = checkoutType.code,
                    checkoutReason = finalReason
                )
                db.leaseDao().updateLease(endedLease)

                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "LEASE_ENDED",
                        entityId = lease.id,
                        occurredAt = clock.now().toString(),
                        summary = "${checkoutType.label} pada $checkoutIso; ${futureIssued.size + extraCancelledCount} tagihan belum terbayar dibatalkan"
                    )
                )

                endedLease
            }
        }
    }
}
