package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class StockMovementWithProduct(
    val id: Long,
    val productId: Long,
    val warehouseId: Long?,
    val movementType: String,
    val quantity: Int,
    val note: String,
    val createdAtUtc: Long,
    val productName: String
)

@Dao
interface InventoryDao {
    @Insert
    suspend fun insertWarehouse(warehouse: WarehouseEntity): Long

    @Insert
    suspend fun insertWarehouseLocation(location: WarehouseLocationEntity): Long

    @Query("SELECT * FROM warehouse_locations WHERE warehouseId = :warehouseId ORDER BY rackCode COLLATE NOCASE")
    fun observeLocations(warehouseId: Long): Flow<List<WarehouseLocationEntity>>

    @Query("SELECT * FROM warehouses ORDER BY name COLLATE NOCASE")
    suspend fun getWarehouses(): List<WarehouseEntity>

    @Query("SELECT * FROM warehouses ORDER BY name COLLATE NOCASE")
    fun observeWarehouses(): Flow<List<WarehouseEntity>>

    @Query("SELECT stock_movements.id, stock_movements.productId, stock_movements.warehouseId, stock_movements.movementType, stock_movements.quantity, stock_movements.note, stock_movements.createdAtUtc, products.name AS productName FROM stock_movements INNER JOIN products ON products.id = stock_movements.productId ORDER BY stock_movements.createdAtUtc DESC")
    suspend fun getAllMovementsForExport(): List<StockMovementWithProduct>

    @Query("SELECT stock_movements.id, stock_movements.productId, stock_movements.warehouseId, stock_movements.movementType, stock_movements.quantity, stock_movements.note, stock_movements.createdAtUtc, products.name AS productName FROM stock_movements INNER JOIN products ON products.id = stock_movements.productId ORDER BY stock_movements.createdAtUtc DESC")
    fun observeAllMovements(): Flow<List<StockMovementWithProduct>>

    @Insert
    suspend fun insertMovement(movement: StockMovementEntity): Long

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY createdAtUtc DESC")
    fun observeMovements(productId: Long): Flow<List<StockMovementEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN movementType = 'IN' THEN quantity ELSE -quantity END), 0) FROM stock_movements WHERE productId = :productId")
    fun observeNetMovement(productId: Long): Flow<Int>

    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE")
    suspend fun getAllProductsForExport(): List<ProductEntity>

    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("UPDATE products SET stock = stock + :delta WHERE id = :productId AND stock + :delta >= 0")
    suspend fun applyStockDelta(productId: Long, delta: Int): Int

    @Transaction
    suspend fun recordMovement(movement: StockMovementEntity): Boolean {
        require(movement.quantity > 0) { "Jumlah stok harus lebih dari nol." }
        val delta = when (movement.movementType) {
            "IN" -> movement.quantity
            "OUT" -> -movement.quantity
            else -> throw IllegalArgumentException("Jenis pergerakan stok tidak valid.")
        }
        val changed = applyStockDelta(movement.productId, delta)
        if (changed == 0) return false
        insertMovement(movement)
        return true
    }
}