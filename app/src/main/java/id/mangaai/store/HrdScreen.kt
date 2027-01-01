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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import id.mangaai.store.data.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
private val HBG=Color(0xFFF4F7FB)
private val HCARD=Color(0xFFFFFFFF)
private val HCYAN=Color(0xFF367CF6)
private val HMUTED=Color(0xFF778399)
@Composable fun HrdScreen(){
 val ctx=LocalContext.current;val db=remember{StoreDatabase.getInstance(ctx)};val scope=rememberCoroutineScope()
 val employees by db.hrdDao().observeEmployees().collectAsState(initial=emptyList())
 val attendance by db.hrdDao().observeAttendance().collectAsState(initial=emptyList())
 val kpis by db.hrdDao().observeKpis().collectAsState(initial=emptyList())
 var tab by remember{mutableStateOf("Data Pegawai")}
 var code by remember{mutableStateOf("")};var name by remember{mutableStateOf("")};var position by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")}
 var empId by remember{mutableStateOf("")};var date by remember{mutableStateOf(SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date()))}
 var status by remember{mutableStateOf("HADIR")};var masuk by remember{mutableStateOf("09:00")};var pulang by remember{mutableStateOf("17:00")}
 var period by remember{mutableStateOf(SimpleDateFormat("yyyy-MM",Locale.US).format(Date()))}
 var indicator by remember{mutableStateOf("")};var target by remember{mutableStateOf("")};var actual by remember{mutableStateOf("")};var note by remember{mutableStateOf("")};var info by remember{mutableStateOf("")}
 Column(Modifier.fillMaxSize().background(HBG).padding(16.dp).verticalScroll(rememberScrollState())){
  Text("HUMAN RESOURCES",color=HCYAN,fontSize=12.sp,fontWeight=FontWeight.Bold)
  Text("HRD & Kepegawaian",color=Color(0xFF172033),fontSize=26.sp,fontWeight=FontWeight.Bold)
  Text("Kelola pegawai, kehadiran, dan performa tim.",color=HMUTED,fontSize=12.sp)
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Data Pegawai","Absensi","Rekap","KPI").forEach{t->FilterChip(selected=tab==t,onClick={tab=t;info=""},label={Text(t,fontSize=10.sp)})}}
  Spacer(Modifier.height(10.dp))
  when(tab){
   "Data Pegawai"->{
    HField(code,{code=it},"Kode Pegawai");HField(name,{name=it},"Nama lengkap");HField(position,{position=it},"Jabatan");HField(phone,{phone=it},"Nomor telepon")
    Button(enabled=code.isNotBlank()&&name.isNotBlank()&&position.isNotBlank(),modifier=Modifier.fillMaxWidth(),onClick={scope.launch{try{db.hrdDao().insertEmployee(EmployeeEntity(employeeCode=code.trim(),fullName=name.trim(),position=position.trim(),phone=phone.trim()));AuditLogger.record(ctx,"HRD Pegawai",code,"CREATE","Menambahkan pegawai "+name);code="";name="";position="";phone="";info="Pegawai tersimpan."}catch(_:Exception){info="Gagal menyimpan. Periksa kode pegawai."}}}){Text("Simpan Pegawai")}
    HInfo(info);HList{items(employees,key={it.id}){e->HCard(e.fullName+" • "+e.employeeCode,e.position+" | "+e.phone)}}
   }
   "Absensi"->{
    HField(empId,{empId=it},"ID Pegawai");HField(date,{date=it},"Tanggal YYYY-MM-DD")
    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){listOf("HADIR","IZIN","SAKIT","CUTI","ALFA").forEach{s->FilterChip(selected=status==s,onClick={status=s},label={Text(s,fontSize=9.sp)})}}
    if(status=="HADIR"){HField(masuk,{masuk=it},"Jam masuk");HField(pulang,{pulang=it},"Jam pulang")}
    HField(note,{note=it},"Catatan")
    Button(enabled=empId.toLongOrNull()!=null&&date.length==10,modifier=Modifier.fillMaxWidth(),onClick={scope.launch{db.hrdDao().saveAttendance(AttendanceEntity(employeeId=empId.toLong(),dateKey=date,status=status,checkIn=if(status=="HADIR")masuk else "",checkOut=if(status=="HADIR")pulang else "",note=note));info="Absensi tersimpan."}}){Text("Simpan Absensi")}
    HInfo(info);HList{items(attendance,key={it.id}){a->val who=employees.firstOrNull{e->e.id==a.employeeId}?.fullName?:("Pegawai #"+a.employeeId);HCard(who+" • "+a.dateKey,a.status+" | "+a.checkIn+" - "+a.checkOut+" | "+a.note)}}
   }
   "Rekap"->{
    HField(period,{period=it},"Periode YYYY-MM")
    HList{items(employees,key={it.id}){e->val rows=attendance.filter{a->a.employeeId==e.id&&a.dateKey.startsWith(period)};HCard(e.fullName,"Hadir "+rows.count{it.status=="HADIR"}+" • Izin "+rows.count{it.status=="IZIN"}+" • Sakit "+rows.count{it.status=="SAKIT"}+" • Cuti "+rows.count{it.status=="CUTI"}+" • Alfa "+rows.count{it.status=="ALFA"})}}
   }
   else->{
    HField(empId,{empId=it},"ID Pegawai");HField(period,{period=it},"Periode YYYY-MM");HField(indicator,{indicator=it},"Indikator KPI");HField(target,{target=it},"Target angka");HField(actual,{actual=it},"Realisasi angka");HField(note,{note=it},"Catatan evaluasi")
    Button(enabled=empId.toLongOrNull()!=null&&indicator.isNotBlank()&&target.toDoubleOrNull()!=null&&actual.toDoubleOrNull()!=null,modifier=Modifier.fillMaxWidth(),onClick={scope.launch{val t=target.toDouble();val a=actual.toDouble();val score=if(t>0)(a/t*100).coerceAtMost(200.0)else 0.0;db.hrdDao().insertKpi(KpiEntity(employeeId=empId.toLong(),periodKey=period,indicator=indicator,targetValue=t,actualValue=a,score=score,note=note));info="KPI tersimpan."}}){Text("Simpan Penilaian KPI")}
    HInfo(info);HList{items(kpis,key={it.id}){k->val who=employees.firstOrNull{e->e.id==k.employeeId}?.fullName?:("Pegawai #"+k.employeeId);HCard(who+" • "+k.periodKey,k.indicator+": "+k.actualValue+"/"+k.targetValue+" • Skor "+String.format(Locale.US,"%.1f",k.score)+"%")}}
   }
  }
 }
}
@Composable private fun HField(v:String,onChange:(String)->Unit,label:String){OutlinedTextField(v,onChange,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true)}
@Composable private fun HInfo(s:String){if(s.isNotBlank())Text(s,color=HCYAN,fontSize=12.sp,modifier=Modifier.padding(5.dp))}
@Composable private fun HList(content:androidx.compose.foundation.lazy.LazyListScope.()->Unit){LazyColumn(modifier=Modifier.heightIn(max=460.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content)}
@Composable private fun HCard(title:String,subtitle:String){Card(colors=CardDefaults.cardColors(containerColor=HCARD),shape=RoundedCornerShape(13.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(title,color=Color(0xFF172033),fontWeight=FontWeight.SemiBold);Spacer(Modifier.height(4.dp));Text(subtitle,color=HMUTED,fontSize=12.sp)}}}
