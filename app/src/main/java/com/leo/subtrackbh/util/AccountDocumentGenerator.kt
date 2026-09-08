package com.leo.subtrackbh.util

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.leo.subtrackbh.R
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.InvoiceEntity
import com.leo.subtrackbh.core.data.local.entity.ReceiptEntity
import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import java.io.File

object AccountDocumentGenerator {
    fun createReceipt(
        context: Context,
        subscriber: SubscriberEntity,
        planName: String,
        summary: BillingSummary,
        payment: PaymentEntity,
        receipt: ReceiptEntity? = null,
        templateBody: String? = null
    ): Uri {
        val templateLines = templateBody
            ?.takeIf { it.isNotBlank() }
            ?.let { renderReceiptTemplate(it, subscriber, planName, summary, payment) }
            .orEmpty()
        return createReceiptPdf(
            context = context,
            filename = "receipt-${receipt?.receiptNumber ?: payment.id}.pdf",
            subscriber = subscriber,
            planName = planName,
            summary = summary,
            payment = payment,
            receipt = receipt,
            noteLines = templateLines
        )
    }

    fun createInvoice(
        context: Context,
        subscriber: SubscriberEntity,
        planName: String,
        summary: BillingSummary,
        payments: List<PaymentEntity> = emptyList(),
        windows: List<SubscriptionWindowEntity> = emptyList(),
        invoice: InvoiceEntity? = null,
        templateBody: String? = null
    ): Uri {
        val defaultHeader = listOf(
            "Document number: ${invoice?.invoiceNumber ?: "STATEMENT-${subscriber.id}"}",
            "Subscriber: ${subscriber.fullName}",
            "Room: ${subscriber.roomLabel}",
            "Contact: ${subscriber.phoneNumber.ifBlank { "Not set" }}",
            "Plan: $planName",
            "Date generated: ${DateUtils.formatReadableDateWithYear(System.currentTimeMillis())}",
            "Period: ${DateUtils.billingPeriodLabel(invoice?.billingPeriodStart ?: summary.cycleStartMillis, invoice?.billingPeriodEnd ?: summary.cycleEndMillis)}",
            "Due date: ${DateUtils.formatDate(invoice?.dueAt ?: summary.nextDueDateMillis)}",
            "Current status: ${subscriber.status.name} / ${summary.paymentState.name}",
            "Amount billed: ${CurrencyUtils.format(invoice?.netAmount ?: summary.amountExpected)}",
            "Payment received: ${CurrencyUtils.format(invoice?.amountPaid ?: summary.amountPaid)}",
            "Credit / discount: ${CurrencyUtils.format((invoice?.creditAmount ?: 0.0) + (invoice?.discountAmount ?: summary.amountDiscounted))}",
            "Carried balance: ${CurrencyUtils.format(summary.carriedBalance)}",
            "Balance outstanding: ${CurrencyUtils.format(invoice?.balance ?: summary.amountOwed)}",
            "Document status: ${invoice?.status?.name ?: summary.paymentState.name}"
        )
        val headerLines = templateBody
            ?.takeIf { it.isNotBlank() }
            ?.let { renderInvoiceTemplate(it, subscriber, planName, summary) }
            ?: defaultHeader
        return createStatementPdf(
            context = context,
            filename = "${invoice?.invoiceNumber ?: "statement-${subscriber.id}"}.pdf",
            subscriber = subscriber,
            headerLines = headerLines,
            items = statementItems(windows, payments)
        )
    }

    fun shareIntent(uri: Uri, title: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    private fun createPdf(context: Context, filename: String, lines: List<String>): Uri {
        val dir = File(context.cacheDir, "subtrack_documents").apply { mkdirs() }
        val file = File(dir, filename)
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
        logo?.let {
            canvas.drawBitmap(it, null, RectF(48f, 40f, 108f, 100f), null)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 14f
            color = android.graphics.Color.rgb(20, 24, 36)
        }
        val titlePaint = Paint(paint).apply {
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        var y = 132f
        lines.forEachIndexed { index, line ->
            val activePaint = if (index == 0) titlePaint else paint
            canvas.drawText(line, 48f, y, activePaint)
            y += if (index == 0) 34f else 24f
        }
        document.finishPage(page)
        file.outputStream().use { output -> document.writeTo(output) }
        document.close()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun createReceiptPdf(
        context: Context,
        filename: String,
        subscriber: SubscriberEntity,
        planName: String,
        summary: BillingSummary,
        payment: PaymentEntity,
        receipt: ReceiptEntity?,
        noteLines: List<String>
    ): Uri {
        val dir = File(context.cacheDir, "subtrack_documents").apply { mkdirs() }
        val file = File(dir, filename)
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(420, 620, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = android.graphics.Color.rgb(10, 16, 32)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10.5f
            color = android.graphics.Color.rgb(25, 30, 45)
        }
        val labelPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = android.graphics.Color.rgb(82, 95, 122)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.rgb(0, 229, 255)
        }
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.rgb(246, 249, 255)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = android.graphics.Color.rgb(205, 214, 232)
        }

        canvas.drawRoundRect(RectF(26f, 24f, 394f, 98f), 18f, 18f, accentPaint)
        logo?.let { canvas.drawBitmap(it, null, RectF(38f, 36f, 84f, 82f), null) }
        canvas.drawText(Constants.BUSINESS_NAME, 96f, 56f, titlePaint)
        canvas.drawText("Payment receipt", 98f, 76f, bodyPaint)

        canvas.drawText("Receipt No: ${receipt?.receiptNumber ?: "R-${payment.id}-${payment.paidAt}"}", 28f, 126f, labelPaint)
        canvas.drawText("Date: ${DateUtils.formatReadableDateWithYear(receipt?.receivedAt ?: payment.paidAt)}", 260f, 126f, bodyPaint)

        val rows = listOf(
            "Subscriber" to subscriber.fullName,
            "Room" to subscriber.roomLabel,
            "Contact" to subscriber.phoneNumber.ifBlank { "Not set" },
            "Plan" to planName,
            "Subscription window" to payment.periodLabel,
            "Payment method" to (receipt?.method ?: payment.method).name.replace('_', ' '),
            "Payment received" to CurrencyUtils.format(receipt?.amount ?: payment.amount),
            "Discount recorded" to CurrencyUtils.format(payment.discountAmount),
            "Expected for window" to CurrencyUtils.format(payment.expectedAmount),
            "Balance outstanding" to CurrencyUtils.format(receipt?.balanceAfterPayment ?: payment.balanceAfter),
            "Current account balance" to CurrencyUtils.format(summary.amountOwed)
        ) + listOfNotNull(
            (receipt?.reference ?: payment.reference).takeIf { it.isNotBlank() }?.let { "Reference" to it },
            (receipt?.notes ?: payment.notes).takeIf { it.isNotBlank() }?.let { "Notes" to it }
        )

        var y = 150f
        rows.forEachIndexed { index, row ->
            val top = y
            panelPaint.color = if (index % 2 == 0) {
                android.graphics.Color.rgb(248, 251, 255)
            } else {
                android.graphics.Color.WHITE
            }
            canvas.drawRect(28f, top, 392f, top + 27f, panelPaint)
            canvas.drawRect(28f, top, 392f, top + 27f, strokePaint)
            canvas.drawText(row.first, 38f, top + 18f, labelPaint)
            canvas.drawText(ellipsize(row.second, 182f, bodyPaint), 198f, top + 18f, bodyPaint)
            y += 27f
        }

        if (noteLines.isNotEmpty()) {
            y += 18f
            canvas.drawText("Receipt note", 28f, y, labelPaint)
            y += 18f
            noteLines.take(4).forEach { line ->
                canvas.drawText(ellipsize(line, 330f, bodyPaint), 38f, y, bodyPaint)
                y += 16f
            }
        }

        canvas.drawText("Thank you for your payment.", 28f, 576f, labelPaint)
        canvas.drawText("Generated by SubTrack BH", 28f, 594f, bodyPaint)
        document.finishPage(page)
        file.outputStream().use { output -> document.writeTo(output) }
        document.close()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun createStatementPdf(
        context: Context,
        filename: String,
        subscriber: SubscriberEntity,
        headerLines: List<String>,
        items: List<StatementItem>
    ): Uri {
        val dir = File(context.cacheDir, "subtrack_documents").apply { mkdirs() }
        val file = File(dir, filename)
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val tableBottom = 790f
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = android.graphics.Color.rgb(12, 17, 32)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f
            color = android.graphics.Color.rgb(76, 87, 112)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            color = android.graphics.Color.rgb(20, 24, 36)
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = android.graphics.Color.WHITE
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 7.2f
            color = android.graphics.Color.rgb(18, 24, 38)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = android.graphics.Color.rgb(205, 214, 232)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.rgb(245, 248, 255)
        }
        val headerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.rgb(0, 87, 255)
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = drawStatementHeader(
            canvas = canvas,
            logo = logo,
            subscriber = subscriber,
            headerLines = headerLines,
            titlePaint = titlePaint,
            subtitlePaint = subtitlePaint,
            bodyPaint = bodyPaint,
            margin = margin,
            pageWidth = pageWidth
        )
        y = drawTableHeader(canvas, y, margin, headerFillPaint, headerPaint)

        if (items.isEmpty()) {
            drawTableRow(
                canvas = canvas,
                y = y,
                values = listOf("-", "Info", "-", "No statement rows yet", "-", "-", "-", "-"),
                fillPaint = fillPaint,
                strokePaint = strokePaint,
                cellPaint = cellPaint,
                margin = margin
            )
        } else {
            items.sortedWith(compareBy<StatementItem> { it.dateMillis }.thenBy { it.type }).forEachIndexed { index, item ->
                if (y + 26f > tableBottom) {
                    drawPageFooter(canvas, pageNumber, pageWidth, pageHeight, subtitlePaint)
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = drawStatementHeader(
                        canvas = canvas,
                        logo = logo,
                        subscriber = subscriber,
                        headerLines = headerLines.take(5),
                        titlePaint = titlePaint,
                        subtitlePaint = subtitlePaint,
                        bodyPaint = bodyPaint,
                        margin = margin,
                        pageWidth = pageWidth
                    )
                    y = drawTableHeader(canvas, y, margin, headerFillPaint, headerPaint)
                }
                fillPaint.color = if (index % 2 == 0) {
                    android.graphics.Color.rgb(249, 251, 255)
                } else {
                    android.graphics.Color.WHITE
                }
                y = drawTableRow(
                    canvas = canvas,
                    y = y,
                    values = listOf(
                        DateUtils.formatReadableDate(item.dateMillis),
                        item.type,
                        item.cycle,
                        item.details,
                        item.method,
                        if (item.debit > 0.0) CurrencyUtils.format(item.debit) else "-",
                        if (item.credit > 0.0) CurrencyUtils.format(item.credit) else "-",
                        CurrencyUtils.format(item.balance.coerceAtLeast(0.0))
                    ),
                    fillPaint = fillPaint,
                    strokePaint = strokePaint,
                    cellPaint = cellPaint,
                    margin = margin
                )
            }
        }
        drawPageFooter(canvas, pageNumber, pageWidth, pageHeight, subtitlePaint)
        document.finishPage(page)
        file.outputStream().use { output -> document.writeTo(output) }
        document.close()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun renderReceiptTemplate(
        template: String,
        subscriber: SubscriberEntity,
        planName: String,
        summary: BillingSummary,
        payment: PaymentEntity
    ): List<String> = template
        .replace("{businessName}", Constants.BUSINESS_NAME)
        .replace("{name}", subscriber.fullName)
        .replace("{room}", subscriber.roomLabel)
        .replace("{plan}", planName)
        .replace("{period}", payment.periodLabel)
        .replace("{periodStart}", DateUtils.formatDate(payment.periodStartMillis))
        .replace("{periodEnd}", DateUtils.formatDate(payment.periodEndMillis))
        .replace("{paymentDate}", if (payment.paymentDateSpecified) DateUtils.formatDate(payment.paidAt) else "")
        .replace("{paymentMethod}", payment.method.name)
        .replace("{amountPaid}", CurrencyUtils.format(payment.amount))
        .replace("{discount}", CurrencyUtils.format(payment.discountAmount))
        .replace("{amountExpected}", CurrencyUtils.format(payment.expectedAmount))
        .replace("{balanceAfter}", CurrencyUtils.format(payment.balanceAfter))
        .replace("{amountOwed}", CurrencyUtils.format(summary.amountOwed))
        .replace("{reference}", payment.reference)
        .replace("{notes}", payment.notes)
        .lines()
        .map { it.trimEnd() }
        .filterNot { line -> line.endsWith(":") || line.endsWith(" -") }

    private fun renderInvoiceTemplate(
        template: String,
        subscriber: SubscriberEntity,
        planName: String,
        summary: BillingSummary
    ): List<String> = template
        .replace("{businessName}", Constants.BUSINESS_NAME)
        .replace("{name}", subscriber.fullName)
        .replace("{room}", subscriber.roomLabel)
        .replace("{plan}", planName)
        .replace("{period}", DateUtils.billingPeriodLabel(summary.cycleStartMillis, summary.cycleEndMillis))
        .replace("{periodStart}", DateUtils.formatDate(summary.cycleStartMillis))
        .replace("{periodEnd}", DateUtils.formatDate(summary.cycleEndMillis))
        .replace("{nextDueDate}", DateUtils.formatDate(summary.nextDueDateMillis))
        .replace("{amountExpected}", CurrencyUtils.format(summary.amountExpected))
        .replace("{amountPaid}", CurrencyUtils.format(summary.amountPaid))
        .replace("{discount}", CurrencyUtils.format(summary.amountDiscounted))
        .replace("{carriedBalance}", CurrencyUtils.format(summary.carriedBalance))
        .replace("{amountOwed}", CurrencyUtils.format(summary.amountOwed))
        .replace("{paymentStatus}", summary.paymentState.name)
        .lines()
        .map { it.trimEnd() }
        .filterNot { line -> line.endsWith(":") || line.endsWith(" -") }

    private fun drawStatementHeader(
        canvas: android.graphics.Canvas,
        logo: android.graphics.Bitmap?,
        subscriber: SubscriberEntity,
        headerLines: List<String>,
        titlePaint: Paint,
        subtitlePaint: Paint,
        bodyPaint: Paint,
        margin: Float,
        pageWidth: Int
    ): Float {
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.rgb(0, 229, 255)
        }
        canvas.drawRoundRect(RectF(margin, 28f, pageWidth - margin, 112f), 18f, 18f, brandPaint)
        logo?.let {
            canvas.drawBitmap(it, null, RectF(margin + 14f, 42f, margin + 68f, 96f), null)
        }
        canvas.drawText(Constants.BUSINESS_NAME, margin + 82f, 64f, titlePaint)
        canvas.drawText("Professional subscriber invoice / statement", margin + 84f, 86f, subtitlePaint)
        canvas.drawText("Account: ${subscriber.fullName}", margin, 136f, bodyPaint)

        var y = 154f
        headerLines.take(12).forEachIndexed { index, line ->
            val x = if (index % 2 == 0) margin else 306f
            if (index % 2 == 0 && index > 0) y += 15f
            canvas.drawText(line.take(72), x, y, bodyPaint)
        }
        return y + 28f
    }

    private fun drawTableHeader(
        canvas: android.graphics.Canvas,
        y: Float,
        margin: Float,
        fillPaint: Paint,
        textPaint: Paint
    ): Float {
        val columns = tableColumns(margin)
        val tableWidth = columns.sumOf { it.width.toDouble() }.toFloat()
        canvas.drawRoundRect(RectF(margin, y, margin + tableWidth, y + 24f), 8f, 8f, fillPaint)
        columns.forEach { column ->
            canvas.drawText(column.title, column.x + 4f, y + 15f, textPaint)
        }
        return y + 24f
    }

    private fun drawTableRow(
        canvas: android.graphics.Canvas,
        y: Float,
        values: List<String>,
        fillPaint: Paint,
        strokePaint: Paint,
        cellPaint: Paint,
        margin: Float
    ): Float {
        val rowHeight = 25f
        val columns = tableColumns(margin)
        columns.forEachIndexed { index, column ->
            canvas.drawRect(column.x, y, column.x + column.width, y + rowHeight, fillPaint)
            canvas.drawRect(column.x, y, column.x + column.width, y + rowHeight, strokePaint)
            canvas.drawText(ellipsize(values.getOrElse(index) { "" }, column.width, cellPaint), column.x + 3f, y + 16f, cellPaint)
        }
        return y + rowHeight
    }

    private fun drawPageFooter(
        canvas: android.graphics.Canvas,
        pageNumber: Int,
        pageWidth: Int,
        pageHeight: Int,
        paint: Paint
    ) {
        canvas.drawText("Generated by SubTrack BH", 36f, pageHeight - 30f, paint)
        canvas.drawText("Page $pageNumber", pageWidth - 76f, pageHeight - 30f, paint)
    }

    private fun tableColumns(margin: Float): List<TableColumn> = listOf(
        TableColumn("Date", margin, 50f),
        TableColumn("Type", margin + 50f, 50f),
        TableColumn("Window", margin + 100f, 100f),
        TableColumn("Details", margin + 200f, 90f),
        TableColumn("Method", margin + 290f, 72f),
        TableColumn("Debit", margin + 362f, 48f),
        TableColumn("Credit", margin + 410f, 48f),
        TableColumn("Balance", margin + 458f, 64f)
    )

    private fun ellipsize(value: String, width: Float, paint: Paint): String {
        if (paint.measureText(value) <= width - 6f) return value
        var text = value
        while (text.length > 4 && paint.measureText("$text...") > width - 6f) {
            text = text.dropLast(1)
        }
        return "$text..."
    }

    private fun statementItems(
        windows: List<SubscriptionWindowEntity>,
        payments: List<PaymentEntity>
    ): List<StatementItem> {
        if (windows.isEmpty() && payments.isEmpty()) return emptyList()
        var balance = 0.0
        val windowRows = windows.map { window ->
            StatementItem(
                dateMillis = window.startDateMillis,
                type = "Subscription",
                cycle = SubscriptionLedger.humanCycle(window),
                details = window.planName,
                method = "-",
                debit = window.baseAmount,
                credit = 0.0,
                balance = 0.0
            )
        }
        val paymentRows = payments.map { payment ->
            StatementItem(
                dateMillis = payment.paidAt,
                type = "Payment",
                cycle = payment.periodLabel,
                details = payment.reference.ifBlank { "Payment received" },
                method = payment.method.name,
                debit = 0.0,
                credit = payment.amount + payment.discountAmount,
                balance = 0.0
            )
        }
        return (windowRows + paymentRows)
            .sortedWith(compareBy<StatementItem> { it.dateMillis }.thenBy { it.type })
            .map { item ->
                balance += item.debit
                balance -= item.credit
                item.copy(balance = balance.coerceAtLeast(0.0))
            }
    }

    private data class TableColumn(
        val title: String,
        val x: Float,
        val width: Float
    )

    private data class StatementItem(
        val dateMillis: Long,
        val type: String,
        val cycle: String,
        val details: String,
        val method: String,
        val debit: Double,
        val credit: Double,
        val balance: Double
    )
}
