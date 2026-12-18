package ir.sahebzaman.autoservice.test

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class PdfPrintAdapter(private val file: File, private val docName: String) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?
    ) {
        if (cancellationSignal != null && cancellationSignal.isCanceled) {
            callback?.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(docName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?
    ) {
        try {
            FileInputStream(file).use { input ->
                FileOutputStream(destination!!.fileDescriptor).use { out ->
                    input.copyTo(out)
                }
            }
            callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback?.onWriteFailed(e.message)
        }
    }
}

object InvoicePdf {
    private const val W = 595
    private const val H = 842
    private const val RIGHT = 559f
    private const val LEFT = 36f
    private val BLUE = 0xFF0D47A1.toInt()

    private fun p(
        size: Float,
        bold: Boolean = false,
        color: Int = Color.BLACK,
        align: Paint.Align = Paint.Align.RIGHT
    ): Paint {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.textSize = size
        paint.color = color
        paint.textAlign = align
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        return paint
    }

    private fun fit(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var t = text
        while (t.isNotEmpty() && paint.measureText(t + "…") > maxW) t = t.dropLast(1)
        return t + "…"
    }

    fun create(ctx: Context, inv: Invoice, c: Customer?): File {
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
        var canvas: Canvas = page.canvas
        var y = 40f

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        linePaint.style = Paint.Style.STROKE
        linePaint.strokeWidth = 0.8f
        linePaint.color = Color.DKGRAY
        val fillPaint = Paint()
        fillPaint.style = Paint.Style.FILL
        fillPaint.color = 0xFFE3EAF5.toInt()

        val edges = floatArrayOf(559f, 524f, 320f, 258f, 152f, 36f)

        fun drawRow(cells: List<String>, paint: Paint, h: Float, filled: Boolean) {
            if (filled) canvas.drawRect(LEFT, y, RIGHT, y + h, fillPaint)
            canvas.drawRect(LEFT, y, RIGHT, y + h, linePaint)
            for (i in 1 until edges.size - 1) {
                canvas.drawLine(edges[i], y, edges[i], y + h, linePaint)
            }
            for (i in cells.indices) {
                val maxW = edges[i] - edges[i + 1] - 8f
                canvas.drawText(fit(cells[i], paint, maxW), edges[i] - 4f, y + h - 8f, paint)
            }
            y += h
        }

        val headPaint = p(11f, true)
        val cellPaint = p(11f)

        fun tableHeader() {
            drawRow(listOf("ردیف", "شرح خدمات", "تعداد", "قیمت واحد", "مبلغ"), headPaint, 24f, true)
        }

        fun newPage(withHeader: Boolean) {
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page.canvas
            y = 40f
            if (withHeader) tableHeader()
        }

        // سربرگ
        val center = W / 2f
        canvas.drawText("اتوسرویس صاحب الزمان", center, y + 22f, p(24f, true, BLUE, Paint.Align.CENTER))
        y += 38f
        canvas.drawText("شماره تماس: " + fa("09130759970"), center, y, p(12f, false, Color.BLACK, Paint.Align.CENTER))
        y += 18f
        canvas.drawText("آدرس: فین بزرگ، جنب هادی ۱۷", center, y, p(12f, false, Color.BLACK, Paint.Align.CENTER))
        y += 12f
        canvas.drawLine(LEFT, y, RIGHT, y, linePaint)
        y += 24f
        canvas.drawText("فاکتور خدمات", center, y, p(16f, true, Color.BLACK, Paint.Align.CENTER))
        y += 26f

        // مشخصات
        val info = p(12f)
        fun infoRow(a: String, b: String) {
            canvas.drawText(fit(a, info, 240f), RIGHT, y, info)
            canvas.drawText(fit(b, info, 240f), 300f, y, info)
            y += 20f
        }
        infoRow("شماره فاکتور: " + fa(inv.number.toString()), "تاریخ: " + fa(inv.date))
        infoRow("مشتری: " + (c?.name ?: "—"), "موبایل: " + fa(c?.phone ?: ""))
        infoRow("خودرو: " + (c?.carType ?: "") + " " + (c?.carModel ?: ""), "پلاک: " + fa(c?.plate ?: ""))
        if (inv.km.isNotEmpty()) {
            infoRow("کیلومتر: " + fa(inv.km), if (inv.nextKm.isNotEmpty()) "کیلومتر بعدی: " + fa(inv.nextKm) else "")
        }
        y += 6f

        // جدول
        tableHeader()
        var idx = 1
        for (item in inv.items) {
            if (y + 24f > H - 60f) newPage(true)
            drawRow(
                listOf(
                    fa(idx.toString()), item.name, fa(item.qty.toString()),
                    num(item.unitPrice), num(item.total)
                ),
                cellPaint, 24f, false
            )
            idx++
        }
        y += 16f

        if (y > H - 270f) newPage(false)

        // جمع‌ها
        val labelPaint = p(12f)
        val boldPaint = p(13f, true)
        fun totalRow(label: String, value: String, bold: Boolean, color: Int = Color.BLACK) {
            val lp = if (bold) boldPaint else labelPaint
            lp.color = color
            canvas.drawText(label, 316f, y, lp)
            canvas.drawText(fit(value, lp, 130f), 148f, y, lp)
            lp.color = Color.BLACK
            y += 20f
        }
        val totalsTop = y
        totalRow("جمع خدمات:", money(inv.subtotal), false)
        totalRow("تخفیف:", money(inv.discount), false)
        totalRow("مبلغ نهایی:", money(inv.finalAmount), true)
        totalRow("پرداخت‌شده:", money(inv.paid), false)
        totalRow("مانده بدهی:", money(inv.balance), true, if (inv.balance > 0) 0xFFB00020.toInt() else Color.BLACK)

        if (inv.notes.isNotEmpty()) {
            val notePaint = p(11f)
            canvas.drawText(fit("توضیحات: " + inv.notes, notePaint, 230f), RIGHT, totalsTop + 6f, notePaint)
        }

        // مهر متنی
        val cx = 130f
        val cy = y + 50f
        canvas.save()
        canvas.rotate(-8f, cx, cy)
        val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        stampPaint.style = Paint.Style.STROKE
        stampPaint.strokeWidth = 2.5f
        stampPaint.color = BLUE
        canvas.drawRoundRect(RectF(cx - 85f, cy - 32f, cx + 85f, cy + 32f), 10f, 10f, stampPaint)
        val st = p(15f, true, BLUE, Paint.Align.CENTER)
        canvas.drawText("اتوسرویس", cx, cy - 4f, st)
        canvas.drawText("صاحب الزمان", cx, cy + 18f, st)
        canvas.restore()

        canvas.drawText(
            "از اعتماد شما سپاسگزاریم",
            center, cy + 80f, p(11f, false, Color.GRAY, Paint.Align.CENTER)
        )

        doc.finishPage(page)
        val dir = File(ctx.cacheDir, "invoices")
        dir.mkdirs()
        val file = File(dir, "invoice-" + inv.number + ".pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun share(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val i = Intent(Intent.ACTION_SEND)
        i.type = "application/pdf"
        i.putExtra(Intent.EXTRA_STREAM, uri)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "اشتراک‌گذاری فاکتور"))
    }

    fun saveToDownloads(ctx: Context, file: File): Boolean {
        val values = ContentValues()
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
        values.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AutoService")
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        val out = ctx.contentResolver.openOutputStream(uri) ?: return false
        out.use { o ->
            FileInputStream(file).use { it.copyTo(o) }
        }
        return true
    }

    fun print(ctx: Context, file: File, jobName: String) {
        val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
        pm.print(jobName, PdfPrintAdapter(file, jobName), null)
    }
}
