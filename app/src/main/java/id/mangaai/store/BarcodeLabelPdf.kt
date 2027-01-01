package id.mangaai.store

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import id.mangaai.store.data.ProductEntity
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.OutputStream

/**
 * Creates an A4 sheet containing 24 identical Code 128 labels for one product.
 * If no dedicated barcode was entered, the SKU is encoded as the fallback value.
 */
fun writeProductBarcodeSheet(product: ProductEntity, output: OutputStream) {
    val value = product.barcode?.trim()?.takeIf { it.isNotEmpty() } ?: product.sku
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 18f
    val columns = 3
    val rows = 8
    val cellWidth = (pageWidth - margin * 2) / columns
    val cellHeight = (pageHeight - margin * 2) / rows
    val barcodeMatrix = MultiFormatWriter().encode(value, BarcodeFormat.CODE_128, 420, 120)
    val barcodeBitmap = Bitmap.createBitmap(barcodeMatrix.width, barcodeMatrix.height, Bitmap.Config.ARGB_8888)
    for (x in 0 until barcodeMatrix.width) {
        for (y in 0 until barcodeMatrix.height) {
            barcodeBitmap.setPixel(x, y, if (barcodeMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }

    val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
    val canvas: Canvas = page.canvas
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.LTGRAY
        style = Paint.Style.STROKE
        strokeWidth = 0.7f
    }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textSize = 10f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.DKGRAY
        textSize = 8f
    }
    val barcodePaint = Paint(Paint.FILTER_BITMAP_FLAG)

    for (row in 0 until rows) {
        for (column in 0 until columns) {
            val left = margin + column * cellWidth
            val top = margin + row * cellHeight
            val right = left + cellWidth - 5f
            val bottom = top + cellHeight - 5f
            canvas.drawRect(left, top, right, bottom, borderPaint)
            val maxNameWidth = cellWidth - 18f
            val productName = product.name.take(32)
            canvas.drawText(productName, left + 8f, top + 17f, titlePaint)
            canvas.drawText("SKU: ${product.sku.take(24)}", left + 8f, top + 30f, detailPaint)
            val barcodeWidth = cellWidth - 22f
            val barcodeHeight = 48f
            val scaled = Bitmap.createScaledBitmap(barcodeBitmap, barcodeWidth.toInt(), barcodeHeight.toInt(), false)
            canvas.drawBitmap(scaled, left + 8f, top + 35f, barcodePaint)
            canvas.drawText(value.take(30), left + 8f, top + 94f, detailPaint)
            scaled.recycle()
        }
    }
    document.finishPage(page)
    document.writeTo(output)
    document.close()
    barcodeBitmap.recycle()
}
