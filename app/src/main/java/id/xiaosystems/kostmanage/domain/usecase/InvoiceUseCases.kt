package id.xiaosystems.kostmanage.domain.usecase

import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.NotFoundException
import id.xiaosystems.kostmanage.domain.ValidationException
import id.xiaosystems.kostmanage.domain.model.DiscountType
import id.xiaosystems.kostmanage.domain.model.PackagePricingCalculator
import id.xiaosystems.kostmanage.domain.model.ReconcileResult
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class ReconcileInvoicesUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    companion object {
        const val MAX_PERIODS_PER_RUN = 120
    }

    suspend operator fun invoke(): ReconcileResult {
        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta() ?: return@withTransaction ReconcileResult(0, false)
                val today = clock.today(ZoneId.of(meta.timezone))
                val leases = db.leaseDao().getAllSnapshot()
                var createdCount = 0
                var hasMore = false

                for (lease in leases) {
                    if (lease.status !in setOf("ACTIVE", "ENDED")) continue
                    val room = db.roomDao().getById(lease.roomId) ?: continue
                    val primaryTenant = db.tenantDao().getById(lease.primaryTenantId) ?: continue
                    val startDate = LocalDate.parse(lease.startDate)
                    val endDateExclusive: LocalDate = if (lease.status == "ENDED" && lease.endDate != null) {
                        val leaseEnd = LocalDate.parse(lease.endDate)
                        val tomorrow = today.plusDays(1)
                        if (leaseEnd.isBefore(tomorrow)) leaseEnd else tomorrow
                    } else {
                        today.plusDays(1)
                    }

                    var n = 0
                    while (true) {
                        val (pStart, pEnd) = BillingCycle.period(startDate, n)
                        if (!pStart.isBefore(endDateExclusive)) {
                            break
                        }
                        val isCovered = db.invoiceDao().hasCoveringInvoice(lease.id, pStart.toString()) == 1
                        if (!isCovered) {
                            if (createdCount >= MAX_PERIODS_PER_RUN) {
                                hasMore = true
                                break
                            }
                            val invoice = InvoiceEntity(
                                id = UUID.randomUUID().toString(),
                                leaseId = lease.id,
                                periodStart = pStart.toString(),
                                periodEnd = pEnd.toString(),
                                dueDate = pStart.toString(),
                                totalAmount = lease.monthlyRate,
                                lifecycle = "ISSUED",
                                cancelReason = "",
                                roomCodeSnapshot = room.code,
                                tenantNameSnapshot = primaryTenant.name,
                                periodMonths = 1,
                                baseAmount = lease.monthlyRate,
                                discountAmount = 0L,
                                discountNote = ""
                            )
                            db.invoiceDao().insert(invoice)
                            db.auditDao().insert(
                                AuditEventEntity(
                                    id = UUID.randomUUID().toString(),
                                    eventType = "INVOICE_GENERATED",
                                    entityId = invoice.id,
                                    occurredAt = clock.now().toString(),
                                    summary = "Tagihan ${room.code} periode $pStart diterbitkan"
                                )
                            )
                            createdCount++
                        }
                        n++
                    }
                    if (hasMore) break
                }

                ReconcileResult(createdCount = createdCount, hasMore = hasMore)
            }
        }
    }
}

class GenerateAdvanceInvoicesUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(leaseId: String, periodCount: Int): List<InvoiceEntity> {
        if (periodCount !in 1..12) {
            throw ValidationException("Jumlah tagihan di muka harus antara 1 sampai 12 bulan.")
        }

        return writeGate.withBusinessWrite {
            db.withTransaction {
                val meta = db.appMetaDao().getMeta()
                    ?: throw ValidationException("Pengaturan properti belum dibuat.")
                val today = clock.today(ZoneId.of(meta.timezone))
                val lease = db.leaseDao().getById(leaseId)
                    ?: throw NotFoundException("Sewa tidak ditemukan.")
                if (lease.status != "ACTIVE") {
                    throw ConflictException("Tagihan di muka hanya dapat dibuat untuk sewa aktif.")
                }
                val room = db.roomDao().getById(lease.roomId)
                    ?: throw NotFoundException("Kamar tidak ditemukan.")
                val primaryTenant = db.tenantDao().getById(lease.primaryTenantId)
                    ?: throw NotFoundException("Penanggung jawab tidak ditemukan.")

                val startDate = LocalDate.parse(lease.startDate)
                val created = mutableListOf<InvoiceEntity>()
                var n = 0
                var safetyGuard = 0
                while (created.size < periodCount && safetyGuard < 500) {
                    safetyGuard++
                    val (pStart, pEnd) = BillingCycle.period(startDate, n)
                    if (pStart.isAfter(today)) {
                        val covered = db.invoiceDao().hasCoveringInvoice(lease.id, pStart.toString()) == 1
                        if (!covered) {
                            val invoice = InvoiceEntity(
                                id = UUID.randomUUID().toString(),
                                leaseId = lease.id,
                                periodStart = pStart.toString(),
                                periodEnd = pEnd.toString(),
                                dueDate = pStart.toString(),
                                totalAmount = lease.monthlyRate,
                                lifecycle = "ISSUED",
                                cancelReason = "",
                                roomCodeSnapshot = room.code,
                                tenantNameSnapshot = primaryTenant.name,
                                periodMonths = 1,
                                baseAmount = lease.monthlyRate,
                                discountAmount = 0L,
                                discountNote = ""
                            )
                            db.invoiceDao().insert(invoice)
                            created += invoice
                        }
                    }
                    n++
                }

                if (created.isNotEmpty()) {
                    db.auditDao().insert(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            eventType = "ADVANCE_INVOICES_GENERATED",
                            entityId = lease.id,
                            occurredAt = clock.now().toString(),
                            summary = "${created.size} tagihan periode mendatang dibuat untuk kamar ${room.code}"
                        )
                    )
                }

                created
            }
        }
    }
}

class GeneratePackageInvoiceUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        leaseId: String,
        months: Int,
        discountType: DiscountType = DiscountType.NONE,
        discountValue: Long = 0L,
        rawDiscountNote: String = ""
    ): InvoiceEntity {
        val discountNote = rawDiscountNote.trim()
        if (discountNote.length > 200) {
            throw ValidationException("Catatan potongan harga maksimal 200 karakter.")
        }
        return writeGate.withBusinessWrite {
            db.withTransaction {
                val lease = db.leaseDao().getById(leaseId)
                    ?: throw NotFoundException("Sewa tidak ditemukan.")
                if (lease.status !in setOf("ACTIVE", "BOOKED")) {
                    throw ConflictException("Tagihan paket hanya dapat dibuat untuk sewa aktif atau booking.")
                }
                val room = db.roomDao().getById(lease.roomId)
                    ?: throw NotFoundException("Kamar tidak ditemukan.")
                val primaryTenant = db.tenantDao().getById(lease.primaryTenantId)
                    ?: throw NotFoundException("Penanggung jawab tidak ditemukan.")

                val pricing = PackagePricingCalculator.compute(
                    monthlyRate = lease.monthlyRate,
                    months = months,
                    discountType = discountType,
                    discountValue = discountValue
                )

                val leaseStart = LocalDate.parse(lease.startDate)
                var startIdx = 0
                var safetyGuard = 0
                while (safetyGuard < 600) {
                    safetyGuard++
                    val candidateStart = BillingCycle.boundary(leaseStart, startIdx)
                    if (db.invoiceDao().hasCoveringInvoice(lease.id, candidateStart.toString()) == 0) {
                        break
                    }
                    startIdx++
                }

                val pStart = BillingCycle.boundary(leaseStart, startIdx)
                val pEnd = BillingCycle.boundary(leaseStart, startIdx + pricing.months)
                if (db.invoiceDao().hasOverlappingInvoice(lease.id, pStart.toString(), pEnd.toString()) == 1) {
                    throw ConflictException("Rentang paket $pStart s.d. $pEnd bertabrakan dengan tagihan yang sudah ada.")
                }

                val invoice = InvoiceEntity(
                    id = UUID.randomUUID().toString(),
                    leaseId = lease.id,
                    periodStart = pStart.toString(),
                    periodEnd = pEnd.toString(),
                    dueDate = pStart.toString(),
                    totalAmount = pricing.totalAmount,
                    lifecycle = "ISSUED",
                    cancelReason = "",
                    roomCodeSnapshot = room.code,
                    tenantNameSnapshot = primaryTenant.name,
                    periodMonths = pricing.months,
                    baseAmount = pricing.baseAmount,
                    discountAmount = pricing.discountAmount,
                    discountNote = discountNote
                )
                db.invoiceDao().insert(invoice)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "PACKAGE_INVOICE_GENERATED",
                        entityId = invoice.id,
                        occurredAt = clock.now().toString(),
                        summary = "Tagihan paket ${pricing.months} bulan (${room.code}) ${RupiahMoney.formatRupiah(pricing.totalAmount)} diterbitkan"
                    )
                )
                invoice
            }
        }
    }
}

class CancelInvoiceUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate,
    private val clock: AppClock
) {
    suspend operator fun invoke(invoiceId: String, rawReason: String) {
        val reason = rawReason.trim()
        if (reason.isEmpty() || reason.length > 500) {
            throw ValidationException("Alasan pembatalan tagihan wajib diisi (maksimal 500 karakter).")
        }

        writeGate.withBusinessWrite {
            db.withTransaction {
                val invoice = db.invoiceDao().getInvoiceBalanceById(invoiceId)
                    ?: throw NotFoundException("Tagihan tidak ditemukan.")
                if (invoice.lifecycle == "CANCELLED") {
                    throw ConflictException("Tagihan sudah dibatalkan sebelumnya.")
                }
                if (invoice.paidAmount != 0L) {
                    throw ConflictException("Tagihan yang sudah memiliki pembayaran bersih tidak dapat dibatalkan.")
                }
                db.invoiceDao().cancelInvoice(invoiceId, reason)
                db.auditDao().insert(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "INVOICE_CANCELLED",
                        entityId = invoiceId,
                        occurredAt = clock.now().toString(),
                        summary = "Tagihan ${invoice.roomCodeSnapshot} periode ${invoice.periodStart} dibatalkan: $reason"
                    )
                )
            }
        }
    }
}
