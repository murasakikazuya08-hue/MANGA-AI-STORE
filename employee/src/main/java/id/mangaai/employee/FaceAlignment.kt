package id.mangaai.employee

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.sqrt

/**
 * Five-point similarity alignment for MobileFaceNet.
 *
 * The supplied bitmap must use the same upright pixel coordinate system as
 * the ML Kit Face/landmark coordinates. Missing landmarks are rejected rather
 * than silently falling back to a loose center crop.
 */
internal object FaceAlignment {
    private const val SIZE = 112

    // MobileFaceNet/ArcFace-style five-point template, centered in a 112x112 crop.
    private val target = arrayOf(
        doubleArrayOf(38.2946, 51.6963), // left eye
        doubleArrayOf(73.5318, 51.5014), // right eye
        doubleArrayOf(56.0252, 71.7366), // nose
        doubleArrayOf(41.5493, 92.3655), // left mouth
        doubleArrayOf(70.7299, 92.2041)  // right mouth
    )

    fun align(bitmap: Bitmap, face: Face): Bitmap? {
        val sourcePoints = arrayOf(
            landmark(face, FaceLandmark.LEFT_EYE),
            landmark(face, FaceLandmark.RIGHT_EYE),
            landmark(face, FaceLandmark.NOSE_BASE),
            landmark(face, FaceLandmark.MOUTH_LEFT),
            landmark(face, FaceLandmark.MOUTH_RIGHT)
        )
        if (sourcePoints.any { it == null }) return null
        val src = Array(5) { i ->
            val p = sourcePoints[i]!!
            doubleArrayOf(p.x.toDouble(), p.y.toDouble())
        }
        val transform = fitSimilarity(src, target) ?: return null
        val matrix = Matrix().apply {
            setValues(floatArrayOf(
                transform[0].toFloat(), (-transform[1]).toFloat(), transform[2].toFloat(),
                transform[1].toFloat(), transform[0].toFloat(), transform[3].toFloat(),
                0f, 0f, 1f
            ))
        }
        val aligned = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        Canvas(aligned).drawBitmap(
            bitmap,
            matrix,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return aligned
    }

    private fun landmark(face: Face, type: Int) = face.getLandmark(type)?.position

    /**
     * Least-squares 2D similarity transform:
     * x' = a*x - b*y + tx; y' = b*x + a*y + ty.
     */
    private fun fitSimilarity(src: Array<DoubleArray>, dst: Array<DoubleArray>): DoubleArray? {
        val n = src.size.toDouble()
        var sx = 0.0; var sy = 0.0; var dx = 0.0; var dy = 0.0
        for (i in src.indices) {
            sx += src[i][0]; sy += src[i][1]
            dx += dst[i][0]; dy += dst[i][1]
        }
        sx /= n; sy /= n; dx /= n; dy /= n

        var denominator = 0.0
        var real = 0.0
        var imag = 0.0
        for (i in src.indices) {
            val x = src[i][0] - sx
            val y = src[i][1] - sy
            val u = dst[i][0] - dx
            val v = dst[i][1] - dy
            denominator += x * x + y * y
            real += x * u + y * v
            imag += x * v - y * u
        }
        if (denominator < 1e-8) return null
        val a = real / denominator
        val b = imag / denominator
        val tx = dx - a * sx + b * sy
        val ty = dy - b * sx - a * sy
        val scale = sqrt(a * a + b * b)
        if (!scale.isFinite() || scale < 0.01 || scale > 20.0) return null
        return doubleArrayOf(a, b, tx, ty)
    }
}
