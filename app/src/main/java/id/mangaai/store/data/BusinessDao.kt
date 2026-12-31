package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessDao {
    @Insert
    suspend fun insertOrder(order: OrderEntity): Long

    @Query("SELECT * FROM orders ORDER BY createdAtUtc DESC")
    suspend fun getOrdersForMatching(): List<OrderEntity>

    @Query("SELECT COUNT(*) FROM orders WHERE orderNumber = :orderNumber")
    suspend fun countOrdersWithNumber(orderNumber: String): Int

    @Query("SELECT * FROM orders ORDER BY createdAtUtc DESC")
    suspend fun getAllOrdersForExport(): List<OrderEntity>

    @Query("SELECT * FROM orders ORDER BY createdAtUtc DESC")
    fun observeOrders(): Flow<List<OrderEntity>>

    @Query("SELECT COUNT(*) FROM orders")
    fun observeOrderCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM orders WHERE shippingStatus = 'PENDING'")
    fun observePendingOrderCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(totalAmount), 0) FROM orders")
    fun observeTotalOrderValue(): Flow<Long>

    @Query("UPDATE orders SET shippingStatus = :status WHERE id = :orderId")
    suspend fun updateShippingStatus(orderId: Long, status: String): Int

    @Query("UPDATE orders SET paymentStatus = :status WHERE id = :orderId")
    suspend fun updatePaymentStatus(orderId: Long, status: String): Int

    @Insert
    suspend fun insertFinanceEntry(entry: FinanceEntryEntity): Long

    @Query("SELECT * FROM finance_entries ORDER BY createdAtUtc DESC")
    suspend fun getAllFinanceEntriesForExport(): List<FinanceEntryEntity>

    @Query("SELECT * FROM finance_entries ORDER BY createdAtUtc DESC")
    fun observeFinanceEntries(): Flow<List<FinanceEntryEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN entryType = 'INCOME' THEN amount WHEN entryType = 'CAPITAL' THEN amount ELSE -amount END), 0) FROM finance_entries")
    fun observeNetCashFlow(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM finance_entries WHERE entryType = 'INCOME'")
    fun observeTotalIncome(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM finance_entries WHERE entryType = 'EXPENSE'")
    fun observeTotalExpense(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM finance_entries WHERE entryType = 'CAPITAL'")
    fun observeTotalCapital(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM finance_entries WHERE entryType = 'EXPENSE' AND category = 'Biaya Marketplace'")
    fun observeMarketplaceFees(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM finance_entries WHERE entryType = 'EXPENSE' AND category = 'Biaya Pengiriman'")
    fun observeShippingFees(): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN entryType = 'INCOME' THEN amount WHEN entryType = 'EXPENSE' THEN -amount ELSE 0 END), 0) FROM finance_entries")
    fun observeNetProfit(): Flow<Long>
}