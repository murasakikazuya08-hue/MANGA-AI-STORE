package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "audit_logs", indices = [Index("createdAtUtc"), Index("entityType"), Index("action")])
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String,
    val entityId: String = "",
    val action: String,
    val summary: String,
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Dao
interface AuditLogDao {
    @Insert
    suspend fun insert(entry: AuditLogEntity): Long

    @Query("SELECT * FROM audit_logs ORDER BY createdAtUtc DESC, id DESC")
    fun observeAll(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAtUtc DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAtUtc DESC, id DESC")
    suspend fun getAllForExport(): List<AuditLogEntity>

    @Query("SELECT COUNT(*) FROM audit_logs")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM audit_logs WHERE id = :id")
    suspend fun deleteById(id: Long)
}
