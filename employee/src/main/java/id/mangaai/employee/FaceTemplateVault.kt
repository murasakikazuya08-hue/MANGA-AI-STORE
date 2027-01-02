package id.mangaai.employee

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores only the normalized 128-float template, encrypted with an Android Keystore AES key. */
internal object FaceTemplateVault {
    private const val ALIAS = "manga_ai_face_template_aes_v1"
    private const val FILE_NAME = "face_template.enc"
    private const val MAGIC = "MAFT1"

    fun save(context: Context, employeeCode: String, embedding: FloatArray) {
        require(employeeCode.isNotBlank())
        require(embedding.size == 128)
        require(embedding.all { it.isFinite() }) { "Template wajah berisi nilai tidak valid." }
        val norm = kotlin.math.sqrt(embedding.sumOf { (it * it).toDouble() }).toFloat()
        require(norm in 0.98f..1.02f) { "Template wajah belum ternormalisasi." }
        val plain = ByteBuffer.allocate(128 * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            embedding.forEach { putFloat(it) }
        }.array()
        try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            cipher.updateAAD(aad(employeeCode))
            val encrypted = cipher.doFinal(plain)
            val output = ByteBuffer.allocate(MAGIC.toByteArray(Charsets.US_ASCII).size + 1 + cipher.iv.size + encrypted.size)
            output.put(MAGIC.toByteArray(Charsets.US_ASCII))
            output.put(cipher.iv.size.toByte())
            output.put(cipher.iv)
            output.put(encrypted)
            val directory = File(context.filesDir, "face_profile").apply { mkdirs() }
            val target = File(directory, FILE_NAME)
            val temporary = File(directory, "$FILE_NAME.tmp")
            temporary.writeBytes(output.array())
            try {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            plain.fill(0)
        }
    }

    fun load(context: Context, employeeCode: String): FloatArray? {
        val file = File(File(context.filesDir, "face_profile"), FILE_NAME)
        if (!file.isFile) return null
        val bytes = file.readBytes()
        val magic = MAGIC.toByteArray(Charsets.US_ASCII)
        require(bytes.size > magic.size + 1 + 12 + 16) { "Template wajah terenkripsi rusak." }
        require(bytes.copyOfRange(0, magic.size).contentEquals(magic)) { "Format template wajah tidak dikenali." }
        val ivLength = bytes[magic.size].toInt() and 0xff
        require(ivLength == 12 && bytes.size > magic.size + 1 + ivLength + 16)
        val ivStart = magic.size + 1
        val iv = bytes.copyOfRange(ivStart, ivStart + ivLength)
        val encrypted = bytes.copyOfRange(ivStart + ivLength, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad(employeeCode))
        val plain = cipher.doFinal(encrypted)
        require(plain.size == 128 * 4) { "Panjang template wajah tidak valid." }
        val buffer = ByteBuffer.wrap(plain).order(ByteOrder.LITTLE_ENDIAN)
        val result = FloatArray(128) { buffer.float }
        plain.fill(0)
        require(result.all { it.isFinite() }) { "Template wajah berisi nilai tidak valid." }
        val norm = kotlin.math.sqrt(result.sumOf { (it * it).toDouble() }).toFloat()
        require(norm in 0.98f..1.02f) { "Normalisasi template wajah tidak valid." }
        return result
    }

    fun delete(context: Context) {
        File(File(context.filesDir, "face_profile"), FILE_NAME).delete()
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (store.containsAlias(ALIAS)) store.deleteEntry(ALIAS)
    }

    private fun aad(employeeCode: String) =
        (MAGIC + "|" + employeeCode.trim()).toByteArray(Charsets.UTF_8)

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
