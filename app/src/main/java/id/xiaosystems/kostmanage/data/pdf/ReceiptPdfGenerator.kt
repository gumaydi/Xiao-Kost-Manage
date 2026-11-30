package id.xiaosystems.kostmanage.data.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import id.xiaosystems.kostmanage.core.money.RupiahMoney
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

data class ReceiptPdfData(
    val propertyName: String,
    val receiptNo: String,
    val statusLabel: String,
    val roomCode: String,
    val roomFacilitiesSummary: String,
    val tenantName: String,
    val periodLabel: String,
    val periodMonths: Int,
    val leaseDurationInfo: String,
    val baseAmount: Long,
    val discountAmount: Long,
    val discountNote: String,
    val invoiceTotalAmount: Long,
    val paymentAmount: Long,
    val totalPaidAmount: Long,
    val outstandingAmount: Long,
    val methodLabel: String,
    val receivedDateLabel: String,
    val reference: String,
    val notes: String,
    val isReversed: Boolean,
    val reversalDate: String?,
    val reversalReason: String?,
    val printedDateLabel: String,
    val propertyAddress: String = "",
    val propertyPhone: String = "",
    val ownerName: String = "",
    val bankInfoSummary: String = "",
    val footerNote: String = ""
)

data class InvoicePdfData(
    val propertyName: String,
    val propertyAddress: String = "",
    val propertyPhone: String = "",
    val ownerName: String = "",
    val bankInfoSummary: String = "",
    val footerNote: String = "",
    val invoiceNo: String,
    val statusLabel: String,
    val isCancelled: Boolean,
    val isPaid: Boolean,
    val isOverdue: Boolean,
    val roomCode: String,
    val roomFacilitiesSummary: String,
    val tenantName: String,
    val periodLabel: String,
    val periodMonths: Int,
    val dueDateLabel: String,
    val leaseDurationInfo: String,
    val baseAmount: Long,
    val discountAmount: Long,
    val discountNote: String,
    val totalAmount: Long,
    val paidAmount: Long,
    val outstandingAmount: Long,
    val cancelReason: String = "",
    val printedDateLabel: String
)

sealed interface PdfDownloadResult {
    data class SavedToDownloads(val displayPath: String, val fileName: String, val uri: Uri) : PdfDownloadResult
    data class RequiresSaf(val suggestedFileName: String) : PdfDownloadResult
}

object ReceiptPdfGenerator {
    private const val PAGE_WIDTH = 420
    private const val PAGE_HEIGHT = 700

    fun suggestedFileName(receiptNo: String): String {
        val safeNo = receiptNo.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "Nota-$safeNo.pdf"
    }

    fun suggestedInvoiceFileName(roomCode: String, periodLabel: String): String {
        val safeRoom = roomCode.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val safePeriod = periodLabel.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "Tagihan-$safeRoom-$safePeriod.pdf"
    }

    fun writePdfToStream(data: ReceiptPdfData, outputStream: OutputStream) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        try {
            drawReceiptPage(page.canvas, data)
        } finally {
            doc.finishPage(page)
        }
        doc.writeTo(outputStream)
        outputStream.flush()
        doc.close()
    }

    fun writeInvoicePdfToStream(data: InvoicePdfData, outputStream: OutputStream) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        try {
            drawInvoicePage(page.canvas, data)
        } finally {
            doc.finishPage(page)
        }
        doc.writeTo(outputStream)
        outputStream.flush()
        doc.close()
    }

    fun createShareablePdfUri(context: Context, data: ReceiptPdfData): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, suggestedFileName(data.receiptNo))
        FileOutputStream(file).use { fos -> writePdfToStream(data, fos) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun createShareableInvoicePdfUri(context: Context, data: InvoicePdfData): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, suggestedInvoiceFileName(data.roomCode, data.periodLabel))
        FileOutputStream(file).use { fos -> writeInvoicePdfToStream(data, fos) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun savePdfToDownloads(context: Context, data: ReceiptPdfData): PdfDownloadResult {
        val fileName = suggestedFileName(data.receiptNo)
        return saveToDownloadsInternal(context, fileName) { os -> writePdfToStream(data, os) }
    }

    fun saveInvoicePdfToDownloads(context: Context, data: InvoicePdfData): PdfDownloadResult {
        val fileName = suggestedInvoiceFileName(data.roomCode, data.periodLabel)
        return saveToDownloadsInternal(context, fileName) { os -> writeInvoicePdfToStream(data, os) }
    }

    private fun saveToDownloadsInternal(
        context: Context,
        fileName: String,
        writer: (OutputStream) -> Unit
    ): PdfDownloadResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return PdfDownloadResult.RequiresSaf(fileName)
        }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/XiaoKostManage")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Gagal membuat berkas PDF di folder Download.")
        try {
            resolver.openOutputStream(itemUri)?.use(writer)
                ?: error("Gagal membuka stream penulisan PDF.")
            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)
            return PdfDownloadResult.SavedToDownloads(
                displayPath = "Download/XiaoKostManage/$fileName",
                fileName = fileName,
                uri = itemUri
            )
        } catch (e: Exception) {
            runCatching { resolver.delete(itemUri, null, null) }
            throw e
        }
    }

    private fun drawReceiptPage(canvas: Canvas, data: ReceiptPdfData) {
        val margin = 22f
        val contentRight = PAGE_WIDTH - margin
        val width = PAGE_WIDTH.toFloat()

        canvas.drawColor(Color.WHITE)

        val headerColor = if (data.isReversed) Color.parseColor("#B42318") else Color.parseColor("#108EE9")
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerColor }
        canvas.drawRect(0f, 0f, width, 128f, headerPaint)

        val propPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(data.propertyName.take(32), margin, 32f, propPaint)

        val contactLine = listOf(data.propertyPhone, data.propertyAddress)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        if (contactLine.isNotBlank()) {
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DCEFFD")
                textSize = 9.5f
            }
            canvas.drawText(contactLine.take(54), margin, 47f, subHeaderPaint)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3F2FD")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val docSubtitle = if (data.isReversed) "NOTA PEMBAYARAN DIBATALKAN" else "NOTA PEMBAYARAN SEWA KOST"
        canvas.drawText(docSubtitle, margin, 66f, titlePaint)

        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(RupiahMoney.formatRupiah(data.paymentAmount), margin, 102f, amountPaint)

        drawStatusBadge(
            canvas = canvas,
            label = data.statusLabel,
            textColor = if (data.isReversed) Color.parseColor("#B42318") else Color.parseColor("#166534"),
            right = contentRight,
            top = 82f
        )

        var y = 148f
        val labelPaint = createLabelPaint()
        val valuePaint = createValuePaint()
        val monoPaint = createMonoPaint()
        val dashPaint = createDashPaint()

        canvas.drawText("Nomor Kuitansi", margin, y, labelPaint)
        y += 14f
        canvas.drawText(data.receiptNo, margin, y, monoPaint)
        y += 12f
        canvas.drawLine(margin, y, contentRight, y, dashPaint)
        y += 16f

        fun drawRow(label: String, value: String, highlightColor: Int? = null) {
            if (value.isBlank()) return
            y = drawKeyValueRow(canvas, margin, contentRight, y, label, value, labelPaint, valuePaint, highlightColor)
        }

        drawRow("Kamar", data.roomCode)
        if (data.roomFacilitiesSummary.isNotBlank()) {
            drawRow("Fasilitas", data.roomFacilitiesSummary)
        }
        drawRow("Penghuni", data.tenantName)
        val durLabel = if (data.periodMonths > 1) "${data.periodLabel} (${data.periodMonths} bln)" else data.periodLabel
        drawRow("Periode Tagihan", durLabel)
        if (data.leaseDurationInfo.isNotBlank()) {
            drawRow("Masa Kost", data.leaseDurationInfo)
        }
        drawRow("Metode Bayar", data.methodLabel)
        drawRow("Tanggal Diterima", data.receivedDateLabel)
        if (data.reference.isNotBlank()) drawRow("Referensi", data.reference)
        if (data.notes.isNotBlank()) drawRow("Catatan", data.notes)

        y += 4f
        canvas.drawLine(margin, y, contentRight, y, dashPaint)
        y += 16f

        val effectiveBase = if (data.baseAmount > 0L) data.baseAmount else data.invoiceTotalAmount
        if (data.discountAmount > 0L) {
            drawRow("Tarif Normal (${data.periodMonths} bln)", RupiahMoney.formatRupiah(effectiveBase))
            val discLabel = if (data.discountNote.isNotBlank()) {
                "-${RupiahMoney.formatRupiah(data.discountAmount)} (${data.discountNote})"
            } else {
                "-${RupiahMoney.formatRupiah(data.discountAmount)}"
            }
            drawRow("Potongan Harga", discLabel, Color.parseColor("#166534"))
        }
        drawRow("Total Tagihan", RupiahMoney.formatRupiah(data.invoiceTotalAmount))
        drawRow("Nominal Pembayaran Ini", RupiahMoney.formatRupiah(data.paymentAmount), Color.parseColor("#087EC1"))
        drawRow("Total Terbayar (Sah)", RupiahMoney.formatRupiah(data.totalPaidAmount))
        drawRow(
            "Sisa Tagihan",
            if (data.outstandingAmount <= 0L) "Rp0 (Lunas)" else RupiahMoney.formatRupiah(data.outstandingAmount),
            if (data.outstandingAmount <= 0L) Color.parseColor("#166534") else Color.parseColor("#B42318")
        )

        if (data.bankInfoSummary.isNotBlank() && data.outstandingAmount > 0L && !data.isReversed) {
            y += 6f
            y = drawInfoBox(canvas, margin, contentRight, y, "Rekening Pelunasan:", data.bankInfoSummary, "#EBF6FE", "#087EC1")
        }

        if (data.isReversed) {
            y += 6f
            y = drawInfoBox(
                canvas,
                margin,
                contentRight,
                y,
                "Dibatalkan pada ${data.reversalDate ?: "-"}",
                "Alasan: ${(data.reversalReason ?: "-").take(46)}",
                "#FFF0ED",
                "#B42318"
            )
        }

        drawDocumentFooter(canvas, margin, contentRight, data.printedDateLabel, data.propertyName, data.ownerName, data.footerNote)
    }

    private fun drawInvoicePage(canvas: Canvas, data: InvoicePdfData) {
        val margin = 22f
        val contentRight = PAGE_WIDTH - margin
        val width = PAGE_WIDTH.toFloat()

        canvas.drawColor(Color.WHITE)

        val headerColor = when {
            data.isCancelled -> Color.parseColor("#526575")
            data.isOverdue -> Color.parseColor("#B42318")
            data.isPaid -> Color.parseColor("#166534")
            else -> Color.parseColor("#108EE9")
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerColor }
        canvas.drawRect(0f, 0f, width, 128f, headerPaint)

        val propPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(data.propertyName.take(32), margin, 32f, propPaint)

        val contactLine = listOf(data.propertyPhone, data.propertyAddress)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        if (contactLine.isNotBlank()) {
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DCEFFD")
                textSize = 9.5f
            }
            canvas.drawText(contactLine.take(54), margin, 47f, subHeaderPaint)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3F2FD")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("TAGIHAN SEWA KOST", margin, 66f, titlePaint)

        val heroAmount = if (data.isCancelled) data.totalAmount else data.outstandingAmount
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(RupiahMoney.formatRupiah(heroAmount), margin, 102f, amountPaint)

        val badgeColor = when {
            data.isCancelled -> Color.parseColor("#526575")
            data.isPaid -> Color.parseColor("#166534")
            data.isOverdue -> Color.parseColor("#B42318")
            else -> Color.parseColor("#087EC1")
        }
        drawStatusBadge(canvas, data.statusLabel, badgeColor, contentRight, 82f)

        var y = 148f
        val labelPaint = createLabelPaint()
        val valuePaint = createValuePaint()
        val monoPaint = createMonoPaint()
        val dashPaint = createDashPaint()

        canvas.drawText("ID Tagihan", margin, y, labelPaint)
        y += 14f
        canvas.drawText(data.invoiceNo, margin, y, monoPaint)
        y += 12f
        canvas.drawLine(margin, y, contentRight, y, dashPaint)
        y += 16f

        fun drawRow(label: String, value: String, highlightColor: Int? = null) {
            if (value.isBlank()) return
            y = drawKeyValueRow(canvas, margin, contentRight, y, label, value, labelPaint, valuePaint, highlightColor)
        }

        drawRow("Kamar", data.roomCode)
        if (data.roomFacilitiesSummary.isNotBlank()) {
            drawRow("Fasilitas", data.roomFacilitiesSummary)
        }
        drawRow("Penghuni", data.tenantName)
        val durLabel = if (data.periodMonths > 1) "${data.periodLabel} (${data.periodMonths} bln)" else data.periodLabel
        drawRow("Periode Tagihan", durLabel)
        drawRow("Jatuh Tempo", data.dueDateLabel)
        if (data.leaseDurationInfo.isNotBlank()) {
            drawRow("Masa Kost", data.leaseDurationInfo)
        }

        y += 4f
        canvas.drawLine(margin, y, contentRight, y, dashPaint)
        y += 16f

        val effectiveBase = if (data.baseAmount > 0L) data.baseAmount else data.totalAmount
        if (data.discountAmount > 0L) {
            drawRow("Tarif Normal (${data.periodMonths} bln)", RupiahMoney.formatRupiah(effectiveBase))
            val discLabel = if (data.discountNote.isNotBlank()) {
                "-${RupiahMoney.formatRupiah(data.discountAmount)} (${data.discountNote})"
            } else {
                "-${RupiahMoney.formatRupiah(data.discountAmount)}"
            }
            drawRow("Potongan Harga", discLabel, Color.parseColor("#166534"))
        }
        drawRow("Total Tagihan", RupiahMoney.formatRupiah(data.totalAmount))
        drawRow("Sudah Dibayar", RupiahMoney.formatRupiah(data.paidAmount), Color.parseColor("#166534"))
        drawRow(
            "Sisa Harus Dibayar",
            if (data.outstandingAmount <= 0L) "Rp0 (Lunas)" else RupiahMoney.formatRupiah(data.outstandingAmount),
            if (data.outstandingAmount <= 0L) Color.parseColor("#166534") else Color.parseColor("#B42318")
        )

        if (data.isCancelled && data.cancelReason.isNotBlank()) {
            y += 6f
            y = drawInfoBox(canvas, margin, contentRight, y, "Tagihan Dibatalkan", data.cancelReason.take(52), "#F1F5F9", "#526575")
        } else if (data.bankInfoSummary.isNotBlank() && !data.isPaid) {
            y += 6f
            y = drawInfoBox(canvas, margin, contentRight, y, "Informasi Pembayaran Transfer:", data.bankInfoSummary, "#EBF6FE", "#087EC1")
        }

        drawDocumentFooter(canvas, margin, contentRight, data.printedDateLabel, data.propertyName, data.ownerName, data.footerNote)
    }

    private fun drawStatusBadge(canvas: Canvas, label: String, textColor: Int, right: Float, top: Float) {
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pillWidth = maxOf(82f, badgeTextPaint.measureText(label) + 20f)
        val pillRect = RectF(right - pillWidth, top, right, top + 23f)
        canvas.drawRoundRect(pillRect, 11f, 11f, badgePaint)
        canvas.drawText(label, pillRect.centerX(), top + 15f, badgeTextPaint)
    }

    private fun drawKeyValueRow(
        canvas: Canvas,
        margin: Float,
        contentRight: Float,
        startY: Float,
        label: String,
        value: String,
        labelPaint: Paint,
        valuePaint: Paint,
        highlightColor: Int?
    ): Float {
        val rowPaint = Paint(valuePaint)
        if (highlightColor != null) rowPaint.color = highlightColor
        val lines = wrapText(value, 32)
        canvas.drawText(label, margin, startY, labelPaint)
        lines.forEachIndexed { idx, line ->
            canvas.drawText(line, contentRight, startY + (idx * 13f), rowPaint)
        }
        return startY + maxOf(18f, lines.size * 13f + 5f)
    }

    private fun drawInfoBox(
        canvas: Canvas,
        margin: Float,
        contentRight: Float,
        startY: Float,
        title: String,
        body: String,
        bgHex: String,
        fgHex: String
    ): Float {
        val wrapped = wrapText(body, 52)
        val height = 28f + wrapped.size * 13f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(bgHex) }
        val rect = RectF(margin, startY, contentRight, startY + height)
        canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(fgHex)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        canvas.drawText(title, margin + 10f, startY + 16f, titlePaint)
        wrapped.forEachIndexed { idx, line ->
            canvas.drawText(line, margin + 10f, startY + 31f + (idx * 13f), bodyPaint)
        }
        return startY + height + 8f
    }

    private fun drawDocumentFooter(
        canvas: Canvas,
        margin: Float,
        contentRight: Float,
        printedDateLabel: String,
        propertyName: String,
        ownerName: String,
        footerNote: String
    ) {
        val footerDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEEEEE")
            strokeWidth = 1f
        }
        val noteLines = if (footerNote.isNotBlank()) wrapText(footerNote, 58) else emptyList()
        val footerTop = PAGE_HEIGHT - (if (noteLines.isNotEmpty()) 54f else 38f)
        canvas.drawLine(margin, footerTop, contentRight, footerTop, footerDividerPaint)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#526575")
            textSize = 8.8f
        }
        var y = footerTop + 14f
        if (noteLines.isNotEmpty()) {
            noteLines.take(2).forEach { line ->
                canvas.drawText(line, margin, y, footerPaint)
                y += 12f
            }
        }
        val ownerPart = if (ownerName.isNotBlank()) " • Pengelola: $ownerName" else ""
        canvas.drawText(
            "Dicetak $printedDateLabel • $propertyName$ownerPart".take(72),
            margin,
            PAGE_HEIGHT - 14f,
            footerPaint
        )
    }

    private fun createLabelPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#526575")
        textSize = 10.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private fun createValuePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 10.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }

    private fun createMonoPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 9.5f
        typeface = Typeface.MONOSPACE
    }

    private fun createDashPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DCE5ED")
        strokeWidth = 1.2f
        pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
    }

    private fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        if (text.length <= maxCharsPerLine) return listOf(text)
        val words = text.split(' ')
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word.take(maxCharsPerLine))
            } else if (current.length + 1 + word.length <= maxCharsPerLine) {
                current.append(' ').append(word)
            } else {
                lines += current.toString()
                current = StringBuilder(word.take(maxCharsPerLine))
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines.take(3)
    }
}
