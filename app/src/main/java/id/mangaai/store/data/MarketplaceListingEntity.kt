package id.mangaai.store.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "marketplace_listings",
    indices = [Index(value = ["productId", "marketplace"], unique = true), Index("updatedAtUtc")]
)
data class MarketplaceListingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val marketplace: String,
    val status: String = "NOT_UPLOADED",
    val listingUrl: String = "",
    val note: String = "",
    val updatedAtUtc: Long = System.currentTimeMillis()
)

data class MarketplaceListingWithProduct(
    val id: Long,
    val productId: Long,
    val marketplace: String,
    val status: String,
    val listingUrl: String,
    val note: String,
    val updatedAtUtc: Long,
    val productName: String,
    val sku: String
)

@Dao
interface MarketplaceListingDao {
    @Query("SELECT marketplace_listings.id, marketplace_listings.productId, marketplace_listings.marketplace, marketplace_listings.status, marketplace_listings.listingUrl, marketplace_listings.note, marketplace_listings.updatedAtUtc, products.name AS productName, products.sku AS sku FROM marketplace_listings INNER JOIN products ON products.id = marketplace_listings.productId ORDER BY marketplace_listings.updatedAtUtc DESC")
    fun observeAll(): Flow<List<MarketplaceListingWithProduct>>

    @Query("SELECT * FROM marketplace_listings ORDER BY updatedAtUtc DESC")
    suspend fun getAllForExport(): List<MarketplaceListingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(listing: MarketplaceListingEntity): Long

    @Query("DELETE FROM marketplace_listings WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM marketplace_listings WHERE status = :status")
    fun observeCountByStatus(status: String): Flow<Int>
}