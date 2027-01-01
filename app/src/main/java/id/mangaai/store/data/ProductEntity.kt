package id.mangaai.store.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "products", indices = [Index(value = ["barcode"], unique = true)])
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sku: String,
    val name: String,
    val category: String,
    val costPrice: Long,
    val sellingPrice: Long,
    val stock: Int,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val photoUri: String? = null,
    val barcode: String? = null
)
