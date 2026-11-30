package id.xiaosystems.kostmanage.data.backup

import id.xiaosystems.kostmanage.data.local.dao.ReceiptEventRow

/**
 * Generates RFC 4180 CSV for receipt & reversal movement reports.
 * Protects spreadsheet-evaluated text cells starting with =, +, -, @, \t, \r
 * using a leading apostrophe without mutating database records.
 */
object CsvExporter {
    private const val HEADER = "event_id,event_type,event_date,receipt_no,room_code,tenant_name,method,signed_amount"
    private val FORMULA_TRIGGERS = setOf('=', '+', '-', '@', '\t', '\r')

    fun buildPaymentEventsCsv(rows: List<ReceiptEventRow>): String {
        val sb = StringBuilder()
        sb.append(HEADER).append("\r\n")
        for (row in rows) {
            val cols = listOf(
                escapeCell(sanitizeFormulaCell(row.eventId)),
                escapeCell(sanitizeFormulaCell(row.eventType)),
                escapeCell(sanitizeFormulaCell(row.eventDate)),
                escapeCell(sanitizeFormulaCell(row.receiptNo)),
                escapeCell(sanitizeFormulaCell(row.roomCode)),
                escapeCell(sanitizeFormulaCell(row.tenantName)),
                escapeCell(sanitizeFormulaCell(row.method)),
                row.signedAmount.toString()
            )
            sb.append(cols.joinToString(",")).append("\r\n")
        }
        return sb.toString()
    }

    internal fun sanitizeFormulaCell(value: String): String {
        if (value.isEmpty()) return value
        return if (value[0] in FORMULA_TRIGGERS) "'$value" else value
    }

    internal fun escapeCell(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }
}
