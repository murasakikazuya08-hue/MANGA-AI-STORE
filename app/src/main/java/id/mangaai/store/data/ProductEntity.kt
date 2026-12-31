package id.mangaai.store.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sku: String,
    val name: String,
    val category: String,
    val costPrice: Long,
    val sellingPrice: Long,
    val stock: Int,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val photoUri: String? = null
)
