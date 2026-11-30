package id.xiaosystems.kostmanage.core.money

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object RupiahMoney {
    const val MAX_RUPIAH: Long = 9_000_000_000_000L

    private val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    fun safeAdd(a: Long, b: Long): Long {
        return try {
            Math.addExact(a, b)
        } catch (e: ArithmeticException) {
            throw IllegalStateException("Overflow nominal rupiah", e)
        }
    }

    fun safeSubtract(a: Long, b: Long): Long {
        return try {
            Math.subtractExact(a, b)
        } catch (e: ArithmeticException) {
            throw IllegalStateException("Overflow pengurangan rupiah", e)
        }
    }

    fun formatRupiah(amount: Long): String {
        val formatter = DecimalFormat("#,##0", symbols)
        return if (amount < 0) {
            "-Rp${formatter.format(kotlin.math.abs(amount))}"
        } else {
            "Rp${formatter.format(amount)}"
        }
    }

    fun formatPlainDigits(amount: Long): String = amount.toString()

    /**
     * Parses operator-entered digit string into Rupiah Long within [1, MAX_RUPIAH].
     * Ignores formatting dots/spaces only when digits-only extraction is unambiguous,
     * never using floating point parsing.
     */
    fun parseRupiahInput(raw: String): Long? {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        val value = digits.toLongOrNull() ?: return null
        if (value !in 1L..MAX_RUPIAH) return null
        return value
    }

    fun isValidAmount(amount: Long): Boolean = amount in 1L..MAX_RUPIAH
}
