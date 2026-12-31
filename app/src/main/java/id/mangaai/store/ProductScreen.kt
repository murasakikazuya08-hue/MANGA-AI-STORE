package id.mangaai.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.NumberFormat
import java.util.Locale

private val ProductBg = Color(0xFF090D14)
private val ProductCard = Color(0xFF111925)
private val ProductCyan = Color(0xFF42D9FF)
private val ProductMuted = Color(0xFF91A4B8)

@Composable
fun ProductScreen() {
    val vm: ProductViewModel = viewModel()
    val products by vm.products.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(ProductBg).padding(20.dp)
    ) {
        Text("KATALOG PRODUK", color = ProductCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Produk", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("${products.size} produk tersimpan di perangkat", color = ProductMuted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))

        if (products.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ProductCard),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Belum ada produk", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Tekan tombol Tambah Produk untuk memasukkan produk pertama.", color = ProductMuted)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { showAdd = true }) { Text("Tambah Produk") }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(products, key = { it.id }) { product ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ProductCard),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(product.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("SKU: ${product.sku} • ${product.category}", color = ProductMuted, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Harga jual", color = ProductMuted, fontSize = 12.sp)
                                Text(formatRupiah(product.sellingPrice), color = ProductCyan, fontWeight = FontWeight.Bold)
                            }
                            Text("Stok: ${product.stock}", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddProductDialog(
            onDismiss = { showAdd = false },
            onSave = { sku, name, category, cost, price, stock, result ->
                vm.addProduct(sku, name, category, cost, price, stock, result)
            }
        )
    }
}

@Composable
private fun AddProductDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Long, Int, (String?) -> Unit) -> Unit
) {
    var sku by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("0") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah produk") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(sku, { sku = it }, label = { Text("SKU") }, singleLine = true)
                OutlinedTextField(name, { name = it }, label = { Text("Nama produk") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Kategori") }, singleLine = true)
                OutlinedTextField(cost, { cost = it }, label = { Text("Harga modal (Rp)") }, singleLine = true)
                OutlinedTextField(price, { price = it }, label = { Text("Harga jual (Rp)") }, singleLine = true)
                OutlinedTextField(stock, { stock = it }, label = { Text("Stok awal") }, singleLine = true)
                error?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val costValue = cost.toLongOrNull()
                val priceValue = price.toLongOrNull()
                val stockValue = stock.toIntOrNull()
                if (costValue == null || priceValue == null || stockValue == null) {
                    error = "Harga dan stok harus berupa angka yang valid."
                } else {
                    onSave(sku, name, category, costValue, priceValue, stockValue) { message ->
                        if (message == null) onDismiss() else error = message
                    }
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

private fun formatRupiah(value: Long): String =
    NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value)
