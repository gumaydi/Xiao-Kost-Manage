package id.xiaosystems.kostmanage.domain.usecase

import androidx.room.withTransaction
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.dao.ReceiptEventRow
import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseMemberEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.data.local.entity.RoomEntity
import id.xiaosystems.kostmanage.data.local.entity.TenantEntity
import id.xiaosystems.kostmanage.domain.ValidationException
import id.xiaosystems.kostmanage.domain.model.ReportSummary
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class GenerateReportUseCase(
    private val db: KostBahagiaDatabase,
    private val clock: AppClock
) {
    suspend operator fun invoke(
        startDate: LocalDate,
        endDate: LocalDate
    ): Pair<ReportSummary, List<ReceiptEventRow>> {
        if (endDate.isBefore(startDate)) {
            throw ValidationException("Tanggal akhir harus sama dengan atau setelah tanggal awal.")
        }
        val meta = db.appMetaDao().getMeta()
        val zoneId = runCatching { ZoneId.of(meta?.timezone ?: "Asia/Jakarta") }
            .getOrDefault(ZoneId.of("Asia/Jakarta"))
        val today = clock.today(zoneId)
        val todayIso = today.toString()

        val events = db.paymentDao().getReceiptEventsInRange(startDate.toString(), endDate.toString())
        var gross = 0L
        var reversals = 0L
        for (ev in events) {
            if (ev.signedAmount >= 0L) {
                gross = RupiahMoney.safeAdd(gross, ev.signedAmount)
            } else {
                reversals = RupiahMoney.safeAdd(reversals, -ev.signedAmount)
            }
        }
        val net = RupiahMoney.safeSubtract(gross, reversals)
        val outflowsInRange = db.cashOutflowDao().getInRange(startDate.toString(), endDate.toString())
        val totalOutflows = outflowsInRange.fold(0L) { acc, out -> RupiahMoney.safeAdd(acc, out.amount) }
        val netCashFlow = RupiahMoney.safeSubtract(net, totalOutflows)

        val allInvoices = db.invoiceDao().getAllSnapshot()
        // Compute outstanding from invoice balances directly
        var receivables = 0L
        var overdue = 0L
        for (inv in allInvoices) {
            if (inv.lifecycle != "ISSUED") continue
            val bal = db.invoiceDao().getInvoiceBalanceById(inv.id) ?: continue
            if (bal.outstanding > 0L) {
                if (bal.dueDate <= todayIso) {
                    receivables = RupiahMoney.safeAdd(receivables, bal.outstanding)
                }
                if (bal.dueDate < todayIso) {
                    overdue = RupiahMoney.safeAdd(overdue, bal.outstanding)
                }
            }
        }

        val summary = ReportSummary(
            startDate = startDate,
            endDate = endDate,
            grossReceipts = gross,
            totalReversals = reversals,
            netReceipts = net,
            currentReceivablesAsOfToday = receivables,
            currentOverdueAsOfToday = overdue,
            totalOutflows = totalOutflows,
            netCashFlow = netCashFlow
        )
        return summary to events
    }
}

/**
 * Fictional demonstration fixture matching database/seed_demo.sql.
 * Only accessible when BuildConfig.ENABLE_DEMO_SEED is true (demo productFlavor).
 */
class DemoSeedUseCase(
    private val db: KostBahagiaDatabase,
    private val writeGate: WriteGate
) {
    suspend operator fun invoke() {
        writeGate.withBusinessWrite {
            db.withTransaction {
                if (db.roomDao().getAllSnapshot().isNotEmpty()) return@withTransaction
                if (db.appMetaDao().getMeta() == null) {
                    db.appMetaDao().insert(
                        AppMetaEntity(
                            id = 1,
                            databaseId = "00000000-0000-0000-0000-000000000001",
                            propertyName = "Kost Contoh (Demo)",
                            timezone = "Asia/Jakarta",
                            logicalSchemaVersion = 1
                        )
                    )
                }
                db.roomDao().insertAll(
                    listOf(
                        RoomEntity("00000000-0000-0000-0000-00000000000a", "A01", "Standard", "1", 1, 750000, "READY", 0, "Data fiktif", "KASUR,LEMARI,WIFI"),
                        RoomEntity("00000000-0000-0000-0000-00000000000b", "A02", "AC Deluxe", "1", 2, 1250000, "READY", 0, "Data fiktif", "AC,KM_DALAM,WIFI,KASUR,LEMARI"),
                        RoomEntity("00000000-0000-0000-0000-00000000000c", "A03", "VIP AC", "2", 2, 1450000, "MAINTENANCE", 0, "Perawatan AC berkala", "AC,KM_DALAM,WIFI,KASUR,MEJA,PARKIR")
                    )
                )
                db.tenantDao().insert(
                    TenantEntity(
                        id = "00000000-0000-0000-0000-000000000014",
                        name = "Penghuni Contoh",
                        notes = "Fiktif, bukan penghuni sebenarnya"
                    )
                )
                db.leaseDao().insertLease(
                    LeaseEntity(
                        id = "00000000-0000-0000-0000-00000000001e",
                        requestId = "00000000-0000-0000-0000-00000000001f",
                        roomId = "00000000-0000-0000-0000-00000000000a",
                        primaryTenantId = "00000000-0000-0000-0000-000000000014",
                        startDate = "2026-11-01",
                        endDate = null,
                        anchorDay = 1,
                        monthlyRate = 750000,
                        status = "ACTIVE",
                        notes = ""
                    )
                )
                db.leaseDao().insertMembers(
                    listOf(
                        LeaseMemberEntity(
                            leaseId = "00000000-0000-0000-0000-00000000001e",
                            tenantId = "00000000-0000-0000-0000-000000000014"
                        )
                    )
                )
                db.invoiceDao().insert(
                    InvoiceEntity(
                        id = "00000000-0000-0000-0000-000000000028",
                        leaseId = "00000000-0000-0000-0000-00000000001e",
                        periodStart = "2026-11-01",
                        periodEnd = "2026-12-01",
                        dueDate = "2026-11-01",
                        totalAmount = 750000,
                        lifecycle = "ISSUED",
                        cancelReason = "",
                        roomCodeSnapshot = "A01",
                        tenantNameSnapshot = "Penghuni Contoh",
                        periodMonths = 1,
                        baseAmount = 750000,
                        discountAmount = 0,
                        discountNote = ""
                    )
                )
                db.paymentDao().insertPayment(
                    PaymentEntity(
                        id = "00000000-0000-0000-0000-000000000032",
                        requestId = "00000000-0000-0000-0000-000000000033",
                        batchId = "00000000-0000-0000-0000-000000000034",
                        invoiceId = "00000000-0000-0000-0000-000000000028",
                        amount = 300000,
                        receivedDate = "2026-11-05",
                        recordedAt = "2026-11-05T03:00:00Z",
                        method = "CASH",
                        reference = "",
                        notes = "",
                        receiptNo = "KB-00000000-0000-0000-0000-000000000032",
                        replacesPaymentId = null
                    )
                )
                db.auditDao().insertAll(
                    listOf(
                        AuditEventEntity("00000000-0000-0000-0000-00000000003c", "LEASE_CREATED", "00000000-0000-0000-0000-00000000001e", "2026-11-01T02:00:00Z", "Sewa contoh dibuat"),
                        AuditEventEntity("00000000-0000-0000-0000-00000000003d", "PAYMENT_CREATED", "00000000-0000-0000-0000-000000000032", "2026-11-05T03:00:00Z", "Pembayaran contoh dicatat")
                    )
                )
            }
        }
    }
}
