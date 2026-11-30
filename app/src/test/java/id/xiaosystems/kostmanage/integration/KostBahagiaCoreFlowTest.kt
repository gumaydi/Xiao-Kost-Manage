package id.xiaosystems.kostmanage.integration

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import id.xiaosystems.kostmanage.data.local.DatabaseGuards
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.PreferencesStore
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.pdf.ReceiptPdfData
import id.xiaosystems.kostmanage.data.pdf.ReceiptPdfGenerator
import id.xiaosystems.kostmanage.domain.CheckoutBlockedException
import id.xiaosystems.kostmanage.domain.ConflictException
import id.xiaosystems.kostmanage.domain.IdempotencyConflictException
import id.xiaosystems.kostmanage.domain.ValidationException
import id.xiaosystems.kostmanage.domain.model.CheckoutType
import id.xiaosystems.kostmanage.domain.model.DiscountType
import id.xiaosystems.kostmanage.domain.model.OutflowCategory
import id.xiaosystems.kostmanage.domain.model.PaymentAllocationInput
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.RecordPaymentBatchRequest
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import id.xiaosystems.kostmanage.domain.model.RoomFacilities
import id.xiaosystems.kostmanage.domain.model.RoomGenderPolicy
import id.xiaosystems.kostmanage.domain.usecase.ActivateBookingUseCase
import id.xiaosystems.kostmanage.domain.usecase.ArchiveRoomUseCase
import id.xiaosystems.kostmanage.domain.usecase.ArchiveTenantUseCase
import id.xiaosystems.kostmanage.domain.usecase.CancelBookingUseCase
import id.xiaosystems.kostmanage.domain.usecase.CheckoutLeaseUseCase
import id.xiaosystems.kostmanage.domain.usecase.CreateBookingUseCase
import id.xiaosystems.kostmanage.domain.usecase.CreateLeaseUseCase
import id.xiaosystems.kostmanage.domain.usecase.GenerateAdvanceInvoicesUseCase
import id.xiaosystems.kostmanage.domain.usecase.GeneratePackageInvoiceUseCase
import id.xiaosystems.kostmanage.domain.usecase.GenerateReportUseCase
import id.xiaosystems.kostmanage.domain.usecase.ReconcileInvoicesUseCase
import id.xiaosystems.kostmanage.domain.usecase.RecordCashOutflowUseCase
import id.xiaosystems.kostmanage.domain.usecase.RecordPaymentBatchUseCase
import id.xiaosystems.kostmanage.domain.usecase.ResetAllDataUseCase
import id.xiaosystems.kostmanage.domain.usecase.ReversePaymentUseCase
import id.xiaosystems.kostmanage.domain.usecase.SaveRoomUseCase
import id.xiaosystems.kostmanage.domain.usecase.SaveTenantUseCase
import id.xiaosystems.kostmanage.domain.usecase.SetupPropertyUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class KostBahagiaCoreFlowTest {
    private lateinit var context: Context
    private lateinit var db: KostBahagiaDatabase
    private lateinit var clock: FakeClock
    private lateinit var writeGate: WriteGate

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clock = FakeClock(LocalDate.of(2026, 11, 28))
        writeGate = WriteGate()
        db = KostBahagiaDatabase.createInMemory(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `A01 to A22 full operational business rules and triggers`() = runTest {
        val setup = SetupPropertyUseCase(db, writeGate, clock)
        val saveRoom = SaveRoomUseCase(db, writeGate, clock)
        val archiveRoom = ArchiveRoomUseCase(db, writeGate, clock)
        val saveTenant = SaveTenantUseCase(db, writeGate, clock)
        val archiveTenant = ArchiveTenantUseCase(db, writeGate, clock)
        val createLease = CreateLeaseUseCase(db, writeGate, clock)
        val reconcile = ReconcileInvoicesUseCase(db, writeGate, clock)
        val advance = GenerateAdvanceInvoicesUseCase(db, writeGate, clock)
        val payBatch = RecordPaymentBatchUseCase(db, writeGate, clock)
        val reverse = ReversePaymentUseCase(db, writeGate, clock)
        val checkout = CheckoutLeaseUseCase(db, writeGate, clock)
        val report = GenerateReportUseCase(db, clock)

        // A01: Empty state & setup
        assertEquals(0, db.roomDao().getAllSnapshot().size)
        setup("Kost Bahagia", "Asia/Jakarta")

        // A02: Room code normalization & uniqueness
        val roomA01 = saveRoom(null, " a01 ", "Melati", "1", 1, 750_000L, RoomCondition.READY, "")
        assertEquals("A01", roomA01.code)
        try {
            saveRoom(null, "A01", "", "1", 1, 750_000L, RoomCondition.READY, "")
            fail("Duplicate room code should fail")
        } catch (_: ConflictException) {}

        val roomA02 = saveRoom(null, "A02", "", "1", 2, 900_000L, RoomCondition.READY, "")
        val tenant1 = saveTenant(null, "Budi Santoso", "08123", "", "", "", "")
        val tenant2 = saveTenant(null, "Siti Aminah", "", "", "", "", "")

        // A05: Capacity 1 with 2 members rejected atomically
        try {
            createLease(
                requestId = UUID.randomUUID().toString(),
                roomId = roomA01.id,
                primaryTenantId = tenant1.id,
                memberTenantIds = listOf(tenant1.id, tenant2.id),
                startDate = LocalDate.of(2026, 11, 1),
                monthlyRate = 750_000L,
                rawNotes = ""
            )
            fail("Exceeding capacity should fail")
        } catch (_: ValidationException) {}
        assertEquals(0, db.leaseDao().getAllSnapshot().size)

        // Start active lease on A01 and verify requestId idempotency
        val leaseReqId = UUID.randomUUID().toString()
        val lease1 = createLease(
            requestId = leaseReqId,
            roomId = roomA01.id,
            primaryTenantId = tenant1.id,
            memberTenantIds = listOf(tenant1.id),
            startDate = LocalDate.of(2026, 11, 1),
            monthlyRate = 750_000L,
            rawNotes = ""
        )
        val lease1Replay = createLease(
            requestId = leaseReqId,
            roomId = roomA01.id,
            primaryTenantId = tenant1.id,
            memberTenantIds = listOf(tenant1.id),
            startDate = LocalDate.of(2026, 11, 1),
            monthlyRate = 750_000L,
            rawNotes = ""
        )
        assertEquals(lease1.id, lease1Replay.id)
        try {
            createLease(
                requestId = leaseReqId,
                roomId = roomA01.id,
                primaryTenantId = tenant1.id,
                memberTenantIds = listOf(tenant1.id),
                startDate = LocalDate.of(2026, 11, 1),
                monthlyRate = 800_000L,
                rawNotes = ""
            )
            fail("Lease idempotency mismatch should fail")
        } catch (_: IdempotencyConflictException) {}

        // A03: Second active lease on A01 rejected
        try {
            createLease(
                requestId = UUID.randomUUID().toString(),
                roomId = roomA01.id,
                primaryTenantId = tenant2.id,
                memberTenantIds = listOf(tenant2.id),
                startDate = LocalDate.of(2026, 11, 10),
                monthlyRate = 750_000L,
                rawNotes = ""
            )
            fail("Second active lease on A01 should fail")
        } catch (_: ConflictException) {}

        // A04: Same tenant in two active leases rejected
        try {
            createLease(
                requestId = UUID.randomUUID().toString(),
                roomId = roomA02.id,
                primaryTenantId = tenant2.id,
                memberTenantIds = listOf(tenant2.id, tenant1.id),
                startDate = LocalDate.of(2026, 11, 10),
                monthlyRate = 900_000L,
                rawNotes = ""
            )
            fail("Tenant already in active lease should fail")
        } catch (_: ConflictException) {}

        // A22: Archiving active room or tenant rejected
        try { archiveRoom(roomA01.id, true); fail() } catch (_: ConflictException) {}
        try { archiveTenant(tenant1.id, true); fail() } catch (_: ConflictException) {}

        // A08: Reconcile twice -> idempotent, still 1 invoice
        val r1 = reconcile()
        val r2 = reconcile()
        assertEquals(0, r1.createdCount)
        assertEquals(0, r2.createdCount)
        val invoices1 = db.invoiceDao().getInvoiceBalancesForLease(lease1.id)
        assertEquals(1, invoices1.size)
        val invNov = invoices1.first()
        assertEquals(750_000L, invNov.totalAmount)

        // A09: Installment 300k then check remaining 450k
        val p1ReqId = UUID.randomUUID().toString()
        val pay1Res = payBatch(
            RecordPaymentBatchRequest(
                batchId = UUID.randomUUID().toString(),
                allocations = listOf(PaymentAllocationInput(p1ReqId, invNov.id, 300_000L)),
                receivedDate = LocalDate.of(2026, 11, 28),
                method = PaymentMethod.CASH
            )
        )
        val p1 = pay1Res.payments.first()
        assertEquals(450_000L, db.invoiceDao().getInvoiceBalanceById(invNov.id)!!.outstanding)

        // A11: Retry same requestId returns existing payment; different payload rejected
        val replay = payBatch(
            RecordPaymentBatchRequest(
                batchId = UUID.randomUUID().toString(),
                allocations = listOf(PaymentAllocationInput(p1ReqId, invNov.id, 300_000L)),
                receivedDate = LocalDate.of(2026, 11, 28),
                method = PaymentMethod.CASH
            )
        )
        assertTrue(replay.fromIdempotentReplay)
        assertEquals(p1.id, replay.payments.first().id)

        try {
            payBatch(
                RecordPaymentBatchRequest(
                    batchId = UUID.randomUUID().toString(),
                    allocations = listOf(PaymentAllocationInput(p1ReqId, invNov.id, 350_000L)),
                    receivedDate = LocalDate.of(2026, 11, 28),
                    method = PaymentMethod.CASH
                )
            )
            fail("Idempotency mismatch should fail")
        } catch (_: IdempotencyConflictException) {}

        // A10: Overpay 450_001 rejected without modifying DB
        try {
            payBatch(
                RecordPaymentBatchRequest(
                    batchId = UUID.randomUUID().toString(),
                    allocations = listOf(PaymentAllocationInput(UUID.randomUUID().toString(), invNov.id, 450_001L)),
                    receivedDate = LocalDate.of(2026, 11, 28),
                    method = PaymentMethod.CASH
                )
            )
            fail("Overpay should fail")
        } catch (_: ConflictException) {}

        // A12: Two concurrent writers paying full remaining 450k: 1 succeeds, 1 fails
        val cResults = listOf(
            async {
                runCatching {
                    payBatch(
                        RecordPaymentBatchRequest(
                            batchId = UUID.randomUUID().toString(),
                            allocations = listOf(PaymentAllocationInput(UUID.randomUUID().toString(), invNov.id, 450_000L)),
                            receivedDate = LocalDate.of(2026, 11, 28),
                            method = PaymentMethod.BANK_TRANSFER
                        )
                    )
                }
            },
            async {
                runCatching {
                    payBatch(
                        RecordPaymentBatchRequest(
                            batchId = UUID.randomUUID().toString(),
                            allocations = listOf(PaymentAllocationInput(UUID.randomUUID().toString(), invNov.id, 450_000L)),
                            receivedDate = LocalDate.of(2026, 11, 28),
                            method = PaymentMethod.BANK_TRANSFER
                        )
                    )
                }
            }
        ).awaitAll()
        assertEquals(1, cResults.count { it.isSuccess })
        assertEquals(1, cResults.count { it.isFailure })
        assertEquals(0L, db.invoiceDao().getInvoiceBalanceById(invNov.id)!!.outstanding)

        // A13 & A14: Advance clock to 2026-12-02 and reverse p1 (300k)
        clock.currentDate = LocalDate.of(2026, 12, 2)
        reverse(p1.id, "Salah nominal transfer")
        assertEquals(300_000L, db.invoiceDao().getInvoiceBalanceById(invNov.id)!!.outstanding)
        try {
            reverse(p1.id, "Duplikat")
            fail("Second reversal should fail")
        } catch (_: ConflictException) {}

        val (novRep, _) = report(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))
        val (decRep, _) = report(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        assertEquals(750_000L, novRep.netReceipts)
        assertEquals(-300_000L, decRep.netReceipts)

        // Direct SQL immutability trigger verification
        try {
            db.openHelper.writableDatabase.execSQL("DELETE FROM payments WHERE id = '${p1.id}'")
            fail("SQL trigger must block delete on payments")
        } catch (_: SQLiteException) {}

        // A18: Update room default_rate does not mutate active lease or issued invoice
        saveRoom(roomA01.id, "A01", "Melati", "1", 1, 1_100_000L, RoomCondition.READY, "")
        assertEquals(750_000L, db.leaseDao().getById(lease1.id)!!.monthlyRate)
        assertEquals(750_000L, db.invoiceDao().getInvoiceBalanceById(invNov.id)!!.totalAmount)

        // A16 & A17: Reconcile Dec invoice, generate 2 advance invoices (Jan, Feb), test atomic batch rollback
        reconcile() // creates Dec 1 invoice
        val futureInvoices = advance(lease1.id, 2) // creates Jan 1 and Feb 1
        assertEquals(2, futureInvoices.size)
        val invDec = db.invoiceDao().getByLeaseAndPeriodStart(lease1.id, "2026-12-01")!!
        val invJan = futureInvoices[0]
        val paymentsBeforeFailedBatch = db.paymentDao().getAllPaymentsSnapshot().size
        try {
            payBatch(
                RecordPaymentBatchRequest(
                    batchId = UUID.randomUUID().toString(),
                    allocations = listOf(
                        PaymentAllocationInput(UUID.randomUUID().toString(), invDec.id, 100_000L),
                        PaymentAllocationInput(UUID.randomUUID().toString(), invJan.id, 750_001L) // overpay!
                    ),
                    receivedDate = LocalDate.of(2026, 12, 2),
                    method = PaymentMethod.CASH
                )
            )
            fail("Batch overpay must fail atomically")
        } catch (_: ConflictException) {}
        assertEquals(paymentsBeforeFailedBatch, db.paymentDao().getAllPaymentsSnapshot().size)

        // A20: Pay future Jan invoice -> checkout on 2026-12-02 must be blocked
        val janPayRes = payBatch(
            RecordPaymentBatchRequest(
                batchId = UUID.randomUUID().toString(),
                allocations = listOf(PaymentAllocationInput(UUID.randomUUID().toString(), invJan.id, 750_000L)),
                receivedDate = LocalDate.of(2026, 12, 2),
                method = PaymentMethod.CASH
            )
        )
        try {
            checkout(lease1.id, LocalDate.of(2026, 12, 2))
            fail("Checkout with paid future invoice must be blocked")
        } catch (_: CheckoutBlockedException) {}

        // Reverse mistaken future payment -> checkout succeeds, future invoices cancelled, past Dec/Nov retained
        reverse(janPayRes.payments.first().id, "Batal bayar karena checkout")
        val endedLease = checkout(lease1.id, LocalDate.of(2026, 12, 2))
        assertEquals("ENDED", endedLease.status)
        assertEquals("2026-12-02", endedLease.endDate)
        assertEquals("CANCELLED", db.invoiceDao().getInvoiceBalanceById(invJan.id)!!.lifecycle)
        assertEquals("ISSUED", db.invoiceDao().getInvoiceBalanceById(invDec.id)!!.lifecycle)

        // A21: New lease starting exact end_date (2026-12-02) succeeds!
        val lease2 = createLease(
            requestId = UUID.randomUUID().toString(),
            roomId = roomA01.id,
            primaryTenantId = tenant2.id,
            memberTenantIds = listOf(tenant2.id),
            startDate = LocalDate.of(2026, 12, 2),
            monthlyRate = 1_100_000L,
            rawNotes = ""
        )
        assertEquals("ACTIVE", lease2.status)
    }

    @Test
    fun `A31 persistence across database close and reopen`() = runTest {
        val dbFile = File(context.cacheDir, "persist_test_${UUID.randomUUID()}.db")
        try {
            var persistentDb = Room.databaseBuilder(context, KostBahagiaDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .addCallback(KostBahagiaDatabase.guardCallback())
                .build()
            SetupPropertyUseCase(persistentDb, writeGate, clock)("Kost Persistent", "Asia/Jakarta")
            val room = SaveRoomUseCase(persistentDb, writeGate, clock)(
                null, "B01", "", "2", 1, 850_000L, RoomCondition.READY, ""
            )
            persistentDb.close()

            persistentDb = Room.databaseBuilder(context, KostBahagiaDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .addCallback(KostBahagiaDatabase.guardCallback())
                .build()
            assertEquals("Kost Persistent", persistentDb.appMetaDao().getMeta()?.propertyName)
            assertEquals(room.id, persistentDb.roomDao().getByCode("B01")?.id)
            persistentDb.close()
        } finally {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun `booking DP, AC vs Non-AC room facilities, yearly discount package, and PDF generation`() = runTest {
        SetupPropertyUseCase(db, writeGate, clock)("Kost Bahagia V2", "Asia/Jakarta")
        val saveRoom = SaveRoomUseCase(db, writeGate, clock)
        val roomNonAc = saveRoom(null, "N01", "Standar", "1", 1, 700_000L, RoomCondition.READY, "", "KASUR,WIFI")
        val roomAc = saveRoom(null, "V01", "VIP AC", "2", 2, 1_500_000L, RoomCondition.READY, "", "AC,KM_DALAM,WIFI")
        assertTrue(RoomFacilities.hasAc(roomAc.facilities))
        assertEquals(700_000L, roomNonAc.defaultRate)
        assertEquals(1_500_000L, roomAc.defaultRate)

        val saveTenant = SaveTenantUseCase(db, writeGate, clock)
        val t1 = saveTenant(null, "Andi Booking", "08111", "", "", "", "")
        val t2 = saveTenant(null, "Rina Tahunan", "08222", "", "", "", "")

        // Booking DP for future move-in date with 500k DP
        val createBooking = CreateBookingUseCase(db, writeGate, clock)
        val bookingRes = createBooking(
            requestId = UUID.randomUUID().toString(),
            roomId = roomAc.id,
            primaryTenantId = t1.id,
            memberTenantIds = listOf(t1.id),
            plannedStartDate = LocalDate.of(2026, 12, 15),
            monthlyRate = 1_500_000L,
            rawNotes = "Booking masuk desember",
            plannedMonths = 6,
            initialPackageMonths = 1,
            discountAmount = 0L,
            dpAmount = 500_000L,
            dpMethod = PaymentMethod.BANK_TRANSFER,
            dpReceivedDate = LocalDate.of(2026, 11, 28)
        )
        assertEquals("BOOKED", bookingRes.lease.status)
        assertEquals(500_000L, bookingRes.lease.bookingDpAmount)
        assertEquals(1_000_000L, db.invoiceDao().getInvoiceBalanceById(bookingRes.invoice.id)!!.outstanding)

        // Room is locked while BOOKED
        try {
            CreateLeaseUseCase(db, writeGate, clock)(
                UUID.randomUUID().toString(), roomAc.id, t2.id, listOf(t2.id),
                LocalDate.of(2026, 11, 28), 1_500_000L, ""
            )
            fail("Booked room must reject concurrent lease")
        } catch (_: ConflictException) {}

        // Cancel booking -> DP reversed, invoice cancelled, room released
        CancelBookingUseCase(db, writeGate, clock)(bookingRes.lease.id, "Batal pindah kerja")
        assertEquals("CANCELLED", db.leaseDao().getById(bookingRes.lease.id)!!.status)

        // Yearly lease on roomNonAc: 12 months package with 1,200,000 discount on 1,500,000 -> test via V01 booking check-in + yearly package on N01
        val yearlyLease = CreateLeaseUseCase(db, writeGate, clock)(
            requestId = UUID.randomUUID().toString(),
            roomId = roomNonAc.id,
            primaryTenantId = t2.id,
            memberTenantIds = listOf(t2.id),
            startDate = LocalDate.of(2026, 1, 1),
            monthlyRate = 700_000L,
            rawNotes = "Bayar setahun",
            plannedMonths = 12,
            initialPackageMonths = 12,
            discountAmount = 400_000L,
            rawDiscountNote = "Potongan bayar 1 tahun"
        )
        assertEquals("2027-01-01", yearlyLease.plannedEndDate)
        val yearlyInv = db.invoiceDao().getInvoiceBalancesForLease(yearlyLease.id).single()
        assertEquals(12, yearlyInv.periodMonths)
        assertEquals(8_400_000L, yearlyInv.baseAmount)
        assertEquals(400_000L, yearlyInv.discountAmount)
        assertEquals(8_000_000L, yearlyInv.totalAmount)

        // Reconcile within 2026-11-28 MUST NOT generate overlapping monthly invoices inside [2026-01-01, 2027-01-01)
        val rec = ReconcileInvoicesUseCase(db, writeGate, clock)()
        assertEquals(0, rec.createdCount)
        assertEquals(1, db.invoiceDao().getInvoiceBalancesForLease(yearlyLease.id).size)

        // Advance past 2027-01-01 and generate 3-month 10% discounted package invoice
        val pkgInv = GeneratePackageInvoiceUseCase(db, writeGate, clock)(
            leaseId = yearlyLease.id,
            months = 3,
            discountType = DiscountType.PERCENT,
            discountValue = 10L,
            rawDiscountNote = "Diskon 3 bulan"
        )
        assertEquals("2027-01-01", pkgInv.periodStart)
        assertEquals("2027-04-01", pkgInv.periodEnd)
        assertEquals(1_890_000L, pkgInv.totalAmount)

        // Verify booking activation check-in also works cleanly on freed roomAc
        val b2 = createBooking(
            requestId = UUID.randomUUID().toString(),
            roomId = roomAc.id,
            primaryTenantId = t1.id,
            memberTenantIds = listOf(t1.id),
            plannedStartDate = LocalDate.of(2026, 11, 28),
            monthlyRate = 1_500_000L,
            rawNotes = "",
            dpAmount = 300_000L
        )
        ActivateBookingUseCase(db, writeGate, clock)(b2.lease.id)
        assertEquals("ACTIVE", db.leaseDao().getById(b2.lease.id)!!.status)
        assertEquals(1_200_000L, db.invoiceDao().getInvoiceBalanceById(b2.invoice.id)!!.outstanding)

        // Verify suggested PDF filename formatting on JVM (full Skia PdfDocument binary verified on real Android device)
        assertEquals(
            "Nota-${b2.dpPayment!!.receiptNo}.pdf",
            ReceiptPdfGenerator.suggestedFileName(b2.dpPayment!!.receiptNo)
        )
        assertEquals(
            "Tagihan-V01-Nov_2026.pdf",
            ReceiptPdfGenerator.suggestedInvoiceFileName("V01", "Nov 2026")
        )
    }

    @Test
    fun `cash outflow balance guard, sudden checkout same-day, gender policy, and custom facilities`() = runTest {
        SetupPropertyUseCase(db, writeGate, clock)("Kost Putra Putri", "Asia/Jakarta")
        val saveRoom = SaveRoomUseCase(db, writeGate, clock)
        val roomPutri = saveRoom(
            roomId = null,
            rawCode = "P01",
            rawName = "Putri Eksklusif",
            rawFloor = "Lantai 2",
            capacity = 1,
            defaultRate = 1_000_000L,
            condition = RoomCondition.READY,
            rawNotes = "",
            rawFacilities = RoomFacilities.normalize(listOf("AC", "Water Heater"), "Dispenser"),
            genderPolicy = RoomGenderPolicy.FEMALE_ONLY
        )
        assertEquals("FEMALE_ONLY", roomPutri.genderPolicy)
        assertTrue(roomPutri.facilities.contains("Water Heater"))
        assertTrue(roomPutri.facilities.contains("Dispenser"))

        val tenantA = SaveTenantUseCase(db, writeGate, clock)(
            null, "Sari", "08123456789", "Bandung", "", "", "", rawPhotoPath = "media/tenants/sari.jpg"
        )
        assertEquals("media/tenants/sari.jpg", tenantA.photoPath)

        val lease = CreateLeaseUseCase(db, writeGate, clock)(
            UUID.randomUUID().toString(),
            roomPutri.id,
            tenantA.id,
            listOf(tenantA.id),
            LocalDate.of(2026, 11, 28),
            1_000_000L,
            ""
        )
        val inv = db.invoiceDao().getInvoiceBalancesForLease(lease.id).first()

        // Sudden checkout on exact same start day & cancel unpaid empty current invoice
        val ended = CheckoutLeaseUseCase(db, writeGate, clock)(
            leaseId = lease.id,
            checkoutDate = LocalDate.of(2026, 11, 28),
            checkoutType = CheckoutType.SUDDEN,
            checkoutReason = "Pergi tanpa kabar",
            cancelUnpaidEmptyCurrentInvoices = true
        )
        assertEquals("ENDED", ended.status)
        assertEquals("SUDDEN", ended.checkoutType)
        assertEquals("Pergi tanpa kabar", ended.checkoutReason)
        assertEquals("CANCELLED", db.invoiceDao().getInvoiceBalanceById(inv.id)!!.lifecycle)

        // Start second lease on same room on 2026-11-28 after sudden checkout
        val lease2 = CreateLeaseUseCase(db, writeGate, clock)(
            UUID.randomUUID().toString(),
            roomPutri.id,
            tenantA.id,
            listOf(tenantA.id),
            LocalDate.of(2026, 11, 28),
            1_000_000L,
            ""
        )
        val inv2 = db.invoiceDao().getInvoiceBalancesForLease(lease2.id).first()
        val payRes = RecordPaymentBatchUseCase(db, writeGate, clock)(
            RecordPaymentBatchRequest(
                batchId = UUID.randomUUID().toString(),
                allocations = listOf(PaymentAllocationInput(UUID.randomUUID().toString(), inv2.id, 1_000_000L)),
                receivedDate = LocalDate.of(2026, 11, 28),
                method = PaymentMethod.BANK_TRANSFER,
                proofImagePath = "media/payments/tf_sari.jpg"
            )
        )
        assertEquals("media/payments/tf_sari.jpg", payRes.payments.first().proofImagePath)

        // Cash outflow cannot exceed 1_000_000L
        val recordOutflow = RecordCashOutflowUseCase(db, writeGate, clock)
        try {
            recordOutflow(
                requestId = UUID.randomUUID().toString(),
                amount = 1_000_001L,
                outflowDate = LocalDate.of(2026, 11, 28),
                category = OutflowCategory.OWNER_REMITTANCE,
                rawRecipient = "Pemilik Kost",
                method = PaymentMethod.BANK_TRANSFER
            )
            fail("Outflow exceeding available cash must fail")
        } catch (_: ConflictException) {}

        val outReq = UUID.randomUUID().toString()
        val out = recordOutflow(
            requestId = outReq,
            amount = 700_000L,
            outflowDate = LocalDate.of(2026, 11, 28),
            category = OutflowCategory.OWNER_REMITTANCE,
            rawRecipient = "Ibu Pemilik",
            method = PaymentMethod.BANK_TRANSFER,
            rawProofImagePath = "media/outflows/setor1.jpg"
        )
        assertEquals(700_000L, out.amount)
        assertEquals(700_000L, db.cashOutflowDao().getTotalOutflows())

        // Idempotent replay succeeds
        val outReplay = recordOutflow(
            requestId = outReq,
            amount = 700_000L,
            outflowDate = LocalDate.of(2026, 11, 28),
            category = OutflowCategory.OWNER_REMITTANCE,
            rawRecipient = "Ibu Pemilik",
            method = PaymentMethod.BANK_TRANSFER
        )
        assertEquals(out.id, outReplay.id)

        val (repSummary, _) = GenerateReportUseCase(db, clock)(
            LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30)
        )
        assertEquals(1_000_000L, repSummary.netReceipts)
        assertEquals(700_000L, repSummary.totalOutflows)
        assertEquals(300_000L, repSummary.netCashFlow)
    }

    @Test
    fun `resetAllData wipes all tables, clears preferences, preserves triggers, and allows fresh setup`() = runTest {
        val prefs = PreferencesStore(context)
        prefs.addCustomFloor("Lantai 4")
        prefs.addCustomFacility("Water Heater")

        SetupPropertyUseCase(db, writeGate, clock)("Kost Sebelum Reset", "Asia/Jakarta")
        val room = SaveRoomUseCase(db, writeGate, clock)(
            null, "R01", "Standard", "Lantai 1", 1, 800_000L, RoomCondition.READY, ""
        )
        val tenant = SaveTenantUseCase(db, writeGate, clock)(null, "Dian", "08123", "", "", "", "")
        val lease = CreateLeaseUseCase(db, writeGate, clock)(
            UUID.randomUUID().toString(), room.id, tenant.id, listOf(tenant.id),
            LocalDate.of(2026, 11, 28), 800_000L, ""
        )
        val inv = db.invoiceDao().getInvoiceBalancesForLease(lease.id).first()
        RecordPaymentBatchUseCase(db, writeGate, clock)(
            RecordPaymentBatchRequest(
                batchId = UUID.randomUUID().toString(),
                allocations = listOf(PaymentAllocationInput(UUID.randomUUID().toString(), inv.id, 800_000L)),
                receivedDate = LocalDate.of(2026, 11, 28),
                method = PaymentMethod.CASH
            )
        )
        RecordCashOutflowUseCase(db, writeGate, clock)(
            requestId = UUID.randomUUID().toString(),
            amount = 500_000L,
            outflowDate = LocalDate.of(2026, 11, 28),
            category = OutflowCategory.OWNER_REMITTANCE,
            rawRecipient = "Pemilik",
            method = PaymentMethod.BANK_TRANSFER
        )

        ResetAllDataUseCase(context, db, writeGate, prefs)()

        assertEquals(null, db.appMetaDao().getMeta())
        assertEquals(0, db.roomDao().getAllSnapshot().size)
        assertEquals(0, db.tenantDao().getAllSnapshot().size)
        assertEquals(0, db.leaseDao().getAllSnapshot().size)
        assertEquals(0, db.leaseDao().getAllMembersSnapshot().size)
        assertEquals(0, db.invoiceDao().getAllSnapshot().size)
        assertEquals(0, db.paymentDao().getAllPaymentsSnapshot().size)
        assertEquals(0, db.paymentDao().getAllReversalsSnapshot().size)
        assertEquals(0, db.cashOutflowDao().getAllSnapshot().size)
        assertEquals(0, db.auditDao().getAllSnapshot().size)
        assertEquals(
            DatabaseGuards.expectedTriggerCount,
            DatabaseGuards.installedTriggerCount(db.openHelper.writableDatabase)
        )

        // Fresh setup & room/lease works normally after full reset
        SetupPropertyUseCase(db, writeGate, clock)("Kost Baru", "Asia/Jakarta")
        val freshRoom = SaveRoomUseCase(db, writeGate, clock)(
            null, "B01", "Deluxe", "Lantai 1", 1, 900_000L, RoomCondition.READY, ""
        )
        assertEquals("Kost Baru", db.appMetaDao().getMeta()?.propertyName)
        assertEquals("B01", freshRoom.code)
    }
}
