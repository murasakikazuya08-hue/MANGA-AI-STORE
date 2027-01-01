package id.mangaai.employee

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Qualcomm MobileFaceNet float recognizer.
 *
 * Model contract (release v0.70.0):
 * - img1/img2: float32 [1, 3, 112, 112], RGB in [0, 1]
 * - embeddings: float32 [2, 128]
 *
 * The model performs its own image normalization. Callers must provide aligned,
 * RGB face crops; this class deliberately does not claim to perform face alignment
 * or decide an attendance threshold.
 */
internal class MobileFaceNetEngine(context: Context) : Closeable {
    private val interpreter: Interpreter

    init {
        val model = context.assets.open("mobilefacenet.tflite").use { input ->
            val bytes = input.readBytes()
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                put(bytes)
                rewind()
            }
        }
        interpreter = Interpreter(model, Interpreter.Options().apply { setNumThreads(2) })
        require(interpreter.inputTensorCount == 2) { "Model MobileFaceNet tidak memiliki dua input yang diharapkan." }
        require(interpreter.getInputTensor(0).shape().contentEquals(intArrayOf(1, 3, 112, 112))) {
            "Ukuran input model MobileFaceNet tidak sesuai."
        }
        require(interpreter.getInputTensor(1).shape().contentEquals(intArrayOf(1, 3, 112, 112))) {
            "Input kedua model MobileFaceNet tidak sesuai."
        }
        require(interpreter.getOutputTensor(0).shape().contentEquals(intArrayOf(2, 128))) {
            "Ukuran embedding model MobileFaceNet tidak sesuai."
        }
    }

    /** Returns cosine similarity for two already-aligned face crops. */
    @Synchronized
    fun cosineSimilarity(firstAlignedFace: Bitmap, secondAlignedFace: Bitmap): Float {
        val input1 = toNchwRgb(firstAlignedFace)
        val input2 = toNchwRgb(secondAlignedFace)
        val output = Array(2) { FloatArray(128) }
        interpreter.runForMultipleInputsOutputs(
            arrayOf(input1, input2),
            hashMapOf(0 to output)
        )
        val a = l2Normalize(output[0])
        val b = l2Normalize(output[1])
        var dot = 0f
        for (i in 0 until 128) dot += a[i] * b[i]
        return dot.coerceIn(-1f, 1f)
    }

    private fun toNchwRgb(source: Bitmap): ByteBuffer {
        val scaled = Bitmap.createScaledBitmap(source, 112, 112, true)
        val pixels = IntArray(112 * 112)
        scaled.getPixels(pixels, 0, 112, 0, 0, 112, 112)
        val buffer = ByteBuffer.allocateDirect(1 * 3 * 112 * 112 * 4)
            .order(ByteOrder.nativeOrder())
        for (channel in 0..2) {
            for (pixel in pixels) {
                val value = when (channel) {
                    0 -> android.graphics.Color.red(pixel)
                    1 -> android.graphics.Color.green(pixel)
                    else -> android.graphics.Color.blue(pixel)
                }
                buffer.putFloat(value / 255f)
            }
        }
        buffer.rewind()
        if (scaled !== source) scaled.recycle()
        return buffer
    }

    private fun l2Normalize(vector: FloatArray): FloatArray {
        var sum = 0f
        for (v in vector) sum += v * v
        val norm = sqrt(sum).coerceAtLeast(1e-12f)
        return FloatArray(vector.size) { vector[it] / norm }
    }

    override fun close() {
        interpreter.close()
    }
}
