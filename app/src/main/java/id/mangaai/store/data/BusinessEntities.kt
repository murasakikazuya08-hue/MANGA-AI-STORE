package id.mangaai.store.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "orders", indices = [Index("orderNumber"), Index("createdAtUtc")])
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String,
    val customerName: String,
    val marketplace: String,
    val totalAmount: Long,
    val shippingStatus: String = "PENDING",
    val paymentStatus: String = "UNPAID",
    val createdAtUtc: Long = System.currentTimeMillis(),
    val receiptPhotoUri: String = ""
)

@Entity(tableName = "finance_entries", indices = [Index("entryType"), Index("createdAtUtc")])
data class FinanceEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryType: String,
    val category: String,
    val amount: Long,
    val note: String = "",
    val createdAtUtc: Long = System.currentTimeMillis(),
    val receiptPhotoUri: String = ""
)
