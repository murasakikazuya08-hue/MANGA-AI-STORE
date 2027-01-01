package id.mangaai.store

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import id.mangaai.store.data.ProductEntity
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import java.text.NumberFormat
import java.util.Locale

private val ProductBg = Color(0xFFF4F7FB)
private val ProductCard = Color(0xFFFFFFFF)
private val ProductCyan = Color(0xFF367CF6)
private val ProductMuted = Color(0xFF778399)

@Composable
fun ProductScreen() {
    val vm: ProductViewModel = viewModel()
    val products by vm.products.collectAsState()
    val context = LocalContext.current
    var pendingPrintProducts by remember { mutableStateOf<List<ProductEntity>>(emptyList()) }
    val labelPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val selectedProducts = pendingPrintProducts
        if (uri != null && selectedProducts.isNotEmpty()) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { output -> writeProductBarcodeSheet(selectedProducts, output) }
                    ?: throw IllegalStateException("File tidak dapat dibuat.")
                Toast.makeText(context, "PDF label barcode berhasil disimpan.", Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                Toast.makeText(context, error.message ?: "Gagal membuat PDF label.", Toast.LENGTH_LONG).show()
            }
        }
        pendingPrintProducts = emptyList()
    }
    var showAdd by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(ProductBg).padding(20.dp).verticalScroll(rememberScrollState())) {
        Text("KATALOG PRODUK", color = ProductCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Produk", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("${products.size} produk tersimpan di perangkat", color = ProductMuted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showAdd = true }) { Text("＋ Tambah Produk") }
            Button(
                onClick = {
                    pendingPrintProducts = products
                    labelPdfLauncher.launch("Label_Barcode_Semua_Produk.pdf")
                },
                enabled = products.isNotEmpty()
            ) { Text("Cetak Semua") }
        }
        Spacer(Modifier.height(12.dp))

        if (products.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = ProductCard), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Belum ada produk", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Setiap produk baru wajib dilengkapi foto.", color = ProductMuted)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                products.forEach { product ->
                    Card(colors = CardDefaults.cardColors(containerColor = ProductCard), shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AsyncImage(
                                model = product.photoUri,
                                contentDescription = "Foto ${product.name}",
                                modifier = Modifier.size(92.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(product.name, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                                Text("SKU: ${product.sku} • ${product.category}", color = ProductMuted, fontSize = 12.sp)
                                product.barcode?.takeIf { it.isNotBlank() }?.let { Text("Barcode: $it", color = ProductMuted, fontSize = 11.sp) }
                                Spacer(Modifier.height(8.dp))
                                Text(formatRupiah(product.sellingPrice), color = ProductCyan, fontWeight = FontWeight.Bold)
                                Text("Stok: ${product.stock}", color = Color(0xFF172033), fontSize = 12.sp)
                                TextButton(onClick = { pendingPrintProducts = listOf(product); labelPdfLauncher.launch("Label_" + product.sku.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".pdf") }) { Text("Cetak Label Barcode", color = ProductCyan, fontSize = 11.sp) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddProductDialog(
            onDismiss = { showAdd = false },
            onSave = { sku, name, category, cost, price, stock, photo, barcode, result ->
                vm.addProduct(sku, name, category, cost, price, stock, photo, barcode, result)
            }
        )
    }
}

@Composable
private fun AddProductDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Long, Int, String, String, (String?) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var sku by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("MALE") }
    var productType by remember { mutableStateOf("T-SHIRT") }
    val productTypes = listOf("T-SHIRT", "POLO", "HOODY", "TAS", "GANTUNGAN KUNCI", "CASING PONSEL", "TOPI")
    val category = "$gender - $productType"
    var cost by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("0") }
    var photoUri by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some document providers grant a temporary read permission only.
            }
            photoUri = uri.toString()
            error = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah produk") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (photoUri != null) {
                    AsyncImage(model = photoUri, contentDescription = "Pratinjau foto produk", modifier = Modifier.fillMaxWidth().height(150.dp))
                } else {
                    Text("FOTO PRODUK WAJIB", color = ProductCyan, fontWeight = FontWeight.Bold)
                    Text("Pilih foto produk dari galeri sebelum menyimpan.", color = ProductMuted, fontSize = 12.sp)
                }
                Button(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (photoUri == null) "Pilih Foto Produk" else "Ganti Foto Produk")
                }
                OutlinedTextField(sku, { sku = it }, label = { Text("SKU") }, singleLine = true)
                OutlinedTextField(barcode, { barcode = it }, label = { Text("Barcode (opsional)") }, singleLine = true)
                Text("Kosongkan jika belum memiliki barcode. Barcode harus unik untuk setiap produk.", color = ProductMuted, fontSize = 11.sp)
                OutlinedTextField(name, { name = it }, label = { Text("Nama produk") }, singleLine = true)
                Text("KATEGORI UTAMA", color = ProductCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("MALE", "FEMALE").forEach { option ->
                        FilterChip(
                            selected = gender == option,
                            onClick = { gender = option },
                            label = { Text(option) }
                        )
                    }
                }
                Text("JENIS PRODUK", color = ProductCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    productTypes.chunked(2).forEach { typeRow ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            typeRow.forEach { option ->
                                FilterChip(
                                    selected = productType == option,
                                    onClick = { productType = option },
                                    label = { Text(option, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
                Text("Kategori dipilih: $category", color = ProductMuted, fontSize = 12.sp)
                OutlinedTextField(cost, { cost = it }, label = { Text("Harga modal (Rp)") }, singleLine = true)
                OutlinedTextField(price, { price = it }, label = { Text("Harga jual (Rp)") }, singleLine = true)
                OutlinedTextField(stock, { stock = it }, label = { Text("Stok awal") }, singleLine = true)
                error?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Button(
                enabled = photoUri != null && sku.isNotBlank() && name.isNotBlank(),
                onClick = {
                    val costValue = cost.toLongOrNull()
                    val priceValue = price.toLongOrNull()
                    val stockValue = stock.toIntOrNull()
                    if (costValue == null || priceValue == null || stockValue == null) {
                        error = "Harga dan stok harus berupa angka yang valid."
                    } else {
                        onSave(sku, name, category, costValue, priceValue, stockValue, photoUri.orEmpty(), barcode) { message ->
                            if (message == null) onDismiss() else error = message
                        }
                    }
                }
            ) { Text("Simpan Produk") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

private fun formatRupiah(value: Long): String =
    NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value)
