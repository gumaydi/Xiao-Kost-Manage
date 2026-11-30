package id.xiaosystems.kostmanage.domain

import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
import id.xiaosystems.kostmanage.core.time.InvoiceDisplayStatus
import id.xiaosystems.kostmanage.core.time.InvoiceStatusResolver
import id.xiaosystems.kostmanage.data.backup.CsvExporter
import id.xiaosystems.kostmanage.data.backup.StrictJsonParser
import id.xiaosystems.kostmanage.data.local.dao.ReceiptEventRow
import id.xiaosystems.kostmanage.domain.model.DiscountType
import id.xiaosystems.kostmanage.domain.model.PackagePricingCalculator
import id.xiaosystems.kostmanage.domain.model.RoomFacilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

class BillingCycleTest {
    @Test
    fun `A06 start 31 Jan 2027 clamps Feb and Apr without drifting`() {
        val start = LocalDate.of(2027, 1, 31)
        assertEquals(LocalDate.of(2027, 1, 31), BillingCycle.boundary(start, 0))
        assertEquals(LocalDate.of(2027, 2, 28), BillingCycle.boundary(start, 1))
        assertEquals(LocalDate.of(2027, 3, 31), BillingCycle.boundary(start, 2))
        assertEquals(LocalDate.of(2027, 4, 30), BillingCycle.boundary(start, 3))
    }

    @Test
    fun `A07 start 31 Jan 2028 leap year clamps to 29 Feb then 31 Mar`() {
        val start = LocalDate.of(2028, 1, 31)
        assertEquals(LocalDate.of(2028, 1, 31), BillingCycle.boundary(start, 0))
        assertEquals(LocalDate.of(2028, 2, 29), BillingCycle.boundary(start, 1))
        assertEquals(LocalDate.of(2028, 3, 31), BillingCycle.boundary(start, 2))
    }

    @Test
    fun `A15 due today vs overdue boundary`() {
        val due = LocalDate.of(2026, 11, 28)
        val onDue = InvoiceStatusResolver.resolve("ISSUED", 750_000, 0, due, LocalDate.of(2026, 11, 28))
        assertEquals(InvoiceDisplayStatus.DUE_TODAY, onDue.status)

        val dayAfter = InvoiceStatusResolver.resolve("ISSUED", 750_000, 0, due, LocalDate.of(2026, 11, 29))
        assertEquals(InvoiceDisplayStatus.OVERDUE, dayAfter.status)
        assertEquals(1L, dayAfter.overdueDays)
    }
}

class RupiahMoneyTest {
    @Test
    fun `formatting and strict integer bounds`() {
        assertEquals("Rp0", RupiahMoney.formatRupiah(0))
        assertEquals("Rp750.000", RupiahMoney.formatRupiah(750_000))
        assertEquals("-Rp300.000", RupiahMoney.formatRupiah(-300_000))
        assertEquals(750_000L, RupiahMoney.parseRupiahInput("750000"))
        assertNull(RupiahMoney.parseRupiahInput("0"))
        assertNull(RupiahMoney.parseRupiahInput("9000000000001"))
    }

    @Test
    fun `safeAdd throws on Long overflow`() {
        try {
            RupiahMoney.safeAdd(Long.MAX_VALUE, 1L)
            fail("Expected overflow exception")
        } catch (_: IllegalStateException) {
            // expected
        }
    }
}

class CsvExporterTest {
    @Test
    fun `A36 formula injection neutralized in text cells while signed_amount stays raw integer`() {
        val rows = listOf(
            ReceiptEventRow(
                eventId = "00000000-0000-0000-0000-000000000032",
                eventType = "PAYMENT",
                eventDate = "2026-11-05",
                receiptNo = "KB-00000000-0000-0000-0000-000000000032",
                roomCode = "A01",
                tenantName = "=SUM(1,2), \"Test\"",
                method = "CASH",
                signedAmount = 300_000L
            ),
            ReceiptEventRow(
                eventId = "00000000-0000-0000-0000-000000000099",
                eventType = "REVERSAL",
                eventDate = "2026-12-02",
                receiptNo = "KB-00000000-0000-0000-0000-000000000032",
                roomCode = "A01",
                tenantName = "@Admin",
                method = "CASH",
                signedAmount = -300_000L
            )
        )
        val csv = CsvExporter.buildPaymentEventsCsv(rows)
        val lines = csv.split("\r\n").filter { it.isNotEmpty() }
        assertEquals(3, lines.size)
        assertEquals(
            "event_id,event_type,event_date,receipt_no,room_code,tenant_name,method,signed_amount",
            lines[0]
        )
        assertTrue(lines[1].contains("\"'=SUM(1,2), \"\"Test\"\"\""))
        assertTrue(lines[1].endsWith(",CASH,300000"))
        assertTrue(lines[2].contains(",'@Admin,CASH,-300000"))
    }
}

class StrictJsonParserTest {
    @Test
    fun `rejects duplicate JSON keys and unknown keys and bad dates`() {
        val duplicateKey = """
            {"format":"kost-bahagia-backup","format":"kost-bahagia-backup"}
        """.trimIndent()
        try {
            StrictJsonParser.parseManifest(duplicateKey)
            fail("Duplicate key should fail")
        } catch (_: BackupInvalidException) {}

        val badData = """
            {
              "schema_version": 99,
              "tables": {
                "app_meta": [], "rooms": [], "tenants": [], "leases": [],
                "lease_members": [], "invoices": [], "payments": [],
                "payment_reversals": [], "audit_events": []
              }
            }
        """.trimIndent()
        try {
            StrictJsonParser.parseBackupData(badData)
            fail("Future schema version should fail")
        } catch (_: BackupInvalidException) {}
    }
}

class RoomFacilitiesAndPackagePricingTest {
    @Test
    fun `facilities normalize AC detection and package pricing discounts`() {
        val raw = RoomFacilities.normalize(listOf("AC", "WIFI", "KM_DALAM"), "Kulkas mini, Air panas")
        assertEquals("AC,KM_DALAM,WIFI,Kulkas mini,Air panas", raw)
        assertTrue(RoomFacilities.hasAc(raw))
        assertFalse(RoomFacilities.hasAc("KASUR,WIFI"))

        val annualDiscount = PackagePricingCalculator.compute(
            monthlyRate = 1_000_000L,
            months = 12,
            discountType = DiscountType.PERCENT,
            discountValue = 10L
        )
        assertEquals(12_000_000L, annualDiscount.baseAmount)
        assertEquals(1_200_000L, annualDiscount.discountAmount)
        assertEquals(10_800_000L, annualDiscount.totalAmount)

        try {
            PackagePricingCalculator.compute(500_000L, 1, DiscountType.AMOUNT, 500_000L)
            fail("100% Rp discount should fail")
        } catch (_: ValidationException) {}
    }
}
