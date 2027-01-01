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

/** Creates one A4 page with 24 copies of a single product label. */
fun writeProductBarcodeSheet(product: ProductEntity, output: OutputStream) {
    writeProductBarcodeSheet(List(24) { product }, output)
}

/** Creates a multi-page A4 PDF with one label per product (24 labels per page). */
fun writeProductBarcodeSheet(products: List<ProductEntity>, output: OutputStream) {
    require(products.isNotEmpty()) { "Pilih minimal satu produk." }
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 18f
    val columns = 3
    val rows = 8
    val cellWidth = (pageWidth - margin * 2) / columns
    val cellHeight = (pageHeight - margin * 2) / rows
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

    products.chunked(columns * rows).forEachIndexed { pageIndex, pageProducts ->
        val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create())
        val canvas: Canvas = page.canvas
        pageProducts.forEachIndexed { index, product ->
            val row = index / columns
            val column = index % columns
            val left = margin + column * cellWidth
            val top = margin + row * cellHeight
            val right = left + cellWidth - 5f
            val bottom = top + cellHeight - 5f
            canvas.drawRect(left, top, right, bottom, borderPaint)
            val value = product.barcode?.trim()?.takeIf { it.isNotEmpty() } ?: product.sku
            canvas.drawText(product.name.take(32), left + 8f, top + 17f, titlePaint)
            canvas.drawText("SKU: ${product.sku.take(24)}", left + 8f, top + 30f, detailPaint)
            val matrix = MultiFormatWriter().encode(value, BarcodeFormat.CODE_128, 420, 120)
            val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
            }
            val scaled = Bitmap.createScaledBitmap(bitmap, (cellWidth - 22f).toInt(), 48, false)
            canvas.drawBitmap(scaled, left + 8f, top + 35f, barcodePaint)
            canvas.drawText(value.take(30), left + 8f, top + 94f, detailPaint)
            scaled.recycle()
            bitmap.recycle()
        }
        document.finishPage(page)
    }
    document.writeTo(output)
    document.close()
}
