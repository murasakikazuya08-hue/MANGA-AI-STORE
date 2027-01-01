package id.mangaai.store

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import id.mangaai.store.data.OrderEntity
import id.mangaai.store.data.ShipmentScanEntity
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ScanCyan = Color(0xFF367CF6)
private val ScanSurface = Color(0xFFFFFFFF)

@Composable
fun ShipmentScanScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val scans by db.shipmentScanDao().observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var tracking by remember { mutableStateOf("") }
    var carrier by remember { mutableStateOf("") }
    var marketplace by remember { mutableStateOf("Shopee") }
    val prefs = remember { context.getSharedPreferences("scanner_dashboard", android.content.Context.MODE_PRIVATE) }
    var marketplaces by remember { mutableStateOf(prefs.getString("marketplaces", "Shopee,TikTok Shop").orEmpty().split(",").filter { it.isNotBlank() }) }
    var returnMode by remember { mutableStateOf(prefs.getBoolean("return_mode", false)) }
    var showAddMarketplace by remember { mutableStateOf(false) }
    var newMarketplace by remember { mutableStateOf("") }
    var scanSource by remember { mutableStateOf("MANUAL") }
    var message by remember { mutableStateOf<String?>(null) }
    var matchingScan by remember { mutableStateOf<ShipmentScanEntity?>(null) }
    var orders by remember { mutableStateOf<List<OrderEntity>>(emptyList()) }

    LaunchedEffect(Unit) {
        orders = db.businessDao().getOrdersForMatching()
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF4F7FB)).padding(18.dp).verticalScroll(rememberScrollState())) {
        Text("SCANNER", color = ScanCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("Dashboard Pengiriman", color = Color(0xFF172033), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Scan barcode / QR resi", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                CameraBarcodeScanner { detected ->
                    val value = detected.trim()
                    if (value.isNotBlank() && value != tracking) {
                        tracking = value
                        scanSource = "CAMERA"
                        val detectedCarrier = detectCarrier(value)
                        carrier = detectedCarrier.orEmpty()
                        scope.launch {
                            val id = db.shipmentScanDao().insert(
                                ShipmentScanEntity(
                                    trackingNumber = value,
                                    marketplace = marketplace,
                                    carrier = detectedCarrier.orEmpty(),
                                    scanSource = "CAMERA"
                                )
                            )
                            message = when {
                                id == -1L -> "Resi $value sudah pernah tercatat."
                                detectedCarrier != null -> "Resi otomatis tersimpan • $detectedCarrier"
                                else -> "Resi tersimpan. Ekspedisi belum dikenali, silakan pilih manual."
                            }
                            if (id != -1L) AuditLogger.record(context, "Resi", id.toString(), "CREATE", "Scan otomatis resi $value; ekspedisi ${detectedCarrier ?: "belum dikenali"}.")
                        }
                    }
                }
                Divider(color = Color(0xFF263648))
                Text("Input resi manual (cadangan)", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = tracking, onValueChange = { tracking = it; scanSource = "MANUAL" },
                    label = { Text("Nomor resi / tracking number") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = carrier, onValueChange = { carrier = it },
                    label = { Text("Ekspedisi (otomatis terdeteksi; bisa dikoreksi)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Text("Marketplace", color = Color(0xFF778399))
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
                                        scanSource = scanSource
                                    )
                                )
                                message = if (id == -1L) "Resi sudah pernah dicatat (duplikat)." else "Resi berhasil disimpan ke arsip."
                                if (id != -1L) AuditLogger.record(context, "Resi", id.toString(), "CREATE", "Menyimpan resi $value dari $marketplace melalui $scanSource.")
                                if (id != -1L) { tracking = ""; carrier = ""; scanSource = "MANUAL" }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Simpan Resi") }
                message?.let { Text(it, color = ScanCyan, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ScannerSummary("Total Paket", scans.size.toString(), Color(0xFF39D98A), Modifier.weight(1f))
            ScannerSummary("Total Return", "0", Color(0xFFFF7777), Modifier.weight(1f))
            ScannerSummary("Total Cancel", "0", Color(0xFFFFC66D), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text("Ekspedisi", color = Color(0xFF172033), fontWeight = FontWeight.Bold)
                scans.groupingBy { it.carrier.ifBlank { "LAINNYA" } }.eachCount().forEach { (name, count) ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(name.uppercase(), color = Color(0xFF172033)); Text(count.toString(), color = Color(0xFF39D98A)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Scan History • ${scans.size}", color = Color(0xFF172033), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(scans, key = { it.id }) { scan ->
                val linkedOrder = orders.firstOrNull { it.id == scan.orderId }
                Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp)) {
                        Text(scan.trackingNumber, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                        Text("${scan.marketplace} • ${scan.carrier.ifBlank { "Kurir belum diisi" }} • ${scan.scanSource}", color = Color(0xFF778399), fontSize = 12.sp)
                        Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(scan.createdAtUtc)), color = ScanCyan, fontSize = 11.sp)
                        Text(
                            linkedOrder?.let { "Terhubung ke pesanan: ${it.orderNumber} — ${it.customerName}" } ?: "Belum terhubung ke pesanan",
                            color = if (linkedOrder == null) Color(0xFFFFC66D) else Color(0xFF39D98A),
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                scope.launch {
                                    orders = db.businessDao().getOrdersForMatching()
                                    matchingScan = scan
                                }
                            }) { Text(if (scan.orderId == null) "Hubungkan Pesanan" else "Ubah Pesanan", color = ScanCyan) }
                            TextButton(onClick = { scope.launch { db.shipmentScanDao().delete(scan.id); AuditLogger.record(context, "Resi", scan.id.toString(), "DELETE", "Menghapus arsip resi ${scan.trackingNumber}.") } }) {
                                Text("Hapus", color = Color(0xFFFF6B6B))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMarketplace) AlertDialog(onDismissRequest = { showAddMarketplace = false }, title = { Text("Tambah Marketplace") }, text = { OutlinedTextField(value = newMarketplace, onValueChange = { newMarketplace = it }, label = { Text("Nama marketplace") }) }, confirmButton = { TextButton(onClick = { val v = newMarketplace.trim(); if (v.isNotBlank() && v !in marketplaces) { marketplaces = marketplaces + v; marketplace = v; prefs.edit().putString("marketplaces", marketplaces.joinToString(",")).apply() }; newMarketplace = ""; showAddMarketplace = false }) { Text("Tambah") } }, dismissButton = { TextButton(onClick = { showAddMarketplace = false }) { Text("Batal") } })

    matchingScan?.let { scan ->
        AlertDialog(
            onDismissRequest = { matchingScan = null },
            title = { Text("Pilih Pesanan") },
            text = {
                if (orders.isEmpty()) {
                    Text("Belum ada pesanan. Tambahkan pesanan terlebih dahulu di menu Pesanan.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(orders, key = { it.id }) { order ->
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        db.shipmentScanDao().linkOrder(scan.id, order.id)
                                        message = "Resi berhasil dihubungkan ke pesanan ${order.orderNumber}."
                                        matchingScan = null
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(order.orderNumber, color = ScanCyan, fontWeight = FontWeight.SemiBold)
                                    Text("${order.customerName} • ${order.marketplace}", color = Color(0xFF172033), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { matchingScan = null }) { Text("Tutup") } }
        )
    }
}

@Composable
private fun ScannerSummary(title: String, value: String, accent: Color, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(10.dp)) { Text(title, color = Color(0xFF778399), fontSize = 10.sp); Text(value, color = accent, fontSize = 22.sp, fontWeight = FontWeight.Bold) } }
}
