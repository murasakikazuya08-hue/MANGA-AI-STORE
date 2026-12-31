package id.mangaai.store.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProductEntity::class,
        WarehouseEntity::class,
        StockMovementEntity::class,
        OrderEntity::class,
        FinanceEntryEntity::class,
        ShipmentScanEntity::class,
        MarketplaceListingEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class StoreDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun businessDao(): BusinessDao
    abstract fun shipmentScanDao(): ShipmentScanDao
    abstract fun marketplaceListingDao(): MarketplaceListingDao

    companion object {
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS shipment_scans (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, trackingNumber TEXT NOT NULL, orderId INTEGER, marketplace TEXT NOT NULL, carrier TEXT NOT NULL, scanSource TEXT NOT NULL, createdAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_shipment_scans_trackingNumber ON shipment_scans(trackingNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shipment_scans_createdAtUtc ON shipment_scans(createdAtUtc)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS marketplace_listings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER NOT NULL, marketplace TEXT NOT NULL, status TEXT NOT NULL, listingUrl TEXT NOT NULL, note TEXT NOT NULL, updatedAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_marketplace_listings_productId_marketplace ON marketplace_listings(productId, marketplace)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_marketplace_listings_updatedAtUtc ON marketplace_listings(updatedAtUtc)")
            }
        }

        @Volatile private var INSTANCE: StoreDatabase? = null

        fun getInstance(context: Context): StoreDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StoreDatabase::class.java,
                    "manga_ai_store.db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
