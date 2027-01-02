package id.mangaai.employee

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageAnalysis
import android.util.Size
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.random.Random
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.DataInputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import java.security.spec.MGF1ParameterSpec
import java.security.KeyStore

private val Navy = Color(0xFF101827)
private val Cyan = Color(0xFF20D9F2)
private val Panel = Color(0xFF1B293B)
private val Muted = Color(0xFF9BAFC4)

class EmployeeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Navy, surface = Panel)) { EmployeeApp() } }
    }
}

private data class LocalAttendance(val date: String, val time: String, val type: String, val photo: String)

@Composable
private fun EmployeeApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("employee_test_profile", 0) }
    var employeeCode by remember { mutableStateOf(prefs.getString("code", "") ?: "") }
    var employeeName by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
    var loggedIn by remember { mutableStateOf(prefs.getBoolean("logged_in", false)) }
    var showCamera by remember { mutableStateOf(false) }
    var showPairing by remember { mutableStateOf(false) }
    var exportAttendanceRequested by remember { mutableStateOf(false) }
    val exportAttendance = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            try {
                val profilePrefs = context.getSharedPreferences("employee_test_profile", 0)
                val code = employeeCode.trim()
                val deviceId = profilePrefs.getString("pairing_device_id", null) ?: error("Perangkat belum dipasangkan dengan Admin.")
                val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                val privateKey = keyStore.getKey("manga_ai_employee_pairing_v1", null) as? java.security.PrivateKey
                    ?: error("Kunci perangkat tidak tersedia. Buka menu pairing terlebih dahulu.")
                val rows = history.sortedWith(compareBy<LocalAttendance> { it.date }.thenBy { it.time })
                val payload = buildString {
                    append("MANGA_AI_ATTENDANCE_1\\n")
                    append(code).append('\\n').append(deviceId).append('\\n')
                    rows.forEach { row ->
                        require(!row.date.contains('|') && !row.time.contains('|') && !row.type.contains('|'))
                        append(row.date).append('|').append(row.time).append('|').append(row.type).append('\\n')
                    }
                }.toByteArray(Charsets.UTF_8)
                val signer = java.security.Signature.getInstance("SHA256withRSA")
                signer.initSign(privateKey)
                signer.update(payload)
                val signature = signer.sign()
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    val out = java.io.DataOutputStream(stream)
                    out.writeUTF("MANGA_AI_ATTENDANCE_PACKAGE_1")
                    out.writeInt(payload.size); out.write(payload)
                    out.writeInt(signature.size); out.write(signature)
                    out.flush()
                } ?: error("File tujuan tidak dapat dibuka.")
                message = "Paket absensi bertanda tangan digital berhasil diekspor."
                payload.fill(0); signature.fill(0)
            } catch (e: Exception) {
                message = "Ekspor absensi gagal: " + (e.message ?: "kesalahan tidak diketahui")
            }
        }
    }
    var confirmDeleteFace by remember { mutableStateOf(false) }
    var faceProfileImported by remember { mutableStateOf(prefs.getBoolean("face_profile_imported", false)) }
    var pendingType by remember { mutableStateOf("MASUK") }
    var message by remember { mutableStateOf("Mode uji lokal. Akun belum diverifikasi server.") }
    val importFacePackage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                val privateKey = keyStore.getKey("manga_ai_employee_pairing_v1", null) as? java.security.PrivateKey
                    ?: error("Kunci perangkat belum tersedia. Buka menu pairing terlebih dahulu.")
                val prefsNow = context.getSharedPreferences("employee_test_profile", 0)
                val expectedDeviceId = prefsNow.getString("pairing_device_id", null) ?: error("ID perangkat belum tersedia.")
                val input = context.contentResolver.openInputStream(uri) ?: error("File tidak dapat dibuka.")
                val decrypted = input.use { stream ->
                    val data = DataInputStream(stream)
                    require(data.readUTF() == "MANGA_AI_FACE_PACKAGE_1") { "Format paket tidak dikenali." }
                    val packageCode = data.readUTF()
                    val packageDeviceId = data.readUTF()
                    require(packageCode == employeeCode.trim()) { "Kode pegawai pada paket tidak cocok." }
                    require(packageDeviceId == expectedDeviceId) { "Paket ini bukan untuk perangkat Employee ini." }
                    val wrappedLength = data.readInt().also { require(it in 128..1024) }
                    val wrappedKey = ByteArray(wrappedLength).also(data::readFully)
                    val ivLength = data.readInt().also { require(it == 12) }
                    val iv = ByteArray(ivLength).also(data::readFully)
                    val encryptedLength = data.readInt().also { require(it in 16..8_000_000) }
                    val encryptedPhoto = ByteArray(encryptedLength).also(data::readFully)
                    require(data.read() == -1) { "Paket memiliki data tambahan yang tidak valid." }
                    val unwrap = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
                    unwrap.init(Cipher.DECRYPT_MODE, privateKey, OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA1, PSource.PSpecified.DEFAULT))
                    val aesBytes = unwrap.doFinal(wrappedKey)
                    try {
                        val aes = javax.crypto.spec.SecretKeySpec(aesBytes, "AES")
                        val decrypt = Cipher.getInstance("AES/GCM/NoPadding")
                        decrypt.init(Cipher.DECRYPT_MODE, aes, GCMParameterSpec(128, iv))
                        decrypt.updateAAD((packageCode + "|" + packageDeviceId).toByteArray(Charsets.UTF_8))
                        decrypt.doFinal(encryptedPhoto)
                    } finally {
                        aesBytes.fill(0)
                        wrappedKey.fill(0)
                        encryptedPhoto.fill(0)
                    }
                }
                val dir = File(context.cacheDir, "face_enrollment").apply { mkdirs() }
                val faceFile = File(dir, "face_reference_import.jpg")
                faceFile.writeBytes(decrypted)
                decrypted.fill(0)
                message = "Memproses profil wajah dan membuat template terenkripsi..."
                FaceIdentityPipeline.enroll(context, faceFile, employeeCode.trim()) { result ->
                    faceFile.delete()
                    if (result.success) {
                        prefsNow.edit().putBoolean("face_profile_imported", true).apply()
                        faceProfileImported = true
                    } else {
                        prefsNow.edit().putBoolean("face_profile_imported", false).apply()
                        faceProfileImported = false
                    }
                    message = result.message
                }
            } catch (e: Exception) {
                message = "Impor paket wajah gagal: " + (e.message ?: "format tidak valid")
            }
        }
    }

    var history by remember { mutableStateOf(loadHistory(prefs)) }
    val today = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")).format(Date())
    val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    val hasCheckIn = history.any { it.date == dateKey && it.type == "MASUK" }
    val hasCheckOut = history.any { it.date == dateKey && it.type == "PULANG" }

    Surface(Modifier.fillMaxSize(), color = Navy) {
        if (!loggedIn) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("MANGA AI STORE", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text("Portal Pegawai", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Masuk untuk menguji alur absensi pegawai.", color = Muted)
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(employeeCode, { employeeCode = it }, label = { Text("Kode pegawai") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(employeeName, { employeeName = it }, label = { Text("Nama pegawai") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(16.dp))
                Button(enabled = employeeCode.isNotBlank() && employeeName.isNotBlank(), onClick = {
                    prefs.edit().putString("code", employeeCode.trim()).putString("name", employeeName.trim()).putBoolean("logged_in", true).apply()
                    loggedIn = true
                    message = "Mode uji lokal aktif. Login belum terhubung ke server admin."
                }, modifier = Modifier.fillMaxWidth()) { Text("Masuk Mode Uji") }
                Spacer(Modifier.height(10.dp))
                Text("PENTING: versi uji ini menyimpan data hanya di HP. Belum mengirim absensi ke APK Admin.", color = Color(0xFFFFC56D), fontSize = 12.sp)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Panel).padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("MANGA AI STORE", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Halo, " + employeeName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("ID: " + employeeCode, color = Muted, fontSize = 12.sp)
                    }
                    IconButton(onClick = { prefs.edit().putBoolean("logged_in", false).apply(); loggedIn = false; showCamera = false }) { Icon(Icons.Default.Logout, contentDescription = "Keluar", tint = Cyan) }
                }
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    OutlinedButton(onClick = { showPairing = true }, modifier = Modifier.fillMaxWidth()) { Text("Hubungkan Perangkat Admin (Offline)") }
                    OutlinedButton(onClick = { importFacePackage.launch(arrayOf("application/octet-stream", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Impor Paket Wajah Terenkripsi") }
                    OutlinedButton(onClick = { exportAttendance.launch("absensi_${employeeCode}_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())}.mai") }, modifier = Modifier.fillMaxWidth()) { Text("Ekspor Riwayat Absensi ke Admin (Offline)") }
                    Text(if (faceProfileImported) "Profil wajah terenkripsi tersimpan di perangkat." else "Profil wajah belum diimpor.", color = Muted, fontSize = 11.sp)
                    if (faceProfileImported) {
                        TextButton(onClick = { confirmDeleteFace = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Hapus Profil Wajah dari Perangkat", color = Color(0xFFFF8A8A))
                        }
                    }
                    if (confirmDeleteFace) {
                        AlertDialog(
                            onDismissRequest = { confirmDeleteFace = false },
                            title = { Text("Hapus profil wajah?") },
                            text = { Text("Template wajah terenkripsi dan kunci lokalnya akan dihapus dari HP Employee. Admin dapat mengirim ulang paket wajah jika diperlukan.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    FaceTemplateVault.delete(context)
                                    prefs.edit().putBoolean("face_profile_imported", false).apply()
                                    faceProfileImported = false
                                    confirmDeleteFace = false
                                    message = "Profil wajah dan kunci enkripsinya telah dihapus dari perangkat."
                                }) { Text("Hapus", color = Color(0xFFFF8A8A)) }
                            },
                            dismissButton = { TextButton(onClick = { confirmDeleteFace = false }) { Text("Batal") } }
                        )
                    }
                    if (showPairing) DevicePairingDialog(employeeCode = employeeCode, employeeName = employeeName, onDismiss = { showPairing = false })
                    Spacer(Modifier.height(10.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text("ABSENSI HARI INI", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(today, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("Jam perangkat: " + SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()), color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(enabled = !hasCheckIn && !showCamera, onClick = { pendingType = "MASUK"; showCamera = true }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(5.dp)); Text("Absen Masuk") }
                                OutlinedButton(enabled = hasCheckIn && !hasCheckOut && !showCamera, onClick = { pendingType = "PULANG"; showCamera = true }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.EventAvailable, null); Spacer(Modifier.width(5.dp)); Text("Absen Pulang") }
                            }
                            if (hasCheckIn) Text("Absensi masuk hari ini sudah tercatat.", color = Color(0xFF72E6AD), fontSize = 12.sp)
                            if (hasCheckOut) Text("Absensi pulang hari ini sudah tercatat.", color = Color(0xFF72E6AD), fontSize = 12.sp)
                        }
                    }
                    if (showCamera) {
                        Spacer(Modifier.height(12.dp))
                        EmployeeSelfieCamera(onCaptured = { path ->
                            val now = Date()
                            val row = LocalAttendance(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now), SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now), pendingType, path)
                            history = listOf(row) + history
                            saveHistory(prefs, history)
                            showCamera = false
                            message = "Bukti selfie " + pendingType + " tersimpan di perangkat. Sinkronisasi cloud belum aktif."
                        }, onCancel = { showCamera = false })
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(message, color = Color(0xFFFFC56D), fontSize = 11.sp)
                    Spacer(Modifier.height(14.dp))
                    Text("Riwayat absensi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history) { row ->
                            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(model = File(row.photo), contentDescription = "Foto selfie absensi", modifier = Modifier.size(64.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(if (row.type == "MASUK") "Absen Masuk" else "Absen Pulang", color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text(row.date + " • " + row.time, color = Muted, fontSize = 12.sp)
                                        Text("Bukti foto tersimpan lokal", color = Cyan, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmployeeSelfieCamera(onCaptured: (String) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var busy by remember { mutableStateOf(false) }
    var livenessPassed by remember { mutableStateOf(false) }
    val turnTarget = remember { if (Random.nextBoolean()) 1f else -1f }
    var validationMessage by remember { mutableStateOf("Ikuti instruksi: kedipkan mata, lalu hadap ${if (turnTarget > 0) "kanan" else "kiri"}.") }
    val livenessStage = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    val frameBusy = remember { AtomicBoolean(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val livenessDetector = remember { AtomicReference<FaceDetector?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            livenessDetector.getAndSet(null)?.close()
            analysisExecutor.shutdown()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    if (!granted) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Izin kamera diperlukan.", color = Color.White)
            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Izinkan Kamera") }
            TextButton(onClick = onCancel) { Text("Batal") }
        }
        return
    }
    AndroidView(modifier = Modifier.fillMaxWidth().height(250.dp), factory = { ctx ->
        val view = PreviewView(ctx)
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            try {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                val image = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(480, 360))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                val options = FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                    .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                    .build()
                val detector = FaceDetection.getClient(options)
                livenessDetector.set(detector)
                analysis.setAnalyzer(analysisExecutor) { proxy ->
                    val media = proxy.image
                    if (media == null || !frameBusy.compareAndSet(false, true)) {
                        proxy.close()
                    } else {
                        val frame = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                        detector.process(frame)
                            .addOnSuccessListener { faces ->
                                if (!livenessPassed && faces.size == 1) {
                                    val face = faces.single()
                                    val left = face.leftEyeOpenProbability ?: 1f
                                    val right = face.rightEyeOpenProbability ?: 1f
                                    val eyes = (left + right) / 2f
                                    when (livenessStage.get()) {
                                        0 -> if (eyes > 0.72f) livenessStage.set(1)
                                        1 -> if (eyes < 0.25f) livenessStage.set(2)
                                        2 -> if (eyes > 0.72f) {
                                            livenessStage.set(3)
                                            validationMessage = "Bagus. Sekarang hadap ${if (turnTarget > 0) "kanan" else "kiri"}."
                                        }
                                        3 -> {
                                            val turned = if (turnTarget > 0) face.headEulerAngleY > 18f else face.headEulerAngleY < -18f
                                            if (turned) {
                                                livenessPassed = true
                                                validationMessage = "Gerakan terdeteksi. Silakan ambil selfie."
                                            }
                                        }
                                    }
                                } else if (faces.size > 1) {
                                    validationMessage = "Hanya satu wajah boleh terlihat."
                                }
                            }
                            .addOnCompleteListener {
                                proxy.close()
                                frameBusy.set(false)
                            }
                    }
                }
                provider.unbindAll()
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, image, analysis)
                capture = image
            } catch (_: Exception) { capture = null }
        }, ContextCompat.getMainExecutor(ctx))
        view
    })
    Text(validationMessage, color = Muted, fontSize = 11.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = capture != null && !busy && livenessPassed, onClick = {
            val current = capture ?: return@Button
            busy = true
            val dir = File(context.filesDir, "employee_attendance").apply { mkdirs() }
            val file = File(dir, "selfie_" + System.currentTimeMillis() + ".jpg")
            current.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val options = FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                        .build()
                    val detector = FaceDetection.getClient(options)
                    try {
                        val input = InputImage.fromFilePath(context, file.toUri())
                        detector.process(input)
                            .addOnSuccessListener { faces ->
                                when {
                                    faces.size == 1 -> {
                                        validationMessage = "Mencocokkan wajah dengan profil pegawai..."
                                        FaceIdentityPipeline.compare(context, file, context.getSharedPreferences("employee_test_profile", 0).getString("code", "") ?: "") { result ->
                                            busy = false
                                            val score = result.similarity
                                            if (result.success && score != null && score >= 0.27f) {
                                                validationMessage = "Wajah cocok dengan profil pegawai."
                                                onCaptured(file.absolutePath)
                                            } else {
                                                file.delete()
                                                validationMessage = if (result.success && score != null) {
                                                    "Wajah tidak cocok dengan profil terdaftar. Silakan coba lagi."
                                                } else {
                                                    result.message
                                                }
                                            }
                                        }
                                    }
                                    faces.isEmpty() -> {
                                        busy = false
                                        file.delete()
                                        validationMessage = "Wajah tidak terdeteksi. Coba ambil selfie dengan pencahayaan cukup."
                                    }
                                    else -> {
                                        busy = false
                                        file.delete()
                                        validationMessage = "Terdeteksi lebih dari satu wajah. Pastikan hanya pegawai yang terlihat."
                                    }
                                }
                            }
                            .addOnFailureListener {
                                busy = false
                                file.delete()
                                validationMessage = "Pemeriksaan wajah gagal. Silakan ulangi selfie."
                            }
                            .addOnCompleteListener { detector.close() }
                    } catch (_: Exception) {
                        busy = false
                        file.delete()
                        detector.close()
                        validationMessage = "Foto tidak dapat diperiksa. Silakan ulangi selfie."
                    }
                }
                override fun onError(exception: ImageCaptureException) {
                    busy = false
                    validationMessage = "Kamera gagal mengambil foto. Coba lagi."
                }
            })
        }, modifier = Modifier.weight(1f)) { Text(if (busy) "Memeriksa..." else "Ambil Selfie") }
        OutlinedButton(onClick = onCancel) { Text("Batal") }
    }
}

private fun loadHistory(prefs: android.content.SharedPreferences): List<LocalAttendance> {
    val raw = prefs.getString("history", "") ?: ""
    return raw.lineSequence().mapNotNull { line ->
        val p = line.split("|", limit = 4)
        if (p.size == 4) LocalAttendance(p[0], p[1], p[2], p[3]) else null
    }.toList()
}

private fun saveHistory(prefs: android.content.SharedPreferences, rows: List<LocalAttendance>) {
    prefs.edit().putString("history", rows.joinToString("\n") { it.date + "|" + it.time + "|" + it.type + "|" + it.photo }).apply()
}