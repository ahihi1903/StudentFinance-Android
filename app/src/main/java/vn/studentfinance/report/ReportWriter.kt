package vn.studentfinance.report

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream
import java.math.BigInteger
import java.util.Calendar
import java.util.Locale

enum class ReportFormat(val extension: String) { PDF("pdf"), CSV("csv") }

object ReportWriter {
    fun write(
        report: MonthlyReport,
        format: ReportFormat,
        out: OutputStream,
        imageLoader: ((ReportReceipt) -> Bitmap?)? = null
    ) {
        report.requireHeader()
        when (format) {
            ReportFormat.CSV -> csv(report, out)
            ReportFormat.PDF -> pdf(report, out, imageLoader)
        }
    }

    private fun csv(r: MonthlyReport, out: OutputStream) {
        val writer = out.bufferedWriter(Charsets.UTF_8)
        writer.write("\uFEFF")
        fun row(cells: List<String>) {
            writer.write(cells.joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" })
            writer.write("\r\n")
        }
        fun text(s: String) = if (s.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$s" else s
        row(listOf(
            "Loại dòng", "Tháng", "Người lập", "MSSV", "Trường/Khoa", "Khoản vay", "Số hợp đồng",
            "Đơn vị cho vay", "Đầu kỳ (VND)", "Giải ngân (VND)", "Chi vốn vay (VND)", "Cuối kỳ (VND)",
            "Ngày", "Đợt giải ngân", "Danh mục", "Nội dung", "Số tiền (VND)", "Chứng từ", "Khai báo"
        ))
        val meta = listOf(
            r.period, text(r.author), text(r.studentId), text(r.school),
            text(r.loan), text(r.contractNo), text(r.lender)
        )
        row(listOf("Tổng hợp") + meta + r.totals.map { it.second.toString() } + List(6) { "" } + DECLARATION)
        r.lines.forEach {
            row(listOf(it.kind) + meta + List(4) { "" } + listOf(
                it.date, text(it.draw), text(it.category), text(it.note),
                it.amount.toString(), text(it.receipts.joinToString("\n")), DECLARATION
            ))
        }
        writer.flush()
    }

    private fun pdf(r: MonthlyReport, out: OutputStream, imageLoader: ((ReportReceipt) -> Bitmap?)?) {
        val doc = PdfDocument()
        try {
            val left = 40f
            val right = 555f
            val width = right - left // 515f
            val bottomLimit = 788f
            val ink = Color.rgb(16, 47, 48)
            val muted = Color.rgb(71, 100, 98)
            val teal = Color.rgb(0, 108, 101)
            val tintBg = Color.rgb(219, 243, 238)
            val softBg = Color.rgb(244, 248, 247)
            val lineColor = Color.rgb(214, 229, 225)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = lineColor
                strokeWidth = 0.8f
            }

            var page: PdfDocument.Page? = null
            var number = 0
            var y = 0f

            fun canvas(): Canvas = page!!.canvas

            fun textPaint(size: Float, bold: Boolean = false, color: Int = ink): TextPaint =
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    this.textSize = size
                    typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                }

            fun buildLayout(
                value: String,
                maxWidth: Int,
                size: Float,
                bold: Boolean = false,
                color: Int = ink,
                align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
            ): StaticLayout = StaticLayout.Builder.obtain(value, 0, value.length, textPaint(size, bold, color), maxWidth.coerceAtLeast(1))
                .setAlignment(align)
                .setIncludePad(false)
                .build()

            fun drawLayout(layout: StaticLayout, x: Float, topY: Float) {
                val c = canvas()
                c.save()
                c.translate(x, topY)
                layout.draw(c)
                c.restore()
            }

            fun nextPage() {
                page?.let(doc::finishPage)
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++number).create())
                val c = page!!.canvas
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = teal
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                }
                c.drawText("StudentFinance", left, 40f, p)
                p.typeface = Typeface.DEFAULT
                p.textSize = 9.5f
                p.color = muted
                val rightHeader = "Giải trình vốn vay · ${r.period}"
                c.drawText(rightHeader, right - p.measureText(rightHeader), 40f, p)
                strokePaint.color = lineColor
                c.drawLine(left, 50f, right, 50f, strokePaint)
                c.drawLine(left, 800f, right, 800f, strokePaint)
                c.drawText("Dữ liệu do người dùng tự khai", left, 816f, p)
                val pageLabel = "Trang $number"
                c.drawText(pageLabel, right - p.measureText(pageLabel), 816f, p)
                y = 68f
            }

            fun sectionTitle(title: String) {
                if (y + 24f > bottomLimit) nextPage()
                val l = buildLayout(title, width.toInt(), 12.5f, bold = true, color = teal)
                drawLayout(l, left, y)
                y += l.height + 6f
            }

            fun drawTableRow(
                cols: List<Pair<String, Float>>,
                aligns: List<Layout.Alignment>,
                size: Float = 9.5f,
                bold: Boolean = false,
                textColor: Int = ink,
                bgColor: Int? = null,
                padH: Float = 5f,
                padV: Float = 5f
            ): Float {
                val layouts = cols.mapIndexed { i, (text, colW) ->
                    buildLayout(text, (colW - padH * 2).toInt(), size, bold, textColor, aligns[i])
                }
                val rowHeight = (layouts.maxOfOrNull { it.height } ?: 0) + padV * 2
                if (bgColor != null) {
                    fillPaint.color = bgColor
                    canvas().drawRect(left, y, right, y + rowHeight, fillPaint)
                }
                strokePaint.color = lineColor
                canvas().drawRect(left, y, right, y + rowHeight, strokePaint)
                var x = left
                cols.forEachIndexed { i, (_, colW) ->
                    if (i > 0) canvas().drawLine(x, y, x, y + rowHeight, strokePaint)
                    drawLayout(layouts[i], x + padH, y + padV)
                    x += colW
                }
                y += rowHeight
                return rowHeight
            }

            fun measureTableRowHeight(
                cols: List<Pair<String, Float>>,
                aligns: List<Layout.Alignment>,
                size: Float = 9.5f,
                bold: Boolean = false,
                padH: Float = 5f,
                padV: Float = 5f
            ): Float {
                val maxH = cols.mapIndexed { i, (text, colW) ->
                    buildLayout(text, (colW - padH * 2).toInt(), size, bold, ink, aligns[i]).height
                }.maxOrNull() ?: 0
                return maxH + padV * 2
            }

            nextPage()
            try {
                // Title block
                val mainTitle = buildLayout(
                    "BÁO CÁO GIẢI TRÌNH SỬ DỤNG VỐN VAY SINH VIÊN",
                    width.toInt(), 15.5f, bold = true, color = teal, align = Layout.Alignment.ALIGN_CENTER
                )
                drawLayout(mainTitle, left, y)
                y += mainTitle.height + 4f

                val subTitle = buildLayout(
                    "Kỳ báo cáo: Tháng ${r.period}",
                    width.toInt(), 11f, bold = false, color = muted, align = Layout.Alignment.ALIGN_CENTER
                )
                drawLayout(subTitle, left, y)
                y += subTitle.height + 12f

                // Section I: Loan & Student Profile box
                val profileLines = buildList {
                    add("Người lập (Sinh viên): ${r.author}")
                    if (r.studentId.isNotBlank()) add("Mã số sinh viên (MSSV): ${r.studentId}")
                    if (r.school.isNotBlank()) add("Trường / Khoa: ${r.school}")
                    add("Khoản vay: ${r.loan}")
                    if (r.contractNo.isNotBlank()) add("Số hợp đồng / Khế ước: ${r.contractNo}")
                    add("Đơn vị cho vay: ${r.lender}")
                }
                val profileLayouts = profileLines.map { buildLayout(it, (width - 20f).toInt(), 10f, color = ink) }
                val declLayout = buildLayout(DECLARATION, (width - 20f).toInt(), 8.8f, color = muted)
                val boxHeight = profileLayouts.sumOf { it.height + 3 } + declLayout.height + 20f
                fillPaint.color = softBg
                canvas().drawRoundRect(RectF(left, y, right, y + boxHeight), 6f, 6f, fillPaint)
                strokePaint.color = lineColor
                canvas().drawRoundRect(RectF(left, y, right, y + boxHeight), 6f, 6f, strokePaint)
                var py = y + 9f
                profileLayouts.forEach {
                    drawLayout(it, left + 10f, py)
                    py += it.height + 3f
                }
                py += 3f
                drawLayout(declLayout, left + 10f, py)
                y += boxHeight + 14f

                // Section II: Monthly summary table
                sectionTitle("I. Tổng hợp tình hình sử dụng vốn vay")
                val sumCols = listOf(335f, 180f)
                val sumAligns = listOf(Layout.Alignment.ALIGN_NORMAL, Layout.Alignment.ALIGN_OPPOSITE)
                drawTableRow(
                    listOf("Chỉ tiêu" to sumCols[0], "Số tiền (VND)" to sumCols[1]),
                    sumAligns, size = 9.5f, bold = true, textColor = teal, bgColor = tintBg
                )
                r.totals.forEachIndexed { idx, (label, value) ->
                    val isClosing = idx == r.totals.lastIndex
                    drawTableRow(
                        listOf(label to sumCols[0], vnd(value) to sumCols[1]),
                        sumAligns,
                        size = 10f,
                        bold = isClosing,
                        textColor = if (isClosing) teal else ink,
                        bgColor = if (isClosing) softBg else null
                    )
                }
                y += 12f

                // Category breakdown table (when there are expenses)
                if (r.categoryTotals.isNotEmpty() && r.figures.spent > BigInteger.ZERO) {
                    sectionTitle("II. Tổng hợp chi vốn vay theo danh mục")
                    val catCols = listOf(265f, 160f, 90f)
                    val catAligns = listOf(
                        Layout.Alignment.ALIGN_NORMAL,
                        Layout.Alignment.ALIGN_OPPOSITE,
                        Layout.Alignment.ALIGN_OPPOSITE
                    )
                    if (y + 44f > bottomLimit) nextPage()
                    drawTableRow(
                        listOf("Danh mục" to catCols[0], "Số tiền (VND)" to catCols[1], "Tỷ trọng" to catCols[2]),
                        catAligns, size = 9.5f, bold = true, textColor = teal, bgColor = tintBg
                    )
                    r.categoryTotals.forEach { (category, amount) ->
                        val pct = (amount * 100.toBigInteger() / r.figures.spent).toInt()
                        val cells = listOf(category to catCols[0], vnd(amount) to catCols[1], "$pct%" to catCols[2])
                        if (y + measureTableRowHeight(cells, catAligns) > bottomLimit) nextPage()
                        drawTableRow(cells, catAligns)
                    }
                    y += 12f
                }

                // Section III: Detailed lines table
                val detailHeading = if (r.categoryTotals.isNotEmpty() && r.figures.spent > BigInteger.ZERO)
                    "III. Bảng kê chi tiết phát sinh" else "II. Bảng kê chi tiết phát sinh"
                sectionTitle(detailHeading)

                val codes = r.receiptCodes
                val detailWidths = listOf(26f, 62f, 95f, 145f, 97f, 90f) // sum = 515f
                val detailAligns = listOf(
                    Layout.Alignment.ALIGN_CENTER,
                    Layout.Alignment.ALIGN_NORMAL,
                    Layout.Alignment.ALIGN_NORMAL,
                    Layout.Alignment.ALIGN_NORMAL,
                    Layout.Alignment.ALIGN_NORMAL,
                    Layout.Alignment.ALIGN_OPPOSITE
                )
                fun drawDetailHeader() {
                    drawTableRow(
                        listOf(
                            "STT" to detailWidths[0],
                            "Ngày" to detailWidths[1],
                            "Loại / Đợt" to detailWidths[2],
                            "Danh mục & Nội dung" to detailWidths[3],
                            "Chứng từ" to detailWidths[4],
                            "Số tiền" to detailWidths[5]
                        ),
                        detailAligns, size = 9f, bold = true, textColor = teal, bgColor = tintBg
                    )
                }

                if (r.lines.isEmpty()) {
                    val emptyLayout = buildLayout("Không có phát sinh trong tháng.", width.toInt(), 10f, color = muted)
                    drawLayout(emptyLayout, left, y)
                    y += emptyLayout.height + 10f
                } else {
                    if (y + 44f > bottomLimit) nextPage()
                    drawDetailHeader()
                    r.lines.forEachIndexed { idx, line ->
                        val typeAndDraw = "${line.kind}\n${line.draw}"
                        val content = if (line.expense) {
                            buildString {
                                append(line.category)
                                if (line.note.isNotBlank()) append("\n").append(line.note)
                            }
                        } else "—"
                        val receiptCell = if (!line.expense) {
                            "—"
                        } else if (line.attachments.isNotEmpty()) {
                            line.attachments.joinToString("\n") { att ->
                                val code = codes[att.id]
                                if (code != null) "[$code] ${att.displayName}" else att.displayName
                            }
                        } else if (line.receipts.isNotEmpty()) {
                            line.receipts.joinToString("\n")
                        } else {
                            "Chưa đính kèm"
                        }
                        val cells = listOf(
                            (idx + 1).toString() to detailWidths[0],
                            line.date to detailWidths[1],
                            typeAndDraw to detailWidths[2],
                            content to detailWidths[3],
                            receiptCell to detailWidths[4],
                            vnd(line.amount) to detailWidths[5]
                        )
                        val rowH = measureTableRowHeight(cells, detailAligns, size = 8.8f)
                        if (y + rowH > bottomLimit) {
                            nextPage()
                            drawDetailHeader()
                        }
                        drawTableRow(cells, detailAligns, size = 8.8f, bgColor = if (idx % 2 == 1) softBg else null)
                    }
                    y += 14f
                }

                // Section IV: Signature block
                if (y + 115f > bottomLimit) nextPage()
                val today = Calendar.getInstance()
                val dateStamp = String.format(
                    Locale.ROOT,
                    "Ngày %02d tháng %02d năm %04d",
                    today.get(Calendar.DAY_OF_MONTH),
                    today.get(Calendar.MONTH) + 1,
                    today.get(Calendar.YEAR)
                )
                val dateLayout = buildLayout(dateStamp, width.toInt(), 9.5f, color = muted, align = Layout.Alignment.ALIGN_OPPOSITE)
                drawLayout(dateLayout, left, y)
                y += dateLayout.height + 10f

                val halfW = (width / 2f).toInt()
                val leftSig = buildLayout(
                    "XÁC NHẬN CỦA GIA ĐÌNH / ĐƠN VỊ\n(Ký, ghi rõ họ tên)",
                    halfW, 9.5f, bold = true, color = ink, align = Layout.Alignment.ALIGN_CENTER
                )
                val rightSig = buildLayout(
                    "SINH VIÊN LẬP BIỂU\n(Ký, ghi rõ họ tên)",
                    halfW, 9.5f, bold = true, color = ink, align = Layout.Alignment.ALIGN_CENTER
                )
                drawLayout(leftSig, left, y)
                drawLayout(rightSig, left + halfW, y)
                y += maxOf(leftSig.height, rightSig.height) + 46f

                val signerName = buildLayout(
                    r.author, halfW, 10f, bold = true, color = ink, align = Layout.Alignment.ALIGN_CENTER
                )
                drawLayout(signerName, left + halfW, y)
                y += signerName.height + 8f

                // Section V: Image Receipts Appendix
                if (imageLoader != null) {
                    val imageItems = buildList {
                        r.lines.forEach { line ->
                            line.attachments.filter { it.isImage }.forEach { att ->
                                add(Triple(line, att, codes[att.id] ?: "CT"))
                            }
                        }
                    }
                    var appendixStarted = false
                    imageItems.forEach { (line, att, code) ->
                        val bitmap = runCatching { imageLoader(att) }.getOrNull() ?: return@forEach
                        try {
                            val cardHeight = 325f
                            if (!appendixStarted) {
                                nextPage()
                                sectionTitle("PHỤ LỤC HÌNH ẢNH CHỨNG TỪ")
                                appendixStarted = true
                            } else if (y + cardHeight > bottomLimit) {
                                nextPage()
                                sectionTitle("PHỤ LỤC HÌNH ẢNH CHỨNG TỪ (tiếp)")
                            }
                            val headerText = "$code · ${line.date} · ${vnd(line.amount)} · ${line.category}"
                            val subText = buildString {
                                append("Tệp: ${att.displayName}")
                                if (line.note.isNotBlank()) append(" — ${line.note}")
                            }
                            val hLayout = buildLayout(headerText, (width - 16f).toInt(), 10f, bold = true, color = teal)
                            val sLayout = buildLayout(subText, (width - 16f).toInt(), 9f, color = muted)
                            val textH = hLayout.height + sLayout.height + 16f
                            val imgMaxW = width - 20f
                            val imgMaxH = (cardHeight - textH - 14f).coerceAtLeast(120f)
                            val scale = minOf(imgMaxW / bitmap.width.toFloat(), imgMaxH / bitmap.height.toFloat(), 1f)
                            val drawW = bitmap.width * scale
                            val drawH = bitmap.height * scale
                            val actualCardH = textH + drawH + 14f

                            fillPaint.color = softBg
                            canvas().drawRoundRect(RectF(left, y, right, y + actualCardH), 6f, 6f, fillPaint)
                            strokePaint.color = lineColor
                            canvas().drawRoundRect(RectF(left, y, right, y + actualCardH), 6f, 6f, strokePaint)

                            drawLayout(hLayout, left + 8f, y + 7f)
                            drawLayout(sLayout, left + 8f, y + 9f + hLayout.height)
                            val imgLeft = left + (width - drawW) / 2f
                            val imgTop = y + textH
                            canvas().drawBitmap(
                                bitmap,
                                Rect(0, 0, bitmap.width, bitmap.height),
                                RectF(imgLeft, imgTop, imgLeft + drawW, imgTop + drawH),
                                null
                            )
                            y += actualCardH + 12f
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            } finally {
                page?.let(doc::finishPage)
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }
}
