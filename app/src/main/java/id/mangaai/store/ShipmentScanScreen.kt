package id.mangaai.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mangaai.store.data.ShipmentScanEntity
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ScanCyan = Color(0xFF42D9FF)
private val ScanSurface = Color(0xFF111925)

@Composable
fun ShipmentScanScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val scans by db.shipmentScanDao().observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var tracking by remember { mutableStateOf("") }
    var carrier by remember { mutableStateOf("") }
    var marketplace by remember { mutableStateOf("Shopee") }
    var message by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Color(0xFF090D14)).padding(18.dp)) {
        Text("Scanner Resi", color = ScanCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("Pencatatan & arsip pengiriman", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Scan barcode / QR resi", color = Color.White, fontWeight = FontWeight.SemiBold)
                CameraBarcodeScanner { detected ->
                    tracking = detected
                    message = "Kode terbaca. Periksa nomor resi lalu simpan."
                }
                Divider(color = Color(0xFF263648))
                Text("Input resi manual", color = Color.White, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = tracking, onValueChange = { tracking = it },
                    label = { Text("Nomor resi / tracking number") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = carrier, onValueChange = { carrier = it },
                    label = { Text("Kurir (opsional)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Text("Marketplace", color = Color(0xFF91A4B8))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Shopee", "TikTok Shop", "Lainnya").forEach { option ->
                        FilterChip(selected = marketplace == option, onClick = { marketplace = option }, label = { Text(option) })
                    }
                }
                Button(
                    onClick = {
                        val value = tracking.trim()
                        if (value.isBlank()) {
                            message = "Nomor resi wajib diisi."
                        } else {
                            scope.launch {
                                val id = db.shipmentScanDao().insert(
                                    ShipmentScanEntity(
                                        trackingNumber = value,
                                        marketplace = marketplace,
                                        carrier = carrier.trim(),
                                        scanSource = "MANUAL"
                                    )
                                )
                                message = if (id == -1L) "Resi sudah pernah dicatat (duplikat)." else "Resi berhasil disimpan ke arsip."
                                if (id != -1L) { tracking = ""; carrier = "" }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Simpan Resi") }
                message?.let { Text(it, color = ScanCyan, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Arsip Resi • ${scans.size}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(scans, key = { it.id }) { scan ->
                Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(scan.trackingNumber, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("${scan.marketplace} • ${scan.carrier.ifBlank { "Kurir belum diisi" }}", color = Color(0xFF91A4B8), fontSize = 12.sp)
                            Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(scan.createdAtUtc)), color = ScanCyan, fontSize = 11.sp)
                        }
                        TextButton(onClick = { scope.launch { db.shipmentScanDao().delete(scan.id) } }) {
                            Text("Hapus", color = Color(0xFFFF6B6B))
                        }
                    }
                }
            }
        }
    }
}
