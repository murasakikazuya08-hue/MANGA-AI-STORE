package id.mangaai.store

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

@Composable
fun AttendanceSelfieCamera(
    onCaptured: (String) -> Unit,
    onCancel: () -> Unit,
    instruction: String = "Gunakan kamera depan. Pastikan wajah terlihat jelas sebelum mengambil foto.",
    actionLabel: String = "Ambil Foto & Catat Kehadiran"
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var busy by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    if (!granted) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Izin kamera diperlukan untuk mengambil foto selfie absensi.")
            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Izinkan Kamera") }
            OutlinedButton(onClick = onCancel) { Text("Batal") }
        }
        return
    }

    AndroidView(
        modifier = Modifier.fillMaxWidth().height(300.dp),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                try {
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, imageCapture)
                    capture = imageCapture
                } catch (_: Exception) {
                    capture = null
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
    Text(instruction)
    Button(
        enabled = capture != null && !busy,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val imageCapture = capture ?: return@Button
            busy = true
            val directory = File(context.filesDir, "attendance").apply { mkdirs() }
            val photo = File(directory, "attendance_${System.currentTimeMillis()}.jpg")
            val options = ImageCapture.OutputFileOptions.Builder(photo).build()
            imageCapture.takePicture(options, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    busy = false
                    onCaptured(photo.absolutePath)
                }
                override fun onError(exception: ImageCaptureException) {
                    busy = false
                }
            })
        }
    ) { Text(if (busy) "Menyimpan foto..." else actionLabel) }
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Batal") }
}
