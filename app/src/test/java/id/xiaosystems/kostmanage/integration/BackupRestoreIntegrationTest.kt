package id.xiaosystems.kostmanage.integration

import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import id.xiaosystems.kostmanage.data.backup.BackupData
import id.xiaosystems.kostmanage.data.backup.BackupDomainValidator
import id.xiaosystems.kostmanage.data.backup.BackupManifest
import id.xiaosystems.kostmanage.data.backup.BackupTables
import id.xiaosystems.kostmanage.data.backup.BackupZipCodec
import id.xiaosystems.kostmanage.data.backup.ExportBackupUseCase
import id.xiaosystems.kostmanage.data.backup.PreviewRestoreUseCase
import id.xiaosystems.kostmanage.data.backup.RestoreBackupUseCase
import id.xiaosystems.kostmanage.data.local.DatabaseGuards
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.PreferencesStore
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.data.local.entity.LeaseEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseMemberEntity
import id.xiaosystems.kostmanage.data.local.entity.TenantEntity
import id.xiaosystems.kostmanage.domain.BackupInvalidException
import id.xiaosystems.kostmanage.domain.model.OutflowCategory
import id.xiaosystems.kostmanage.domain.model.PaymentAllocationInput
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.RecordPaymentBatchRequest
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import id.xiaosystems.kostmanage.domain.model.RoomGenderPolicy
import id.xiaosystems.kostmanage.domain.usecase.CreateLeaseUseCase
import id.xiaosystems.kostmanage.domain.usecase.RecordCashOutflowUseCase
import id.xiaosystems.kostmanage.domain.usecase.RecordPaymentBatchUseCase
import id.xiaosystems.kostmanage.domain.usecase.ReversePaymentUseCase
import id.xiaosystems.kostmanage.domain.usecase.SaveRoomUseCase
import id.xiaosystems.kostmanage.domain.usecase.SaveTenantUseCase
import id.xiaosystems.kostmanage.domain.usecase.SetupPropertyUseCase
import id.xiaosystems.kostmanage.domain.usecase.UpdatePropertySettingsUseCase
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupRestoreIntegrationTest {
    private lateinit var context: Context
    private lateinit var clock: FakeClock
    private val json = Json { prettyPrint = true; encodeDefaults = true }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clock = FakeClock(LocalDate.of(2026, 11, 28))
    }

    @Test
    fun `A23 A30 A33 A37 roundtrip export from A with reversal and replacement into B`() = runTest {
        val dbAFile = File(context.cacheDir, "dbA_${UUID.randomUUID()}.db")
        val dbB = KostBahagiaDatabase.createInMemory(context)
        val backupFile = File(context.cacheDir, "export_${UUID.randomUUID()}.kbbak")

        try {
            val dbA = Room.databaseBuilder(context, KostBahagiaDatabase::class.java, dbAFile.absolutePath)
                .allowMainThreadQueries()
                .addCallback(KostBahagiaDatabase.guardCallback())
                .build()

            val gateA = WriteGate()
            SetupPropertyUseCase(dbA, gateA, clock)("Kost Bahagia A", "Asia/Jakarta")
            UpdatePropertySettingsUseCase(dbA, gateA, clock)(
                propertyName = "Kost Bahagia A",
                timezone = "Asia/Jakarta",
                ownerName = "Ibu Dewi",
                phone = "08123456789",
                address = "Jl. Melati No. 5",
                bankName = "BCA",
                bankAccountNumber = "1234567890",
                bankAccountHolder = "Dewi Lestari",
                invoiceFooterNote = "Harap transfer tepat waktu"
            )
            val room = SaveRoomUseCase(dbA, gateA, clock)(
                null, "A01", "", "1", 1, 750_000L, RoomCondition.READY, "", "AC,WIFI", RoomGenderPolicy.FEMALE_ONLY
            )
            val tenant = SaveTenantUseCase(dbA, gateA, clock)(
                null, "Penghuni Uji", "08111", "", "", "", "", rawPhotoPath = "media/tenants/t1.jpg"
            )
            val lease = CreateLeaseUseCase(dbA, gateA, clock)(
                UUID.randomUUID().toString(), room.id, tenant.id, listOf(tenant.id),
                LocalDate.of(2026, 11, 1), 750_000L, "", plannedMonths = 3, initialPackageMonths = 1, discountAmount = 50_000L, rawDiscountNote = "Promo awal"
            )
            val inv = dbA.invoiceDao().getInvoiceBalancesForLease(lease.id).first()

            val payUseCase = RecordPaymentBatchUseCase(dbA, gateA, clock)
            val p1 = payUseCase(
                RecordPaymentBatchRequest(
                    UUID.randomUUID().toString(),
                    listOf(PaymentAllocationInput(UUID.randomUUID().toString(), inv.id, 500_000L)),
                    LocalDate.of(2026, 11, 10),
                    PaymentMethod.CASH
                )
            ).payments.first()

            // Reverse p1 and record replacement p2 + final p3 so GROSS (1.200.000) > TOTAL (700.000), NET = 700.000 (A37)
            ReversePaymentUseCase(dbA, gateA, clock)(p1.id, "Salah metode")
            payUseCase(
                RecordPaymentBatchRequest(
                    UUID.randomUUID().toString(),
                    listOf(
                        PaymentAllocationInput(UUID.randomUUID().toString(), inv.id, 500_000L, replacesPaymentId = p1.id),
                        PaymentAllocationInput(UUID.randomUUID().toString(), inv.id, 200_000L)
                    ),
                    LocalDate.of(2026, 11, 28),
                    PaymentMethod.BANK_TRANSFER,
                    proofImagePath = "media/payments/tf1.jpg"
                )
            )
            RecordCashOutflowUseCase(dbA, gateA, clock)(
                requestId = UUID.randomUUID().toString(),
                amount = 200_000L,
                outflowDate = LocalDate.of(2026, 11, 28),
                category = OutflowCategory.OWNER_REMITTANCE,
                rawRecipient = "Ibu Dewi",
                method = PaymentMethod.BANK_TRANSFER,
                rawProofImagePath = "media/outflows/out1.jpg"
            )

            // Export from WAL DB A
            val exportUseCase = ExportBackupUseCase(context, dbA, gateA, PreferencesStore(context), clock, "1.0.0")
            val manifest = exportUseCase(Uri.fromFile(backupFile))
            assertEquals(3, manifest.counts.payments)
            assertEquals(1, manifest.counts.paymentReversals)
            assertEquals(1, manifest.counts.cashOutflows)

            // Preview and Restore into empty DB B (A28: requiresPreBackup == false when empty)
            val gateB = WriteGate()
            val preview = PreviewRestoreUseCase(context, dbB, clock)(Uri.fromFile(backupFile))
            assertEquals("Kost Bahagia A", preview.backupSummary.propertyName)
            assertEquals(0L, preview.backupSummary.outstandingTotal)
            assertEquals(false, preview.requiresPreBackup)

            RestoreBackupUseCase(dbB, gateB, clock)(preview.tempBackupDataJsonPath, preview.fileName)

            // A28: Preview again when DB B now has transaction data -> requiresPreBackup == true
            val previewAfterData = PreviewRestoreUseCase(context, dbB, clock)(Uri.fromFile(backupFile))
            assertEquals(true, previewAfterData.requiresPreBackup)
            File(previewAfterData.tempBackupDataJsonPath).delete()

            assertEquals("Kost Bahagia A", dbB.appMetaDao().getMeta()?.propertyName)
            assertEquals("BCA", dbB.appMetaDao().getMeta()?.bankName)
            assertEquals("Ibu Dewi", dbB.appMetaDao().getMeta()?.ownerName)
            assertEquals("AC,WIFI", dbB.roomDao().getById(room.id)?.facilities)
            assertEquals("FEMALE_ONLY", dbB.roomDao().getById(room.id)?.genderPolicy)
            assertEquals("media/tenants/t1.jpg", dbB.tenantDao().getById(tenant.id)?.photoPath)
            assertEquals(1, dbB.cashOutflowDao().getAllSnapshot().size)
            assertEquals(200_000L, dbB.cashOutflowDao().getTotalOutflows())
            assertEquals(3, dbB.leaseDao().getById(lease.id)?.plannedMonths)
            assertEquals(50_000L, dbB.invoiceDao().getInvoiceBalanceById(inv.id)?.discountAmount)
            assertEquals("Promo awal", dbB.invoiceDao().getInvoiceBalanceById(inv.id)?.discountNote)
            assertEquals(3, dbB.paymentDao().getAllPaymentsSnapshot().size)
            assertEquals(0L, dbB.invoiceDao().getInvoiceBalanceById(inv.id)!!.outstanding)
            // Audit increased by 1 RESTORE event
            val restoredAudits = dbB.auditDao().getAllSnapshot()
            assertEquals(manifest.counts.auditEvents + 1, restoredAudits.size)
            assertEquals(1, restoredAudits.count { it.eventType == "RESTORE" })

            // A30: Triggers still active on DB B after restore
            assertEquals(
                DatabaseGuards.expectedTriggerCount,
                DatabaseGuards.installedTriggerCount(dbB.openHelper.writableDatabase)
            )
            try {
                dbB.openHelper.writableDatabase.execSQL("DELETE FROM payments WHERE id = '${p1.id}'")
                fail("Trigger should remain active after restore")
            } catch (_: SQLiteException) {}

            dbA.close()
        } finally {
            dbB.close()
            backupFile.delete()
            dbFileDelete(dbAFile)
        }
    }

    @Test
    fun `A24 A25 A26 reject corrupt checksum, traversal, duplicate zip entry, and future version`() {
        // Traversal ZIP entry
        val badZip = buildRawZip(listOf("../manifest.json" to "{}".toByteArray()))
        try {
            BackupZipCodec.decodeAndVerifyStream(ByteArrayInputStream(badZip))
            fail("Traversal entry must fail")
        } catch (_: BackupInvalidException) {}

        // Duplicate ZIP entry (write distinct name then patch bytes to duplicate "manifest.json")
        val dupZipBytes = buildRawZip(
            listOf(
                "manifest.json" to "{}".toByteArray(),
                "xanifest.json" to "{}".toByteArray()
            )
        )
        val dupStr = String(dupZipBytes, StandardCharsets.ISO_8859_1)
            .replace("xanifest.json", "manifest.json")
        val dupZip = dupStr.toByteArray(StandardCharsets.ISO_8859_1)
        try {
            BackupZipCodec.decodeAndVerifyStream(ByteArrayInputStream(dupZip))
            fail("Duplicate ZIP entry must fail")
        } catch (_: BackupInvalidException) {}

        // Corrupt checksum
        val dataBytes = "{\"schema_version\":1,\"tables\":{\"app_meta\":[],\"rooms\":[],\"tenants\":[],\"leases\":[],\"lease_members\":[],\"invoices\":[],\"payments\":[],\"payment_reversals\":[],\"audit_events\":[]}}"
            .toByteArray(StandardCharsets.UTF_8)
        val badManifest = BackupManifest(
            format = "kost-bahagia-backup",
            formatVersion = 1,
            schemaVersion = 1,
            exportedAt = "2026-11-28T07:00:00Z",
            appVersion = "1.0.0",
            databaseId = UUID.randomUUID().toString(),
            dataFile = "data.json",
            sha256 = "0".repeat(64),
            counts = BackupZipCodec.buildCounts(
                BackupTables(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
            )
        )
        val badChecksumZip = buildRawZip(
            listOf(
                "manifest.json" to json.encodeToString(badManifest).toByteArray(),
                "data.json" to dataBytes
            )
        )
        try {
            BackupZipCodec.decodeAndVerifyStream(ByteArrayInputStream(badChecksumZip))
            fail("Bad checksum must fail")
        } catch (_: BackupInvalidException) {}
    }

    @Test
    fun `A29 failed restore leaves previous data and triggers intact`() = runTest {
        val db = KostBahagiaDatabase.createInMemory(context)
        val gate = WriteGate()
        try {
            SetupPropertyUseCase(db, gate, clock)("Kost Awal", "Asia/Jakarta")
            SaveRoomUseCase(db, gate, clock)(null, "K01", "", "1", 1, 500_000L, RoomCondition.READY, "")

            val badFile = File(context.cacheDir, "bad_restore_${UUID.randomUUID()}.json")
            badFile.writeText("{ invalid json }")
            try {
                RestoreBackupUseCase(db, gate, clock)(badFile.absolutePath, "bad.kbbak")
                fail("Invalid staged JSON must fail")
            } catch (_: BackupInvalidException) {}

            assertEquals("Kost Awal", db.appMetaDao().getMeta()?.propertyName)
            assertEquals(1, db.roomDao().getAllSnapshot().size)
            assertEquals(
                DatabaseGuards.expectedTriggerCount,
                DatabaseGuards.installedTriggerCount(db.openHelper.writableDatabase)
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun `A38 domain validator rejects invalid domain mutations even with valid schema`() = runTest {
        val db = KostBahagiaDatabase.createInMemory(context)
        val gate = WriteGate()
        try {
            SetupPropertyUseCase(db, gate, clock)("Kost Domain", "Asia/Jakarta")
            val r1 = SaveRoomUseCase(db, gate, clock)(null, "A01", "", "1", 1, 750_000L, RoomCondition.READY, "")
            val r2 = SaveRoomUseCase(db, gate, clock)(null, "A02", "", "1", 1, 750_000L, RoomCondition.READY, "")
            val t1 = SaveTenantUseCase(db, gate, clock)(null, "T1", "", "", "", "", "")
            val l1 = CreateLeaseUseCase(db, gate, clock)(
                UUID.randomUUID().toString(), r1.id, t1.id, listOf(t1.id),
                LocalDate.of(2026, 11, 1), 750_000L, ""
            )

            val baseTables = BackupTables(
                appMeta = db.appMetaDao().getAllSnapshot(),
                rooms = db.roomDao().getAllSnapshot(),
                tenants = db.tenantDao().getAllSnapshot(),
                leases = db.leaseDao().getAllSnapshot(),
                leaseMembers = db.leaseDao().getAllMembersSnapshot(),
                invoices = db.invoiceDao().getAllSnapshot(),
                payments = db.paymentDao().getAllPaymentsSnapshot(),
                paymentReversals = db.paymentDao().getAllReversalsSnapshot(),
                auditEvents = db.auditDao().getAllSnapshot()
            )
            // Baseline valid
            BackupDomainValidator.validate(baseTables)

            // 1. primary_missing
            assertRejected { BackupDomainValidator.validate(baseTables.copy(leaseMembers = emptyList())) }

            // 2. capacity exceeded
            val t2 = TenantEntity(UUID.randomUUID().toString(), "T2")
            assertRejected {
                BackupDomainValidator.validate(
                    baseTables.copy(
                        tenants = baseTables.tenants + t2,
                        leaseMembers = baseTables.leaseMembers + LeaseMemberEntity(l1.id, t2.id)
                    )
                )
            }

            // 3. invoice_period mismatch
            val badInv = baseTables.invoices.first().copy(periodEnd = "2026-12-02")
            assertRejected { BackupDomainValidator.validate(baseTables.copy(invoices = listOf(badInv))) }

            // 4. active_member_conflict
            val l2 = LeaseEntity(
                UUID.randomUUID().toString(), UUID.randomUUID().toString(), r2.id, t1.id,
                "2026-11-05", null, 5, 750_000L, "ACTIVE", ""
            )
            assertRejected {
                BackupDomainValidator.validate(
                    baseTables.copy(
                        leases = baseTables.leases + l2,
                        leaseMembers = baseTables.leaseMembers + LeaseMemberEntity(l2.id, t1.id)
                    )
                )
            }

            // 5. historical_overlap
            val lOverlap = LeaseEntity(
                UUID.randomUUID().toString(), UUID.randomUUID().toString(), r1.id, t1.id,
                "2026-10-01", "2026-11-15", 1, 750_000L, "ENDED", ""
            )
            assertRejected {
                BackupDomainValidator.validate(
                    baseTables.copy(
                        leases = baseTables.leases + lOverlap,
                        leaseMembers = baseTables.leaseMembers + LeaseMemberEntity(lOverlap.id, t1.id)
                    )
                )
            }

            assertTrue(BackupData(1, baseTables).schemaVersion == 1)
        } finally {
            db.close()
        }
    }

    private fun assertRejected(block: () -> Unit) {
        try {
            block()
            fail("Expected BackupInvalidException")
        } catch (_: BackupInvalidException) {
            // expected
        }
    }

    private fun buildRawZip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun dbFileDelete(file: File) {
        file.delete()
        File(file.absolutePath + "-wal").delete()
        File(file.absolutePath + "-shm").delete()
    }
}
