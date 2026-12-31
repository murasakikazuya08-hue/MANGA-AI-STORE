package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "suppliers", indices = [Index("name")])
data class SupplierEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val contactPerson: String = "", val phone: String = "", val address: String = "", val note: String = "", val createdAtUtc: Long = System.currentTimeMillis())

@Entity(tableName = "stock_purchases", indices = [Index("supplierId"), Index("productId"), Index("createdAtUtc")])
data class StockPurchaseEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val supplierId: Long, val productId: Long, val quantity: Int, val unitCost: Long, val totalCost: Long, val note: String = "", val createdAtUtc: Long = System.currentTimeMillis(), val receiptPhotoUri: String = "")

data class StockPurchaseWithNames(val id: Long, val supplierName: String, val productName: String, val quantity: Int, val unitCost: Long, val totalCost: Long, val note: String, val createdAtUtc: Long, val receiptPhotoUri: String)

@Dao
interface SupplierDao {
    @Insert suspend fun insertSupplier(supplier: SupplierEntity): Long
    @Query("SELECT * FROM suppliers ORDER BY name COLLATE NOCASE") fun observeSuppliers(): Flow<List<SupplierEntity>>
    @Query("SELECT * FROM suppliers ORDER BY name COLLATE NOCASE") suspend fun getAllSuppliers(): List<SupplierEntity>
    @Query("SELECT stock_purchases.id, suppliers.name AS supplierName, products.name AS productName, stock_purchases.quantity, stock_purchases.unitCost, stock_purchases.totalCost, stock_purchases.note, stock_purchases.createdAtUtc, stock_purchases.receiptPhotoUri FROM stock_purchases INNER JOIN suppliers ON suppliers.id = stock_purchases.supplierId INNER JOIN products ON products.id = stock_purchases.productId ORDER BY stock_purchases.createdAtUtc DESC") fun observePurchases(): Flow<List<StockPurchaseWithNames>>
    @Query("SELECT stock_purchases.id, suppliers.name AS supplierName, products.name AS productName, stock_purchases.quantity, stock_purchases.unitCost, stock_purchases.totalCost, stock_purchases.note, stock_purchases.createdAtUtc, stock_purchases.receiptPhotoUri FROM stock_purchases INNER JOIN suppliers ON suppliers.id = stock_purchases.supplierId INNER JOIN products ON products.id = stock_purchases.productId ORDER BY stock_purchases.createdAtUtc DESC") suspend fun getPurchasesForExport(): List<StockPurchaseWithNames>
    @Insert suspend fun insertPurchase(purchase: StockPurchaseEntity): Long
    @Query("UPDATE products SET stock = stock + :quantity, costPrice = :unitCost WHERE id = :productId") suspend fun increaseStockAndUpdateCost(productId: Long, quantity: Int, unitCost: Long): Int
    @Insert suspend fun insertStockMovement(movement: StockMovementEntity): Long
    @Insert suspend fun insertFinanceEntry(entry: FinanceEntryEntity): Long
    @Transaction
    suspend fun recordPurchase(purchase: StockPurchaseEntity): Long {
        require(purchase.quantity > 0) { "Jumlah pembelian harus lebih dari nol." }
        require(purchase.unitCost >= 0) { "Harga modal tidak valid." }
        require(purchase.totalCost == purchase.quantity.toLong() * purchase.unitCost) { "Total pembelian tidak sesuai." }
        val purchaseId = insertPurchase(purchase)
        val changed = increaseStockAndUpdateCost(purchase.productId, purchase.quantity, purchase.unitCost)
        check(changed == 1) { "Produk tidak ditemukan." }
        insertStockMovement(StockMovementEntity(productId = purchase.productId, warehouseId = null, movementType = "IN", quantity = purchase.quantity, note = "Pembelian stok #" + purchaseId + " dari supplier " + purchase.supplierId))
        insertFinanceEntry(FinanceEntryEntity(entryType = "EXPENSE", category = "Pembelian Stok", amount = purchase.totalCost, note = purchase.note.ifBlank { "Pembelian stok #" + purchaseId }, createdAtUtc = purchase.createdAtUtc))
        return purchaseId
    }
}
