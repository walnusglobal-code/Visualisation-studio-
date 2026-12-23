package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.Building
import com.example.data.CurrencyOption
import com.example.data.DiagnosticEvent
import com.example.data.GeometryType
import com.example.data.Project
import com.example.data.QuotationEngine
import com.example.data.QuotationRecord
import com.example.data.QuotationStatus
import com.example.data.VisualDesign
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PdfQuotationExporter {

    private const val PAGE_WIDTH = 595 // A4 pt
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun generateAndSharePdf(
        context: Context,
        project: Project,
        building: Building,
        design: VisualDesign?,
        quote: QuotationRecord,
        calc: QuotationEngine.QuotationCalculation,
        previewBitmap: Bitmap? = null
    ): Result<File> {
        return try {
            val file = buildPdfFile(context, project, building, design, quote, calc, previewBitmap)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Quotation ${quote.quoteNumber} — ${project.name}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Please find attached the Walnus Global Ventures finishing quotation (${quote.quoteNumber}) for ${project.name}, ${building.name}."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Quotation PDF"))
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildPdfFile(
        context: Context,
        project: Project,
        building: Building,
        design: VisualDesign?,
        quote: QuotationRecord,
        calc: QuotationEngine.QuotationCalculation,
        previewBitmap: Bitmap? = null
    ): File {
        val currency = CurrencyOption.fromRaw(quote.currency)
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val issueDate = Date()
        val cal = Calendar.getInstance().apply {
            time = issueDate
            add(Calendar.DAY_OF_YEAR, quote.validityDays.toInt().coerceIn(1, 365))
        }
        val validUntil = dateFmt.format(cal.time)
        val geoType = GeometryType.fromRaw(building.geometryType)
        val status = QuotationStatus.fromRaw(quote.status)

        val pdf = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = 0f

        val slate = Color.parseColor("#16222E")
        val brass = Color.parseColor("#C86D3B")
        val teal = Color.parseColor("#1E6F7A")
        val bgWarm = Color.parseColor("#F7F5F0")
        val borderCol = Color.parseColor("#D5CEC2")
        val textDark = Color.parseColor("#141C24")
        val textMuted = Color.parseColor("#54606C")

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = borderCol
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 8.0f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 8.4f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(MARGIN, PAGE_HEIGHT - 34f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 34f, strokePaint)
            mutedPaint.textAlign = Paint.Align.LEFT
            c.drawText("Walnus Global Ventures • SmartView Pro Building Visualisation Studio", MARGIN, PAGE_HEIGHT - 20f, mutedPaint)
            mutedPaint.textAlign = Paint.Align.RIGHT
            c.drawText("${quote.quoteNumber} • Page $pNum", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 20f, mutedPaint)
            mutedPaint.textAlign = Paint.Align.LEFT
        }

        fun newPage() {
            drawFooter(canvas, pageNumber)
            pdf.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = pdf.startPage(pageInfo)
            canvas = page.canvas
            y = 42f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 50f) {
                newPage()
            }
        }

        // --- Header Masthead ---
        fillPaint.color = slate
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, fillPaint)
        fillPaint.color = brass
        canvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 96f, fillPaint)

        canvas.drawText("WALNUS GLOBAL VENTURES", MARGIN, 34f, Paint(mutedPaint).apply {
            color = Color.parseColor("#E59568")
            textSize = 8.5f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText("COMMERCIAL FINISHING QUOTATION", MARGIN, 56f, titlePaint)
        canvas.drawText(
            "SmartView Pro • Building Visualisation Studio",
            MARGIN,
            74f,
            Paint(mutedPaint).apply {
                color = Color.parseColor("#C7D2DC")
                textSize = 9.0f
            }
        )

        // Status pill top-right
        val badgeText = status.label.uppercase(Locale.US)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(quote.quoteNumber, PAGE_WIDTH - MARGIN, 44f, Paint(badgePaint).apply { textSize = 11.5f })
        canvas.drawText(badgeText, PAGE_WIDTH - MARGIN, 60f, Paint(badgePaint).apply { color = Color.parseColor("#E59568") })
        canvas.drawText("Issued: ${dateFmt.format(issueDate)}", PAGE_WIDTH - MARGIN, 75f, Paint(badgePaint).apply {
            color = Color.parseColor("#C7D2DC")
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        })

        y = 114f

        // --- Client, Project & Building Metadata Card ---
        val infoBox = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 76f)
        fillPaint.color = bgWarm
        canvas.drawRoundRect(infoBox, 6f, 6f, fillPaint)
        canvas.drawRoundRect(infoBox, 6f, 6f, strokePaint)

        val colMid = PAGE_WIDTH / 2f
        canvas.drawText("CLIENT & PROJECT", MARGIN + 12f, y + 16f, Paint(sectionPaint).apply { textSize = 7.8f; color = brass })
        canvas.drawText(quote.clientCompany.ifBlank { project.clientCompany.ifBlank { "Client Property" } }, MARGIN + 12f, y + 31f, Paint(bodyPaint).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 9.5f })
        canvas.drawText("Attn: ${quote.clientName.ifBlank { project.clientName.ifBlank { "—" } }}", MARGIN + 12f, y + 44f, bodyPaint)
        canvas.drawText(project.siteAddress.ifBlank { "Site address pending" }, MARGIN + 12f, y + 57f, mutedPaint)
        canvas.drawText("Valid Until: $validUntil", MARGIN + 12f, y + 69f, mutedPaint)

        canvas.drawText("BUILDING & PROPOSAL", colMid + 8f, y + 16f, Paint(sectionPaint).apply { textSize = 7.8f; color = teal })
        canvas.drawText("${project.name} (${project.referenceCode})", colMid + 8f, y + 31f, Paint(bodyPaint).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 9.5f })
        canvas.drawText("Bldg #${building.buildingNumber} — ${building.name}", colMid + 8f, y + 44f, bodyPaint)
        canvas.drawText("Design: ${design?.let { "#${it.designNumber} ${it.name}" } ?: "Custom Surface Schedule"}", colMid + 8f, y + 57f, mutedPaint)
        canvas.drawText("Geometry Basis: ${geoType.label} (${geoType.badge})", colMid + 8f, y + 69f, mutedPaint)

        y += 90f

        // --- Optional Visual Proposal Banner ---
        if (previewBitmap != null) {
            ensureSpace(92f)
            val boxH = 82f
            val imgW = 128f
            val dst = RectF(MARGIN, y, MARGIN + imgW, y + boxH)
            canvas.drawBitmap(previewBitmap, null, dst, null)
            canvas.drawRect(dst, strokePaint)

            val tx = MARGIN + imgW + 14f
            canvas.drawText("PROPOSED FINISH VISUALISATION", tx, y + 16f, Paint(sectionPaint).apply { textSize = 8.2f; color = slate })
            canvas.drawText(design?.styleCategory ?: "Walnus Architectural Finish", tx, y + 31f, Paint(bodyPaint).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) })
            val specLine = design?.coatingSpec?.ifBlank { "Exterior protective masonry coatings per schedule below." }
                ?: "Exterior protective masonry coatings per schedule below."
            drawWrappedText(canvas, specLine, tx, y + 45f, PAGE_WIDTH - MARGIN - tx, 11f, mutedPaint)
            canvas.drawText(
                "Note: Visual concept illustrates aesthetic direction; quantities derive from measured surface records.",
                tx,
                y + boxH - 8f,
                Paint(mutedPaint).apply { textSize = 7.0f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC) }
            )
            y += boxH + 14f
        }

        // --- Surface & Coating Schedule Table ---
        ensureSpace(64f)
        canvas.drawText("1. SURFACE MEASUREMENT & COATING SCHEDULE", MARGIN, y + 10f, sectionPaint)
        y += 18f

        // Table Header
        val tblW = PAGE_WIDTH - (MARGIN * 2)
        fillPaint.color = slate
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, fillPaint)
        val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val colSurface = MARGIN + 6f
        val colArea = MARGIN + 150f
        val colPaint = MARGIN + 206f
        val colPrimer = MARGIN + 310f
        val colLabor = MARGIN + 398f
        val colTotal = PAGE_WIDTH - MARGIN - 6f

        canvas.drawText("SURFACE / FINISH", colSurface, y + 13f, hp)
        canvas.drawText("NET m²", colArea, y + 13f, hp)
        canvas.drawText("TOPCOAT QTY & PACK", colPaint, y + 13f, hp)
        canvas.drawText("PRIMER", colPrimer, y + 13f, hp)
        canvas.drawText("PREP + LABOUR", colLabor, y + 13f, hp)
        hp.textAlign = Paint.Align.RIGHT
        canvas.drawText("LINE COST", colTotal, y + 13f, hp)
        hp.textAlign = Paint.Align.LEFT
        y += 20f

        calc.lines.forEachIndexed { idx, line ->
            ensureSpace(34f)
            val rowH = 30f
            fillPaint.color = if (idx % 2 == 0) Color.WHITE else bgWarm
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, fillPaint)
            canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, strokePaint)

            // Color swatch chip
            val swColor = try { Color.parseColor(line.colorHex) } catch (_: Exception) { slate }
            fillPaint.color = swColor
            canvas.drawRect(colSurface, y + 6f, colSurface + 8f, y + 16f, fillPaint)
            canvas.drawRect(colSurface, y + 6f, colSurface + 8f, y + 16f, strokePaint)

            canvas.drawText(line.surfaceName.take(26), colSurface + 12f, y + 13f, Paint(bodyPaint).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 7.8f })
            canvas.drawText("${line.colorName} • ${line.coatCount}c ${line.finishLabel}".take(32), colSurface + 12f, y + 23f, Paint(mutedPaint).apply { textSize = 6.9f })

            canvas.drawText(QuotationEngine.formatNumber(line.netAreaSqm), colArea, y + 13f, monoBoldPaint)
            canvas.drawText("${line.confidence.name} conf.", colArea, y + 23f, Paint(mutedPaint).apply { textSize = 6.8f })

            canvas.drawText("${QuotationEngine.formatNumber(line.billedPaintLitres)} L (${line.orderedPaintPack.format()})".take(22), colPaint, y + 13f, monoPaint)
            canvas.drawText(QuotationEngine.formatMoney(line.paintCost, currency) + " • ${line.coverageRateSqmPerL} m²/L", colPaint, y + 23f, Paint(mutedPaint).apply { textSize = 6.7f })

            if (line.primerRequired) {
                canvas.drawText("${QuotationEngine.formatNumber(line.billedPrimerLitres)} L", colPrimer, y + 13f, monoPaint)
                canvas.drawText(QuotationEngine.formatMoney(line.primerCost, currency), colPrimer, y + 23f, Paint(mutedPaint).apply { textSize = 6.7f })
            } else {
                canvas.drawText("None", colPrimer, y + 16f, mutedPaint)
            }

            val laborTotal = line.prepCost + line.paintingLaborCost + line.primerLaborCost
            canvas.drawText(QuotationEngine.formatMoney(laborTotal, currency), colLabor, y + 16f, monoPaint)

            monoBoldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(QuotationEngine.formatMoney(line.lineSubtotal, currency), colTotal, y + 16f, monoBoldPaint)
            monoBoldPaint.textAlign = Paint.Align.LEFT
            y += rowH
        }
        canvas.drawRect(MARGIN, y - (calc.lines.size * 30f) - 20f, MARGIN + tblW, y, strokePaint)
        y += 16f

        // --- Commercial Summary & Material Totals ---
        ensureSpace(172f)
        canvas.drawText("2. COMMERCIAL SUMMARY", MARGIN, y + 10f, sectionPaint)
        y += 18f

        val leftW = 240f
        val leftBox = RectF(MARGIN, y, MARGIN + leftW, y + 134f)
        fillPaint.color = bgWarm
        canvas.drawRoundRect(leftBox, 6f, 6f, fillPaint)
        canvas.drawRoundRect(leftBox, 6f, 6f, strokePaint)

        canvas.drawText("QUANTITY & PROGRAMME SUMMARY", MARGIN + 10f, y + 16f, Paint(sectionPaint).apply { textSize = 7.6f; color = teal })
        val qtyItems = listOf(
            "Total Gross Area" to "${QuotationEngine.formatNumber(calc.totalGrossAreaSqm)} m²",
            "Openings Deductions" to "-${QuotationEngine.formatNumber(calc.totalDeductionsSqm)} m²",
            "Net Paintable Area" to "${QuotationEngine.formatNumber(calc.totalNetAreaSqm)} m²",
            "Topcoat (${if (calc.usePackRounding) "Packed" else "Exact"})" to "${QuotationEngine.formatNumber(calc.billedTopcoatLitres)} L",
            "Primer (${if (calc.usePackRounding) "Packed" else "Exact"})" to "${QuotationEngine.formatNumber(calc.billedPrimerLitres)} L",
            "Est. Crew Duration" to "${QuotationEngine.formatNumber(calc.estimatedCrewDays)} days",
            "Unit Rate / m²" to QuotationEngine.formatMoney(calc.costPerSqm, currency)
        )
        var qy = y + 32f
        qtyItems.forEach { (k, v) ->
            canvas.drawText(k, MARGIN + 10f, qy, mutedPaint)
            monoBoldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(v, MARGIN + leftW - 10f, qy, monoBoldPaint)
            monoBoldPaint.textAlign = Paint.Align.LEFT
            qy += 14.5f
        }

        // Right financial table
        val rx = MARGIN + leftW + 18f
        val rEnd = PAGE_WIDTH - MARGIN
        val finRows = mutableListOf(
            "Topcoat Paint Materials" to QuotationEngine.formatMoney(calc.totalTopcoatCost, currency),
            "Primer & Sealer Materials" to QuotationEngine.formatMoney(calc.totalPrimerCost, currency),
            "Surface Preparation (Condition-Adj.)" to QuotationEngine.formatMoney(calc.totalSurfacePrepCost, currency),
            "Painting & Primer Application Labour" to QuotationEngine.formatMoney(calc.totalPaintingLaborCost + calc.totalPrimerLaborCost, currency),
            "Equipment, Scaffolding & Access" to QuotationEngine.formatMoney(calc.equipmentCost, currency),
            "Transport & Mobilisation" to QuotationEngine.formatMoney(calc.transportCost, currency),
            "Sundries (Masking, Rollers, Tapes)" to QuotationEngine.formatMoney(calc.sundriesCost, currency),
            "Direct Cost Subtotal" to QuotationEngine.formatMoney(calc.directCostSubtotal, currency),
            "Contractor Margin (${QuotationEngine.formatNumber(calc.marginPercent)}%)" to QuotationEngine.formatMoney(calc.marginAmount, currency)
        )
        if (calc.discountPercent > 0.0) {
            finRows.add("Discount (${QuotationEngine.formatNumber(calc.discountPercent)}%)" to "-${QuotationEngine.formatMoney(calc.discountAmount, currency)}")
        }
        finRows.add("Tax / VAT (${QuotationEngine.formatNumber(calc.taxPercent)}%)" to QuotationEngine.formatMoney(calc.taxAmount, currency))

        var fy = y + 10f
        finRows.forEachIndexed { i, (label, value) ->
            val isSub = label.startsWith("Direct Cost")
            canvas.drawText(label, rx, fy, if (isSub) Paint(bodyPaint).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) } else mutedPaint)
            val vp = if (isSub) monoBoldPaint else monoPaint
            vp.textAlign = Paint.Align.RIGHT
            canvas.drawText(value, rEnd, fy, vp)
            vp.textAlign = Paint.Align.LEFT
            fy += 11.8f
            if (isSub || i == finRows.lastIndex) {
                canvas.drawLine(rx, fy - 7f, rEnd, fy - 7f, strokePaint)
            }
        }

        // Grand total highlight bar
        val gtBox = RectF(rx - 6f, fy - 1f, rEnd + 2f, fy + 26f)
        fillPaint.color = slate
        canvas.drawRoundRect(gtBox, 5f, 5f, fillPaint)
        canvas.drawText("TOTAL QUOTATION (${currency.code})", rx + 4f, fy + 16f, Paint(sectionPaint).apply { color = Color.WHITE; textSize = 9.0f })
        canvas.drawText(QuotationEngine.formatMoney(calc.grandTotal, currency), rEnd - 6f, fy + 16.5f, Paint(monoBoldPaint).apply {
            color = Color.parseColor("#F5C3A2")
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
        })

        y += 156f

        // --- Assumptions & Terms ---
        ensureSpace(125f)
        canvas.drawText("3. RECORDED ASSUMPTIONS & TERMS", MARGIN, y + 10f, sectionPaint)
        y += 18f
        y = drawWrappedText(canvas, quote.assumptionsNote, MARGIN, y + 6f, tblW, 10.5f, mutedPaint) + 8f
        y = drawWrappedText(canvas, quote.termsText, MARGIN, y + 4f, tblW, 10.5f, bodyPaint) + 18f

        // --- Client Approval & Authorisation Block ---
        ensureSpace(74f)
        val sigBox = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 62f)
        fillPaint.color = Color.WHITE
        canvas.drawRoundRect(sigBox, 6f, 6f, fillPaint)
        canvas.drawRoundRect(sigBox, 6f, 6f, strokePaint)

        canvas.drawText("4. CLIENT APPROVAL & AUTHORISATION", MARGIN + 12f, y + 15f, Paint(sectionPaint).apply { textSize = 8.0f; color = slate })
        val approvedLabel = if (status == QuotationStatus.APPROVED && quote.approvedByName.isNotBlank()) {
            "SIGNED OFF BY: ${quote.approvedByName} — ${quote.approvalNote.ifBlank { "Approved" }}"
        } else {
            "Authorised Client Signature: ________________________     Date: _______________"
        }
        canvas.drawText(approvedLabel, MARGIN + 12f, y + 36f, bodyPaint)
        canvas.drawText("Prepared by: Walnus Global Ventures • SmartView Pro Building Visualisation Studio", MARGIN + 12f, y + 51f, mutedPaint)

        drawFooter(canvas, pageNumber)
        pdf.finishPage(page)

        val outDir = File(context.cacheDir, "quotations").apply { mkdirs() }
        val safeName = quote.quoteNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(outDir, "${safeName}.pdf")
        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    fun shareQuotationSummaryText(
        context: Context,
        project: Project,
        building: Building,
        quote: QuotationRecord,
        calc: QuotationEngine.QuotationCalculation
    ) {
        val currency = CurrencyOption.fromRaw(quote.currency)
        val sb = StringBuilder()
        sb.appendLine("WALNUS GLOBAL VENTURES — SMARTVIEW PRO")
        sb.appendLine("Commercial Finishing Quotation: ${quote.quoteNumber}")
        sb.appendLine("Project: ${project.name} (${project.referenceCode})")
        sb.appendLine("Building: #${building.buildingNumber} ${building.name}")
        sb.appendLine("Client: ${quote.clientCompany.ifBlank { project.clientCompany }} (${quote.clientName.ifBlank { project.clientName }})")
        sb.appendLine("Status: ${QuotationStatus.fromRaw(quote.status).label}")
        sb.appendLine("----------------------------------------")
        calc.lines.forEach { l ->
            sb.appendLine("• ${l.surfaceName} (${QuotationEngine.formatNumber(l.netAreaSqm)} m²)")
            sb.appendLine("  ${l.colorName} | ${l.coatingName} (${l.coatCount}c) -> ${QuotationEngine.formatNumber(l.billedPaintLitres)}L [${l.orderedPaintPack.format()}]")
            if (l.primerRequired) {
                sb.appendLine("  Primer: ${l.primerName} -> ${QuotationEngine.formatNumber(l.billedPrimerLitres)}L")
            }
            sb.appendLine("  Line Total: ${QuotationEngine.formatMoney(l.lineSubtotal, currency)}")
        }
        sb.appendLine("----------------------------------------")
        sb.appendLine("Net Paintable Area: ${QuotationEngine.formatNumber(calc.totalNetAreaSqm)} m²")
        sb.appendLine("Topcoat Total: ${QuotationEngine.formatNumber(calc.billedTopcoatLitres)} L | ${QuotationEngine.formatMoney(calc.totalTopcoatCost, currency)}")
        sb.appendLine("Primer Total: ${QuotationEngine.formatNumber(calc.billedPrimerLitres)} L | ${QuotationEngine.formatMoney(calc.totalPrimerCost, currency)}")
        sb.appendLine("Prep & Labour: ${QuotationEngine.formatMoney(calc.totalLaborAndPrepCost, currency)} (Est. ${QuotationEngine.formatNumber(calc.estimatedCrewDays)} crew days)")
        sb.appendLine("Equipment/Transport/Sundries: ${QuotationEngine.formatMoney(calc.totalLogisticsCost, currency)}")
        sb.appendLine("Margin (${QuotationEngine.formatNumber(calc.marginPercent)}%): ${QuotationEngine.formatMoney(calc.marginAmount, currency)}")
        if (calc.discountPercent > 0) sb.appendLine("Discount: -${QuotationEngine.formatMoney(calc.discountAmount, currency)}")
        sb.appendLine("Tax (${QuotationEngine.formatNumber(calc.taxPercent)}%): ${QuotationEngine.formatMoney(calc.taxAmount, currency)}")
        sb.appendLine("GRAND TOTAL: ${QuotationEngine.formatMoney(calc.grandTotal, currency)}")
        sb.appendLine("Rate per m²: ${QuotationEngine.formatMoney(calc.costPerSqm, currency)}")

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Quotation ${quote.quoteNumber} — ${project.name}")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(intent, "Share Quotation Summary"))
    }

    fun exportDiagnosticsReport(context: Context, events: List<DiagnosticEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            // Strictly excludes secrets, API keys, emails, and customer PII
            arr.put(
                JSONObject().apply {
                    put("projectId", e.projectId)
                    put("buildingId", e.buildingId)
                    put("jobId", e.jobId)
                    put("status", e.status)
                    put("provider", e.provider)
                    put("model", e.model)
                    put("detail", e.detail)
                    put("payloadBytes", e.payloadBytes)
                    put("durationMs", e.durationMs)
                    put("httpStatus", e.httpStatus)
                    put("retryable", e.retryable)
                    put("timestamp", e.createdAt?.toDate()?.toString() ?: "")
                }
            )
        }
        val root = JSONObject().apply {
            put("app", "SmartView Pro - Building Visualisation Studio")
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
            put("redactedSecrets", true)
            put("events", arr)
        }
        val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val file = File(dir, "smartview_diagnostics.json")
        file.writeText(root.toString(2))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "SmartView Pro Diagnostics Export (Secret-Free)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Diagnostics"))
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ): Float {
        var y = startY
        val bounds = Rect()
        text.split("\n").forEach { paragraph ->
            if (paragraph.isBlank()) {
                y += lineHeight * 0.5f
                return@forEach
            }
            val words = paragraph.split(" ")
            var line = ""
            words.forEach { w ->
                val test = if (line.isEmpty()) w else "$line $w"
                paint.getTextBounds(test, 0, test.length, bounds)
                if (paint.measureText(test) > maxWidth && line.isNotEmpty()) {
                    canvas.drawText(line, x, y, paint)
                    y += lineHeight
                    line = w
                } else {
                    line = test
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line, x, y, paint)
                y += lineHeight
            }
        }
        return y
    }
}
