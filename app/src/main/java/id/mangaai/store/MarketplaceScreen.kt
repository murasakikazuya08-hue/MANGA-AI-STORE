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
import id.mangaai.store.data.MarketplaceListingEntity
import id.mangaai.store.data.MarketplaceListingWithProduct
import id.mangaai.store.data.ProductEntity
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MarketBg = Color(0xFFF4F7FB)
private val MarketCard = Color(0xFFFFFFFF)
private val MarketCyan = Color(0xFF367CF6)
private val MarketMuted = Color(0xFF778399)

private val listingStatuses = listOf(
    "NOT_UPLOADED" to "Belum di-upload",
    "PROCESSING" to "Sedang diproses",
    "UPLOADED" to "Berhasil di-upload",
    "NEEDS_REVISION" to "Perlu revisi",
    "INACTIVE" to "Tidak aktif"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val listings by db.marketplaceListingDao().observeAll().collectAsState(initial = emptyList())
    val products by db.inventoryDao().observeProducts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<MarketplaceListingWithProduct?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    val counts = listingStatuses.associate { it.first to listings.count { row -> row.status == it.first } }

    Column(Modifier.fillMaxSize().background(MarketBg).padding(18.dp).verticalScroll(rememberScrollState())) {
        Text("MARKETPLACE TRACKER", color = MarketCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Status Upload Produk", color = Color(0xFF172033), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Pantau proses listing Shopee dan TikTok Shop.", color = MarketMuted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusSummary("Belum upload", counts["NOT_UPLOADED"] ?: 0, Modifier.weight(1f))
            StatusSummary("Diproses", counts["PROCESSING"] ?: 0, Modifier.weight(1f))
            StatusSummary("Aktif upload", counts["UPLOADED"] ?: 0, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { showAdd = true }, colors = ButtonDefaults.buttonColors(containerColor = MarketCyan, contentColor = MarketBg)) {
            Text("Tambah pelacakan")
        }
        Spacer(Modifier.height(12.dp))
        if (listings.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MarketCard), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text("Belum ada produk yang dilacak", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                    Text("Tambahkan produk dan pilih marketplace untuk mulai mencatat status upload.", color = MarketMuted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(listings, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = MarketCard), shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(item.productName, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                            Text("SKU: ${item.sku} • ${item.marketplace}", color = MarketMuted, fontSize = 12.sp)
                            Text(listingStatuses.firstOrNull { it.first == item.status }?.second ?: item.status,
                                color = statusColor(item.status), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (item.listingUrl.isNotBlank()) Text(item.listingUrl, color = MarketCyan, fontSize = 11.sp)
                            if (item.note.isNotBlank()) Text(item.note, color = MarketMuted, fontSize = 11.sp)
                            Text("Diperbarui: ${SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(item.updatedAtUtc))}", color = MarketMuted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { editing = item }) { Text("Ubah status / detail", color = MarketCyan) }
                                TextButton(onClick = { scope.launch { db.marketplaceListingDao().delete(item.id); AuditLogger.record(context, "Marketplace", item.id.toString(), "DELETE", "Menghapus listing ${item.productName} di ${item.marketplace}.") } }) { Text("Hapus", color = Color(0xFFFF6B6B)) }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Pencatatan status dilakukan manual. Integrasi API marketplace resmi akan ditambahkan hanya jika akses dan dukungannya tersedia.", color = MarketMuted, fontSize = 10.sp)
    }

    if (showAdd) ListingEditor(products, null, onDismiss = { showAdd = false }) { value ->
        scope.launch {
            db.marketplaceListingDao().save(value)
            AuditLogger.record(context, "Marketplace", value.productId.toString(), "CREATE", "Menambahkan pelacakan listing produk ID ${value.productId} di ${value.marketplace} dengan status ${value.status}.")
            showAdd = false
        }
    }
    editing?.let { item ->
        val product = products.firstOrNull { it.id == item.productId }
        ListingEditor(products, item, onDismiss = { editing = null }) { value ->
            scope.launch {
                db.marketplaceListingDao().save(value.copy(id = item.id))
                AuditLogger.record(context, "Marketplace", item.id.toString(), "UPDATE", "Memperbarui listing ${item.productName} di ${item.marketplace} menjadi ${value.status}.")
                editing = null
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListingEditor(
    products: List<ProductEntity>,
    existing: MarketplaceListingWithProduct?,
    onDismiss: () -> Unit,
    onSave: (MarketplaceListingEntity) -> Unit
) {
    var productId by remember(existing?.id) { mutableStateOf(existing?.productId ?: products.firstOrNull()?.id ?: 0L) }
    var marketplace by remember(existing?.id) { mutableStateOf(existing?.marketplace ?: "Shopee") }
    var status by remember(existing?.id) { mutableStateOf(existing?.status ?: "NOT_UPLOADED") }
    var url by remember(existing?.id) { mutableStateOf(existing?.listingUrl ?: "") }
    var note by remember(existing?.id) { mutableStateOf(existing?.note ?: "") }
    var productMenu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    val selectedProduct = products.firstOrNull { it.id == productId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah pelacakan" else "Ubah pelacakan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (products.isEmpty()) {
                    Text("Tambahkan produk terlebih dahulu di menu Produk.")
                } else {
                    ExposedDropdownMenuBox(expanded = productMenu, onExpandedChange = { productMenu = it }) {
                        OutlinedTextField(
                            value = selectedProduct?.name ?: "Pilih produk",
                            onValueChange = {}, readOnly = true, label = { Text("Produk") },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = productMenu, onDismissRequest = { productMenu = false }) {
                            products.forEach { p ->
                                DropdownMenuItem(text = { Text("${p.name} • ${p.sku}") }, onClick = { productId = p.id; productMenu = false })
                            }
                        }
                    }
                }
                Text("Marketplace", color = MarketMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Shopee", "TikTok Shop", "Lainnya").forEach { value ->
                        FilterChip(selected = marketplace == value, onClick = { marketplace = value }, label = { Text(value, fontSize = 10.sp) })
                    }
                }
                ExposedDropdownMenuBox(expanded = statusMenu, onExpandedChange = { statusMenu = it }) {
                    OutlinedTextField(
                        value = listingStatuses.firstOrNull { it.first == status }?.second ?: status,
                        onValueChange = {}, readOnly = true, label = { Text("Status upload") },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        listingStatuses.forEach { (key, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { status = key; statusMenu = false })
                        }
                    }
                }
                OutlinedTextField(url, { url = it }, label = { Text("URL produk (opsional)") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Catatan (opsional)") })
            }
        },
        confirmButton = {
            TextButton(enabled = selectedProduct != null, onClick = {
                selectedProduct?.let {
                    onSave(MarketplaceListingEntity(
                        productId = productId, marketplace = marketplace, status = status,
                        listingUrl = url.trim(), note = note.trim()
                    ))
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun StatusSummary(label: String, count: Int, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MarketCard), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(label, color = MarketMuted, fontSize = 9.sp)
            Text(count.toString(), color = Color(0xFF172033), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun statusColor(status: String): Color = when (status) {
    "UPLOADED" -> Color(0xFF39D98A)
    "NEEDS_REVISION", "INACTIVE" -> Color(0xFFFF6B6B)
    "PROCESSING" -> Color(0xFFFFC66D)
    else -> MarketCyan
}
