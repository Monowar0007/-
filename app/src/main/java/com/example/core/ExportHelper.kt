package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.FinancialTransaction
import com.example.data.Loan
import com.example.data.Member
import com.example.data.SocietySettings
import java.io.File
import java.io.FileOutputStream

object ExportHelper {

    private fun getExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun generateReceiptPdf(
        context: Context,
        tx: FinancialTransaction,
        settings: SocietySettings
    ): File {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 93, 59)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 97, 84)
            textSize = 11f
        }
        val headerBg = Paint().apply {
            color = Color.rgb(232, 245, 238)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.rgb(11, 93, 59)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 97, 84)
            textSize = 12f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 36, 25)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 93, 59)
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Outer box
        canvas.drawRect(32f, 32f, 563f, 780f, borderPaint)
        canvas.drawRect(32f, 32f, 563f, 130f, headerBg)

        // Logo
        try {
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.img_society_logo)
            if (logo != null) {
                val scaled = Bitmap.createScaledBitmap(logo, 68, 68, true)
                canvas.drawBitmap(scaled, null, Rect(48, 46, 116, 114), null)
            }
        } catch (_: Exception) { }

        canvas.drawText(settings.societyName, 130f, 70f, titlePaint)
        canvas.drawText("${settings.englishName} | ${settings.address}", 130f, 90f, subPaint)
        canvas.drawText("ফোন: ${Formatters.toBengaliDigits(settings.phone)}", 130f, 108f, subPaint)

        // Receipt title badge
        val badgePaint = Paint().apply { color = Color.rgb(11, 93, 59) }
        canvas.drawRect(32f, 130f, 563f, 165f, badgePaint)
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("লেনদেনের রশিদ / TRANSACTION RECEIPT", 50f, 153f, whiteBold)

        var y = 205f
        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 52f, y, labelPaint)
            canvas.drawText(value, 240f, y, valuePaint)
            y += 32f
        }

        drawRow("রশিদ নম্বর:", Formatters.toBengaliDigits(tx.receiptNumber))
        drawRow("লেনদেন আইডি:", Formatters.toBengaliDigits(tx.transactionCode))
        drawRow("সদস্যের নাম:", tx.memberName)
        drawRow("সদস্য আইডি:", if (tx.memberCode.isNotBlank()) Formatters.toBengaliDigits(tx.memberCode) else "প্রযোজ্য নয়")
        drawRow("লেনদেনের ধরন:", tx.txType.bnLabel)
        drawRow("তারিখ ও সময়:", Formatters.formatDateTimeDhaka(tx.createdAt))
        drawRow("পূর্ববর্তী ব্যালেন্স:", Formatters.formatTaka(tx.previousBalance))
        drawRow("নতুন ব্যালেন্স:", Formatters.formatTaka(tx.newBalance))
        if (tx.note.isNotBlank()) {
            drawRow("মন্তব্য:", tx.note.take(45))
        }

        y += 10f
        canvas.drawRect(50f, y, 545f, y + 60f, headerBg)
        canvas.drawText("মোট পরিমাণ:", 68f, y + 36f, valuePaint)
        canvas.drawText(Formatters.formatTaka(tx.amount), 240f, y + 38f, amountPaint)

        // Signature section
        val sigY = 690f
        val linePaint = Paint().apply {
            color = Color.rgb(71, 97, 84)
            strokeWidth = 1f
        }
        canvas.drawLine(60f, sigY, 220f, sigY, linePaint)
        canvas.drawText("সদস্যের স্বাক্ষর", 95f, sigY + 20f, labelPaint)

        canvas.drawLine(350f, sigY, 520f, sigY, linePaint)
        canvas.drawText("কর্তৃপক্ষের স্বাক্ষর", 385f, sigY + 20f, labelPaint)

        pdf.finishPage(page)
        val outFile = File(getExportDir(context), "receipt_${tx.receiptNumber}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    fun generateTableReportPdf(
        context: Context,
        title: String,
        subtitle: String,
        settings: SocietySettings,
        headers: List<String>,
        rows: List<List<String>>,
        summaryLines: List<Pair<String, String>>
    ): File {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val maxRowsPerPage = 24
        val chunks = if (rows.isEmpty()) listOf(emptyList()) else rows.chunked(maxRowsPerPage)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 93, 59)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 97, 84)
            textSize = 11f
        }
        val headerBg = Paint().apply { color = Color.rgb(11, 93, 59) }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 36, 25)
            textSize = 9.5f
        }
        val rowBgAlt = Paint().apply { color = Color.rgb(243, 250, 246) }

        chunks.forEachIndexed { pageIndex, chunk ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create())
            val canvas: Canvas = page.canvas

            canvas.drawText(settings.societyName, 36f, 44f, titlePaint)
            canvas.drawText("$title — $subtitle", 36f, 64f, subPaint)
            canvas.drawText("তৈরির তারিখ: ${Formatters.toBengaliDigits(Formatters.todayDateStr())} | পাতা ${Formatters.toBengaliDigits((pageIndex + 1).toString())}", 36f, 80f, subPaint)

            var y = 100f
            if (pageIndex == 0 && summaryLines.isNotEmpty()) {
                summaryLines.forEach { (k, v) ->
                    canvas.drawText("$k: $v", 36f, y, cellText)
                    y += 16f
                }
                y += 8f
            }

            // Table header
            val colCount = headers.size.coerceAtLeast(1)
            val usableWidth = pageWidth - 72f
            val colWidth = usableWidth / colCount

            canvas.drawRect(36f, y, pageWidth - 36f, y + 24f, headerBg)
            headers.forEachIndexed { idx, h ->
                canvas.drawText(h.take(18), 42f + idx * colWidth, y + 16f, headerText)
            }
            y += 28f

            chunk.forEachIndexed { rIdx, row ->
                if (rIdx % 2 == 1) {
                    canvas.drawRect(36f, y - 4f, pageWidth - 36f, y + 18f, rowBgAlt)
                }
                row.forEachIndexed { cIdx, cell ->
                    if (cIdx < colCount) {
                        canvas.drawText(cell.take(20), 42f + cIdx * colWidth, y + 11f, cellText)
                    }
                }
                y += 22f
            }

            pdf.finishPage(page)
        }

        val safeName = "report_${System.currentTimeMillis()}.pdf"
        val outFile = File(getExportDir(context), safeName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    fun generateMemberStatementPdf(
        context: Context,
        member: Member,
        loans: List<Loan>,
        transactions: List<FinancialTransaction>,
        settings: SocietySettings
    ): File {
        val headers = listOf("তারিখ", "রশিদ", "ধরন", "পরিমাণ", "ব্যালেন্স")
        val rows = transactions.map { tx ->
            listOf(
                Formatters.toBengaliDigits(tx.dateStr),
                Formatters.toBengaliDigits(tx.receiptNumber),
                tx.txType.bnLabel,
                Formatters.formatTaka(tx.amount),
                Formatters.formatTaka(tx.newBalance)
            )
        }
        val summary = listOf(
            "সদস্যের নাম" to "${member.name} (${Formatters.toBengaliDigits(member.memberCode)})",
            "মোবাইল" to Formatters.toBengaliDigits(member.phone),
            "মোট সঞ্চয়" to Formatters.formatTaka(member.totalSavings),
            "মোট উত্তোলন" to Formatters.formatTaka(member.totalWithdrawals),
            "বর্তমান সঞ্চয় ব্যালেন্স" to Formatters.formatTaka(member.savingsBalance),
            "বকেয়া ঋণ" to Formatters.formatTaka(member.outstandingLoanBalance),
            "সক্রিয় ঋণের সংখ্যা" to Formatters.toBengaliDigits(loans.count { it.status == "ACTIVE" }.toString())
        )
        return generateTableReportPdf(
            context = context,
            title = "সদস্য হিসাব বিবরণী",
            subtitle = member.name,
            settings = settings,
            headers = headers,
            rows = rows,
            summaryLines = summary
        )
    }

    fun generateCsvFile(
        context: Context,
        fileNamePrefix: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel opens Bengali Unicode cleanly
        sb.append('\uFEFF')
        fun esc(v: String): String = "\"${v.replace("\"", "\"\"")}\""
        sb.append(headers.joinToString(",") { esc(it) }).append("\n")
        for (row in rows) {
            sb.append(row.joinToString(",") { esc(it) }).append("\n")
        }
        val outFile = File(getExportDir(context), "${fileNamePrefix}_${System.currentTimeMillis()}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    fun writeBackupJsonFile(context: Context, jsonContent: String): File {
        val outFile = File(getExportDir(context), "jannat_samity_backup_${System.currentTimeMillis()}.json")
        outFile.writeText(jsonContent, Charsets.UTF_8)
        return outFile
    }
}
