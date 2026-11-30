package id.xiaosystems.kostmanage.domain.model

import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.data.local.view.InvoiceBalanceView
import id.xiaosystems.kostmanage.domain.ValidationException
import java.time.LocalDate

enum class RoomFacilityOption(val code: String, val label: String) {
    AC("AC", "AC"),
    KM_DALAM("KM_DALAM", "KM Dalam"),
    WIFI("WIFI", "WiFi"),
    KASUR("KASUR", "Kasur"),
    LEMARI("LEMARI", "Lemari"),
    MEJA("MEJA", "Meja Belajar"),
    PARKIR("PARKIR", "Parkir Motor"),
    LISTRIK("LISTRIK", "Listrik Termasuk");

    companion object {
        fun fromCode(code: String): RoomFacilityOption? =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
    }
}

object RoomFacilities {
    fun parse(raw: String): List<String> =
        raw.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun displayLabel(token: String): String =
        RoomFacilityOption.fromCode(token)?.label ?: token.trim()

    fun hasAc(raw: String): Boolean =
        parse(raw).any { it.equals("AC", ignoreCase = true) }

    fun formatSummary(raw: String): String {
        val items = parse(raw)
        if (items.isEmpty()) return ""
        return items.joinToString(" · ") { displayLabel(it) }
    }

    fun normalize(selectedCodes: List<String>, customRaw: String): String {
        val orderedCodes = RoomFacilityOption.entries
            .map { it.code }
            .filter { code -> selectedCodes.any { it.equals(code, ignoreCase = true) } }
        val customFromSelection = selectedCodes
            .map { it.trim() }
            .filter { it.isNotEmpty() && RoomFacilityOption.fromCode(it) == null }
        val customParts = customRaw.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filter { token -> RoomFacilityOption.fromCode(token) == null }
        val combined = orderedCodes + customFromSelection + customParts
        val seen = linkedMapOf<String, String>()
        for (item in combined) {
            val key = item.lowercase()
            if (!seen.containsKey(key)) {
                seen[key] = item
            }
        }
        return seen.values.joinToString(",")
    }
}

enum class DiscountType {
    NONE,
    AMOUNT,
    PERCENT
}

data class PackagePricing(
    val months: Int,
    val baseAmount: Long,
    val discountAmount: Long,
    val totalAmount: Long
)

data class PackageBillingInput(
    val months: Int,
    val discountType: DiscountType = DiscountType.NONE,
    val discountValue: Long = 0L,
    val discountNote: String = ""
)

object PackagePricingCalculator {
    fun compute(
        monthlyRate: Long,
        months: Int,
        discountType: DiscountType,
        discountValue: Long
    ): PackagePricing {
        if (!RupiahMoney.isValidAmount(monthlyRate)) {
            throw ValidationException("Tarif bulanan tidak valid.")
        }
        if (months !in 1..24) {
            throw ValidationException("Durasi paket tagihan harus 1 sampai 24 bulan.")
        }
        val baseAmount = try {
            Math.multiplyExact(monthlyRate, months.toLong())
        } catch (_: ArithmeticException) {
            throw ValidationException("Nominal paket melebihi batas Rupiah.")
        }
        if (baseAmount > RupiahMoney.MAX_RUPIAH) {
            throw ValidationException("Total paket maksimal Rp9.000.000.000.000.")
        }
        val discountAmount = when (discountType) {
            DiscountType.NONE -> 0L
            DiscountType.AMOUNT -> {
                if (discountValue < 0L) throw ValidationException("Potongan harga tidak boleh negatif.")
                discountValue
            }
            DiscountType.PERCENT -> {
                if (discountValue < 0L || discountValue > 99L) {
                    throw ValidationException("Persentase potongan harus antara 0% sampai 99%.")
                }
                (baseAmount * discountValue) / 100L
            }
        }
        if (discountAmount >= baseAmount) {
            throw ValidationException("Potongan harga harus lebih kecil dari total tarif normal (${RupiahMoney.formatRupiah(baseAmount)}).")
        }
        val totalAmount = baseAmount - discountAmount
        if (!RupiahMoney.isValidAmount(totalAmount)) {
            throw ValidationException("Total tagihan setelah potongan harus minimal Rp1.")
        }
        return PackagePricing(
            months = months,
            baseAmount = baseAmount,
            discountAmount = discountAmount,
            totalAmount = totalAmount
        )
    }
}

data class CreateBookingResult(
    val lease: LeaseEntity,
    val invoice: InvoiceEntity,
    val dpPayment: PaymentEntity?
)

enum class RoomGenderPolicy(val code: String, val label: String) {
    MIXED("MIXED", "Campur / Umum"),
    FEMALE_ONLY("FEMALE_ONLY", "Khusus Putri"),
    MALE_ONLY("MALE_ONLY", "Khusus Putra");

    companion object {
        fun fromCode(code: String): RoomGenderPolicy =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: MIXED
    }
}

enum class CheckoutType(val code: String, val label: String) {
    NORMAL("NORMAL", "Keluar Sesuai Waktu"),
    SUDDEN("SUDDEN", "Keluar Mendadak / Tanpa Kabar");

    companion object {
        fun fromCode(code: String?): CheckoutType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

enum class OutflowCategory(val code: String, val label: String) {
    OWNER_REMITTANCE("OWNER_REMITTANCE", "Setor ke Pemilik"),
    OPERATIONAL("OPERATIONAL", "Operasional Kost"),
    MAINTENANCE("MAINTENANCE", "Perawatan Kamar"),
    OTHER("OTHER", "Pengeluaran Lain");

    companion object {
        fun fromCode(code: String): OutflowCategory =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class RoomCondition(val code: String, val label: String) {
    READY("READY", "Siap huni"),
    MAINTENANCE("MAINTENANCE", "Perawatan");

    companion object {
        fun fromCode(code: String): RoomCondition =
            entries.firstOrNull { it.code == code } ?: READY
    }
}

enum class PaymentMethod(val code: String, val label: String) {
    CASH("CASH", "Tunai"),
    BANK_TRANSFER("BANK_TRANSFER", "Transfer"),
    OTHER("OTHER", "Lainnya");

    companion object {
        fun fromCode(code: String): PaymentMethod =
            entries.firstOrNull { it.code == code } ?: CASH
    }
}

data class PaymentAllocationInput(
    val requestId: String,
    val invoiceId: String,
    val amount: Long,
    val replacesPaymentId: String? = null
)

data class RecordPaymentBatchRequest(
    val batchId: String,
    val allocations: List<PaymentAllocationInput>,
    val receivedDate: LocalDate,
    val method: PaymentMethod,
    val reference: String = "",
    val notes: String = "",
    val proofImagePath: String = ""
)

data class ReconcileResult(
    val createdCount: Int,
    val hasMore: Boolean
)

data class CheckoutPreview(
    val lease: LeaseEntity,
    val checkoutDate: LocalDate,
    val checkoutType: CheckoutType = CheckoutType.NORMAL,
    val currentOrPastOutstanding: Long,
    val futureInvoicesToCancel: List<InvoiceBalanceView>,
    val blockingPaidFutureInvoices: List<InvoiceBalanceView>,
    val cancellableUnpaidCurrentInvoices: List<InvoiceBalanceView> = emptyList()
)

data class ReportSummary(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val grossReceipts: Long,
    val totalReversals: Long,
    val netReceipts: Long,
    val currentReceivablesAsOfToday: Long,
    val currentOverdueAsOfToday: Long,
    val totalOutflows: Long = 0L,
    val netCashFlow: Long = netReceipts
)

data class SnapshotSummary(
    val propertyName: String,
    val databaseId: String,
    val exportedAt: String?,
    val roomCount: Int,
    val tenantCount: Int,
    val activeLeaseCount: Int,
    val totalLeaseCount: Int,
    val invoiceCount: Int,
    val paymentCount: Int,
    val reversalCount: Int,
    val outstandingTotal: Long,
    val netReceiptsThisMonth: Long
)

data class RestorePreview(
    val fileName: String,
    val backupSummary: SnapshotSummary,
    val currentSummary: SnapshotSummary,
    val requiresPreBackup: Boolean,
    val tempBackupDataJsonPath: String
)

data class RecordPaymentBatchResult(
    val batchId: String,
    val payments: List<PaymentEntity>,
    val fromIdempotentReplay: Boolean
)
