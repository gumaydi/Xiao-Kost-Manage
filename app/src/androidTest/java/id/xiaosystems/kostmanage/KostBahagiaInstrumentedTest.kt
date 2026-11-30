package id.xiaosystems.kostmanage

import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import id.xiaosystems.kostmanage.app.AppContainer
import id.xiaosystems.kostmanage.app.KostBahagiaRoot
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.core.ui.theme.KostBahagiaTheme
import id.xiaosystems.kostmanage.data.backup.ExportBackupUseCase
import id.xiaosystems.kostmanage.data.backup.PreviewRestoreUseCase
import id.xiaosystems.kostmanage.data.backup.RestoreBackupUseCase
import id.xiaosystems.kostmanage.data.pdf.InvoicePdfData
import id.xiaosystems.kostmanage.data.pdf.ReceiptPdfData
import id.xiaosystems.kostmanage.data.pdf.ReceiptPdfGenerator
import id.xiaosystems.kostmanage.data.local.DatabaseGuards
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.PreferencesStore
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.domain.model.PaymentAllocationInput
import id.xiaosystems.kostmanage.domain.model.PaymentMethod
import id.xiaosystems.kostmanage.domain.model.RecordPaymentBatchRequest
import id.xiaosystems.kostmanage.domain.model.RoomCondition
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class KostBahagiaInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        KostBahagiaDatabase::class.java
    )

    private class FixedAndroidClock(
        private val date: LocalDate = LocalDate.of(2026, 11, 28),
        private val instant: Instant = Instant.parse("2026-11-28T07:00:00Z")
    ) : AppClock {
        override fun now(): Instant = instant
        override fun today(zoneId: ZoneId): LocalDate = date
    }

    @Test
    fun freshInstallSetupAndNavigateAllTabs() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = KostBahagiaDatabase.createInMemory(context)
        var showRoot by mutableStateOf(true)
        try {
            val container = AppContainer(
                context = context,
                db = db,
                clock = FixedAndroidClock()
            )
            composeRule.setContent {
                if (showRoot) {
                    KostBahagiaTheme {
                        KostBahagiaRoot(container = container)
                    }
                }
            }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("by Xiao Systems").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("by Xiao Systems").assertIsDisplayed()

            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Selamat datang").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Selamat datang").assertIsDisplayed()
            composeRule.onNodeWithText("Nama properti kost").performTextInput("Kost Mawar")
            composeRule.onNodeWithText("Mulai kelola").performClick()

            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Saldo Kas Tersedia").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Saldo Kas Tersedia").assertIsDisplayed()
            composeRule.onNodeWithText("Ringkasan Okupansi Kamar").assertIsDisplayed()

            composeRule.onNodeWithTag("nav_rooms").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("＋ Tambah kamar").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("＋ Tambah kamar").assertIsDisplayed()

            composeRule.onNodeWithTag("nav_invoices").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Tunggakan terlambat").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Tunggakan terlambat").assertIsDisplayed()

            composeRule.onNodeWithTag("nav_more").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Cadangkan & Pulihkan").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Cadangkan & Pulihkan").assertIsDisplayed()

            composeRule.onNodeWithText("Tentang & Kredit").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Ahmad Ghumaydi").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("by Xiao Systems").assertIsDisplayed()
            composeRule.onNodeWithText("Universitas Bina Darma").assertIsDisplayed()
            composeRule.onNodeWithText("Ahmad Ghumaydi").assertIsDisplayed()
            composeRule.onNodeWithText("Yeni Natalia").assertIsDisplayed()
            composeRule.onNodeWithText("Dwi Margaretta Manihuruk").assertIsDisplayed()
            composeRule.onNodeWithText("Zalwanda Vadissa Arla").assertIsDisplayed()
            composeRule.onNodeWithText("Rivina Kayla Nazeva").assertIsDisplayed()
            composeRule.onNodeWithText("GitHub").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Instagram").performScrollTo().assertIsDisplayed()

            showRoot = false
            composeRule.waitForIdle()
            Thread.sleep(200)
        } finally {
            db.close()
        }
    }

    @Test
    fun realAndroidSqliteTriggersAndBackupRoundTrip() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val clock = FixedAndroidClock()
        val dbAFile = File(context.cacheDir, "android_dbA_${UUID.randomUUID()}.db")
        val dbBFile = File(context.cacheDir, "android_dbB_${UUID.randomUUID()}.db")
        val backupFile = File(context.cacheDir, "android_backup_${UUID.randomUUID()}.kbbak")

        try {
            val dbA = Room.databaseBuilder(context, KostBahagiaDatabase::class.java, dbAFile.absolutePath)
                .addCallback(KostBahagiaDatabase.guardCallback())
                .build()
            val containerA = AppContainer(context = context, db = dbA, clock = clock)

            containerA.setupProperty("Kost Bahagia HP", "Asia/Jakarta")
            val room = containerA.saveRoom(null, "A01", "Mawar", "1", 1, 750_000L, RoomCondition.READY, "")
            val tenant = containerA.saveTenant(null, "Penghuni Uji HP", "", "", "", "", "")
            val lease = containerA.createLease(
                UUID.randomUUID().toString(),
                room.id,
                tenant.id,
                listOf(tenant.id),
                LocalDate.of(2026, 11, 1),
                750_000L,
                ""
            )
            val inv = dbA.invoiceDao().getInvoiceBalancesForLease(lease.id).first()

            val p1 = containerA.recordPaymentBatch(
                RecordPaymentBatchRequest(
                    batchId = UUID.randomUUID().toString(),
                    allocations = listOf(PaymentAllocationInput(UUID.randomUUID().toString(), inv.id, 400_000L)),
                    receivedDate = LocalDate.of(2026, 11, 10),
                    method = PaymentMethod.CASH
                )
            ).payments.first()

            containerA.reversePayment(p1.id, "Koreksi uji perangkat")
            containerA.recordPaymentBatch(
                RecordPaymentBatchRequest(
                    batchId = UUID.randomUUID().toString(),
                    allocations = listOf(
                        PaymentAllocationInput(UUID.randomUUID().toString(), inv.id, 400_000L, replacesPaymentId = p1.id),
                        PaymentAllocationInput(UUID.randomUUID().toString(), inv.id, 350_000L)
                    ),
                    receivedDate = LocalDate.of(2026, 11, 28),
                    method = PaymentMethod.BANK_TRANSFER
                )
            )

            // Verify immutability trigger on real Android SQLite
            try {
                dbA.openHelper.writableDatabase.execSQL("DELETE FROM payments WHERE id = '${p1.id}'")
                fail("Android SQLite trigger must reject payment delete")
            } catch (_: SQLiteException) {}

            val manifest = ExportBackupUseCase(
                context, dbA, WriteGate(), PreferencesStore(context), clock, "1.0.0"
            )(Uri.fromFile(backupFile))
            assertEquals(3, manifest.counts.payments)
            dbA.close()

            // Restore into fresh DB B
            var dbB = Room.databaseBuilder(context, KostBahagiaDatabase::class.java, dbBFile.absolutePath)
                .addCallback(KostBahagiaDatabase.guardCallback())
                .build()
            val preview = PreviewRestoreUseCase(context, dbB, clock)(Uri.fromFile(backupFile))
            assertEquals("Kost Bahagia HP", preview.backupSummary.propertyName)
            assertEquals(0L, preview.backupSummary.outstandingTotal)

            RestoreBackupUseCase(dbB, WriteGate(), clock)(preview.tempBackupDataJsonPath, preview.fileName)
            assertEquals(
                DatabaseGuards.expectedTriggerCount,
                DatabaseGuards.installedTriggerCount(dbB.openHelper.writableDatabase)
            )
            dbB.close()

            // Reopen DB B to verify real file persistence
            dbB = Room.databaseBuilder(context, KostBahagiaDatabase::class.java, dbBFile.absolutePath)
                .addCallback(KostBahagiaDatabase.guardCallback())
                .build()
            assertEquals("Kost Bahagia HP", dbB.appMetaDao().getMeta()?.propertyName)
            assertEquals(3, dbB.paymentDao().getAllPaymentsSnapshot().size)
            assertEquals(0L, dbB.invoiceDao().getInvoiceBalanceById(inv.id)!!.outstanding)

            // Verify ResetAllDataUseCase clears all tables, preserves triggers, and supports fresh setup
            val containerB = AppContainer(context = context, db = dbB, clock = clock)
            containerB.resetAllData()
            assertEquals(null, dbB.appMetaDao().getMeta())
            assertEquals(0, dbB.roomDao().getAllSnapshot().size)
            assertEquals(0, dbB.paymentDao().getAllPaymentsSnapshot().size)
            assertEquals(
                DatabaseGuards.expectedTriggerCount,
                DatabaseGuards.installedTriggerCount(dbB.openHelper.writableDatabase)
            )
            containerB.setupProperty("Kost Baru Setelah Reset", "Asia/Jakarta")
            assertEquals("Kost Baru Setelah Reset", dbB.appMetaDao().getMeta()?.propertyName)
            dbB.close()
        } finally {
            backupFile.delete()
            deleteDbFiles(dbAFile)
            deleteDbFiles(dbBFile)
        }
    }

    @Test
    fun realAndroidMigrationSchemaV1ToV2Validation() {
        val dbName = "android_mig_${System.nanoTime()}.db"
        val context: Context = ApplicationProvider.getApplicationContext()
        try {
            val v1 = migrationHelper.createDatabase(dbName, 1)
            v1.execSQL(
                "INSERT INTO app_meta (id, database_id, property_name, timezone, logical_schema_version) " +
                    "VALUES (1, '00000000-0000-0000-0000-000000000001', 'Kost Android 12', 'Asia/Jakarta', 1)"
            )
            v1.execSQL(
                "INSERT INTO rooms (id, code, name, floor, capacity, default_rate, condition, archived, notes) " +
                    "VALUES ('00000000-0000-0000-0000-00000000000a', 'M01', 'Standar', '1', 1, 700000, 'READY', 0, '')"
            )
            v1.close()

            val validated = migrationHelper.runMigrationsAndValidate(
                dbName,
                3,
                true,
                KostBahagiaDatabase.MIGRATION_1_2,
                KostBahagiaDatabase.MIGRATION_2_3
            )
            validated.query("SELECT property_name, bank_name FROM app_meta WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Kost Android 12", c.getString(0))
                assertEquals("", c.getString(1))
            }
            validated.query("SELECT facilities, gender_policy FROM rooms WHERE code = 'M01'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("", c.getString(0))
                assertEquals("MIXED", c.getString(1))
            }
            validated.query("SELECT COUNT(*) FROM cash_outflows").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }
            assertEquals(
                DatabaseGuards.expectedTriggerCount,
                DatabaseGuards.installedTriggerCount(validated)
            )
            validated.close()
        } finally {
            deleteDbFiles(context.getDatabasePath(dbName))
        }
    }

    @Test
    fun realAndroidPdfReceiptAndInvoiceGenerationProducesValidPdfBytes() {
        val out = ByteArrayOutputStream()
        ReceiptPdfGenerator.writePdfToStream(
            ReceiptPdfData(
                propertyName = "Kost Bahagia Uji",
                receiptNo = "KB-TEST-001",
                statusLabel = "LUNAS",
                roomCode = "V01",
                roomFacilitiesSummary = "AC · KM Dalam · WiFi",
                tenantName = "Penghuni Uji",
                periodLabel = "28 Nov – 28 Des 2026",
                periodMonths = 12,
                leaseDurationInfo = "Mulai 2026-11-28 s.d. 2027-11-28",
                baseAmount = 12_000_000L,
                discountAmount = 1_200_000L,
                discountNote = "Diskon Tahunan 10%",
                invoiceTotalAmount = 10_800_000L,
                paymentAmount = 10_800_000L,
                totalPaidAmount = 10_800_000L,
                outstandingAmount = 0L,
                methodLabel = "Transfer",
                receivedDateLabel = "28 November 2026",
                reference = "TRX-999",
                notes = "DP & Pelunasan",
                isReversed = false,
                reversalDate = null,
                reversalReason = null,
                printedDateLabel = "28 November 2026",
                propertyAddress = "Jl. Bahagia No. 1",
                propertyPhone = "081234567890",
                ownerName = "Ibu Dewi",
                bankInfoSummary = "BCA 12345678 a.n. Dewi",
                footerNote = "Terima kasih telah membayar tepat waktu."
            ),
            out
        )
        val bytes = out.toByteArray()
        assertTrue(bytes.size > 1000)
        assertTrue(String(bytes.copyOfRange(0, 5), Charsets.US_ASCII).startsWith("%PDF-"))

        val invOut = ByteArrayOutputStream()
        ReceiptPdfGenerator.writeInvoicePdfToStream(
            InvoicePdfData(
                propertyName = "Kost Bahagia Uji",
                propertyAddress = "Jl. Bahagia No. 1",
                propertyPhone = "081234567890",
                ownerName = "Ibu Dewi",
                bankInfoSummary = "BCA 12345678 a.n. Dewi",
                footerNote = "Mohon transfer sebelum jatuh tempo.",
                invoiceNo = "INV-12345678",
                statusLabel = "BELUM LUNAS",
                isCancelled = false,
                isPaid = false,
                isOverdue = false,
                roomCode = "V01",
                roomFacilitiesSummary = "AC · KM Dalam",
                tenantName = "Penghuni Uji",
                periodLabel = "1 – 31 Des 2026",
                periodMonths = 1,
                dueDateLabel = "1 Desember 2026",
                leaseDurationInfo = "Mulai 2026-12-01 (Bulanan)",
                baseAmount = 1_500_000L,
                discountAmount = 0L,
                discountNote = "",
                totalAmount = 1_500_000L,
                paidAmount = 500_000L,
                outstandingAmount = 1_000_000L,
                printedDateLabel = "28 November 2026"
            ),
            invOut
        )
        val invBytes = invOut.toByteArray()
        assertTrue(invBytes.size > 1000)
        assertTrue(String(invBytes.copyOfRange(0, 5), Charsets.US_ASCII).startsWith("%PDF-"))
    }

    private fun deleteDbFiles(dbFile: File) {
        dbFile.delete()
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()
    }
}
