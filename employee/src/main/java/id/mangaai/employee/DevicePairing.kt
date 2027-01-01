package id.mangaai.employee

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.spec.MGF1ParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import java.util.UUID

private const val PAIRING_KEY_ALIAS = "manga_ai_employee_pairing_v1"

private fun getOrCreatePairingPayload(employeeCode: String, context: android.content.Context): String {
    val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    if (!keyStore.containsAlias(PAIRING_KEY_ALIAS)) {
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            PAIRING_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .build()
        generator.initialize(spec)
        generator.generateKeyPair()
    }
    val publicKey = keyStore.getCertificate(PAIRING_KEY_ALIAS).publicKey.encoded
    val prefs = context.getSharedPreferences("employee_test_profile", 0)
    val deviceId = prefs.getString("pairing_device_id", null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString("pairing_device_id", it).apply()
    }
    val encodedKey = android.util.Base64.encodeToString(publicKey, android.util.Base64.NO_WRAP)
    return "MANGA_AI_PAIR|1|${employeeCode.trim()}|${deviceId}|${encodedKey}"
}

@Composable
internal fun DevicePairingDialog(employeeCode: String, employeeName: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val result = remember(employeeCode) {
        runCatching {
            val payload = getOrCreatePairingPayload(employeeCode, context)
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 720, 720)
            val bitmap = android.graphics.Bitmap.createBitmap(720, 720, android.graphics.Bitmap.Config.ARGB_8888)
            for (y in 0 until 720) for (x in 0 until 720) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
            bitmap
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pasangkan Perangkat Employee") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pegawai: $employeeName ($employeeCode)")
                if (result.isSuccess) {
                    Image(bitmap = result.getOrThrow().asImageBitmap(), contentDescription = "QR pairing perangkat Employee", modifier = Modifier.size(230.dp))
                    Text("Tampilkan QR ini, lalu pindai dari APK Admin. Kunci privat tetap tersimpan di perangkat ini.")
                    Text("QR ini hanya mendaftarkan kunci perangkat. Belum mengirim atau mencocokkan data wajah.")
                } else {
                    Text("Kunci perangkat gagal dibuat: ${result.exceptionOrNull()?.localizedMessage ?: "kesalahan tidak diketahui"}")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
