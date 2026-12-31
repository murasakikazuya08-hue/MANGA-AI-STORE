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
import id.mangaai.store.data.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SupplierBg = Color(0xFF090D14)
private val SupplierCard = Color(0xFF111925)
private val SupplierCyan = Color(0xFF42D9FF)
private val SupplierMuted = Color(0xFF91A4B8)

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

    Column(Modifier.fillMaxSize().background(SupplierBg).padding(18.dp)) {
        Text("PEMASOK & PEMBELIAN", color = SupplierCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Supplier", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Data pemasok dan pembelian stok terhubung ke inventori serta keuangan.", color = SupplierMuted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { addSupplier = true }, colors = ButtonDefaults.buttonColors(containerColor = SupplierCyan, contentColor = SupplierBg), modifier = Modifier.weight(1f)) { Text("Tambah Supplier") }
            Button(onClick = { error = null; addPurchase = true }, enabled = suppliers.isNotEmpty() && products.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26394A)), modifier = Modifier.weight(1f)) { Text("Catat Pembelian", color = Color.White) }
        }
        Spacer(Modifier.height(14.dp))
        Text("Daftar pemasok • ${suppliers.size}", color = Color.White, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        if (suppliers.isEmpty()) Text("Belum ada supplier. Tambahkan pemasok terlebih dahulu.", color = SupplierMuted, fontSize = 12.sp)
        else suppliers.forEach { supplier ->
            Card(Modifier.fillMaxWidth().padding(bottom = 7.dp), colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(13.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(supplier.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(listOf(supplier.contactPerson, supplier.phone).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Kontak belum diisi" }, color = SupplierMuted, fontSize = 11.sp)
                    if (supplier.address.isNotBlank()) Text(supplier.address, color = SupplierMuted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Riwayat pembelian • ${purchases.size}", color = Color.White, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        if (purchases.isEmpty()) Text("Belum ada transaksi pembelian stok.", color = SupplierMuted, fontSize = 12.sp)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(purchases, key = { it.id }) { purchase ->
                Card(colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(13.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(purchase.productName, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Supplier: ${purchase.supplierName} • ${purchase.quantity} unit", color = SupplierMuted, fontSize = 11.sp)
                        Text("${supplierRupiah(purchase.unitCost)} / unit", color = SupplierMuted, fontSize = 11.sp)
                        Text("Total ${supplierRupiah(purchase.totalCost)}", color = SupplierCyan, fontWeight = FontWeight.Bold)
                        Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(purchase.createdAtUtc)), color = SupplierMuted, fontSize = 10.sp)
                        if (purchase.note.isNotBlank()) Text(purchase.note, color = SupplierMuted, fontSize = 11.sp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseEditor(suppliers: List<SupplierEntity>, products: List<ProductEntity>, errorMessage: String?, onDismiss: () -> Unit, onSave: (StockPurchaseEntity) -> Unit) {
    var supplierId by remember { mutableStateOf(suppliers.firstOrNull()?.id ?: 0L) }
    var productId by remember { mutableStateOf(products.firstOrNull()?.id ?: 0L) }
    var quantity by remember { mutableStateOf("1") }
    var unitCost by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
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
            OutlinedTextField(note, { note = it }, label = { Text("Catatan / nomor invoice") })
            error?.let { Text(it, color = Color.Red, fontSize = 11.sp) }
            errorMessage?.let { Text(it, color = Color(0xFFFF7777), fontSize = 11.sp) }
        }
    }, confirmButton = { TextButton(onClick = { if (supplier == null || product == null || total == null || total <= 0) error = "Supplier, produk, jumlah, dan harga wajib valid." else onSave(StockPurchaseEntity(supplierId = supplierId, productId = productId, quantity = qty!!, unitCost = cost!!, totalCost = total, note = note.trim())) }) { Text("Simpan Pembelian") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}

private fun supplierRupiah(value: Long): String = NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value).replace(",00", "")


@Composable
fun PurchasingScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val purchases by db.supplierDao().observePurchases().collectAsState(initial = emptyList())
    val suppliers by db.supplierDao().observeSuppliers().collectAsState(initial = emptyList())
    val products by db.inventoryDao().observeProducts().collectAsState(initial = emptyList())
    var addPurchase by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val totalCost = purchases.sumOf { it.totalCost }
    val totalUnits = purchases.sumOf { it.quantity }
    Column(Modifier.fillMaxSize().background(SupplierBg).padding(18.dp)) {
        Text("PURCHASING", color = SupplierCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Pembelian & Biaya", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Catat pembelian barang, biaya modal, dan pantau pengeluaran pembelian.", color = SupplierMuted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(13.dp)) { Text("Total biaya pembelian", color = SupplierMuted, fontSize = 11.sp); Text(supplierRupiah(totalCost), color = SupplierCyan, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
            }
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(13.dp)) { Text("Barang dibeli", color = SupplierMuted, fontSize = 11.sp); Text("$totalUnits unit", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { error = null; addPurchase = true }, enabled = suppliers.isNotEmpty() && products.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = SupplierCyan, contentColor = SupplierBg)) { Text("+ Catat Pembelian") }
        if (suppliers.isEmpty() || products.isEmpty()) Text("Untuk mencatat pembelian, tambahkan supplier dan produk terlebih dahulu melalui menu Supplier dan Produk.", color = SupplierMuted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Text("Riwayat pembelian • ${purchases.size}", color = Color.White, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        if (purchases.isEmpty()) Text("Belum ada pembelian yang tercatat.", color = SupplierMuted)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(purchases, key = { it.id }) { purchase ->
                Card(colors = CardDefaults.cardColors(containerColor = SupplierCard), shape = RoundedCornerShape(13.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(purchase.productName, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Supplier: ${purchase.supplierName} • ${purchase.quantity} unit", color = SupplierMuted, fontSize = 11.sp)
                        Text("Harga/unit: ${supplierRupiah(purchase.unitCost)}", color = SupplierMuted, fontSize = 11.sp)
                        Text("Total biaya: ${supplierRupiah(purchase.totalCost)}", color = SupplierCyan, fontWeight = FontWeight.Bold)
                        Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(purchase.createdAtUtc)), color = SupplierMuted, fontSize = 10.sp)
                        if (purchase.note.isNotBlank()) Text("Catatan: ${purchase.note}", color = SupplierMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
    if (addPurchase) PurchaseEditor(suppliers, products, error, onDismiss = { addPurchase = false }) { purchase ->
        scope.launch {
            try {
                db.supplierDao().recordPurchase(purchase)
                AuditLogger.record(context, "Purchasing", purchase.productId.toString(), "CREATE", "Pembelian ${purchase.quantity} unit produk dari ${purchase.supplierId}, total Rp${purchase.totalCost}.")
                addPurchase = false
                error = null
            } catch (e: Exception) { error = e.message ?: "Pembelian gagal disimpan." }
        }
    }
}
