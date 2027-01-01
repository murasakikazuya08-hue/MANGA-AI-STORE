package id.mangaai.store

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import id.mangaai.store.data.StoreDatabase
import java.text.NumberFormat
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Background = Color(0xFFF4F7FB)
private val SurfaceDark = Color(0xFFFFFFFF)
private val Cyan = Color(0xFF367CF6)
private val Muted = Color(0xFF778399)
private val Green = Color(0xFF39D98A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { MangaStoreApp() } }
    }
}

private data class DashboardMenu(val title: String, val subtitle: String, val icon: ImageVector, val destination: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MangaStoreApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val labels = listOf("Beranda", "Produk", "Inventory", "Pesanan", "Keuangan", "Scanner", "Marketplace", "Supplier", "Purchasing", "Laporan", "Aktivitas", "HRD")
    val icons = listOf(
        Icons.Default.Inventory2, Icons.Default.Storefront, Icons.Default.Warehouse,
        Icons.Default.ReceiptLong, Icons.Default.AccountBalanceWallet, Icons.Default.ReceiptLong,
        Icons.Default.Storefront, Icons.Default.Warehouse, Icons.Default.AccountBalanceWallet,
        Icons.Default.AccountBalanceWallet, Icons.Default.Inventory2, Icons.Default.ReceiptLong
    )
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = SurfaceDark, drawerContentColor = Color(0xFF172033)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 22.dp)) {
                    Text("MANGA AI STORE", color = Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Menu utama aplikasi", color = Muted, fontSize = 12.sp)
                }
                labels.forEachIndexed { index, label ->
                    NavigationDrawerItem(
                        label = { Text(label) },
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(icons[index], contentDescription = label) },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        colors = androidx.compose.material3.NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = Cyan.copy(alpha = 0.16f),
                            selectedIconColor = Cyan,
                            selectedTextColor = Cyan,
                            unselectedIconColor = Muted,
                            unselectedTextColor = Color(0xFF172033)
                        )
                    )
                }
            }
        }
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Background) {
            Scaffold(
                containerColor = Background,
                topBar = {
                    TopAppBar(
                        title = { Text(labels[selectedTab], color = Color(0xFF172033), fontWeight = FontWeight.SemiBold) },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Buka menu fitur", tint = Cyan)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
                    )
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (selectedTab) {
                        1 -> ProductScreen()
                        2 -> InventoryScreen()
                        3 -> OrdersScreen()
                        4 -> FinanceScreen()
                        5 -> ShipmentScanScreen()
                        6 -> MarketplaceScreen()
                        7 -> SupplierScreen()
                        8 -> PurchasingScreen()
                        9 -> ExportScreen()
                        10 -> AuditLogScreen()
                        11 -> HrdScreen()
                        else -> DashboardContent(androidx.compose.foundation.layout.PaddingValues(0.dp)) { selectedTab = it }
                    }
                }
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
        DashboardMenu("Inventori", "Inventory", Icons.Default.Warehouse, 2),
        DashboardMenu("Pesanan", "Order & pengiriman", Icons.Default.ReceiptLong, 3),
        DashboardMenu("Keuangan", "Pemasukan & biaya", Icons.Default.AccountBalanceWallet, 4)
    )
    Column(
        modifier = Modifier.fillMaxSize().background(Background).padding(padding)
            .padding(horizontal = 20.dp, vertical = 18.dp).verticalScroll(rememberScrollState())
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF367CF6))
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Color(0xFF367CF6), Color(0xFF7658E8))))
                    .padding(22.dp)
            ) {
                Text("MANGA AI STORE", color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(9.dp))
                Text("Halo, Seller! 👋", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(5.dp))
                Text("Pantau toko, produk, pesanan, dan keuangan dalam satu tempat.", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Ringkasan toko", color = Color(0xFF172033), fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("Performa tokomu hari ini", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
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
        Text("Menu utama", color = Color(0xFF172033), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            menus.chunked(2).forEach { rowMenus ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowMenus.forEach { menu ->
                        Box(Modifier.weight(1f)) { MenuCard(menu) { onNavigate(menu.destination) } }
                    }
                    if (rowMenus.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun dashboardRupiah(value: Long): String = NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value).replace(",00", "")

@Composable
private fun PlaceholderScreen(title: String, description: String) {
    Column(Modifier.fillMaxSize().background(Background).padding(22.dp)) {
        Text(title, color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(description, color = Muted)
    }
}

@Composable
private fun SummaryCard(title: String, value: String, caption: String, modifier: Modifier = Modifier) {
    val colors = when (title) {
        "Pesanan" -> listOf(Color(0xFF3478F6), Color(0xFF55B8F5))
        "Stok Menipis" -> listOf(Color(0xFFFF8B5E), Color(0xFFFFB15E))
        "Nilai Pesanan" -> listOf(Color(0xFF08A982), Color(0xFF36C99B))
        "Arus Kas Bersih" -> listOf(Color(0xFF7358E8), Color(0xFF9A78F4))
        else -> listOf(Color(0xFF367CF6), Color(0xFF55B8F5))
    }
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = colors.first())) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(colors))
                .padding(16.dp)
        ) {
            Text(title, color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Text(value, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(caption, color = Color.White.copy(alpha = 0.88f), fontSize = 10.sp)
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
            Text(menu.title, color = Color(0xFF172033), fontWeight = FontWeight.SemiBold)
            Text(menu.subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}
