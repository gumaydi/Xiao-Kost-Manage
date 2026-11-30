package id.xiaosystems.kostmanage.core.time

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object BillingCycle {
    private val idLocale = Locale("id", "ID")
    private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", idLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", idLocale)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)
    private val shortDayMonthFormatter = DateTimeFormatter.ofPattern("d MMM", idLocale)

    /**
     * Computes the nth billing boundary from the original startDate.
     * Day is clamped to target month length using the original anchor day (never drifting).
     */
    fun boundary(startDate: LocalDate, n: Int): LocalDate {
        require(n >= 0) { "n must be non-negative" }
        val totalMonths = startDate.year * 12 + (startDate.monthValue - 1) + n
        val year = totalMonths / 12
        val month = (totalMonths % 12) + 1
        val ym = YearMonth.of(year, month)
        val day = minOf(startDate.dayOfMonth, ym.lengthOfMonth())
        return LocalDate.of(year, month, day)
    }

    fun period(startDate: LocalDate, n: Int): Pair<LocalDate, LocalDate> {
        return boundary(startDate, n) to boundary(startDate, n + 1)
    }

    fun periodIndexFor(startDate: LocalDate, periodStart: LocalDate): Int? {
        val monthsDiff = (periodStart.year - startDate.year) * 12 +
            (periodStart.monthValue - startDate.monthValue)
        if (monthsDiff < 0) return null
        return if (boundary(startDate, monthsDiff) == periodStart) monthsDiff else null
    }

    fun formatDateId(date: LocalDate): String = date.format(fullDateFormatter)

    fun formatShortDateId(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatMonthYearId(yearMonth: YearMonth): String =
        yearMonth.atDay(1).format(monthYearFormatter).replaceFirstChar { it.titlecase(idLocale) }

    fun formatPeriodRangeId(start: LocalDate, endExclusive: LocalDate): String {
        val startPart = if (start.year == endExclusive.year) {
            start.format(shortDayMonthFormatter)
        } else {
            start.format(shortDateFormatter)
        }
        return "$startPart – ${endExclusive.format(shortDateFormatter)}"
    }

    fun daysOverdue(dueDate: LocalDate, today: LocalDate): Long {
        return if (today.isAfter(dueDate)) ChronoUnit.DAYS.between(dueDate, today) else 0L
    }

    fun parseStrictLocalDate(value: String): LocalDate? {
        return try {
            val parsed = LocalDate.parse(value)
            if (parsed.toString() == value) parsed else null
        } catch (_: Exception) {
            null
        }
    }
}

enum class InvoiceDisplayStatus {
    CANCELLED,
    PAID,
    OVERDUE_PARTIAL,
    OVERDUE,
    DUE_TODAY_PARTIAL,
    DUE_TODAY,
    PARTIAL,
    UNPAID
}

data class InvoiceStatusInfo(
    val status: InvoiceDisplayStatus,
    val label: String,
    val overdueDays: Long = 0L
)

object InvoiceStatusResolver {
    fun resolve(
        lifecycle: String,
        totalAmount: Long,
        paidAmount: Long,
        dueDate: LocalDate,
        today: LocalDate
    ): InvoiceStatusInfo {
        if (lifecycle == "CANCELLED") {
            return InvoiceStatusInfo(InvoiceDisplayStatus.CANCELLED, "Dibatalkan")
        }
        val outstanding = totalAmount - paidAmount
        if (outstanding <= 0L) {
            return InvoiceStatusInfo(InvoiceDisplayStatus.PAID, "Lunas")
        }
        val overdueDays = BillingCycle.daysOverdue(dueDate, today)
        return when {
            overdueDays > 0L && paidAmount > 0L -> InvoiceStatusInfo(
                InvoiceDisplayStatus.OVERDUE_PARTIAL,
                "Terlambat $overdueDays hari • Dibayar sebagian",
                overdueDays
            )
            overdueDays > 0L -> InvoiceStatusInfo(
                InvoiceDisplayStatus.OVERDUE,
                "Terlambat $overdueDays hari",
                overdueDays
            )
            dueDate == today && paidAmount > 0L -> InvoiceStatusInfo(
                InvoiceDisplayStatus.DUE_TODAY_PARTIAL,
                "Jatuh tempo hari ini • Dibayar sebagian"
            )
            dueDate == today -> InvoiceStatusInfo(
                InvoiceDisplayStatus.DUE_TODAY,
                "Jatuh tempo hari ini"
            )
            paidAmount > 0L -> InvoiceStatusInfo(
                InvoiceDisplayStatus.PARTIAL,
                "Dibayar sebagian"
            )
            else -> InvoiceStatusInfo(
                InvoiceDisplayStatus.UNPAID,
                "Belum dibayar"
            )
        }
    }
}
