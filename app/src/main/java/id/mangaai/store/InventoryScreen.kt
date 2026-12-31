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
import id.mangaai.store.data.StockMovementEntity
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch

private val InventoryBg = Color(0xFF090D14)
private val InventoryCard = Color(0xFF111925)
private val InventoryBlue = Color(0xFF42D9FF)
private val InventoryMuted = Color(0xFF91A4B8)

@Composable
fun InventoryScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val products by db.productDao().observeAll().collectAsState(initial = emptyList())
    var selectedProductId by remember { mutableStateOf<Long?>(null) }
    var movementType by remember { mutableStateOf("IN") }
    var quantity by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(InventoryBg).padding(20.dp)) {
        Text("INVENTORI", color = InventoryBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(7.dp))
        Text("Stok & gudang", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Perubahan stok tercatat dalam riwayat.", color = InventoryMuted)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InventoryMetric("Jenis produk", products.size.toString(), Modifier.weight(1f))
            InventoryMetric("Total unit", products.sumOf { it.stock }.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Text("Daftar stok", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(9.dp))
        if (products.isEmpty()) {
            Text("Tambahkan produk terlebih dahulu pada menu Produk.", color = InventoryMuted)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(products, key = { it.id }) { product ->
                    Card(colors = CardDefaults.cardColors(containerColor = InventoryCard), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(product.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("SKU: ${product.sku}", color = InventoryMuted, fontSize = 11.sp)
                            }
                            Column {
                                Text("${product.stock} unit", color = if (product.stock <= 5) Color(0xFFFF7777) else InventoryBlue, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { selectedProductId = product.id; showDialog = true; error = null }) { Text("Ubah stok") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Catat pergerakan stok") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(products.firstOrNull { it.id == selectedProductId }?.name.orEmpty(), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = movementType == "IN", onClick = { movementType = "IN" }, label = { Text("Stok masuk") })
                        FilterChip(selected = movementType == "OUT", onClick = { movementType = "OUT" }, label = { Text("Stok keluar") })
                    }
                    OutlinedTextField(quantity, { quantity = it.filter(Char::isDigit) }, label = { Text("Jumlah unit") }, singleLine = true)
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
                                val saved = db.inventoryDao().recordMovement(
                                    StockMovementEntity(productId = productId, warehouseId = null, movementType = movementType, quantity = qty, note = note.trim())
                                )
                                if (saved) {
                                    showDialog = false; quantity = "1"; note = ""; error = null
                                } else {
                                    error = "Stok tidak cukup untuk pengeluaran."
                                }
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
}

@Composable
private fun InventoryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = InventoryCard), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = InventoryMuted, fontSize = 11.sp)
            Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
