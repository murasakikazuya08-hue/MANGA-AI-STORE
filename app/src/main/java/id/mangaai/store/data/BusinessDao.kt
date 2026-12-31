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
    fun observeOrders(): Flow<List<OrderEntity>>

    @Query("SELECT COUNT(*) FROM orders")
    fun observeOrderCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM orders WHERE shippingStatus = 'PENDING'")
    fun observePendingOrderCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(totalAmount), 0) FROM orders")
    fun observeTotalOrderValue(): Flow<Long>

    @Insert
    suspend fun insertFinanceEntry(entry: FinanceEntryEntity): Long

    @Query("SELECT * FROM finance_entries ORDER BY createdAtUtc DESC")
    fun observeFinanceEntries(): Flow<List<FinanceEntryEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN entryType = 'INCOME' THEN amount ELSE -amount END), 0) FROM finance_entries")
    fun observeNetCashFlow(): Flow<Long>
}
