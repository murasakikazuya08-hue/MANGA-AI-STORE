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
    val description: String = "",
    val capacity: Int = 0
)


@Entity(tableName = "product_rack_assignments", indices = [Index(value = ["productId", "locationId"], unique = true), Index("locationId")])
data class ProductRackAssignmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val locationId: Long,
    val quantity: Int = 0,
    val updatedAtUtc: Long = System.currentTimeMillis()
)


@Entity(tableName = "stock_opname_records", indices = [Index("productId"), Index("createdAtUtc")])
data class StockOpnameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val locationId: Long?,
    val systemQty: Int,
    val countedQty: Int,
    val difference: Int,
    val note: String = "",
    val createdAtUtc: Long = System.currentTimeMillis()
)
