package id.mangaai.store.data
import androidx.room.*
import kotlinx.coroutines.flow.Flow
@Entity(tableName="hrd_employees",indices=[Index(value=["employeeCode"],unique=true)])
data class EmployeeEntity(@PrimaryKey(autoGenerate=true) val id:Long=0,val employeeCode:String,val fullName:String,val position:String,val phone:String,val joinedAtUtc:Long=System.currentTimeMillis(),val isActive:Boolean=true)
@Entity(tableName="hrd_attendance",indices=[Index(value=["employeeId","dateKey"],unique=true),Index("dateKey")])
data class AttendanceEntity(@PrimaryKey(autoGenerate=true) val id:Long=0,val employeeId:Long,val dateKey:String,val status:String,val checkIn:String="",val checkOut:String="",val note:String="",val evidencePhotoUri:String="")
@Entity(tableName="hrd_kpi",indices=[Index("employeeId"),Index("periodKey")])
data class KpiEntity(@PrimaryKey(autoGenerate=true) val id:Long=0,val employeeId:Long,val periodKey:String,val indicator:String,val targetValue:Double,val actualValue:Double,val score:Double,val note:String="",val createdAtUtc:Long=System.currentTimeMillis())
@Dao interface HrdDao {
 @Query("SELECT * FROM hrd_employees ORDER BY fullName COLLATE NOCASE") fun observeEmployees():Flow<List<EmployeeEntity>>
 @Insert(onConflict=OnConflictStrategy.ABORT) suspend fun insertEmployee(employee:EmployeeEntity):Long
 @Query("SELECT * FROM hrd_attendance ORDER BY dateKey DESC,id DESC") fun observeAttendance():Flow<List<AttendanceEntity>>
 @Query("SELECT * FROM hrd_attendance WHERE employeeId=:employeeId AND dateKey=:dateKey LIMIT 1") suspend fun findAttendance(employeeId:Long,dateKey:String):AttendanceEntity?
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveAttendance(attendance:AttendanceEntity)
 @Query("SELECT * FROM hrd_kpi ORDER BY periodKey DESC,id DESC") fun observeKpis():Flow<List<KpiEntity>>
 @Insert suspend fun insertKpi(kpi:KpiEntity)
}
