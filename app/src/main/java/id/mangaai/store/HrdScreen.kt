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
import coil.compose.AsyncImage
import id.mangaai.store.data.*
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.util.Base64
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import android.content.Intent
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import java.security.spec.MGF1ParameterSpec
import java.io.DataOutputStream

private val HBG=Color(0xFFF4F7FB)
private val HCARD=Color(0xFFFFFFFF)
private val HCYAN=Color(0xFF367CF6)
private val HMUTED=Color(0xFF778399)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun HrdScreen(){
 val ctx=LocalContext.current
 val db=remember{StoreDatabase.getInstance(ctx)}
 val scope=rememberCoroutineScope()
 val employees by db.hrdDao().observeEmployees().collectAsState(initial=emptyList())
 val attendance by db.hrdDao().observeAttendance().collectAsState(initial=emptyList())
 val kpis by db.hrdDao().observeKpis().collectAsState(initial=emptyList())
 val faceProfiles by db.faceProfileDao().observeAll().collectAsState(initial=emptyList())
 var tab by remember{mutableStateOf("Data Pegawai")}
 var code by remember{mutableStateOf("")}
 var name by remember{mutableStateOf("")}
 var position by remember{mutableStateOf("")}
 var phone by remember{mutableStateOf("")}
 var empId by remember{mutableStateOf("")}
 var status by remember{mutableStateOf("HADIR")}
 var period by remember{mutableStateOf(SimpleDateFormat("yyyy-MM",Locale.getDefault()).format(Date()))}
 var indicator by remember{mutableStateOf("")}
 var target by remember{mutableStateOf("")}
 var actual by remember{mutableStateOf("")}
 var note by remember{mutableStateOf("")}
 var info by remember{mutableStateOf("")}
 val attendancePrefs=remember{ctx.getSharedPreferences("hrd_attendance_settings",android.content.Context.MODE_PRIVATE)}
 var workStart by remember{mutableStateOf(attendancePrefs.getString("work_start","09:00")?:"09:00")}
 var workEnd by remember{mutableStateOf(attendancePrefs.getString("work_end","17:00")?:"17:00")}
 var showSelfieCamera by remember{mutableStateOf(false)}
 var faceEmployeeId by remember{mutableStateOf("")}
 var showFaceCamera by remember{mutableStateOf(false)}
 var showPairingScanner by remember{mutableStateOf(false)}
 var exportEmployeeId by remember{mutableStateOf<Long?>(null)}
 val exportLauncher=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
  val id=exportEmployeeId
  exportEmployeeId=null
  if(uri!=null&&id!=null){
   scope.launch{
    try{
     val profile=db.faceProfileDao().findByEmployee(id)?:error("Foto wajah belum didaftarkan.")
     val paired=ctx.getSharedPreferences("hrd_face_pairing",android.content.Context.MODE_PRIVATE)
     val deviceId=paired.getString("employee_${id}_device_id",null)?:error("Perangkat Employee belum dipasangkan.")
     val publicEncoded=paired.getString("employee_${id}_public_key",null)?:error("Kunci publik tidak ditemukan.")
     val publicKey=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.decode(publicEncoded,Base64.DEFAULT)))
     val photo=File(profile.photoPath).readBytes()
     require(photo.size in 1..8_000_000){"Foto referensi terlalu besar atau kosong. Ambil ulang foto wajah."}
     try {
      val aes=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey()
      val employee=employees.firstOrNull{it.id==id}?:error("Data pegawai tidak ditemukan.")
      val cipher=Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE,aes)
      cipher.updateAAD((employee.employeeCode+"|"+deviceId).toByteArray(Charsets.UTF_8))
      val encryptedPhoto=cipher.doFinal(photo)
      val aesBytes=aes.encoded
      val wrappedKey=try {
       val wrap=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
       wrap.init(Cipher.ENCRYPT_MODE,publicKey,OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA1,PSource.PSpecified.DEFAULT))
       wrap.doFinal(aesBytes)
      } finally { aesBytes?.fill(0) }
      ctx.contentResolver.openOutputStream(uri)?.use{stream->
       DataOutputStream(stream).use{out->
        out.writeUTF("MANGA_AI_FACE_PACKAGE_1")
        out.writeUTF(employee.employeeCode)
        out.writeUTF(deviceId)
        out.writeInt(wrappedKey.size);out.write(wrappedKey)
        out.writeInt(cipher.iv.size);out.write(cipher.iv)
        out.writeInt(encryptedPhoto.size);out.write(encryptedPhoto)
       }
      }?:error("File tujuan tidak dapat dibuka.")
     } finally { photo.fill(0) }
     AuditLogger.record(ctx,"HRD Daftar Wajah",id.toString(),"EXPORT_ENCRYPTED","Mengekspor paket wajah terenkripsi untuk perangkat Employee")
     info="Paket wajah terenkripsi berhasil dibuat. Kirim file ini ke perangkat Employee yang dipasangkan."
    }catch(e:Exception){info="Ekspor gagal: "+(e.message?: "kesalahan tidak diketahui")}
   }
  }
 }
 val importAttendanceLauncher=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null){
   scope.launch{
    try{
     val data=ctx.contentResolver.openInputStream(uri)?:error("File tidak dapat dibuka.")
     val (payload,signature)=data.use{stream->
      val input=java.io.DataInputStream(stream)
      require(input.readUTF()=="MANGA_AI_ATTENDANCE_PACKAGE_1"){"Format paket absensi tidak dikenali."}
      val payloadSize=input.readInt().also{require(it in 1..2_000_000){"Ukuran data tidak valid."}}
      val body=ByteArray(payloadSize).also(input::readFully)
      val signatureSize=input.readInt().also{require(it in 128..1024){"Tanda tangan tidak valid."}}
      val signed=ByteArray(signatureSize).also(input::readFully)
      require(input.read()==-1){"Paket memiliki data tambahan."}
      body to signed
     }
     try{
      val lines=String(payload,Charsets.UTF_8).split("\\n")
      require(lines.size>=3&&lines[0]=="MANGA_AI_ATTENDANCE_1"){"Isi paket absensi tidak valid."}
      val employeeCode=lines[1].trim()
      val deviceId=lines[2].trim()
      val employee=employees.firstOrNull{it.employeeCode==employeeCode}?:error("Kode pegawai tidak ditemukan di Admin.")
      val paired=ctx.getSharedPreferences("hrd_face_pairing",android.content.Context.MODE_PRIVATE)
      require(paired.getString("employee_${employee.id}_device_id",null)==deviceId){"Paket berasal dari perangkat yang tidak dipasangkan."}
      val encoded=paired.getString("employee_${employee.id}_public_key",null)?:error("Kunci publik perangkat tidak ditemukan.")
      val publicKey=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.decode(encoded,Base64.DEFAULT)))
      val verifier=java.security.Signature.getInstance("SHA256withRSA")
      verifier.initVerify(publicKey);verifier.update(payload)
      require(verifier.verify(signature)){"Tanda tangan digital tidak cocok. Data mungkin diubah atau bukan dari perangkat terdaftar."}
      var imported=0
      var skipped=0
      lines.drop(3).filter{it.isNotBlank()}.forEach{line->
       val fields=line.split("|")
       require(fields.size==3){"Baris absensi tidak valid."}
       val date=fields[0];val time=fields[1];val type=fields[2]
       require(date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))&&time.matches(Regex("\\d{2}:\\d{2}:\\d{2}"))&&type in listOf("MASUK","PULANG")){"Format catatan absensi tidak valid."}
       val old=db.hrdDao().findAttendance(employee.id,date)
       if(old==null){
        db.hrdDao().saveAttendance(AttendanceEntity(employeeId=employee.id,dateKey=date,status="HADIR",checkIn=if(type=="MASUK")time else "",checkOut=if(type=="PULANG")time else "",note="Impor offline bertanda tangan digital dari Employee"))
        imported++
       }else{
        val updated=old.copy(
         checkIn=if(type=="MASUK"&&old.checkIn.isBlank())time else old.checkIn,
         checkOut=if(type=="PULANG"&&old.checkOut.isBlank())time else old.checkOut,
         note=if(old.note.isBlank())"Impor offline bertanda tangan digital dari Employee" else old.note
        )
        if(updated!=old){db.hrdDao().saveAttendance(updated);imported++}else skipped++
       }
      }
      AuditLogger.record(ctx,"HRD Absensi",employee.id.toString(),"IMPORT_SIGNED_OFFLINE","Impor absensi bertanda tangan digital: $imported catatan baru/diperbarui, $skipped dilewati")
      info="Impor selesai: $imported catatan ditambahkan/diperbarui, $skipped dilewati. Verifikasi tanda tangan berhasil."
     }finally{payload.fill(0);signature.fill(0)}
    }catch(e:Exception){info="Impor absensi gagal: "+(e.message?:"data tidak valid")}
   }
  }
 }
 val today=SimpleDateFormat("EEEE, dd MMMM yyyy",Locale.getDefault()).format(Date())
 val todayKey=SimpleDateFormat("yyyy-MM-dd",Locale.getDefault()).format(Date())

 Column(Modifier.fillMaxSize().background(HBG).padding(16.dp).verticalScroll(rememberScrollState())){
  Text("HUMAN RESOURCES",color=HCYAN,fontSize=12.sp,fontWeight=FontWeight.Bold)
  Text("HRD & Kepegawaian",color=Color(0xFF172033),fontSize=26.sp,fontWeight=FontWeight.Bold)
  Text("Kelola pegawai, kehadiran, dan performa tim.",color=HMUTED,fontSize=12.sp)
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Data Pegawai","Absensi","Daftar Wajah","Rekap","KPI").forEach{t->FilterChip(selected=tab==t,onClick={tab=t;info="";showSelfieCamera=false},label={Text(t,fontSize=10.sp)})}}
  Spacer(Modifier.height(10.dp))
  when(tab){
   "Data Pegawai"->{
    HField(code,{code=it},"Kode Pegawai")
    HField(name,{name=it},"Nama lengkap")
    HField(position,{position=it},"Jabatan")
    HField(phone,{phone=it},"Nomor telepon")
    Button(enabled=code.isNotBlank()&&name.isNotBlank()&&position.isNotBlank(),modifier=Modifier.fillMaxWidth(),onClick={scope.launch{try{db.hrdDao().insertEmployee(EmployeeEntity(employeeCode=code.trim(),fullName=name.trim(),position=position.trim(),phone=phone.trim()));AuditLogger.record(ctx,"HRD Pegawai",code,"CREATE","Menambahkan pegawai "+name);code="";name="";position="";phone="";info="Pegawai tersimpan."}catch(_:Exception){info="Gagal menyimpan. Periksa kode pegawai."}}}){Text("Simpan Pegawai")}
    HInfo(info)
    HList{items(employees,key={it.id}){e->HCard(e.fullName+" • "+e.employeeCode,e.position+" | "+e.phone)}}
   }
   "Absensi"->{
    Text("ABSENSI DENGAN SELFIE",color=HCYAN,fontSize=11.sp,fontWeight=FontWeight.Bold)
    Text("Tanggal otomatis dari perangkat",color=Color(0xFF172033),fontWeight=FontWeight.SemiBold)
    Text(today+" • "+todayKey,color=HMUTED,fontSize=12.sp)
    Text("Jadwal kerja",color=Color(0xFF172033),fontWeight=FontWeight.SemiBold,fontSize=14.sp)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
     Column(Modifier.weight(1f)) { HField(workStart,{workStart=it},"Jam mulai (HH:mm)") }
     Column(Modifier.weight(1f)) { HField(workEnd,{workEnd=it},"Jam selesai (HH:mm)") }
    }
    OutlinedButton(
     enabled=attendanceMinutes(workStart)!=null&&attendanceMinutes(workEnd)!=null&&attendanceMinutes(workEnd)!!>attendanceMinutes(workStart)!!,
     modifier=Modifier.fillMaxWidth(),
     onClick={attendancePrefs.edit().putString("work_start",workStart).putString("work_end",workEnd).apply();info="Jadwal kerja disimpan."}
    ){Text("Simpan Jadwal Kerja")}
    Text("Jadwal tersimpan di perangkat ini. Jam terlambat dihitung dari jam mulai.",color=HMUTED,fontSize=11.sp)
    var employeeExpanded by remember{mutableStateOf(false)}
    ExposedDropdownMenuBox(expanded=employeeExpanded,onExpandedChange={employeeExpanded=it}) {
     OutlinedTextField(
      value=employees.firstOrNull{it.id==empId.toLongOrNull()}?.let{"${it.fullName} • ${it.employeeCode}"}?:"Pilih pegawai",
      onValueChange={},readOnly=true,label={Text("Pegawai")},modifier=Modifier.menuAnchor().fillMaxWidth(),
      trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded=employeeExpanded)}
     )
     ExposedDropdownMenu(expanded=employeeExpanded,onDismissRequest={employeeExpanded=false}) {
      employees.filter{it.isActive}.forEach{employee->
       DropdownMenuItem(text={Text(employee.fullName+" • "+employee.employeeCode)},onClick={empId=employee.id.toString();employeeExpanded=false;info="";showSelfieCamera=false})
      }
     }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
     listOf("HADIR","IZIN","SAKIT","CUTI","ALFA").forEach{s->FilterChip(selected=status==s,onClick={status=s;showSelfieCamera=false},label={Text(s,fontSize=9.sp)})}
    }
    HField(note,{note=it},"Catatan (opsional)")
    if(status=="HADIR"){
     Text("Jam masuk akan direkam otomatis saat foto diambil, mengikuti jam lokal HP.",color=HMUTED,fontSize=12.sp)
     Button(enabled=empId.toLongOrNull()!=null&&!showSelfieCamera,modifier=Modifier.fillMaxWidth(),onClick={showSelfieCamera=true;info=""}){Text("Buka Kamera Depan & Absen Masuk")}
     if(showSelfieCamera&&empId.toLongOrNull()!=null){
      AttendanceSelfieCamera(
       onCaptured={photoPath->
        val selectedId=empId.toLongOrNull()
        if(selectedId!=null){
         val capturedAt=Date()
         val dateKey=SimpleDateFormat("yyyy-MM-dd",Locale.getDefault()).format(capturedAt)
         val timeKey=SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(capturedAt)
         scope.launch{
          try{
           val existing=db.hrdDao().findAttendance(selectedId,dateKey)
           if(existing!=null){
            File(photoPath).delete()
            info="Pegawai ini sudah memiliki catatan absensi untuk tanggal "+dateKey+". Data sebelumnya dipertahankan."
           }else{
            db.hrdDao().saveAttendance(AttendanceEntity(employeeId=selectedId,dateKey=dateKey,status="HADIR",checkIn=timeKey,note=note.trim(),evidencePhotoUri=photoPath))
            AuditLogger.record(ctx,"HRD Absensi",selectedId.toString(),"CHECK_IN","Absen masuk dengan selfie pada "+dateKey+" "+timeKey)
            info="Absensi berhasil disimpan. Foto bukti tersimpan di perangkat."
           }
          }catch(e:Exception){File(photoPath).delete();info="Gagal menyimpan absensi: "+(e.message?: "coba lagi")}
          showSelfieCamera=false
         }
        }
       },
       onCancel={showSelfieCamera=false}
      )
     }
    }else{
     Button(enabled=empId.toLongOrNull()!=null,modifier=Modifier.fillMaxWidth(),onClick={
      val selectedId=empId.toLongOrNull()
      if(selectedId!=null)scope.launch{
       val dateKey=SimpleDateFormat("yyyy-MM-dd",Locale.getDefault()).format(Date())
       val existing=db.hrdDao().findAttendance(selectedId,dateKey)
       if(existing!=null){
        info="Pegawai ini sudah memiliki catatan absensi untuk tanggal "+dateKey+". Data sebelumnya dipertahankan."
       }else{
        db.hrdDao().saveAttendance(AttendanceEntity(employeeId=selectedId,dateKey=dateKey,status=status,note=note.trim()))
        AuditLogger.record(ctx,"HRD Absensi",selectedId.toString(),status,"Mencatat status "+status+" pada "+dateKey)
        info="Status "+status+" tersimpan untuk "+dateKey
       }
      }
     }){Text("Simpan Status "+status)}
    }
    OutlinedButton(modifier=Modifier.fillMaxWidth(),onClick={importAttendanceLauncher.launch(arrayOf("application/octet-stream","*/*"))}){Text("Impor Paket Absensi Employee (Offline)") }
    Text("Paket diverifikasi memakai tanda tangan digital perangkat Employee yang sudah dipasangkan. Catatan duplikat tidak menggandakan data.",color=HMUTED,fontSize=11.sp)
    HInfo(info)
    Text("Riwayat absensi",color=Color(0xFF172033),fontWeight=FontWeight.SemiBold,fontSize=16.sp)
    HList{
     items(attendance,key={it.id}){a->
      val who=employees.firstOrNull{e->e.id==a.employeeId}?.fullName?:("Pegawai #"+a.employeeId)
      Card(colors=CardDefaults.cardColors(containerColor=HCARD),shape=RoundedCornerShape(13.dp),modifier=Modifier.fillMaxWidth()){
       Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(who+" • "+a.dateKey,color=Color(0xFF172033),fontWeight=FontWeight.SemiBold)
        Text(a.status+" • Jam masuk: "+if(a.checkIn.isBlank())"-" else a.checkIn,color=HMUTED,fontSize=12.sp)
        val lateMinutes=if(a.status=="HADIR") {
         val actualMinutes=attendanceMinutes(a.checkIn)
         val scheduledMinutes=attendanceMinutes(workStart)
         if(actualMinutes!=null&&scheduledMinutes!=null)(actualMinutes-scheduledMinutes).coerceAtLeast(0) else 0
        } else 0
        if(a.status=="HADIR") Text(if(lateMinutes>0)"Terlambat $lateMinutes menit" else "Tepat waktu",color=if(lateMinutes>0)Color(0xFFB7791F) else Color(0xFF168A58),fontSize=11.sp)
        if(a.evidencePhotoUri.isNotBlank()){
         AsyncImage(model=File(a.evidencePhotoUri),contentDescription="Foto bukti absensi "+who,modifier=Modifier.fillMaxWidth().height(170.dp))
         Text("Bukti selfie tersimpan",color=Color(0xFF168A58),fontSize=11.sp)
        }
        if(a.note.isNotBlank())Text(a.note,color=HMUTED,fontSize=11.sp)
       }
      }
     }
    }
   }
   "Daftar Wajah"->{
    Text("REGISTRASI WAJAH PEGAWAI",color=HCYAN,fontSize=11.sp,fontWeight=FontWeight.Bold)
    Text("Daftarkan satu foto wajah yang jelas untuk setiap pegawai. Menu ini hanya tersedia di APK Admin.",color=HMUTED,fontSize=12.sp)
    Text("Pastikan pegawai sudah memberikan persetujuan sebelum foto wajah didaftarkan.",color=Color(0xFFB7791F),fontSize=12.sp)
    var faceEmployeeExpanded by remember{mutableStateOf(false)}
    ExposedDropdownMenuBox(expanded=faceEmployeeExpanded,onExpandedChange={faceEmployeeExpanded=it}) {
     OutlinedTextField(
      value=employees.firstOrNull{it.id==faceEmployeeId.toLongOrNull()}?.let{"${it.fullName} • ${it.employeeCode}"}?:"Pilih pegawai",
      onValueChange={},readOnly=true,label={Text("Pegawai untuk registrasi wajah")},modifier=Modifier.menuAnchor().fillMaxWidth(),
      trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded=faceEmployeeExpanded)}
     )
     ExposedDropdownMenu(expanded=faceEmployeeExpanded,onDismissRequest={faceEmployeeExpanded=false}) {
      employees.filter{it.isActive}.forEach{employee->
       DropdownMenuItem(text={Text(employee.fullName+" • "+employee.employeeCode)},onClick={faceEmployeeId=employee.id.toString();faceEmployeeExpanded=false;showFaceCamera=false;info=""})
      }
     }
    }
    Button(enabled=faceEmployeeId.toLongOrNull()!=null&&!showFaceCamera,modifier=Modifier.fillMaxWidth(),onClick={showFaceCamera=true;info=""}){Text(if(faceProfiles.any{it.employeeId==faceEmployeeId.toLongOrNull()})"Ambil Ulang Foto Wajah" else "Daftarkan Wajah dengan Kamera Depan")}
    OutlinedButton(enabled=faceEmployeeId.toLongOrNull()!=null,modifier=Modifier.fillMaxWidth(),onClick={showPairingScanner=true;info=""}){Text("Pasangkan HP Employee dengan QR")}
    if(showPairingScanner){
     FacePairingScanner(
      onDismiss={showPairingScanner=false},
      onScanned={raw->
       showPairingScanner=false
       val parts=raw.split("|")
       val selected=employees.firstOrNull{it.id==faceEmployeeId.toLongOrNull()}
       try{
        require(parts.size==5&&parts[0]=="MANGA_AI_PAIR"&&parts[1]=="1"){"QR tidak dikenali."}
        require(selected!=null&&parts[2]==selected.employeeCode){"Kode pegawai pada QR tidak cocok dengan pilihan Admin."}
        require(parts[3].isNotBlank()){"ID perangkat kosong."}
        val bytes=Base64.decode(parts[4],Base64.DEFAULT)
        val publicKey=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(bytes))
        require(publicKey.algorithm=="RSA"){"Kunci perangkat tidak valid."}
        ctx.getSharedPreferences("hrd_face_pairing",android.content.Context.MODE_PRIVATE).edit()
         .putString("employee_${selected!!.id}_device_id",parts[3])
         .putString("employee_${selected.id}_public_key",parts[4])
         .apply()
        scope.launch{
         AuditLogger.record(ctx,"HRD Daftar Wajah",selected.id.toString(),"PAIR_DEVICE","Memasangkan perangkat Employee secara offline")
         info="Perangkat Employee berhasil dipasangkan. Kunci publik tersimpan di perangkat Admin."
        }
       }catch(e:Exception){info="QR gagal diproses: "+(e.message?: "format tidak valid")}
      }
     )
    }
    if(showFaceCamera){
     AttendanceSelfieCamera(
      instruction="Posisikan satu wajah menghadap kamera, dengan pencahayaan cukup dan tanpa penutup wajah.",
      actionLabel="Ambil Foto Registrasi Wajah",
      onCaptured={photoPath->
       val selectedId=faceEmployeeId.toLongOrNull()
       if(selectedId!=null)scope.launch{
        try{
         val folder=File(ctx.filesDir,"face_registry").apply{mkdirs()}
         val destination=File(folder,"face_employee_${selectedId}.jpg")
         File(photoPath).copyTo(destination,overwrite=true)
         File(photoPath).delete()
         val old= db.faceProfileDao().findByEmployee(selectedId)
         if(old!=null&&old.photoPath!=destination.absolutePath)File(old.photoPath).delete()
         db.faceProfileDao().save(FaceProfileEntity(employeeId=selectedId,photoPath=destination.absolutePath))
         AuditLogger.record(ctx,"HRD Daftar Wajah",selectedId.toString(),"ENROLL","Mendaftarkan atau memperbarui foto referensi wajah")
         info="Foto referensi wajah tersimpan di perangkat Admin."
        }catch(e:Exception){File(photoPath).delete();info="Gagal menyimpan foto wajah: "+(e.message?:"coba lagi")}
        showFaceCamera=false
       }
      },
      onCancel={showFaceCamera=false}
     )
    }
    if(faceEmployeeId.toLongOrNull()!=null){
     val selected=faceEmployeeId.toLongOrNull()!!
     val paired=ctx.getSharedPreferences("hrd_face_pairing",android.content.Context.MODE_PRIVATE)
     val isPaired=paired.contains("employee_${selected}_public_key")
     OutlinedButton(enabled=isPaired&&faceProfiles.any{it.employeeId==selected},modifier=Modifier.fillMaxWidth(),onClick={exportEmployeeId=selected;exportLauncher.launch("manga_ai_face_${selected}.maiface")}){Text("Ekspor Paket Wajah Terenkripsi")}
     Text(if(isPaired)"Perangkat sudah dipasangkan. Paket ekspor dienkripsi untuk perangkat tersebut." else "Pasangkan perangkat Employee terlebih dahulu sebelum ekspor.",color=HMUTED,fontSize=11.sp)
    }
    HInfo(info)
    Text("Wajah terdaftar",color=Color(0xFF172033),fontWeight=FontWeight.SemiBold,fontSize=16.sp)
    HList{
     items(employees.filter{e->faceProfiles.any{it.employeeId==e.id}},key={it.id}){employee->
      val profile=faceProfiles.firstOrNull{it.employeeId==employee.id}
      if(profile!=null)Card(colors=CardDefaults.cardColors(containerColor=HCARD),shape=RoundedCornerShape(13.dp),modifier=Modifier.fillMaxWidth()){
       Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(employee.fullName+" • "+employee.employeeCode,color=Color(0xFF172033),fontWeight=FontWeight.SemiBold)
        Text(employee.position,color=HMUTED,fontSize=12.sp)
        AsyncImage(model=File(profile.photoPath),contentDescription="Foto referensi wajah "+employee.fullName,modifier=Modifier.fillMaxWidth().height(170.dp))
        Text("Foto referensi tersimpan di perangkat Admin",color=Color(0xFF168A58),fontSize=11.sp)
        OutlinedButton(onClick={faceEmployeeId=employee.id.toString();showFaceCamera=true;info=""},modifier=Modifier.fillMaxWidth()){Text("Perbarui Foto Wajah")}
        OutlinedButton(onClick={scope.launch{db.faceProfileDao().deleteByEmployee(employee.id);File(profile.photoPath).delete();ctx.getSharedPreferences("hrd_face_pairing",android.content.Context.MODE_PRIVATE).edit().remove("employee_${employee.id}_device_id").remove("employee_${employee.id}_public_key").apply();AuditLogger.record(ctx,"HRD Daftar Wajah",employee.id.toString(),"DELETE","Menghapus foto referensi wajah dan data pairing Admin");info="Data wajah dan pairing Admin dihapus. Template yang sudah diimpor di HP Employee perlu dihapus dari perangkat tersebut secara terpisah."}},modifier=Modifier.fillMaxWidth()){Text("Hapus Data Wajah")}
       }
      }
     }
    }
    if(faceProfiles.isEmpty())Text("Belum ada wajah yang didaftarkan.",color=HMUTED,fontSize=12.sp)
    Text("Pencocokan identitas berjalan di APK Employee menggunakan template terenkripsi. Pemeriksaan liveness dasar meminta kedipan dan gerakan kepala; ini bukan jaminan anti-spoofing sempurna.",color=HMUTED,fontSize=11.sp)
   }
   "Rekap"->{
    HField(period,{period=it},"Periode YYYY-MM")
    HList{items(employees,key={it.id}){e->val rows=attendance.filter{a->a.employeeId==e.id&&a.dateKey.startsWith(period)};HCard(e.fullName,"Hadir "+rows.count{it.status=="HADIR"}+" • Izin "+rows.count{it.status=="IZIN"}+" • Sakit "+rows.count{it.status=="SAKIT"}+" • Cuti "+rows.count{it.status=="CUTI"}+" • Alfa "+rows.count{it.status=="ALFA"})}}
   }
   else->{
    HField(empId,{empId=it},"ID Pegawai")
    HField(period,{period=it},"Periode YYYY-MM")
    HField(indicator,{indicator=it},"Indikator KPI")
    HField(target,{target=it},"Target angka")
    HField(actual,{actual=it},"Realisasi angka")
    HField(note,{note=it},"Catatan evaluasi")
    Button(enabled=empId.toLongOrNull()!=null&&indicator.isNotBlank()&&target.toDoubleOrNull()!=null&&actual.toDoubleOrNull()!=null,modifier=Modifier.fillMaxWidth(),onClick={scope.launch{val t=target.toDouble();val a=actual.toDouble();val score=if(t>0)(a/t*100).coerceAtMost(200.0)else 0.0;db.hrdDao().insertKpi(KpiEntity(employeeId=empId.toLong(),periodKey=period,indicator=indicator,targetValue=t,actualValue=a,score=score,note=note));info="KPI tersimpan."}}){Text("Simpan Penilaian KPI")}
    HInfo(info)
    HList{items(kpis,key={it.id}){k->val who=employees.firstOrNull{e->e.id==k.employeeId}?.fullName?:("Pegawai #"+k.employeeId);HCard(who+" • "+k.periodKey,k.indicator+": "+k.actualValue+"/"+k.targetValue+" • Skor "+String.format(Locale.US,"%.1f",k.score)+"%")}}
   }
  }
 }
}

@Composable private fun HField(v:String,onChange:(String)->Unit,label:String){OutlinedTextField(v,onChange,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true)}
@Composable private fun HInfo(s:String){if(s.isNotBlank())Text(s,color=HCYAN,fontSize=12.sp,modifier=Modifier.padding(5.dp))}
@Composable private fun HList(content:androidx.compose.foundation.lazy.LazyListScope.()->Unit){LazyColumn(modifier=Modifier.heightIn(max=460.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content)}
@Composable private fun HCard(title:String,subtitle:String){Card(colors=CardDefaults.cardColors(containerColor=HCARD),shape=RoundedCornerShape(13.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(title,color=Color(0xFF172033),fontWeight=FontWeight.SemiBold);Spacer(Modifier.height(4.dp));Text(subtitle,color=HMUTED,fontSize=12.sp)}}}

private fun attendanceMinutes(value:String):Int? {
 val parts=value.trim().split(":")
 if(parts.size<2)return null
 val hour=parts[0].toIntOrNull()?:return null
 val minute=parts[1].toIntOrNull()?:return null
 if(hour !in 0..23 || minute !in 0..59)return null
 return hour*60+minute
}
