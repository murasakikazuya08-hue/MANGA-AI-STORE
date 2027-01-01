package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "purchase_order_checklists", indices = [Index(value = ["poNumber"], unique = true), Index("updatedAtUtc")])
data class PurchaseOrderChecklistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val poNumber: String,
    val supplierName: String,
    val itemSummary: String,
    val quantity: Int,
    val estimatedTotal: Long,
    val orderDateUtc: Long,
    val expectedDateUtc: Long,
    val supplierConfirmed: Boolean = false,
    val invoiceReceived: Boolean = false,
    val goodsReceived: Boolean = false,
    val quantityChecked: Boolean = false,
    val qualityChecked: Boolean = false,
    val stockPosted: Boolean = false,
    val note: String = "",
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

@Dao
interface PurchaseOrderChecklistDao {
    @Query("SELECT * FROM purchase_order_checklists ORDER BY updatedAtUtc DESC")
    fun observeAll(): Flow<List<PurchaseOrderChecklistEntity>>
    @Query("SELECT COUNT(*) FROM purchase_order_checklists WHERE poNumber = :poNumber")
    suspend fun countByPoNumber(poNumber: String): Int
    @Insert
    suspend fun insert(item: PurchaseOrderChecklistEntity): Long
    @Query("UPDATE purchase_order_checklists SET supplierConfirmed = :supplierConfirmed, invoiceReceived = :invoiceReceived, goodsReceived = :goodsReceived, quantityChecked = :quantityChecked, qualityChecked = :qualityChecked, stockPosted = :stockPosted, updatedAtUtc = :updatedAtUtc WHERE id = :id")
    suspend fun updateChecklist(id: Long, supplierConfirmed: Boolean, invoiceReceived: Boolean, goodsReceived: Boolean, quantityChecked: Boolean, qualityChecked: Boolean, stockPosted: Boolean, updatedAtUtc: Long = System.currentTimeMillis()): Int
    @Query("DELETE FROM purchase_order_checklists WHERE id = :id")
    suspend fun delete(id: Long): Int
}
