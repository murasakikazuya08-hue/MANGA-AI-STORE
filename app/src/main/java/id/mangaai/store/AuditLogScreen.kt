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
import id.mangaai.store.data.StoreDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AuditLogScreen() {
    val context = LocalContext.current
    val db = remember { StoreDatabase.getInstance(context) }
    val logs by db.auditLogDao().observeRecent(500).collectAsState(initial = emptyList())
    val count by db.auditLogDao().observeCount().collectAsState(initial = 0)
    Column(Modifier.fillMaxSize().background(Color(0xFFF4F7FB)).padding(18.dp).verticalScroll(rememberScrollState())) {
        Text("KEAMANAN & AKTIVITAS", color = Color(0xFF367CF6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Audit Log", color = Color(0xFF172033), fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Riwayat aktivitas admin yang tercatat di perangkat ini.", color = Color(0xFF778399), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFFFF)), shape = RoundedCornerShape(14.dp)) {
            Row(Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total aktivitas tercatat", color = Color(0xFF778399), fontSize = 13.sp)
                Text(count.toString(), color = Color(0xFF367CF6), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (logs.isEmpty()) {
            Text("Belum ada aktivitas yang tercatat. Aktivitas akan muncul setelah pencatatan audit diaktifkan pada modul terkait.", color = Color(0xFF778399), fontSize = 13.sp)
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(logs, key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFFFF)), shape = RoundedCornerShape(13.dp)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.entityType, color = Color(0xFF367CF6), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(log.action, color = Color(0xFF39D98A), fontSize = 11.sp)
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(log.summary, color = Color(0xFF172033), fontSize = 13.sp)
                            Spacer(Modifier.height(5.dp))
                            Text(SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale("id", "ID")).format(Date(log.createdAtUtc)), color = Color(0xFF778399), fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}
