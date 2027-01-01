package id.mangaai.store

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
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
import id.mangaai.store.data.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar
import java.io.File
import java.io.FileOutputStream

private val SupplierBg = Color(0xFFF4F7FB)
private val SupplierCard = Color(0xFFFFFFFF)
private val SupplierCyan = Color(0xFF367CF6)
private val SupplierMuted = Color(0xFF778399)

@Composable
fun SupplierScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val suppliers by db.supplierDao().observeSuppliers().collectAsState(initial = emptyList())
    val purchases by db.supplierDao().observePurchases().collectAsState(initial = emptyList())
    val products by db.inventoryDao().observeProducts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var addSupplier by remember { mutableStateOf(false) }
    var addPurchase by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(SupplierBg).padding(18.dp).verticalScroll(rememberScrollState())) {
        Text("PEMASOK & PEMBELIAN", color = SupplierCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Supplier", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Data pemasok dan pembelian stok terhubung ke inventori serta keuangan.", color = SupplierMuted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { addSupplier = true }, colors = ButtonDefaults.buttonColors(containerColor = SupplierCyan, contentColor = SupplierBg), modifier = Modifier.weight(1f)) { Text("Tambah Supplier") }
            Button(onClick = { error = null; addPurchase = true }, enabled = suppliers.isNotEmpty() && products.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26394A)), modifier = Modifier.weight(1f)) { Text("Catat Pembelian", color = Color(0xFF172033)) }
        }
        Spacer(Modifier.height(14.dp))
        Text("Daftar pemasok • ${suppliers.size}", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        if (suppliers.isEmpty()) Text("Belum ada supplier. Tambahkan pemasok terlebih dahulu.", color = SupplierMuted, fontSize = 12.sp)
        else suppliers.forEach { supplier ->
            Card(Modifier.fillMaxWidth().padding(bottom = 7.dp), colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(13.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(supplier.name, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                    Text(listOf(supplier.contactPerson, supplier.phone).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Kontak belum diisi" }, color = SupplierMuted, fontSize = 11.sp)
                    if (supplier.address.isNotBlank()) Text(supplier.address, color = SupplierMuted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Riwayat pembelian • ${purchases.size}", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        if (purchases.isEmpty()) Text("Belum ada transaksi pembelian stok.", color = SupplierMuted, fontSize = 12.sp)
        else LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(purchases, key = { it.id }) { purchase ->
                Card(colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(13.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(purchase.productName, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                        Text("Supplier: ${purchase.supplierName} • ${purchase.quantity} unit", color = SupplierMuted, fontSize = 11.sp)
                        Text("${supplierRupiah(purchase.unitCost)} / unit", color = SupplierMuted, fontSize = 11.sp)
                        Text("Total ${supplierRupiah(purchase.totalCost)}", color = SupplierCyan, fontWeight = FontWeight.Bold)
                        Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(purchase.createdAtUtc)), color = SupplierMuted, fontSize = 10.sp)
                        if (purchase.note.isNotBlank()) Text(purchase.note, color = SupplierMuted, fontSize = 11.sp)
                        if (purchase.receiptPhotoUri.isNotBlank()) AsyncImage(model = purchase.receiptPhotoUri, contentDescription = "Galeri nota pembelian", modifier = Modifier.fillMaxWidth().height(160.dp))
                    }
                }
            }
        }
    }

    if (addSupplier) SupplierEditor(onDismiss = { addSupplier = false }) { supplier ->
        scope.launch { db.supplierDao().insertSupplier(supplier); AuditLogger.record(context, "Supplier", "", "CREATE", "Menambahkan supplier ${supplier.name}."); addSupplier = false }
    }
    if (addPurchase) PurchaseEditor(suppliers, products, error, onDismiss = { addPurchase = false }) { purchase ->
        scope.launch {
            try {
                db.supplierDao().recordPurchase(purchase)
                AuditLogger.record(context, "Pembelian Stok", purchase.productId.toString(), "CREATE", "Pembelian ${purchase.quantity} unit produk ID ${purchase.productId} dari supplier ID ${purchase.supplierId}, total Rp${purchase.totalCost}.")
                addPurchase = false
                error = null
            } catch (e: Exception) { error = e.message ?: "Pembelian gagal disimpan." }
        }
    }
}

@Composable
private fun SupplierEditor(onDismiss: () -> Unit, onSave: (SupplierEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Tambah Supplier") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Nama supplier *") }, singleLine = true)
            OutlinedTextField(contact, { contact = it }, label = { Text("Nama kontak") }, singleLine = true)
            OutlinedTextField(phone, { phone = it }, label = { Text("Nomor telepon") }, singleLine = true)
            OutlinedTextField(address, { address = it }, label = { Text("Alamat") })
            OutlinedTextField(note, { note = it }, label = { Text("Catatan") })
            error?.let { Text(it, color = Color.Red, fontSize = 11.sp) }
        }
    }, confirmButton = { TextButton(onClick = { if (name.isBlank()) error = "Nama supplier wajib diisi." else onSave(SupplierEntity(name = name.trim(), contactPerson = contact.trim(), phone = phone.trim(), address = address.trim(), note = note.trim())) }) { Text("Simpan") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun PurchaseEditor(suppliers: List<SupplierEntity>, products: List<ProductEntity>, errorMessage: String?, onDismiss: () -> Unit, onSave: (StockPurchaseEntity) -> Unit) {
    var supplierId by remember { mutableStateOf(suppliers.firstOrNull()?.id ?: 0L) }
    var productId by remember { mutableStateOf(products.firstOrNull()?.id ?: 0L) }
    var quantity by remember { mutableStateOf("1") }
    var unitCost by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf("") }
    val context = LocalContext.current
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) receiptUri = saveReceiptPhoto(context, uri) }
    var selectedDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var supplierMenu by remember { mutableStateOf(false) }
    var productMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val supplier = suppliers.firstOrNull { it.id == supplierId }
    val product = products.firstOrNull { it.id == productId }
    val qty = quantity.toIntOrNull()
    val cost = unitCost.toLongOrNull()
    val total = if (qty != null && cost != null && qty > 0 && cost >= 0) qty.toLong() * cost else null
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Catat Pembelian Stok") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            ExposedDropdownMenuBox(expanded = supplierMenu, onExpandedChange = { supplierMenu = it }) {
                OutlinedTextField(supplier?.name ?: "Pilih supplier", {}, readOnly = true, label = { Text("Supplier") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                ExposedDropdownMenu(expanded = supplierMenu, onDismissRequest = { supplierMenu = false }) { suppliers.forEach { s -> DropdownMenuItem(text = { Text(s.name) }, onClick = { supplierId = s.id; supplierMenu = false }) } }
            }
            ExposedDropdownMenuBox(expanded = productMenu, onExpandedChange = { productMenu = it }) {
                OutlinedTextField(product?.name ?: "Pilih produk", {}, readOnly = true, label = { Text("Produk") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                ExposedDropdownMenu(expanded = productMenu, onDismissRequest = { productMenu = false }) { products.forEach { p -> DropdownMenuItem(text = { Text("${p.name} • ${p.sku}") }, onClick = { productId = p.id; productMenu = false }) } }
            }
            OutlinedTextField(quantity, { quantity = it.filter(Char::isDigit) }, label = { Text("Jumlah unit") }, singleLine = true)
            OutlinedTextField(unitCost, { unitCost = it.filter(Char::isDigit) }, label = { Text("Harga modal per unit (Rp)") }, singleLine = true)
            Text("Total pembelian: ${total?.let(::supplierRupiah) ?: "—"}", color = SupplierCyan, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Tanggal pembelian: ${SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date(selectedDateMillis))}") }
            OutlinedButton(onClick = { receiptPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text(if (receiptUri.isBlank()) "＋ Foto Nota (wajib)" else "Ganti Foto Nota") }
            if (receiptUri.isNotBlank()) AsyncImage(model = receiptUri, contentDescription = "Foto nota pembelian", modifier = Modifier.fillMaxWidth().height(150.dp))
            OutlinedTextField(note, { note = it }, label = { Text("Catatan / nomor invoice") })
            error?.let { Text(it, color = Color.Red, fontSize = 11.sp) }
            errorMessage?.let { Text(it, color = Color(0xFFFF7777), fontSize = 11.sp) }
        }
    }, confirmButton = { TextButton(onClick = { if (supplier == null || product == null || total == null || total <= 0) error = "Supplier, produk, jumlah, dan harga wajib valid." else if (receiptUri.isBlank()) error = "Foto nota wajib dilampirkan." else onSave(StockPurchaseEntity(supplierId = supplierId, productId = productId, quantity = qty!!, unitCost = cost!!, totalCost = total, note = note.trim(), createdAtUtc = selectedDateMillis, receiptPhotoUri = receiptUri)) }) { Text("Simpan Pembelian") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(onDismissRequest = { showDatePicker = false }, confirmButton = { TextButton(onClick = { pickerState.selectedDateMillis?.let { selectedDateMillis = it }; showDatePicker = false }) { Text("Pilih") } }, dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Batal") } }) { DatePicker(state = pickerState) }
    }
}

private fun saveReceiptPhoto(context: android.content.Context, uri: Uri): String {
    val directory = File(context.filesDir, "receipt_gallery").apply { mkdirs() }
    val destination = File(directory, "receipt_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(destination).use { output -> input.copyTo(output) }
    } ?: return ""
    return destination.absolutePath
}

private fun supplierRupiah(value: Long): String = NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value).replace(",00", "")


@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PurchasingScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    var showPoChecklist by remember { mutableStateOf(false) }
    if (showPoChecklist) {
        PurchaseOrderChecklistScreen(onBack = { showPoChecklist = false })
        return
    }
    val purchases by db.supplierDao().observePurchases().collectAsState(initial = emptyList())
    val suppliers by db.supplierDao().observeSuppliers().collectAsState(initial = emptyList())
    val products by db.inventoryDao().observeProducts().collectAsState(initial = emptyList())
    val financeEntries by db.businessDao().observeFinanceEntries().collectAsState(initial = emptyList())
    val otherCosts = financeEntries.filter { it.entryType == "EXPENSE" && it.category != "Pembelian Stok" }
    val otherCostTotal = otherCosts.sumOf { it.amount }
    var addPurchase by remember { mutableStateOf(false) }
    var costType by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var costCategory by remember { mutableStateOf("") }
    var costAmount by remember { mutableStateOf("") }
    var costNote by remember { mutableStateOf("") }
    var costReceiptUri by remember { mutableStateOf("") }
    val costReceiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) costReceiptUri = saveReceiptPhoto(context, uri) }
    var costDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var showCostDatePicker by remember { mutableStateOf(false) }
    var costError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val totalCost = purchases.sumOf { it.totalCost }
    val totalUnits = purchases.sumOf { it.quantity }
    val costOptions = when (costType) {
        "OPEX Packing" -> listOf("Bubble wrap", "Polymailer", "Kardus", "Lakban", "Label pengiriman", "Printer / tinta", "Perlengkapan packing lain")
        "Biaya Operasional Harian" -> listOf("Transportasi", "Listrik", "Internet / telepon", "Konsumsi", "Parkir", "Kebersihan", "Operasional lainnya")
        else -> emptyList()
    }
    Column(Modifier.fillMaxSize().background(SupplierBg).padding(18.dp).verticalScroll(rememberScrollState())) {
        Text("PURCHASING", color = SupplierCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Pembelian & Biaya", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Pisahkan HPP produk, OPEX packing, dan biaya operasional harian.", color = SupplierMuted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = { showPoChecklist = true }, modifier = Modifier.fillMaxWidth()) {
            Text("PO Checklist • Pantau Purchase Order")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(13.dp)) { Text("Pembelian HPP SKU", color = SupplierMuted, fontSize = 11.sp); Text(supplierRupiah(totalCost), color = SupplierCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(13.dp)) { Text("Total OPEX & biaya", color = SupplierMuted, fontSize = 11.sp); Text(supplierRupiah(otherCostTotal), color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Total unit SKU dibeli: $totalUnits", color = SupplierMuted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Text("FITUR PURCHASING", color = SupplierCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(7.dp))
        Button(onClick = { error = null; addPurchase = true }, enabled = suppliers.isNotEmpty() && products.isNotEmpty(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = SupplierCyan, contentColor = SupplierBg)) {
            Text("＋ Pembelian HPP SKU")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { costType = "OPEX Packing"; costCategory = "Bubble wrap"; costAmount = ""; costNote = ""; costReceiptUri = ""; costDateMillis = System.currentTimeMillis(); costError = null }, modifier = Modifier.weight(1f)) { Text("OPEX Packing") }
            OutlinedButton(onClick = { costType = "Biaya Operasional Harian"; costCategory = "Transportasi"; costAmount = ""; costNote = ""; costDateMillis = System.currentTimeMillis(); costError = null }, modifier = Modifier.weight(1f)) { Text("Operasional Harian") }
        }
        if (suppliers.isEmpty() || products.isEmpty()) Text("Untuk Pembelian HPP SKU, tambahkan supplier dan produk beserta SKU terlebih dahulu.", color = SupplierMuted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("Riwayat pembelian HPP SKU • ${purchases.size}", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold) }
            if (purchases.isEmpty()) item { Text("Belum ada pembelian HPP SKU.", color = SupplierMuted, fontSize = 12.sp) }
            items(purchases, key = { "purchase-${it.id}" }) { purchase ->
                Card(colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(13.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(purchase.productName, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                        Text("Supplier: ${purchase.supplierName} • ${purchase.quantity} unit", color = SupplierMuted, fontSize = 11.sp)
                        Text("HPP/unit: ${supplierRupiah(purchase.unitCost)}", color = SupplierMuted, fontSize = 11.sp)
                        Text("Total pembelian: ${supplierRupiah(purchase.totalCost)}", color = SupplierCyan, fontWeight = FontWeight.Bold)
                        Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(purchase.createdAtUtc)), color = SupplierMuted, fontSize = 10.sp)
                        if (purchase.note.isNotBlank()) Text("Catatan/invoice: ${purchase.note}", color = SupplierMuted, fontSize = 11.sp)
                        if (purchase.receiptPhotoUri.isNotBlank()) AsyncImage(model = purchase.receiptPhotoUri, contentDescription = "Galeri nota HPP SKU", modifier = Modifier.fillMaxWidth().height(160.dp))
                    }
                }
            }
            item { Spacer(Modifier.height(6.dp)); Text("Riwayat OPEX Packing & Operasional Harian • ${otherCosts.size}", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold) }
            if (otherCosts.isEmpty()) item { Text("Belum ada biaya tambahan yang dicatat.", color = SupplierMuted, fontSize = 12.sp) }
            items(otherCosts, key = { "cost-${it.id}" }) { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(13.dp)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.category, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                            if (entry.note.isNotBlank()) Text(entry.note, color = SupplierMuted, fontSize = 11.sp)
                            if (entry.receiptPhotoUri.isNotBlank()) AsyncImage(model = entry.receiptPhotoUri, contentDescription = "Galeri nota biaya", modifier = Modifier.fillMaxWidth().height(160.dp))
                            Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(entry.createdAtUtc)), color = SupplierMuted, fontSize = 10.sp)
                        }
                        Text(supplierRupiah(entry.amount), color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (addPurchase) PurchaseEditor(suppliers, products, error, onDismiss = { addPurchase = false }) { purchase ->
        scope.launch {
            try {
                db.supplierDao().recordPurchase(purchase)
                AuditLogger.record(context, "Purchasing HPP SKU", purchase.productId.toString(), "CREATE", "Pembelian ${purchase.quantity} unit SKU dari supplier ${purchase.supplierId}, total Rp${purchase.totalCost}.")
                addPurchase = false
                error = null
            } catch (e: Exception) { error = e.message ?: "Pembelian gagal disimpan." }
        }
    }
    if (showCostDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = costDateMillis)
        DatePickerDialog(onDismissRequest = { showCostDatePicker = false }, confirmButton = { TextButton(onClick = { pickerState.selectedDateMillis?.let { costDateMillis = it }; showCostDatePicker = false }) { Text("Pilih") } }, dismissButton = { TextButton(onClick = { showCostDatePicker = false }) { Text("Batal") } }) { DatePicker(state = pickerState) }
    }
    if (costType != null) AlertDialog(
        onDismissRequest = { costType = null },
        title = { Text("Catat $costType") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Jenis biaya", color = SupplierMuted, fontSize = 12.sp)
                costOptions.forEach { option ->
                    FilterChip(selected = costCategory == option, onClick = { costCategory = option }, label = { Text(option) })
                }
                OutlinedButton(onClick = { showCostDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Tanggal biaya: ${SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date(costDateMillis))}") }
                OutlinedButton(onClick = { costReceiptPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text(if (costReceiptUri.isBlank()) "＋ Foto Nota (wajib)" else "Ganti Foto Nota") }
                if (costReceiptUri.isNotBlank()) AsyncImage(model = costReceiptUri, contentDescription = "Foto nota biaya", modifier = Modifier.fillMaxWidth().height(150.dp))
                OutlinedTextField(costAmount, { costAmount = it.filter(Char::isDigit) }, label = { Text("Nominal biaya (Rp)") }, singleLine = true)
                OutlinedTextField(costNote, { costNote = it }, label = { Text("Keterangan / nomor nota") })
                costError?.let { Text(it, color = Color(0xFFFF7777), fontSize = 11.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = costAmount.toLongOrNull()
                if (amount == null || amount <= 0 || costCategory.isBlank()) costError = "Pilih jenis biaya dan isi nominal lebih dari nol."
                else if (costReceiptUri.isBlank()) costError = "Foto nota wajib dilampirkan."
                else scope.launch {
                    val category = "$costType - $costCategory"
                    db.businessDao().insertFinanceEntry(FinanceEntryEntity(entryType = "EXPENSE", category = category, amount = amount, note = costNote.trim(), createdAtUtc = costDateMillis, receiptPhotoUri = costReceiptUri))
                    AuditLogger.record(context, "Purchasing", "", "CREATE", "Mencatat $category sebesar Rp$amount.")
                    costType = null
                    costAmount = ""; costNote = ""; costError = null
                }
            }) { Text("Simpan Biaya") }
        },
        dismissButton = { TextButton(onClick = { costType = null }) { Text("Batal") } }
    )
}
