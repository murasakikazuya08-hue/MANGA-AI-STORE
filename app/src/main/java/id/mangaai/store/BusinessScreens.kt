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
import id.mangaai.store.data.FinanceEntryEntity
import id.mangaai.store.data.OrderEntity
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val PageBg = Color(0xFF090D14)
private val CardBg = Color(0xFF111925)
private val AccentBlue = Color(0xFF42D9FF)
private val SubtleText = Color(0xFF91A4B8)

private fun rupiah(value: Long): String =
    NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value).replace(",00", "")

@Composable
fun OrdersScreen() {
    val context = LocalContext.current
    val dao = remember { StoreDatabase.getInstance(context).businessDao() }
    val orders by dao.observeOrders().collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    var number by remember { mutableStateOf("") }
    var customer by remember { mutableStateOf("") }
    var marketplace by remember { mutableStateOf("Shopee") }
    var amount by remember { mutableStateOf("") }
    var editingOrder by remember { mutableStateOf<OrderEntity?>(null) }
    var statusKind by remember { mutableStateOf("SHIPPING") }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(PageBg).padding(20.dp)) {
        Text("Pesanan", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Kelola order dan status pengiriman", color = SubtleText)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Total pesanan", orders.size.toString(), Modifier.weight(1f))
            MetricCard("Menunggu proses", orders.count { it.shippingStatus == "PENDING" }.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = { showAdd = true }, colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PageBg)) {
            Text("Tambah pesanan")
        }
        Spacer(Modifier.height(12.dp))
        if (orders.isEmpty()) {
            Text("Belum ada pesanan. Tambahkan pesanan pertama untuk mulai mencatat order.", color = SubtleText)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(orders, key = { it.id }) { order ->
                    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(order.orderNumber, color = AccentBlue, fontWeight = FontWeight.Bold)
                            Text(order.customerName, color = Color.White)
                            Text("${order.marketplace} • ${rupiah(order.totalAmount)}", color = SubtleText, fontSize = 12.sp)
                            Text("Pengiriman: ${order.shippingStatus}  |  Pembayaran: ${order.paymentStatus}", color = Color(0xFF39D98A), fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { editingOrder = order; statusKind = "SHIPPING" }) { Text("Status kirim") }
                                TextButton(onClick = { editingOrder = order; statusKind = "PAYMENT" }) { Text("Status bayar") }
                            }
                        }
                    }
                }
            }
        }
    }

    editingOrder?.let { order ->
        val choices = if (statusKind == "SHIPPING")
            listOf("PENDING", "PROCESSING", "SHIPPED", "DELIVERED", "CANCELLED")
        else listOf("UNPAID", "PAID", "REFUNDED")
        AlertDialog(
            onDismissRequest = { editingOrder = null },
            title = { Text(if (statusKind == "SHIPPING") "Status pengiriman" else "Status pembayaran") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    choices.forEach { choice ->
                        TextButton(onClick = {
                            scope.launch {
                                if (statusKind == "SHIPPING") dao.updateShippingStatus(order.id, choice)
                                else dao.updatePaymentStatus(order.id, choice)
                                editingOrder = null
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(choice, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editingOrder = null }) { Text("Tutup") } }
        )
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Tambah pesanan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(number, { number = it }, label = { Text("Nomor pesanan") }, singleLine = true)
                    OutlinedTextField(customer, { customer = it }, label = { Text("Nama pelanggan") }, singleLine = true)
                    OutlinedTextField(marketplace, { marketplace = it }, label = { Text("Marketplace") }, singleLine = true)
                    OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("Total (Rupiah)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val total = amount.toLongOrNull()
                    if (number.isNotBlank() && customer.isNotBlank() && total != null && total >= 0) {
                        scope.launch {
                            dao.insertOrder(OrderEntity(orderNumber = number.trim(), customerName = customer.trim(), marketplace = marketplace.trim().ifBlank { "Manual" }, totalAmount = total))
                            number = ""; customer = ""; amount = ""; showAdd = false
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun FinanceScreen() {
    val context = LocalContext.current
    val dao = remember { StoreDatabase.getInstance(context).businessDao() }
    val entries by dao.observeFinanceEntries().collectAsState(initial = emptyList())
    val net by dao.observeNetCashFlow().collectAsState(initial = 0L)
    var showAdd by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf("INCOME") }
    var category by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(PageBg).padding(20.dp)) {
        Text("Keuangan", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Catat pemasukan dan pengeluaran toko", color = SubtleText)
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Arus kas bersih tercatat", color = SubtleText, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text(rupiah(net), color = if (net >= 0) Color(0xFF39D98A) else Color(0xFFFF6B6B), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("${entries.size} transaksi tersimpan", color = SubtleText, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = { showAdd = true }, colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PageBg)) {
            Text("Tambah transaksi")
        }
        Spacer(Modifier.height(12.dp))
        if (entries.isEmpty()) {
            Text("Belum ada transaksi keuangan.", color = SubtleText)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.category, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(entry.note.ifBlank { if (entry.entryType == "INCOME") "Pemasukan" else "Pengeluaran" }, color = SubtleText, fontSize = 11.sp)
                            }
                            Text((if (entry.entryType == "INCOME") "+" else "-") + rupiah(entry.amount), color = if (entry.entryType == "INCOME") Color(0xFF39D98A) else Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Tambah transaksi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == "INCOME", onClick = { type = "INCOME" }, label = { Text("Pemasukan") })
                        FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE" }, label = { Text("Pengeluaran") })
                    }
                    OutlinedTextField(category, { category = it }, label = { Text("Kategori") }, singleLine = true)
                    OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("Nominal Rupiah") }, singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text("Catatan (opsional)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = amount.toLongOrNull()
                    if (category.isNotBlank() && value != null && value > 0) {
                        scope.launch {
                            dao.insertFinanceEntry(FinanceEntryEntity(entryType = type, category = category.trim(), amount = value, note = note.trim()))
                            category = ""; amount = ""; note = ""; showAdd = false
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = SubtleText, fontSize = 11.sp)
            Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
