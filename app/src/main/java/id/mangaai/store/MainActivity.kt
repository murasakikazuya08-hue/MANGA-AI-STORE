package id.mangaai.store

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import id.mangaai.store.data.StoreDatabase
import java.text.NumberFormat
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF090D14)
private val SurfaceDark = Color(0xFF111925)
private val Cyan = Color(0xFF42D9FF)
private val Muted = Color(0xFF91A4B8)
private val Green = Color(0xFF39D98A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { MangaStoreApp() } }
    }
}

private data class DashboardMenu(val title: String, val subtitle: String, val icon: ImageVector, val destination: Int)

@Composable
private fun MangaStoreApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = SurfaceDark) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        listOf("Beranda", "Produk", "Stok", "Pesanan", "Keuangan", "Resi", "Market", "Supplier", "Laporan", "Aktivitas").forEachIndexed { index, label ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = when (index) {
                                            1 -> Icons.Default.Storefront
                                            2 -> Icons.Default.Warehouse
                                            3 -> Icons.Default.ReceiptLong
                                            4 -> Icons.Default.AccountBalanceWallet
                                            5 -> Icons.Default.ReceiptLong
                                            6 -> Icons.Default.Storefront
                                            7 -> Icons.Default.Warehouse
                                            8 -> Icons.Default.AccountBalanceWallet
                                            else -> Icons.Default.Inventory2
                                        },
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            when (selectedTab) {
                1 -> ProductScreen()
                2 -> InventoryScreen()
                3 -> OrdersScreen()
                4 -> FinanceScreen()
                5 -> ShipmentScanScreen()
                6 -> MarketplaceScreen()
                7 -> SupplierScreen()
                8 -> ExportScreen()
                9 -> AuditLogScreen()
                else -> DashboardContent(padding) { selectedTab = it }
            }
        }
    }
}

@Composable
private fun DashboardContent(padding: androidx.compose.foundation.layout.PaddingValues, onNavigate: (Int) -> Unit) {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val productCount by db.productDao().observeCount().collectAsState(initial = 0)
    val lowStockCount by db.productDao().observeLowStockCount().collectAsState(initial = 0)
    val orderCount by db.businessDao().observeOrderCount().collectAsState(initial = 0)
    val pendingOrders by db.businessDao().observePendingOrderCount().collectAsState(initial = 0)
    val orderValue by db.businessDao().observeTotalOrderValue().collectAsState(initial = 0L)
    val netCash by db.businessDao().observeNetCashFlow().collectAsState(initial = 0L)
    val menus = listOf(
        DashboardMenu("Produk", "Katalog & harga", Icons.Default.Storefront, 1),
        DashboardMenu("Inventori", "Stok & gudang", Icons.Default.Warehouse, 2),
        DashboardMenu("Pesanan", "Order & pengiriman", Icons.Default.ReceiptLong, 3),
        DashboardMenu("Keuangan", "Pemasukan & biaya", Icons.Default.AccountBalanceWallet, 4)
    )
    Column(
        modifier = Modifier.fillMaxSize().background(Background).padding(padding)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Text("MANGA AI STORE", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Dashboard", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Ringkasan toko hari ini", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Total Produk", productCount.toString(), "Tersimpan", Modifier.weight(1f))
            SummaryCard("Pesanan", orderCount.toString(), "$pendingOrders menunggu proses", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Stok Menipis", lowStockCount.toString(), "Ambang ≤ 5 unit", Modifier.weight(1f))
            SummaryCard("Nilai Pesanan", dashboardRupiah(orderValue), "Akumulasi pesanan", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        SummaryCard("Arus Kas Bersih", dashboardRupiah(netCash), "Berdasarkan transaksi tercatat", Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
        Text("Menu utama", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) { items(menus) { MenuCard(it) { onNavigate(it.destination) } } }
    }
}

private fun dashboardRupiah(value: Long): String = NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value).replace(",00", "")

@Composable
private fun PlaceholderScreen(title: String, description: String) {
    Column(Modifier.fillMaxSize().background(Background).padding(22.dp)) {
        Text(title, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(description, color = Muted)
    }
}

@Composable
private fun SummaryCard(title: String, value: String, caption: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
        Column(Modifier.padding(15.dp)) {
            Text(title, color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(9.dp))
            Text(value, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(caption, color = Green, fontSize = 10.sp)
        }
    }
}

@Composable
private fun MenuCard(menu: DashboardMenu, onClick: () -> Unit) {
    Card(modifier = Modifier.clickable(onClick = onClick), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(42.dp).background(Cyan.copy(alpha = 0.13f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(menu.icon, contentDescription = null, tint = Cyan) }
            Text(menu.title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(menu.subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}
