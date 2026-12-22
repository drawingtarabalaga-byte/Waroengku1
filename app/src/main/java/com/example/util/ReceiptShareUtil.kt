package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.i18n.AppStrings
import com.example.data.model.CartItem
import com.example.data.model.SharePriceMode
import com.example.data.model.WarungProfile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ReceiptShareUtil {

    fun buildReceiptText(
        profile: WarungProfile?,
        items: List<CartItem>,
        priceMode: SharePriceMode,
        strings: AppStrings,
        languageCode: String
    ): String {
        val sb = StringBuilder()
        val warung = profile?.businessName?.ifBlank { strings.appName } ?: strings.appName
        val divider = "────────────────────────"
        sb.appendLine(warung.uppercase())
        if (!profile?.phoneNumber.isNullOrBlank()) {
            sb.appendLine("HP: ${profile?.phoneNumber}")
        }
        sb.appendLine(formatReceiptDate(languageCode = languageCode))
        sb.appendLine(divider)
        sb.appendLine(strings.receiptTitle)
        if (priceMode == SharePriceMode.WITHOUT_PRICES) {
            sb.appendLine("(${strings.receiptNoPriceNote})")
        }
        sb.appendLine(divider)

        var grandTotal = 0L
        var totalUnits = 0L
        items.forEachIndexed { idx, item ->
            val mark = if (item.checked) "✓ " else ""
            totalUnits += item.quantity
            if (priceMode == SharePriceMode.WITH_PRICES) {
                grandTotal += item.subtotal
                sb.appendLine("${idx + 1}. $mark${item.productName}")
                val qtyExpr = formatReceiptMultiplier(item.quantity, item.unit)
                sb.appendLine("   $qtyExpr × ${formatRupiah(item.unitPrice)} = ${formatRupiah(item.subtotal)}")
            } else {
                val qtyLabel = formatQuantityWithUnit(item.quantity, item.unit)
                sb.appendLine("${idx + 1}. $mark${item.productName}  ($qtyLabel)")
            }
        }

        sb.appendLine(divider)
        sb.appendLine("${strings.receiptItemsCount}: ${items.size} (${totalUnits} unit)")
        if (priceMode == SharePriceMode.WITH_PRICES) {
            sb.appendLine("${strings.receiptTotalLabel}: ${formatRupiah(grandTotal)}")
        }
        sb.appendLine(divider)
        sb.appendLine(strings.receiptFooter)
        return sb.toString().trimEnd()
    }

    fun copyTextToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareText(context: Context, text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareToWhatsApp(context: Context, text: String, title: String): Boolean {
        val pm = context.packageManager
        val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
        val target = waPackages.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
        return if (target != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(target)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(intent)
            true
        } else {
            shareText(context, text, title)
            false
        }
    }

    private fun sharedDir(context: Context): File {
        val dir = File(context.cacheDir, "shared")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getShareUri(context: Context, file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareTxtFile(
        context: Context,
        text: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val file = File(sharedDir(context), "waroengku_belanja_${System.currentTimeMillis()}.txt")
        file.writeText(text, Charsets.UTF_8)
        val uri = getShareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun renderReceiptBitmap(
        profile: WarungProfile?,
        items: List<CartItem>,
        priceMode: SharePriceMode,
        strings: AppStrings,
        languageCode: String
    ): Bitmap {
        val width = 800
        val pad = 56f
        val lineHeight = 38f
        val headerHeight = 250f
        val rowHeight = if (priceMode == SharePriceMode.WITH_PRICES) 78f else 52f
        val footerHeight = if (priceMode == SharePriceMode.WITH_PRICES) 220f else 170f
        val height = (headerHeight + items.size * rowHeight + footerHeight).toInt().coerceAtLeast(520)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Subtle warm paper background
        canvas.drawColor(Color.parseColor("#F4F7F5"))
        val cardRect = RectF(24f, 24f, width - 24f, height - 24f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)

        // Emerald top ribbon
        val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F6B4E") }
        canvas.drawRoundRect(RectF(24f, 24f, width - 24f, 44f), 20f, 20f, ribbonPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B4E")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#42544C")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15201B")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15201B")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#42544C")
            textSize = 23f
            typeface = Typeface.MONOSPACE
        }
        val monoRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15201B")
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B5C8BF")
            strokeWidth = 2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }

        var y = 104f
        val warung = profile?.businessName?.ifBlank { strings.appName } ?: strings.appName
        canvas.drawText(warung.uppercase(), width / 2f, y, titlePaint)
        y += 38f
        if (!profile?.phoneNumber.isNullOrBlank()) {
            canvas.drawText("HP: ${profile?.phoneNumber}", width / 2f, y, subPaint)
            y += 32f
        }
        canvas.drawText(formatReceiptDate(languageCode = languageCode), width / 2f, y, subPaint)
        y += 28f
        canvas.drawLine(pad, y, width - pad, y, dashPaint)
        y += 38f
        val labelPaint = Paint(subPaint).apply {
            color = Color.parseColor("#C96A0A")
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerLabel = if (priceMode == SharePriceMode.WITH_PRICES) {
            strings.receiptTitle
        } else {
            "${strings.receiptTitle} • ${strings.receiptNoPriceNote}"
        }
        canvas.drawText(headerLabel, width / 2f, y, labelPaint)
        y += 22f
        canvas.drawLine(pad, y, width - pad, y, dashPaint)
        y += 40f

        var total = 0L
        var totalUnits = 0L
        items.forEachIndexed { idx, item ->
            totalUnits += item.quantity
            val mark = if (item.checked) "✓ " else ""
            val name = "${idx + 1}. $mark${item.productName}".take(34)
            canvas.drawText(name, pad, y, boldBodyPaint)
            if (priceMode == SharePriceMode.WITH_PRICES) {
                total += item.subtotal
                y += 32f
                val qtyExpr = formatReceiptMultiplier(item.quantity, item.unit)
                canvas.drawText("$qtyExpr × ${formatRupiah(item.unitPrice)}", pad + 26f, y, monoPaint)
                canvas.drawText(formatRupiah(item.subtotal), width - pad, y, monoRightPaint)
                y += 46f
            } else {
                canvas.drawText(formatQuantityWithUnit(item.quantity, item.unit), width - pad, y, monoRightPaint)
                y += 52f
            }
        }

        canvas.drawLine(pad, y - 10f, width - pad, y - 10f, dashPaint)
        y += lineHeight

        canvas.drawText(strings.receiptItemsCount, pad, y, bodyPaint)
        canvas.drawText("${items.size} (${totalUnits} unit)", width - pad, y, monoRightPaint)
        y += 44f

        if (priceMode == SharePriceMode.WITH_PRICES) {
            val totalLabelPaint = Paint(boldBodyPaint).apply {
                textSize = 32f
                color = Color.parseColor("#0F6B4E")
            }
            val totalValuePaint = Paint(monoRightPaint).apply {
                textSize = 32f
                color = Color.parseColor("#0F6B4E")
            }
            canvas.drawText(strings.receiptTotalLabel, pad, y, totalLabelPaint)
            canvas.drawText(formatRupiah(total), width - pad, y, totalValuePaint)
            y += 48f
        }

        canvas.drawLine(pad, y - 8f, width - pad, y - 8f, dashPaint)
        y += 40f
        canvas.drawText(strings.receiptFooter, width / 2f, y, subPaint)
        return bitmap
    }

    fun shareImageReceipt(
        context: Context,
        profile: WarungProfile?,
        items: List<CartItem>,
        priceMode: SharePriceMode,
        strings: AppStrings,
        languageCode: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val bitmap = renderReceiptBitmap(profile, items, priceMode, strings, languageCode)
        val file = File(sharedDir(context), "waroengku_nota_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = getShareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun createPdfReceiptFile(
        context: Context,
        profile: WarungProfile?,
        items: List<CartItem>,
        priceMode: SharePriceMode,
        strings: AppStrings,
        languageCode: String
    ): File {
        val doc = PdfDocument()
        val pageWidth = 420
        val pageHeight = (260 + items.size * (if (priceMode == SharePriceMode.WITH_PRICES) 44 else 28) + 140)
            .coerceAtLeast(420)
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B4E")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#42544C")
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }
        val bodyBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15201B")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#42544C")
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        val monoRight = Paint(monoPaint).apply {
            color = Color.parseColor("#15201B")
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#C8D7CF")
            strokeWidth = 1f
        }

        val pad = 28f
        var y = 46f
        val warung = profile?.businessName?.ifBlank { strings.appName } ?: strings.appName
        canvas.drawText(warung.uppercase(), pageWidth / 2f, y, titlePaint)
        y += 20f
        if (!profile?.phoneNumber.isNullOrBlank()) {
            canvas.drawText("HP: ${profile?.phoneNumber}", pageWidth / 2f, y, subPaint)
            y += 16f
        }
        canvas.drawText(formatReceiptDate(languageCode = languageCode), pageWidth / 2f, y, subPaint)
        y += 14f
        canvas.drawLine(pad, y, pageWidth - pad, y, linePaint)
        y += 18f
        canvas.drawText(
            if (priceMode == SharePriceMode.WITH_PRICES) strings.receiptTitle
            else "${strings.receiptTitle} (${strings.receiptNoPriceNote})",
            pageWidth / 2f, y, subPaint
        )
        y += 12f
        canvas.drawLine(pad, y, pageWidth - pad, y, linePaint)
        y += 22f

        var total = 0L
        var totalUnits = 0L
        items.forEachIndexed { idx, item ->
            totalUnits += item.quantity
            val mark = if (item.checked) "✓ " else ""
            canvas.drawText("${idx + 1}. $mark${item.productName}".take(34), pad, y, bodyBold)
            if (priceMode == SharePriceMode.WITH_PRICES) {
                total += item.subtotal
                y += 16f
                val qtyExpr = formatReceiptMultiplier(item.quantity, item.unit)
                canvas.drawText("$qtyExpr × ${formatRupiah(item.unitPrice)}", pad + 14f, y, monoPaint)
                canvas.drawText(formatRupiah(item.subtotal), pageWidth - pad, y, monoRight)
                y += 26f
            } else {
                canvas.drawText(formatQuantityWithUnit(item.quantity, item.unit), pageWidth - pad, y, monoRight)
                y += 26f
            }
        }

        canvas.drawLine(pad, y - 6f, pageWidth - pad, y - 6f, linePaint)
        y += 18f
        canvas.drawText(strings.receiptItemsCount, pad, y, monoPaint)
        canvas.drawText("${items.size} (${totalUnits} unit)", pageWidth - pad, y, monoRight)
        y += 22f
        if (priceMode == SharePriceMode.WITH_PRICES) {
            val totalPaint = Paint(bodyBold).apply {
                textSize = 15f
                color = Color.parseColor("#0F6B4E")
            }
            val totalVal = Paint(monoRight).apply {
                textSize = 15f
                color = Color.parseColor("#0F6B4E")
            }
            canvas.drawText(strings.receiptTotalLabel, pad, y, totalPaint)
            canvas.drawText(formatRupiah(total), pageWidth - pad, y, totalVal)
            y += 24f
        }
        canvas.drawLine(pad, y - 6f, pageWidth - pad, y - 6f, linePaint)
        y += 20f
        canvas.drawText(strings.receiptFooter, pageWidth / 2f, y, subPaint)

        doc.finishPage(page)
        val file = File(sharedDir(context), "waroengku_nota_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    fun sharePdfReceipt(
        context: Context,
        profile: WarungProfile?,
        items: List<CartItem>,
        priceMode: SharePriceMode,
        strings: AppStrings,
        languageCode: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val file = createPdfReceiptFile(context, profile, items, priceMode, strings, languageCode)
        val uri = getShareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun printReceipt(
        context: Context,
        profile: WarungProfile?,
        items: List<CartItem>,
        priceMode: SharePriceMode,
        strings: AppStrings,
        languageCode: String
    ): Result<Unit> = runCatching {
        val pdfFile = createPdfReceiptFile(context, profile, items, priceMode, strings, languageCode)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "Waroengku_${profile?.businessName?.ifBlank { "Nota" } ?: "Nota"}"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("waroengku_nota.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
