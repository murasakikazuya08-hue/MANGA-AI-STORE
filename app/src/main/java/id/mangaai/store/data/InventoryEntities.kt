package id.mangaai.store.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "warehouses")
data class WarehouseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String = ""
)

@Entity(
    tableName = "stock_movements",
    indices = [Index("productId"), Index("warehouseId"), Index("createdAtUtc")]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val warehouseId: Long?,
    val movementType: String,
    val quantity: Int,
    val note: String = "",
    val createdAtUtc: Long = System.currentTimeMillis()
)


@Entity(tableName = "warehouse_locations", indices = [Index("warehouseId")])
data class WarehouseLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val warehouseId: Long,
    val rackCode: String,
    val description: String = ""
)
