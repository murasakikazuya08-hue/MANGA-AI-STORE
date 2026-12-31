package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
    @Insert
    suspend fun insertWarehouse(warehouse: WarehouseEntity): Long

    @Query("SELECT * FROM warehouses ORDER BY name COLLATE NOCASE")
    fun observeWarehouses(): Flow<List<WarehouseEntity>>

    @Insert
    suspend fun insertMovement(movement: StockMovementEntity): Long

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY createdAtUtc DESC")
    fun observeMovements(productId: Long): Flow<List<StockMovementEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN movementType = 'IN' THEN quantity ELSE -quantity END), 0) FROM stock_movements WHERE productId = :productId")
    fun observeNetMovement(productId: Long): Flow<Int>
}
