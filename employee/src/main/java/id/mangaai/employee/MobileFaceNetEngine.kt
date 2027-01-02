package id.mangaai.employee

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Qualcomm MobileFaceNet float recognizer.
 * Inputs: img1/img2 float32 [1,3,112,112], RGB in [0,1].
 * Output: float32 [2,128]. Inputs must already be five-point aligned.
 */
internal class MobileFaceNetEngine(context: Context) : Closeable {
    private val interpreter: Interpreter

    init {
        val model = context.assets.open("mobilefacenet.tflite").use { input ->
            val bytes = input.readBytes()
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                put(bytes); rewind()
            }
        }
        interpreter = Interpreter(model, Interpreter.Options().apply { setNumThreads(2) })
        require(interpreter.inputTensorCount == 2)
        require(interpreter.getInputTensor(0).shape().contentEquals(intArrayOf(1, 3, 112, 112)))
        require(interpreter.getInputTensor(1).shape().contentEquals(intArrayOf(1, 3, 112, 112)))
        require(interpreter.getOutputTensor(0).shape().contentEquals(intArrayOf(2, 128)))
    }

    @Synchronized
    fun embeddings(firstAlignedFace: Bitmap, secondAlignedFace: Bitmap): Pair<FloatArray, FloatArray> {
        val output = Array(2) { FloatArray(128) }
        interpreter.runForMultipleInputsOutputs(
            arrayOf(toNchwRgb(firstAlignedFace), toNchwRgb(secondAlignedFace)),
            hashMapOf<Int, Any>(0 to output)
        )
        return l2Normalize(output[0]) to l2Normalize(output[1])
    }

    @Synchronized
    fun embedding(alignedFace: Bitmap): FloatArray {
        // The model compares two inputs in one pass. Use the same crop in both
        // slots and retain the first output as the deterministic single-face vector.
        return embeddings(alignedFace, alignedFace).first
    }

    fun cosineSimilarity(first: FloatArray, second: FloatArray): Float {
        require(first.size == 128 && second.size == 128)
        var dot = 0f
        for (i in 0 until 128) dot += first[i] * second[i]
        return dot.coerceIn(-1f, 1f)
    }

    private fun toNchwRgb(source: Bitmap): ByteBuffer {
        val scaled = Bitmap.createScaledBitmap(source, 112, 112, true)
        val pixels = IntArray(112 * 112)
        scaled.getPixels(pixels, 0, 112, 0, 0, 112, 112)
        val buffer = ByteBuffer.allocateDirect(3 * 112 * 112 * 4).order(ByteOrder.nativeOrder())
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

    override fun close() = interpreter.close()
}
