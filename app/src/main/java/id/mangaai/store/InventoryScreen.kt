package id.mangaai.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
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
import id.mangaai.store.data.StockMovementEntity
import id.mangaai.store.data.StoreDatabase
import id.mangaai.store.data.WarehouseEntity
import id.mangaai.store.data.WarehouseLocationEntity
import id.mangaai.store.data.ProductRackAssignmentEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val InventoryBg = Color(0xFFF4F7FB)
private val InventoryCard = Color(0xFFFFFFFF)
private val InventoryBlue = Color(0xFF367CF6)
private val InventoryMuted = Color(0xFF778399)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val products by db.productDao().observeAll().collectAsState(initial = emptyList())
    val warehouses by db.inventoryDao().observeWarehouses().collectAsState(initial = emptyList())
    val movements by db.inventoryDao().observeAllMovements().collectAsState(initial = emptyList())
    val allLocations by db.inventoryDao().observeAllLocations().collectAsState(initial = emptyList())
    val rackAssignments by db.inventoryDao().observeRackAssignments().collectAsState(initial = emptyList())
    val opnameRecords by db.inventoryDao().observeStockOpname().collectAsState(initial = emptyList())
    var activeSection by remember { mutableStateOf("Cek Stok") }
    var searchQuery by remember { mutableStateOf("") }
    var showInventoryScanner by remember { mutableStateOf(false) }
    var onlyLowStock by remember { mutableStateOf(false) }
    var selectedProductId by remember { mutableStateOf<Long?>(null) }
    var movementType by remember { mutableStateOf("IN") }
    var quantity by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }
    var selectedWarehouseId by remember { mutableStateOf<Long?>(null) }
    var selectedLocationId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var movementScanning by remember { mutableStateOf(false) }
    var opnameScanning by remember { mutableStateOf(false) }
    var showWarehouseDialog by remember { mutableStateOf(false) }
    var warehouseName by remember { mutableStateOf("") }
    var warehouseAddress by remember { mutableStateOf("") }
    var showRackDialog by remember { mutableStateOf(false) }
    var rackWarehouseId by remember { mutableStateOf<Long?>(null) }
    var rackCode by remember { mutableStateOf("") }
    var rackDescription by remember { mutableStateOf("") }
    var rackCapacity by remember { mutableStateOf("0") }
    var rackError by remember { mutableStateOf<String?>(null) }
    var showAssignRackDialog by remember { mutableStateOf(false) }
    var assignProductId by remember { mutableStateOf<Long?>(null) }
    var assignLocationId by remember { mutableStateOf<Long?>(null) }
    var assignQuantity by remember { mutableStateOf("0") }
    var assignError by remember { mutableStateOf<String?>(null) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var transferProductId by remember { mutableStateOf<Long?>(null) }
    var transferFromLocationId by remember { mutableStateOf<Long?>(null) }
    var transferToLocationId by remember { mutableStateOf<Long?>(null) }
    var transferQuantity by remember { mutableStateOf("1") }
    var transferNote by remember { mutableStateOf("") }
    var transferError by remember { mutableStateOf<String?>(null) }
    var showOpnameDialog by remember { mutableStateOf(false) }
    var opnameProductId by remember { mutableStateOf<Long?>(null) }
    var opnameLocationId by remember { mutableStateOf<Long?>(null) }
    var opnameCountedQty by remember { mutableStateOf("0") }
    var opnameNote by remember { mutableStateOf("") }
    var opnameError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(InventoryBg).padding(20.dp).verticalScroll(rememberScrollState())) {
        Text("INVENTORI", color = InventoryBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(7.dp))
        Text("Inventory", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Pantau stok, barang masuk-keluar, mutasi, dan lokasi gudang.", color = InventoryMuted)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Dashboard", "Cek Stok", "Scan Barcode", "Barang Masuk", "Barang Keluar", "Pindah Rak", "Stock Opname", "Layout Rak", "Riwayat Mutasi", "Gudang").forEach { section ->
                FilterChip(
                    selected = activeSection == section,
                    onClick = {
                        activeSection = section
                        if (section == "Scan Barcode") {
                            showInventoryScanner = true
                        } else if (section == "Barang Masuk" || section == "Barang Keluar") {
                            movementType = if (section == "Barang Masuk") "IN" else "OUT"
                            selectedProductId = null
                            showDialog = true
                            error = null
                        } else if (section == "Pindah Rak") {
                            transferProductId = products.firstOrNull()?.id
                            transferFromLocationId = null
                            transferToLocationId = null
                            transferQuantity = "1"
                            transferNote = ""
                            transferError = null
                            showTransferDialog = true
                        } else if (section == "Stock Opname") {
                            opnameProductId = products.firstOrNull()?.id
                            opnameCountedQty = products.firstOrNull()?.stock?.toString() ?: "0"
                            opnameNote = ""
                            opnameError = null
                            showOpnameDialog = true
                        }
                    },
                    label = { Text(section, fontSize = 11.sp) }
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        if (activeSection == "Cek Stok" || activeSection == "Gudang") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InventoryMetric("Jenis produk", products.size.toString(), Modifier.weight(1f))
            InventoryMetric("Total unit", products.sumOf { it.stock }.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Gudang", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            TextButton(onClick = { showWarehouseDialog = true }) { Text("+ Tambah Gudang", color = InventoryBlue) }
        }
        if (warehouses.isEmpty()) {
            Text("Belum ada gudang. Pergerakan stok tetap bisa dicatat tanpa memilih gudang.", color = InventoryMuted, fontSize = 12.sp)
        } else {
            warehouses.forEach { warehouse ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
                    colors = CardDefaults.cardColors(containerColor = InventoryCard),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(warehouse.name, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                        if (warehouse.address.isNotBlank()) Text(warehouse.address, color = InventoryMuted, fontSize = 12.sp)
                        val locations by db.inventoryDao().observeLocations(warehouse.id).collectAsState(initial = emptyList())
                        if (locations.isNotEmpty()) {
                            Spacer(Modifier.height(7.dp))
                            Text("Lokasi rak: " + locations.joinToString(" • ") { it.rackCode }, color = InventoryBlue, fontSize = 12.sp)
                            locations.forEach { location ->
                                if (location.description.isNotBlank()) Text("${location.rackCode}: ${location.description}", color = InventoryMuted, fontSize = 11.sp)
                            }
                        }
                        TextButton(onClick = { rackWarehouseId = warehouse.id; rackCode = ""; rackDescription = ""; rackCapacity = "0"; rackError = null; showRackDialog = true }) { Text("+ Tambah lokasi rak", color = InventoryBlue) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        }
        if (activeSection == "Dashboard") {
            val rackStats = allLocations.map { location ->
                val used = rackAssignments.filter { it.locationId == location.id }.sumOf { it.quantity }
                val capacity = location.capacity
                Triple(location, used, capacity)
            }
            val occupiedRacks = rackStats.count { it.second > 0 }
            val emptyRacks = rackStats.count { it.second == 0 }
            val fullRacks = rackStats.count { it.third > 0 && it.second >= it.third }
            val limitedRacks = rackStats.count { it.third > 0 && it.second < it.third && it.second * 100 >= it.third * 80 }
            val totalCapacity = rackStats.filter { it.third > 0 }.sumOf { it.third }
            val limitedUsed = rackStats.filter { it.third > 0 }.sumOf { it.second }
            Text("INVENTORY OVERVIEW", color = InventoryBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("Dashboard Gudang", color = Color(0xFF172033), fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("Ringkasan stok dan kapasitas penyimpanan secara langsung.", color = InventoryMuted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Text("Akses cepat", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("Cek Stok", "Layout Rak", "Barang Masuk", "Barang Keluar").forEach { destination ->
                    AssistChip(
                        onClick = {
                            activeSection = destination
                            if (destination == "Barang Masuk" || destination == "Barang Keluar") {
                                movementType = if (destination == "Barang Masuk") "IN" else "OUT"
                                selectedProductId = null
                                selectedWarehouseId = null
                                selectedLocationId = null
                                quantity = "1"
                                note = ""
                                error = null
                                showDialog = true
                            }
                        },
                        label = { Text(destination, fontSize = 11.sp) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InventoryMetric("Produk", products.size.toString(), Modifier.weight(1f))
                InventoryMetric("Total unit", products.sumOf { it.stock }.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InventoryMetric("Gudang", warehouses.size.toString(), Modifier.weight(1f))
                InventoryMetric("Total rak", allLocations.size.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = InventoryCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kondisi rak", color = Color(0xFF172033), fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Terisi", color = InventoryMuted, fontSize = 12.sp)
                        Text("$occupiedRacks rak", color = Color(0xFF168A58), fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Kosong", color = InventoryMuted, fontSize = 12.sp)
                        Text("$emptyRacks rak", color = InventoryBlue, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hampir penuh (≥80%)", color = InventoryMuted, fontSize = 12.sp)
                        Text("$limitedRacks rak", color = Color(0xFFB7791F), fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Penuh", color = InventoryMuted, fontSize = 12.sp)
                        Text("$fullRacks rak", color = Color(0xFFD94B55), fontWeight = FontWeight.SemiBold)
                    }
                    if (totalCapacity > 0) {
                        val utilization = (limitedUsed * 100 / totalCapacity).coerceIn(0, 100)
                        Text("Pemakaian kapasitas rak terbatas: $limitedUsed / $totalCapacity unit ($utilization%)", color = InventoryMuted, fontSize = 11.sp)
                        LinearProgressIndicator(progress = { utilization / 100f }, modifier = Modifier.fillMaxWidth())
                    } else {
                        Text("Belum ada kapasitas rak terbatas. Rak dengan kapasitas 0 dihitung tanpa batas.", color = InventoryMuted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Perlu perhatian", color = Color(0xFF172033), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            val lowStockProducts = products.filter { it.stock <= 5 }
            if (lowStockProducts.isEmpty() && limitedRacks == 0 && fullRacks == 0) {
                Text("Semua indikator utama dalam kondisi aman.", color = Color(0xFF168A58), fontSize = 12.sp)
            } else {
                lowStockProducts.take(8).forEach { product ->
                    Text("• Stok menipis: ${product.name} (${product.stock} unit)", color = Color(0xFFB7791F), fontSize = 12.sp)
                }
                rackStats.filter { it.third > 0 && it.second * 100 >= it.third * 80 }.forEach { (location, used, capacity) ->
                    Text("• Rak ${location.rackCode}: $used / $capacity unit", color = if (used >= capacity) Color(0xFFD94B55) else Color(0xFFB7791F), fontSize = 12.sp)
                }
            }
        }
        if (activeSection == "Scan Barcode") {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = InventoryCard), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Scan Barcode Produk", color = Color(0xFF172033), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Arahkan kamera ke barcode produk. Hasil scan akan dicocokkan dengan SKU yang tersimpan.", color = InventoryMuted, fontSize = 12.sp)
                    CameraBarcodeScanner { detected ->
                        val code = detected.trim()
                        if (code.isNotBlank()) {
                            searchQuery = code
                            activeSection = "Cek Stok"
                            showInventoryScanner = false
                        }
                    }
                    TextButton(onClick = { activeSection = "Cek Stok"; showInventoryScanner = false }) { Text("Kembali ke daftar stok") }
                }
            }
        }
        if (activeSection == "Cek Stok") {
        Text("Daftar stok", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Cari nama produk atau SKU") })
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${products.count { it.stock <= 5 }} produk stok menipis (≤ 5)", color = InventoryMuted, fontSize = 12.sp)
            FilterChip(selected = onlyLowStock, onClick = { onlyLowStock = !onlyLowStock }, label = { Text("Stok menipis") })
        }
        val visibleProducts = products.filter { product ->
            val matchesQuery = product.name.contains(searchQuery, ignoreCase = true) || product.sku.contains(searchQuery, ignoreCase = true) || (product.barcode?.contains(searchQuery, ignoreCase = true) == true)
            matchesQuery && (!onlyLowStock || product.stock <= 5)
        }
        Spacer(Modifier.height(6.dp))
        if (visibleProducts.isEmpty()) {
            Text(if (products.isEmpty()) "Tambahkan produk terlebih dahulu pada menu Produk." else "Produk tidak ditemukan pada filter ini.", color = InventoryMuted)
        } else {
            visibleProducts.forEach { product ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
                    colors = CardDefaults.cardColors(containerColor = InventoryCard),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                            Text("SKU: ${product.sku}", color = InventoryMuted, fontSize = 11.sp)
                            val productAssignments = rackAssignments.filter { it.productId == product.id }
                            if (productAssignments.isEmpty()) {
                                Text("Lokasi rak belum ditentukan", color = InventoryMuted, fontSize = 11.sp)
                            } else {
                                productAssignments.forEach { assignment ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${assignment.warehouseName} • Rak ${assignment.rackCode}: ${assignment.quantity} unit", color = InventoryBlue, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                        TextButton(onClick = {
                                            scope.launch {
                                                db.inventoryDao().deleteRackAssignment(assignment.id)
                                                AuditLogger.record(context, "Lokasi Produk", product.id.toString(), "DELETE", "Menghapus penempatan produk dari rak ${assignment.rackCode}.")
                                            }
                                        }) { Text("Hapus", color = Color(0xFFD94B55), fontSize = 10.sp) }
                                    }
                                }
                                val allocated = productAssignments.sumOf { it.quantity }
                                Text("Tersebar: $allocated / ${product.stock} unit", color = if (allocated == product.stock) Color(0xFF168A58) else Color(0xFFB7791F), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                            TextButton(onClick = {
                                assignProductId = product.id
                                assignLocationId = productAssignments.firstOrNull()?.locationId ?: allLocations.firstOrNull()?.id
                                assignQuantity = (productAssignments.firstOrNull()?.quantity ?: 0).toString()
                                assignError = null
                                showAssignRackDialog = true
                            }) { Text("Atur lokasi rak", color = InventoryBlue) }
                        }
                        Column {
                            Text("${product.stock} unit", color = if (product.stock <= 5) Color(0xFFFF7777) else InventoryBlue, fontWeight = FontWeight.Bold)
                            TextButton(onClick = {
                                selectedProductId = product.id
                                selectedWarehouseId = null
                                showDialog = true
                                error = null
                            }) { Text("Ubah stok") }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        }
        if (activeSection == "Layout Rak") {
            Text("WAREHOUSE RACK LAYOUT", color = InventoryBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("Peta lokasi penyimpanan", color = Color(0xFF172033), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Lihat isi setiap rak dan pantau sebaran SKU dari satu layar.", color = InventoryMuted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InventoryMetric("Gudang", warehouses.size.toString(), Modifier.weight(1f))
                InventoryMetric("Lokasi rak", allLocations.size.toString(), Modifier.weight(1f))
                InventoryMetric("Penempatan SKU", rackAssignments.size.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            if (warehouses.isEmpty()) {
                Text("Belum ada gudang. Tambahkan gudang melalui tab Gudang terlebih dahulu.", color = InventoryMuted, fontSize = 12.sp)
            } else {
                warehouses.forEach { warehouse ->
                    val warehouseLocations = allLocations.filter { it.warehouseId == warehouse.id }
                    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), colors = CardDefaults.cardColors(containerColor = InventoryCard), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp)) {
                            Text(warehouse.name, color = Color(0xFF172033), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            if (warehouse.address.isNotBlank()) Text(warehouse.address, color = InventoryMuted, fontSize = 11.sp)
                            Spacer(Modifier.height(10.dp))
                            if (warehouseLocations.isEmpty()) {
                                Text("Belum ada rak di gudang ini.", color = InventoryMuted, fontSize = 12.sp)
                            } else {
                                warehouseLocations.chunked(2).forEach { rackRow ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rackRow.forEach { location ->
                                            val contents = rackAssignments.filter { it.locationId == location.id }
                                            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF2FF)), shape = RoundedCornerShape(12.dp)) {
                                                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                                    Text(location.rackCode, color = InventoryBlue, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                                    if (location.description.isNotBlank()) Text(location.description, color = InventoryMuted, fontSize = 10.sp)
                                                    Spacer(Modifier.height(5.dp))
                                                    Text("${contents.sumOf { it.quantity }} unit • ${contents.size} SKU", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                                    if (contents.isEmpty()) Text("Kosong", color = InventoryMuted, fontSize = 10.sp)
                                                    else contents.forEach { item ->
                                                        Text("• ${item.productName}: ${item.quantity}", color = Color(0xFF40516B), fontSize = 10.sp, maxLines = 2)
                                                    }
                                                }
                                            }
                                        }
                                        if (rackRow.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                            OutlinedButton(onClick = {
                                rackWarehouseId = warehouse.id
                                rackCode = ""
                                rackDescription = ""
                                rackError = null
                                showRackDialog = true
                            }, modifier = Modifier.fillMaxWidth()) { Text("+ Tambah rak di gudang ini") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Catatan: Layout ini membaca penempatan SKU yang sama dengan menu Atur lokasi rak. Mutasi antar rak tetap tercatat di Riwayat Mutasi.", color = InventoryMuted, fontSize = 11.sp)
        }
        if (activeSection == "Riwayat Mutasi" || activeSection == "Cek Stok") {
        Text("Riwayat Pergerakan Stok • ${movements.size}", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        if (movements.isEmpty()) {
            Text("Belum ada riwayat pergerakan stok.", color = InventoryMuted, fontSize = 12.sp)
        } else {
            movements.take(100).forEach { movement ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
                    colors = CardDefaults.cardColors(containerColor = InventoryCard),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(movement.productName, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                            Text(
                                (if (movement.movementType == "IN") "+" else "−") + movement.quantity,
                                color = if (movement.movementType == "IN") Color(0xFF39D98A) else Color(0xFFFF7777),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "${if (movement.movementType == "IN") "Stok masuk" else "Stok keluar"} • ${warehouses.firstOrNull { it.id == movement.warehouseId }?.name ?: "Tanpa gudang"}",
                            color = InventoryMuted, fontSize = 12.sp
                        )
                        if (movement.note.isNotBlank()) Text(movement.note, color = InventoryMuted, fontSize = 12.sp)
                        Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(movement.createdAtUtc)), color = InventoryBlue, fontSize = 11.sp)
                    }
                }
            }
        }
        }
    }


    if (activeSection == "Stock Opname") {
        Text("Riwayat Stock Opname", color = Color(0xFF172033), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("Total pemeriksaan: " + opnameRecords.size, color = InventoryMuted, fontSize = 12.sp)
        Button(onClick = { opnameProductId = products.firstOrNull()?.id; opnameCountedQty = products.firstOrNull()?.stock?.toString() ?: "0"; opnameNote = ""; opnameError = null; showOpnameDialog = true }, enabled = products.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Mulai Stock Opname") }
        opnameRecords.forEach { record ->
            Card(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), colors = CardDefaults.cardColors(containerColor = InventoryCard)) {
                Column(Modifier.padding(13.dp)) {
                    Text(record.productName, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                    Text("Sistem: " + record.systemQty + " • Fisik: " + record.countedQty, color = InventoryMuted)
                    Text("Selisih: " + record.difference, color = if (record.difference < 0) Color.Red else Color(0xFF159B68), fontWeight = FontWeight.Bold)
                    if (record.note.isNotBlank()) Text(record.note, color = InventoryMuted, fontSize = 11.sp)
                    Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(record.createdAtUtc)), color = InventoryBlue, fontSize = 10.sp)
                }
            }
        }
    }
    if (showOpnameDialog) {
        AlertDialog(
            onDismissRequest = { showOpnameDialog = false },
            title = { Text("Stock Opname Produk") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pilih produk atau scan barcode", color = InventoryMuted, fontSize = 12.sp)
                        TextButton(onClick = { opnameScanning = !opnameScanning }) { Text(if (opnameScanning) "Tutup scanner" else "Scan barcode") }
                    }
                    if (opnameScanning) {
                        CameraBarcodeScanner { code ->
                            val match = products.firstOrNull { (it.sku.equals(code.trim(), ignoreCase = true) || it.barcode?.equals(code.trim(), ignoreCase = true) == true) }
                            if (match != null) { opnameProductId = match.id; opnameCountedQty = match.stock.toString(); opnameScanning = false; opnameError = null }
                            else opnameError = "Barcode/SKU tidak cocok dengan data produk yang terdaftar."
                        }
                    }
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(products.firstOrNull { it.id == opnameProductId }?.name ?: "Pilih produk", {}, readOnly = true, label = { Text("Produk") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            products.forEach { product -> DropdownMenuItem(text = { Text(product.name) }, onClick = { opnameProductId = product.id; opnameLocationId = null; opnameCountedQty = product.stock.toString(); expanded = false }) }
                        }
                    }
                    val opnameRacks = rackAssignments.filter { it.productId == opnameProductId }
                    var rackExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = rackExpanded, onExpandedChange = { rackExpanded = it }) {
                        OutlinedTextField(
                            value = opnameRacks.firstOrNull { it.locationId == opnameLocationId }?.let { it.warehouseName + " • " + it.rackCode } ?: "Seluruh stok produk",
                            onValueChange = {}, readOnly = true, label = { Text("Lokasi hitung (opsional)") },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = rackExpanded, onDismissRequest = { rackExpanded = false }) {
                            DropdownMenuItem(text = { Text("Seluruh stok produk") }, onClick = { opnameLocationId = null; opnameCountedQty = (products.firstOrNull { it.id == opnameProductId }?.stock ?: 0).toString(); rackExpanded = false })
                            opnameRacks.forEach { rack -> DropdownMenuItem(text = { Text(rack.warehouseName + " • " + rack.rackCode) }, onClick = { opnameLocationId = rack.locationId; opnameCountedQty = rack.quantity.toString(); rackExpanded = false }) }
                        }
                    }
                    val opnameSystemQty = if (opnameLocationId == null) products.firstOrNull { it.id == opnameProductId }?.stock ?: 0 else opnameRacks.firstOrNull { it.locationId == opnameLocationId }?.quantity ?: 0
                    Text("Stok sistem: " + opnameSystemQty + " unit", color = InventoryMuted, fontSize = 12.sp)
                    OutlinedTextField(opnameCountedQty, { opnameCountedQty = it.filter(Char::isDigit) }, label = { Text("Hasil hitung fisik") }, singleLine = true)
                    OutlinedTextField(opnameNote, { opnameNote = it }, label = { Text("Catatan (opsional)") })
                    opnameError?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = opnameProductId
                    val counted = opnameCountedQty.toIntOrNull()
                    if (id == null || counted == null) opnameError = "Pilih produk dan masukkan hasil hitung yang valid."
                    else scope.launch {
                        val saved = db.inventoryDao().saveStockOpname(id, opnameLocationId, counted, opnameNote)
                        if (saved) {
                            AuditLogger.record(context, "Stock Opname", id.toString(), "ADJUST", "Hasil hitung fisik: " + counted + " unit; lokasi " + (allLocations.firstOrNull { it.id == opnameLocationId }?.rackCode ?: "seluruh stok") + ".")
                            showOpnameDialog = false
                        } else opnameError = "Penyesuaian gagal. Periksa kembali stok."
                    }
                }) { Text("Simpan & Sesuaikan") }
            },
            dismissButton = { TextButton(onClick = { showOpnameDialog = false }) { Text("Batal") } }
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Catat pergerakan stok") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pilih produk atau scan barcode", color = InventoryMuted, fontSize = 12.sp)
                        TextButton(onClick = { movementScanning = !movementScanning }) { Text(if (movementScanning) "Tutup scanner" else "Scan barcode") }
                    }
                    if (movementScanning) {
                        CameraBarcodeScanner { code ->
                            val match = products.firstOrNull { it.sku.equals(code.trim(), ignoreCase = true) }
                            if (match != null) { selectedProductId = match.id; movementScanning = false; error = null }
                            else error = "Barcode tidak cocok dengan SKU produk yang terdaftar."
                        }
                    }
                    var productExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = productExpanded, onExpandedChange = { productExpanded = it }) {
                        OutlinedTextField(value = products.firstOrNull { it.id == selectedProductId }?.name ?: "Pilih produk", onValueChange = {}, readOnly = true, label = { Text("Produk") }, modifier = Modifier.menuAnchor().fillMaxWidth(), trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productExpanded) })
                        ExposedDropdownMenu(expanded = productExpanded, onDismissRequest = { productExpanded = false }) {
                            products.forEach { product -> DropdownMenuItem(text = { Text(product.name) }, onClick = { selectedProductId = product.id; productExpanded = false }) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = movementType == "IN", onClick = { movementType = "IN" }, label = { Text("Stok masuk") })
                        FilterChip(selected = movementType == "OUT", onClick = { movementType = "OUT" }, label = { Text("Stok keluar") })
                    }
                    OutlinedTextField(quantity, { quantity = it.filter(Char::isDigit) }, label = { Text("Jumlah unit") }, singleLine = true)
                    Text("Gudang (opsional)", color = InventoryMuted)
                    var warehouseExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = warehouseExpanded, onExpandedChange = { warehouseExpanded = it }) {
                        OutlinedTextField(
                            value = warehouses.firstOrNull { it.id == selectedWarehouseId }?.name ?: "Tanpa gudang",
                            onValueChange = {}, readOnly = true,
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = warehouseExpanded) }
                        )
                        ExposedDropdownMenu(expanded = warehouseExpanded, onDismissRequest = { warehouseExpanded = false }) {
                            DropdownMenuItem(text = { Text("Tanpa gudang") }, onClick = { selectedWarehouseId = null; warehouseExpanded = false })
                            warehouses.forEach { warehouse ->
                                DropdownMenuItem(text = { Text(warehouse.name) }, onClick = { selectedWarehouseId = warehouse.id; warehouseExpanded = false })
                            }
                        }
                    }
                    val movementLocations = allLocations.filter { it.warehouseId == selectedWarehouseId }
                    if (selectedWarehouseId != null && movementLocations.isNotEmpty()) {
                        var movementRackExpanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = movementRackExpanded, onExpandedChange = { movementRackExpanded = it }) {
                            OutlinedTextField(value = movementLocations.firstOrNull { it.id == selectedLocationId }?.rackCode ?: "Pilih rak (opsional)", onValueChange = {}, readOnly = true, label = { Text("Rak tujuan / asal") }, modifier = Modifier.menuAnchor().fillMaxWidth(), trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = movementRackExpanded) })
                            ExposedDropdownMenu(expanded = movementRackExpanded, onDismissRequest = { movementRackExpanded = false }) {
                                DropdownMenuItem(text = { Text("Tanpa rak") }, onClick = { selectedLocationId = null; movementRackExpanded = false })
                                movementLocations.forEach { location -> DropdownMenuItem(text = { Text(location.rackCode) }, onClick = { selectedLocationId = location.id; movementRackExpanded = false }) }
                            }
                        }
                        Text("Jika rak dipilih, jumlah stok rak ikut diperbarui.", color = InventoryMuted, fontSize = 11.sp)
                    }
                    OutlinedTextField(note, { note = it }, label = { Text("Catatan (opsional)") })
                    error?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val qty = quantity.toIntOrNull()
                    val productId = selectedProductId
                    if (qty == null || qty <= 0 || productId == null) {
                        error = "Masukkan jumlah unit yang valid."
                    } else {
                        scope.launch {
                            try {
                                val movement = StockMovementEntity(productId = productId, warehouseId = selectedWarehouseId, movementType = movementType, quantity = qty, note = note.trim())
                                val saved = if (selectedLocationId != null) db.inventoryDao().recordMovementAtRack(movement, selectedLocationId!!) else db.inventoryDao().recordMovement(movement)
                                if (saved) {
                                    AuditLogger.record(context, "Stok", productId.toString(), movementType, "${movementType} ${qty} unit produk ${products.firstOrNull { it.id == productId }?.name ?: productId}; gudang ${warehouses.firstOrNull { it.id == selectedWarehouseId }?.name ?: "tanpa gudang"}.")
                                    showDialog = false
                                    quantity = "1"
                                    note = ""
                                    error = null
                                } else error = "Stok tidak cukup untuk pengeluaran."
                            } catch (e: IllegalArgumentException) {
                                error = e.message ?: "Data stok tidak valid."
                            }
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Batal") } }
        )
    }

    if (showTransferDialog) {
        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            title = { Text("Mutasi Antar Rak") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    var productExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = productExpanded, onExpandedChange = { productExpanded = it }) {
                        OutlinedTextField(value = products.firstOrNull { it.id == transferProductId }?.name ?: "Pilih produk", onValueChange = {}, readOnly = true, label = { Text("Produk") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = productExpanded, onDismissRequest = { productExpanded = false }) {
                            products.forEach { product -> DropdownMenuItem(text = { Text(product.name) }, onClick = { transferProductId = product.id; transferFromLocationId = null; transferToLocationId = null; productExpanded = false }) }
                        }
                    }
                    val sourceLocations = rackAssignments.filter { it.productId == transferProductId && it.quantity > 0 }
                    var fromExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = fromExpanded, onExpandedChange = { fromExpanded = it }) {
                        OutlinedTextField(value = sourceLocations.firstOrNull { it.locationId == transferFromLocationId }?.let { it.warehouseName + " • " + it.rackCode + " (" + it.quantity + ")" } ?: "Pilih rak asal", onValueChange = {}, readOnly = true, label = { Text("Rak asal") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = fromExpanded, onDismissRequest = { fromExpanded = false }) {
                            sourceLocations.forEach { item -> DropdownMenuItem(text = { Text(item.warehouseName + " • " + item.rackCode + " (" + item.quantity + ")") }, onClick = { transferFromLocationId = item.locationId; if (transferToLocationId == item.locationId) transferToLocationId = null; fromExpanded = false }) }
                        }
                    }
                    var toExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = toExpanded, onExpandedChange = { toExpanded = it }) {
                        OutlinedTextField(value = allLocations.firstOrNull { it.id == transferToLocationId }?.let { it.rackCode } ?: "Pilih rak tujuan", onValueChange = {}, readOnly = true, label = { Text("Rak tujuan") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = toExpanded, onDismissRequest = { toExpanded = false }) {
                            allLocations.filter { it.id != transferFromLocationId }.forEach { loc -> DropdownMenuItem(text = { Text((warehouses.firstOrNull { it.id == loc.warehouseId }?.name ?: "Gudang") + " • " + loc.rackCode) }, onClick = { transferToLocationId = loc.id; toExpanded = false }) }
                        }
                    }
                    OutlinedTextField(transferQuantity, { transferQuantity = it.filter(Char::isDigit) }, label = { Text("Jumlah unit dipindahkan") }, singleLine = true)
                    OutlinedTextField(transferNote, { transferNote = it }, label = { Text("Catatan (opsional)") })
                    transferError?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val productId = transferProductId
                    val fromId = transferFromLocationId
                    val toId = transferToLocationId
                    val qty = transferQuantity.toIntOrNull()
                    if (productId == null || fromId == null || toId == null || qty == null || qty <= 0) transferError = "Pilih produk, rak asal, rak tujuan, dan jumlah yang valid."
                    else scope.launch {
                        val saved = db.inventoryDao().transferRackStock(productId, fromId, toId, qty, transferNote.trim())
                        if (saved) {
                            AuditLogger.record(context, "Mutasi Rak", productId.toString(), "TRANSFER", "Memindahkan " + qty + " unit dari rak " + fromId + " ke rak " + toId + ".")
                            showTransferDialog = false
                        } else transferError = "Stok rak asal tidak cukup atau tujuan tidak valid."
                    }
                }) { Text("Pindahkan") }
            },
            dismissButton = { TextButton(onClick = { showTransferDialog = false }) { Text("Batal") } }
        )
    }

    if (showAssignRackDialog) {
        AlertDialog(
            onDismissRequest = { showAssignRackDialog = false },
            title = { Text("Tempatkan Produk di Rak") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(products.firstOrNull { it.id == assignProductId }?.name.orEmpty(), fontWeight = FontWeight.SemiBold)
                    if (allLocations.isEmpty()) {
                        Text("Buat gudang dan lokasi rak terlebih dahulu pada tab Gudang.", color = InventoryMuted)
                    } else {
                        var locationExpanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = locationExpanded, onExpandedChange = { locationExpanded = it }) {
                            OutlinedTextField(
                                value = allLocations.firstOrNull { it.id == assignLocationId }?.let { location ->
                                    val warehouseName = warehouses.firstOrNull { it.id == location.warehouseId }?.name ?: "Gudang"
                                    "$warehouseName • ${location.rackCode}"
                                } ?: "Pilih rak",
                                onValueChange = {}, readOnly = true, label = { Text("Gudang dan rak") },
                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locationExpanded) }
                            )
                            ExposedDropdownMenu(expanded = locationExpanded, onDismissRequest = { locationExpanded = false }) {
                                allLocations.forEach { location ->
                                    DropdownMenuItem(text = { Text("${warehouses.firstOrNull { it.id == location.warehouseId }?.name ?: "Gudang"} • ${location.rackCode}") },
                                        onClick = {
                                            assignLocationId = location.id
                                            assignQuantity = rackAssignments.firstOrNull { it.productId == assignProductId && it.locationId == location.id }?.quantity?.toString() ?: "0"
                                            locationExpanded = false
                                        })
                                }
                            }
                        }
                        OutlinedTextField(assignQuantity, { assignQuantity = it.filter(Char::isDigit) }, label = { Text("Jumlah unit di rak") }, singleLine = true)
                    }
                    assignError?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(enabled = allLocations.isNotEmpty(), onClick = {
                    val productId = assignProductId
                    val locationId = assignLocationId
                    val qty = assignQuantity.toIntOrNull()
                    if (productId == null || locationId == null || qty == null || qty < 0) { assignError = "Pilih rak dan masukkan jumlah unit yang valid." }
                    else {
                        scope.launch {
                            val saved = db.inventoryDao().saveRackAssignmentWithinCapacity(ProductRackAssignmentEntity(productId = productId, locationId = locationId, quantity = qty))
                            if (saved) {
                                AuditLogger.record(context, "Lokasi Produk", productId.toString(), "UPSERT", "Penempatan produk diperbarui pada rak " + (allLocations.firstOrNull { it.id == locationId }?.rackCode ?: locationId) + ", jumlah " + qty + " unit.")
                                showAssignRackDialog = false
                            } else assignError = "Kapasitas rak terlampaui. Kurangi jumlah atau pilih rak lain."
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAssignRackDialog = false }) { Text("Batal") } }
        )
    }

    if (showRackDialog) {
        AlertDialog(
            onDismissRequest = { showRackDialog = false },
            title = { Text("Tambah Lokasi Rak") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gudang: " + (warehouses.firstOrNull { it.id == rackWarehouseId }?.name ?: "-"), color = InventoryMuted)
                    OutlinedTextField(rackCode, { rackCode = it }, label = { Text("Kode rak (contoh: A-01)") }, singleLine = true)
                    OutlinedTextField(rackDescription, { rackDescription = it }, label = { Text("Keterangan (opsional)") })
                    OutlinedTextField(rackCapacity, { rackCapacity = it.filter(Char::isDigit) }, label = { Text("Kapasitas unit (0 = tanpa batas)") }, singleLine = true)
                    rackError?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val warehouseId = rackWarehouseId
                    val capacity = rackCapacity.toIntOrNull()
                    if (warehouseId == null || rackCode.isBlank()) { rackError = "Pilih gudang dan isi kode rak."; return@TextButton }
                    if (capacity == null || capacity < 0) { rackError = "Kapasitas harus berupa angka nol atau lebih."; return@TextButton }
                    scope.launch {
                        db.inventoryDao().insertWarehouseLocation(WarehouseLocationEntity(warehouseId = warehouseId, rackCode = rackCode.trim(), description = rackDescription.trim(), capacity = capacity))
                        AuditLogger.record(context, "Lokasi Rak", warehouseId.toString(), "CREATE", "Menambahkan rak " + rackCode.trim() + " pada gudang " + (warehouses.firstOrNull { it.id == warehouseId }?.name ?: warehouseId))
                        showRackDialog = false
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showRackDialog = false }) { Text("Batal") } }
        )
    }

    if (showWarehouseDialog) {
        AlertDialog(
            onDismissRequest = { showWarehouseDialog = false },
            title = { Text("Tambah Gudang") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(warehouseName, { warehouseName = it }, label = { Text("Nama gudang") }, singleLine = true)
                    OutlinedTextField(warehouseAddress, { warehouseAddress = it }, label = { Text("Alamat / lokasi (opsional)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (warehouseName.isBlank()) return@TextButton
                    scope.launch {
                        db.inventoryDao().insertWarehouse(WarehouseEntity(name = warehouseName.trim(), address = warehouseAddress.trim()))
                        AuditLogger.record(context, "Gudang", "", "CREATE", "Menambahkan gudang ${warehouseName.trim()}.")
                        warehouseName = ""
                        warehouseAddress = ""
                        showWarehouseDialog = false
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showWarehouseDialog = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun InventoryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = InventoryCard), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = InventoryMuted, fontSize = 11.sp)
            Text(value, color = Color(0xFF172033), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
