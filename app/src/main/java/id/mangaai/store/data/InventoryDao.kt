package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class ProductRackAssignmentWithNames(
    val id: Long,
    val productId: Long,
    val locationId: Long,
    val quantity: Int,
    val productName: String,
    val warehouseName: String,
    val rackCode: String
)

data class StockOpnameWithProduct(
    val id: Long,
    val productId: Long,
    val locationId: Long?,
    val systemQty: Int,
    val countedQty: Int,
    val difference: Int,
    val note: String,
    val createdAtUtc: Long,
    val productName: String,
    val rackCode: String
)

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

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun saveRackAssignment(assignment: ProductRackAssignmentEntity): Long

    @Query("SELECT a.id, a.productId, a.locationId, a.quantity, p.name AS productName, w.name AS warehouseName, l.rackCode AS rackCode FROM product_rack_assignments a INNER JOIN products p ON p.id = a.productId INNER JOIN warehouse_locations l ON l.id = a.locationId INNER JOIN warehouses w ON w.id = l.warehouseId ORDER BY p.name COLLATE NOCASE")
    fun observeRackAssignments(): Flow<List<ProductRackAssignmentWithNames>>

    @Query("SELECT * FROM product_rack_assignments WHERE productId = :productId ORDER BY updatedAtUtc DESC")
    suspend fun getRackAssignments(productId: Long): List<ProductRackAssignmentEntity>

    @Query("DELETE FROM product_rack_assignments WHERE id = :assignmentId")
    suspend fun deleteRackAssignment(assignmentId: Long): Int

    @Query("SELECT * FROM product_rack_assignments WHERE productId = :productId AND locationId = :locationId LIMIT 1")
    suspend fun findRackAssignment(productId: Long, locationId: Long): ProductRackAssignmentEntity?

    @Query("UPDATE product_rack_assignments SET quantity = :quantity, updatedAtUtc = :updatedAtUtc WHERE id = :assignmentId")
    suspend fun updateRackQuantity(assignmentId: Long, quantity: Int, updatedAtUtc: Long): Int

    @Query("SELECT warehouseId FROM warehouse_locations WHERE id = :locationId LIMIT 1")
    suspend fun getWarehouseIdForLocation(locationId: Long): Long?

    @Query("SELECT capacity FROM warehouse_locations WHERE id = :locationId LIMIT 1")
    suspend fun getLocationCapacity(locationId: Long): Int?

    @Query("SELECT COALESCE(SUM(quantity), 0) FROM product_rack_assignments WHERE locationId = :locationId")
    suspend fun getLocationAllocatedUnits(locationId: Long): Int

    @Transaction
    suspend fun saveRackAssignmentWithinCapacity(assignment: ProductRackAssignmentEntity): Boolean {
        require(assignment.quantity >= 0) { "Jumlah unit tidak boleh negatif." }
        val capacity = getLocationCapacity(assignment.locationId) ?: return false
        val existing = findRackAssignment(assignment.productId, assignment.locationId)
        val allocated = getLocationAllocatedUnits(assignment.locationId) - (existing?.quantity ?: 0)
        if (capacity > 0 && allocated + assignment.quantity > capacity) return false
        saveRackAssignment(assignment.copy(updatedAtUtc = System.currentTimeMillis()))
        return true
    }

    @Query("SELECT * FROM warehouse_locations WHERE warehouseId = :warehouseId ORDER BY rackCode COLLATE NOCASE")
    fun observeLocations(warehouseId: Long): Flow<List<WarehouseLocationEntity>>

    @Query("SELECT * FROM warehouse_locations ORDER BY rackCode COLLATE NOCASE")
    fun observeAllLocations(): Flow<List<WarehouseLocationEntity>>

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



    @Query("SELECT r.*, p.name AS productName, COALESCE(l.rackCode, 'Stok keseluruhan') AS rackCode FROM stock_opname_records r INNER JOIN products p ON p.id = r.productId LEFT JOIN warehouse_locations l ON l.id = r.locationId ORDER BY r.createdAtUtc DESC")
    fun observeStockOpname(): Flow<List<StockOpnameWithProduct>>

    @Transaction
    suspend fun saveStockOpname(productId: Long, locationId: Long?, countedQty: Int, note: String): Boolean {
        require(countedQty >= 0) { "Hasil hitung tidak boleh negatif." }
        val product = getProductForOpname(productId) ?: return false
        val rack = if (locationId != null) findRackAssignment(productId, locationId) else null
        if (locationId != null && getWarehouseIdForLocation(locationId) == null) return false
        val systemQty = if (locationId == null) product.stock else (rack?.quantity ?: 0)
        val difference = countedQty - systemQty
        if (difference != 0 && applyStockDelta(productId, difference) == 0) return false
        if (locationId != null) {
            if (rack == null) saveRackAssignment(ProductRackAssignmentEntity(productId = productId, locationId = locationId, quantity = countedQty))
            else updateRackQuantity(rack.id, countedQty, System.currentTimeMillis())
        }
        insertStockOpname(StockOpnameEntity(productId = productId, locationId = locationId, systemQty = systemQty, countedQty = countedQty, difference = difference, note = note.trim()))
        return true
    }

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductForOpname(productId: Long): ProductEntity?

    @Insert
    suspend fun insertStockOpname(record: StockOpnameEntity): Long

    @Transaction
    suspend fun recordMovementAtRack(movement: StockMovementEntity, locationId: Long): Boolean {
        require(movement.quantity > 0) { "Jumlah stok harus lebih dari nol." }
        val warehouseId = getWarehouseIdForLocation(locationId) ?: return false
        if (movement.warehouseId != null && movement.warehouseId != warehouseId) return false
        val current = findRackAssignment(movement.productId, locationId)
        val capacity = getLocationCapacity(locationId) ?: return false
        val allocated = getLocationAllocatedUnits(locationId)
        val nextRackQuantity = when (movement.movementType) {
            "IN" -> (current?.quantity ?: 0) + movement.quantity
            "OUT" -> {
                if (current == null || current.quantity < movement.quantity) return false
                current.quantity - movement.quantity
            }
            else -> throw IllegalArgumentException("Jenis pergerakan stok tidak valid.")
        }
        if (capacity > 0 && movement.movementType == "IN" && allocated + movement.quantity > capacity) return false
        val delta = if (movement.movementType == "IN") movement.quantity else -movement.quantity
        if (applyStockDelta(movement.productId, delta) == 0) return false
        if (current == null) {
            saveRackAssignment(ProductRackAssignmentEntity(productId = movement.productId, locationId = locationId, quantity = nextRackQuantity))
        } else {
            updateRackQuantity(current.id, nextRackQuantity, System.currentTimeMillis())
        }
        insertMovement(movement.copy(warehouseId = warehouseId, note = listOf(movement.note, "Rak: $locationId").filter { it.isNotBlank() }.joinToString(" • ")))
        return true
    }

    @Transaction
    suspend fun transferRackStock(productId: Long, fromLocationId: Long, toLocationId: Long, quantity: Int, note: String): Boolean {
        require(quantity > 0) { "Jumlah transfer harus lebih dari nol." }
        if (fromLocationId == toLocationId) return false
        val fromWarehouseId = getWarehouseIdForLocation(fromLocationId) ?: return false
        val toWarehouseId = getWarehouseIdForLocation(toLocationId) ?: return false
        val source = findRackAssignment(productId, fromLocationId) ?: return false
        if (source.quantity < quantity) return false
        val destination = findRackAssignment(productId, toLocationId)
        val destinationCapacity = getLocationCapacity(toLocationId) ?: return false
        val destinationAllocated = getLocationAllocatedUnits(toLocationId)
        if (destinationCapacity > 0 && destinationAllocated + quantity > destinationCapacity) return false
        updateRackQuantity(source.id, source.quantity - quantity, System.currentTimeMillis())
        if (destination == null) {
            saveRackAssignment(ProductRackAssignmentEntity(productId = productId, locationId = toLocationId, quantity = quantity))
        } else {
            updateRackQuantity(destination.id, destination.quantity + quantity, System.currentTimeMillis())
        }
        val stamp = System.currentTimeMillis()
        insertMovement(StockMovementEntity(productId = productId, warehouseId = fromWarehouseId, movementType = "OUT", quantity = quantity, note = "Transfer antar rak ke lokasi $toLocationId. $note", createdAtUtc = stamp))
        insertMovement(StockMovementEntity(productId = productId, warehouseId = toWarehouseId, movementType = "IN", quantity = quantity, note = "Transfer antar rak dari lokasi $fromLocationId. $note", createdAtUtc = stamp + 1))
        return true
    }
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