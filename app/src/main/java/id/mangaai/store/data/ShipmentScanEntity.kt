package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "shipment_scans",
    indices = [Index(value = ["trackingNumber"], unique = true), Index("createdAtUtc")]
)
data class ShipmentScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackingNumber: String,
    val orderId: Long? = null,
    val marketplace: String = "Manual",
    val carrier: String = "",
    val scanSource: String = "MANUAL",
    val createdAtUtc: Long = System.currentTimeMillis()
)

@Dao
interface ShipmentScanDao {
    @Query("SELECT * FROM shipment_scans ORDER BY createdAtUtc DESC")
    suspend fun getAllForExport(): List<ShipmentScanEntity>

    @Query("SELECT * FROM shipment_scans ORDER BY createdAtUtc DESC")
    fun observeAll(): Flow<List<ShipmentScanEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM shipment_scans WHERE trackingNumber = :trackingNumber)")
    suspend fun exists(trackingNumber: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(scan: ShipmentScanEntity): Long

    @Query("UPDATE shipment_scans SET orderId = :orderId WHERE id = :scanId")
    suspend fun linkOrder(scanId: Long, orderId: Long): Int

    @Query("DELETE FROM shipment_scans WHERE id = :id")
    suspend fun delete(id: Long)
}