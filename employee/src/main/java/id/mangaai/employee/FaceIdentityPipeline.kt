package id.mangaai.employee

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.File

/**
 * Callback-based bridge joining upright image decoding, ML Kit five-point
 * landmarks, MobileFaceNet and the encrypted template vault.
 */
internal object FaceIdentityPipeline {
    data class Result(val success: Boolean, val similarity: Float? = null, val message: String)

    fun enroll(context: Context, imageFile: File, employeeCode: String, callback: (Result) -> Unit) {
        process(context, imageFile) { bitmap, aligned, error ->
            if (error != null || aligned == null) {
                bitmap.recycle()
                callback(Result(false, message = error ?: "Wajah tidak dapat disejajarkan."))
                return@process
            }
            try {
                MobileFaceNetEngine(context).use { engine ->
                    val vector = engine.embedding(aligned)
                    FaceTemplateVault.save(context, employeeCode, vector)
                }
                callback(Result(true, message = "Template wajah terenkripsi berhasil disimpan."))
            } catch (e: Exception) {
                callback(Result(false, message = e.message ?: "Gagal menyimpan template wajah."))
            } finally {
                aligned.recycle()
                bitmap.recycle()
            }
        }
    }

    fun compare(context: Context, imageFile: File, employeeCode: String, callback: (Result) -> Unit) {
        process(context, imageFile) { bitmap, aligned, error ->
            if (error != null || aligned == null) {
                bitmap.recycle()
                callback(Result(false, message = error ?: "Wajah tidak dapat disejajarkan."))
                return@process
            }
            try {
                val reference = FaceTemplateVault.load(context, employeeCode)
                    ?: error("Profil wajah belum didaftarkan. Hubungi Admin.")
                MobileFaceNetEngine(context).use { engine ->
                    val current = engine.embedding(aligned)
                    val score = engine.cosineSimilarity(reference, current)
                    callback(Result(true, score, "Pencocokan wajah selesai."))
                }
            } catch (e: Exception) {
                callback(Result(false, message = e.message ?: "Pencocokan wajah gagal."))
            } finally {
                aligned.recycle()
                bitmap.recycle()
            }
        }
    }

    private fun process(
        context: Context,
        file: File,
        callback: (Bitmap, Bitmap?, String?) -> Unit
    ) {
        val raw = BitmapFactory.decodeFile(file.absolutePath)
        if (raw == null) {
            callback(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), null, "Foto tidak dapat dibaca.")
            return
        }
        val upright = try {
            val exif = ExifInterface(file)
            val rotation = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (rotation == 0f) raw else Bitmap.createBitmap(
                raw, 0, 0, raw.width, raw.height,
                Matrix().apply { postRotate(rotation) }, true
            ).also { if (it !== raw) raw.recycle() }
        } catch (_: Exception) { raw }

        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
        val detector = FaceDetection.getClient(options)
        detector.process(InputImage.fromBitmap(upright, 0))
            .addOnSuccessListener { faces ->
                if (faces.size != 1) {
                    detector.close()
                    callback(upright, null, if (faces.isEmpty()) "Wajah tidak terdeteksi." else "Terdeteksi lebih dari satu wajah.")
                } else {
                    val aligned = FaceAlignment.align(upright, faces.single())
                    detector.close()
                    callback(upright, aligned, if (aligned == null) "Landmark wajah tidak lengkap. Ambil foto menghadap kamera dengan jelas." else null)
                }
            }
            .addOnFailureListener { error ->
                detector.close()
                callback(upright, null, error.message ?: "Pemeriksaan wajah gagal.")
            }
    }
}
