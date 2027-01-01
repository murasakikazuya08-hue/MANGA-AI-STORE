package id.mangaai.store

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ExportOption(val key: String, val title: String, val description: String, val filePrefix: String)

@Composable
fun ExportScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val options = listOf(
        ExportOption("finance", "Laporan Keuangan", "Omzet, biaya, modal, kategori, dan catatan transaksi.", "Keuangan"),
        ExportOption("inventory", "Laporan Inventori", "Daftar produk, SKU, harga, stok, dan riwayat pergerakan.", "Inventori"),
        ExportOption("orders", "Laporan Pesanan", "Nomor pesanan, pelanggan, marketplace, nominal, dan status.", "Pesanan"),
        ExportOption("receipts", "Arsip Resi", "Nomor resi, marketplace, kurir, sumber scan, dan pesanan terkait.", "Arsip_Resi"),
        ExportOption("marketplace", "Laporan Marketplace", "Status listing produk Shopee dan TikTok Shop.", "Marketplace"),
        ExportOption("purchases", "Laporan Pembelian Stok", "Riwayat supplier, produk, jumlah, harga modal, dan total pembelian.", "Pembelian_Stok"),
        ExportOption("audit", "Audit Log Aktivitas", "Riwayat tindakan admin, modul, ID data, dan waktu aktivitas.", "Audit_Log")
    )
    var pending by remember { mutableStateOf<ExportOption?>(null) }
    var message by remember { mutableStateOf("Pilih laporan untuk membuat file Excel (.xlsx).") }
    var busy by remember { mutableStateOf(false) }

    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    )) { uri: Uri? ->
        val selected = pending
        if (uri == null || selected == null) {
            message = "Penyimpanan dibatalkan."
            pending = null
        } else {
            scope.launch {
                busy = true
                try {
                    val rows: List<List<Any?>> = when (selected.key) {
                        "finance" -> buildList {
                            add(listOf("ID", "Jenis", "Kategori", "Nominal (IDR)", "Catatan", "Waktu (UTC)"))
                            db.businessDao().getAllFinanceEntriesForExport().forEach { e ->
                                add(listOf(e.id, e.entryType, e.category, e.amount, e.note, dateText(e.createdAtUtc)))
                            }
                        }
                        "inventory" -> buildList {
                            add(listOf("ID Produk", "SKU", "Nama Produk", "Kategori", "Harga Modal", "Harga Jual", "Stok Saat Ini"))
                            db.inventoryDao().getAllProductsForExport().forEach { p ->
                                add(listOf(p.id, p.sku, p.name, p.category, p.costPrice, p.sellingPrice, p.stock))
                            }
                            add(emptyList())
                            add(listOf("RIWAYAT STOK"))
                            add(listOf("ID", "Produk", "Jenis", "Jumlah", "ID Gudang", "Catatan", "Waktu (UTC)"))
                            db.inventoryDao().getAllMovementsForExport().forEach { m ->
                                add(listOf(m.id, m.productName, m.movementType, m.quantity, m.warehouseId ?: "", m.note, dateText(m.createdAtUtc)))
                            }
                        }
                        "orders" -> buildList {
                            add(listOf("ID", "Nomor Pesanan", "Pelanggan", "Marketplace", "Total (IDR)", "Status Pengiriman", "Status Pembayaran", "Waktu (UTC)"))
                            db.businessDao().getAllOrdersForExport().forEach { o ->
                                add(listOf(o.id, o.orderNumber, o.customerName, o.marketplace, o.totalAmount, o.shippingStatus, o.paymentStatus, dateText(o.createdAtUtc)))
                            }
                        }
                        "audit" -> buildList {
                            add(listOf("ID", "Modul", "ID Data", "Aksi", "Ringkasan", "Waktu (UTC)"))
                            db.auditLogDao().getAllForExport().forEach { log ->
                                add(listOf(log.id, log.entityType, log.entityId, log.action, log.summary, dateText(log.createdAtUtc)))
                            }
                        }
                        "receipts" -> {
                            val orders = db.businessDao().getAllOrdersForExport().associateBy { it.id }
                            buildList {
                                add(listOf("ID", "Nomor Resi", "Marketplace", "Kurir", "Sumber", "ID Pesanan", "Nomor Pesanan", "Waktu (UTC)"))
                                db.shipmentScanDao().getAllForExport().forEach { s ->
                                    add(listOf(s.id, s.trackingNumber, s.marketplace, s.carrier, s.scanSource, s.orderId ?: "", s.orderId?.let { orders[it]?.orderNumber } ?: "", dateText(s.createdAtUtc)))
                                }
                            }
                        }
                        "marketplace" -> {
                            val products = db.inventoryDao().getAllProductsForExport().associateBy { it.id }
                            buildList {
                                add(listOf("ID", "SKU", "Produk", "Marketplace", "Status", "URL Listing", "Catatan", "Diperbarui (UTC)"))
                                db.marketplaceListingDao().getAllForExport().forEach { listing ->
                                    val product = products[listing.productId]
                                    add(listOf(listing.id, product?.sku ?: "", product?.name ?: "Produk dihapus", listing.marketplace, listing.status, listing.listingUrl, listing.note, dateText(listing.updatedAtUtc)))
                                }
                            }
                        }
                        else -> buildList {
                            add(listOf("ID", "Supplier", "Produk", "Jumlah", "Harga Modal / Unit", "Total (IDR)", "Catatan", "Waktu (UTC)"))
                            db.supplierDao().getPurchasesForExport().forEach { purchase ->
                                add(listOf(purchase.id, purchase.supplierName, purchase.productName, purchase.quantity, purchase.unitCost, purchase.totalCost, purchase.note, dateText(purchase.createdAtUtc)))
                            }
                        }
                    }
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: error("File tujuan tidak dapat dibuka.")
                    output.use { XlsxWorkbookWriter.write(it, selected.filePrefix, rows) }
                    message = "Berhasil membuat laporan ${selected.title}."
                } catch (error: Exception) {
                    message = "Gagal mengekspor: ${error.message ?: "kesalahan tidak diketahui"}"
                } finally {
                    busy = false
                    pending = null
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF4F7FB)).padding(20.dp).verticalScroll(rememberScrollState())) {
        Text("Laporan & Ekspor", color = Color(0xFF367CF6), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("Ekspor Excel", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Simpan laporan toko dalam format .xlsx yang dapat dibuka di Excel atau aplikasi spreadsheet.", color = Color(0xFF778399), fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFFFF)), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("Status ekspor", color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(message, color = Color(0xFF367CF6), fontSize = 12.sp)
                if (busy) { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(options, key = { it.key }) { option ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFFFF)), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp)) {
                        Text(option.title, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(option.description, color = Color(0xFF778399), fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                pending = option
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                createFile.launch("MangaAIStore_${option.filePrefix}_$stamp.xlsx")
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF367CF6), contentColor = Color(0xFFF4F7FB))
                        ) { Text("Ekspor .xlsx") }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Laporan marketplace mencakup status listing yang sudah dicatat di menu Market.", color = Color(0xFF778399), fontSize = 11.sp)
    }
}

private fun dateText(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestamp))
