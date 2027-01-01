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
import id.mangaai.store.data.PurchaseOrderChecklistEntity
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PoBlue = Color(0xFF367CF6)
private val PoMuted = Color(0xFF778399)
private fun poRupiah(value: Long) = NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value).replace(",00", "")
private fun poDate(value: Long) = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date(value))

@Composable
fun PurchaseOrderChecklistScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val dao = remember { StoreDatabase.getInstance(context).purchaseOrderChecklistDao() }
    val records by dao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var poNumber by remember { mutableStateOf("") }
    var supplier by remember { mutableStateOf("") }
    var itemsText by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var total by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Color(0xFFF4F7FB)).padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("PURCHASING", color = PoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("PO Checklist", color = Color(0xFF172033), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Pantau konfirmasi supplier sampai stok masuk sistem.", color = PoMuted, fontSize = 12.sp)
            }
            TextButton(onClick = onBack) { Text("Kembali") }
        }
        Spacer(Modifier.height(12.dp))
        val done = records.count { it.stockPosted }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp)) { Text("Total PO", color = PoMuted, fontSize = 11.sp); Text(records.size.toString(), fontWeight = FontWeight.Bold, color = PoBlue, fontSize = 21.sp) }
            }
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp)) { Text("Selesai", color = PoMuted, fontSize = 11.sp); Text(done.toString(), fontWeight = FontWeight.Bold, color = Color(0xFF159B72), fontSize = 21.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { error = null; showAdd = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PoBlue)) { Text("＋ Buat PO Checklist") }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (records.isEmpty()) item { Text("Belum ada PO. Buat checklist untuk mulai memantau pembelian.", color = PoMuted, fontSize = 12.sp) }
            items(records, key = { it.id }) { record ->
                var supplierConfirmed by remember(record.id, record.supplierConfirmed) { mutableStateOf(record.supplierConfirmed) }
                var invoiceReceived by remember(record.id, record.invoiceReceived) { mutableStateOf(record.invoiceReceived) }
                var goodsReceived by remember(record.id, record.goodsReceived) { mutableStateOf(record.goodsReceived) }
                var quantityChecked by remember(record.id, record.quantityChecked) { mutableStateOf(record.quantityChecked) }
                var qualityChecked by remember(record.id, record.qualityChecked) { mutableStateOf(record.qualityChecked) }
                var stockPosted by remember(record.id, record.stockPosted) { mutableStateOf(record.stockPosted) }
                val checks = listOf(supplierConfirmed, invoiceReceived, goodsReceived, quantityChecked, qualityChecked, stockPosted)
                val labels = listOf("Supplier mengonfirmasi PO", "Invoice / nota diterima", "Barang sudah diterima", "Jumlah barang sudah dihitung", "Kualitas barang sudah dicek", "Stok sudah dicatat di Inventory")
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(record.poNumber, color = PoBlue, fontWeight = FontWeight.Bold)
                                Text(record.supplierName, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                            }
                            Text("\${checks.count { it }}/6", color = if (checks.all { it }) Color(0xFF159B72) else PoBlue, fontWeight = FontWeight.Bold)
                        }
                        Text(record.itemSummary, color = PoMuted, fontSize = 12.sp)
                        Text("\${record.quantity} unit • Estimasi \${poRupiah(record.estimatedTotal)}", color = PoMuted, fontSize = 11.sp)
                        Text("Tanggal PO: \${poDate(record.orderDateUtc)} • Target: \${poDate(record.expectedDateUtc)}", color = PoMuted, fontSize = 10.sp)
                        HorizontalDivider()
                        labels.forEachIndexed { index, label ->
                            Row(Modifier.fillMaxWidth()) {
                                Checkbox(checked = checks[index], onCheckedChange = { value ->
                                    when (index) {
                                        0 -> supplierConfirmed = value
                                        1 -> invoiceReceived = value
                                        2 -> goodsReceived = value
                                        3 -> quantityChecked = value
                                        4 -> qualityChecked = value
                                        5 -> stockPosted = value
                                    }
                                    scope.launch {
                                        dao.updateChecklist(record.id, if(index==0)value else supplierConfirmed, if(index==1)value else invoiceReceived, if(index==2)value else goodsReceived, if(index==3)value else quantityChecked, if(index==4)value else qualityChecked, if(index==5)value else stockPosted)
                                    }
                                })
                                Text(label, modifier = Modifier.padding(top = 12.dp), color = Color(0xFF172033), fontSize = 12.sp)
                            }
                        }
                        if (record.note.isNotBlank()) Text("Catatan: \${record.note}", color = PoMuted, fontSize = 11.sp)
                        TextButton(onClick = { scope.launch { dao.delete(record.id) } }) { Text("Hapus PO", color = Color(0xFFD34D59)) }
                    }
                }
            }
        }
    }

    if (showAdd) AlertDialog(
        onDismissRequest = { showAdd = false },
        title = { Text("Buat PO Checklist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(poNumber, { poNumber = it }, label = { Text("Nomor PO") }, singleLine = true)
                OutlinedTextField(supplier, { supplier = it }, label = { Text("Nama supplier") }, singleLine = true)
                OutlinedTextField(itemsText, { itemsText = it }, label = { Text("Ringkasan barang / SKU") })
                OutlinedTextField(quantity, { quantity = it.filter(Char::isDigit) }, label = { Text("Total kuantitas") }, singleLine = true)
                OutlinedTextField(total, { total = it.filter(Char::isDigit) }, label = { Text("Estimasi total (Rp)") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Catatan") })
                error?.let { Text(it, color = Color(0xFFD34D59), fontSize = 11.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val qty = quantity.toIntOrNull()
                val amount = total.toLongOrNull()
                when {
                    poNumber.isBlank() || supplier.isBlank() || itemsText.isBlank() -> error = "Nomor PO, supplier, dan ringkasan barang wajib diisi."
                    qty == null || qty <= 0 -> error = "Kuantitas harus lebih dari nol."
                    amount == null || amount < 0 -> error = "Estimasi total tidak valid."
                    else -> scope.launch {
                        val normalized = poNumber.trim()
                        if (dao.countByPoNumber(normalized) > 0) error = "Nomor PO sudah digunakan."
                        else {
                            val now = System.currentTimeMillis()
                            dao.insert(PurchaseOrderChecklistEntity(poNumber = normalized, supplierName = supplier.trim(), itemSummary = itemsText.trim(), quantity = qty, estimatedTotal = amount, orderDateUtc = now, expectedDateUtc = now, note = note.trim()))
                            poNumber = ""; supplier = ""; itemsText = ""; quantity = "1"; total = ""; note = ""; error = null; showAdd = false
                        }
                    }
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
    )
}
