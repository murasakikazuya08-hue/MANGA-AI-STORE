package id.mangaai.store.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "hrd_face_profiles",
    indices = [Index(value = ["employeeId"], unique = true)]
)
data class FaceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employeeId: Long,
    val photoPath: String,
    val enrolledAtUtc: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

@Dao
interface FaceProfileDao {
    @Query("SELECT * FROM hrd_face_profiles ORDER BY enrolledAtUtc DESC")
    fun observeAll(): Flow<List<FaceProfileEntity>>

    @Query("SELECT * FROM hrd_face_profiles WHERE employeeId = :employeeId LIMIT 1")
    suspend fun findByEmployee(employeeId: Long): FaceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(profile: FaceProfileEntity)

    @Query("DELETE FROM hrd_face_profiles WHERE employeeId = :employeeId")
    suspend fun deleteByEmployee(employeeId: Long)
}
