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
import id.mangaai.store.data.FinanceEntryEntity
import id.mangaai.store.data.OrderEntity
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val PageBg = Color(0xFFF4F7FB)
private val CardBg = Color(0xFFFFFFFF)
private val AccentBlue = Color(0xFF367CF6)
private val SubtleText = Color(0xFF778399)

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
    var orderError by remember { mutableStateOf("") }
    var editingOrder by remember { mutableStateOf<OrderEntity?>(null) }
    var statusKind by remember { mutableStateOf("SHIPPING") }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(PageBg).padding(20.dp).verticalScroll(rememberScrollState())) {
        Text("Pesanan", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Kelola order dan status pengiriman", color = SubtleText)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Total pesanan", orders.size.toString(), Modifier.weight(1f))
            MetricCard("Menunggu proses", orders.count { it.shippingStatus == "PENDING" }.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = { orderError = ""; showAdd = true }, colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PageBg)) {
            Text("Tambah pesanan")
        }
        Spacer(Modifier.height(12.dp))
        if (orders.isEmpty()) {
            Text("Belum ada pesanan. Tambahkan pesanan pertama untuk mulai mencatat order.", color = SubtleText)
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(orders, key = { it.id }) { order ->
                    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(order.orderNumber, color = AccentBlue, fontWeight = FontWeight.Bold)
                            Text(order.customerName, color = Color(0xFF172033))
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
                                AuditLogger.record(context, "Pesanan", order.id.toString(), "UPDATE", "${if (statusKind == "SHIPPING") "Status pengiriman" else "Status pembayaran"} pesanan ${order.orderNumber} diubah menjadi $choice.")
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
                    if (orderError.isNotBlank()) Text(orderError, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val total = amount.toLongOrNull()
                    when {
                        number.isBlank() -> orderError = "Nomor pesanan wajib diisi."
                        customer.isBlank() -> orderError = "Nama pelanggan wajib diisi."
                        total == null || total < 0 -> orderError = "Nominal pesanan tidak valid."
                        else -> scope.launch {
                            val normalizedNumber = number.trim()
                            if (dao.countOrdersWithNumber(normalizedNumber) > 0) {
                                orderError = "Nomor pesanan sudah pernah dicatat."
                            } else {
                                dao.insertOrder(OrderEntity(orderNumber = normalizedNumber, customerName = customer.trim(), marketplace = marketplace.trim().ifBlank { "Manual" }, totalAmount = total))
                                AuditLogger.record(context, "Pesanan", normalizedNumber, "CREATE", "Menambahkan pesanan $normalizedNumber untuk ${customer.trim()}.")
                                number = ""; customer = ""; amount = ""; orderError = ""; showAdd = false
                            }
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
    val cashFlow by dao.observeNetCashFlow().collectAsState(initial = 0L)
    val income by dao.observeTotalIncome().collectAsState(initial = 0L)
    val expense by dao.observeTotalExpense().collectAsState(initial = 0L)
    val capital by dao.observeTotalCapital().collectAsState(initial = 0L)
    val marketplaceFees by dao.observeMarketplaceFees().collectAsState(initial = 0L)
    val shippingFees by dao.observeShippingFees().collectAsState(initial = 0L)
    val profit by dao.observeNetProfit().collectAsState(initial = 0L)
    var showAdd by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf("INCOME") }
    var category by remember { mutableStateOf("Penjualan") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val categories = when (type) {
        "CAPITAL" -> listOf("Modal Awal", "Tambahan Modal")
        "EXPENSE" -> listOf("Biaya Operasional", "Biaya Marketplace", "Biaya Pengiriman", "Pembelian Stok", "Lainnya")
        else -> listOf("Penjualan", "Pendapatan Lainnya")
    }

    Column(Modifier.fillMaxSize().background(PageBg).padding(20.dp).verticalScroll(rememberScrollState())) {
        Text("Keuangan", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Modal, omzet, biaya, dan laba toko", color = SubtleText)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Arus kas bersih", color = SubtleText, fontSize = 12.sp)
                Text(rupiah(cashFlow), color = if (cashFlow >= 0) Color(0xFF39D98A) else Color(0xFFFF6B6B), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Laba operasional tercatat", color = SubtleText, fontSize = 12.sp)
                Text(rupiah(profit), color = if (profit >= 0) Color(0xFF39D98A) else Color(0xFFFF6B6B), fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("Omzet", rupiah(income), Modifier.weight(1f))
            MetricCard("Pengeluaran", rupiah(expense), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("Modal masuk", rupiah(capital), Modifier.weight(1f))
            MetricCard("Biaya marketplace", rupiah(marketplaceFees), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        MetricCard("Biaya pengiriman", rupiah(shippingFees), Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        Button(onClick = { showAdd = true }, colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PageBg)) {
            Text("Tambah transaksi")
        }
        Spacer(Modifier.height(12.dp))
        Text("Riwayat transaksi • ${entries.size}", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        if (entries.isEmpty()) {
            Text("Belum ada transaksi keuangan.", color = SubtleText)
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries, key = { it.id }) { entry ->
                    val label = when (entry.entryType) {
                        "CAPITAL" -> "Modal"
                        "INCOME" -> "Pemasukan"
                        else -> "Pengeluaran"
                    }
                    val positive = entry.entryType != "EXPENSE"
                    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.category, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                                Text(entry.note.ifBlank { label }, color = SubtleText, fontSize = 11.sp)
                            }
                            Text((if (positive) "+" else "-") + rupiah(entry.amount), color = if (positive) Color(0xFF39D98A) else Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = type == "INCOME", onClick = { type = "INCOME"; category = "Penjualan" }, label = { Text("Omzet") })
                        FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE"; category = "Biaya Operasional" }, label = { Text("Biaya") })
                        FilterChip(selected = type == "CAPITAL", onClick = { type = "CAPITAL"; category = "Modal Awal" }, label = { Text("Modal") })
                    }
                    Text("Kategori", color = SubtleText, fontSize = 12.sp)
                    categories.forEach { option ->
                        FilterChip(selected = category == option, onClick = { category = option }, label = { Text(option) })
                    }
                    OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("Nominal Rupiah") }, singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text("Catatan (opsional)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = amount.toLongOrNull()
                    if (value != null && value > 0) {
                        scope.launch {
                            dao.insertFinanceEntry(FinanceEntryEntity(entryType = type, category = category, amount = value, note = note.trim()))
                            AuditLogger.record(context, "Keuangan", "", "CREATE", "Mencatat $type kategori $category sebesar Rp$value.")
                            category = when (type) {
                                "CAPITAL" -> "Modal Awal"
                                "EXPENSE" -> "Biaya Operasional"
                                else -> "Penjualan"
                            }
                            amount = ""
                            note = ""
                            showAdd = false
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
            Text(value, color = Color(0xFF172033), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
