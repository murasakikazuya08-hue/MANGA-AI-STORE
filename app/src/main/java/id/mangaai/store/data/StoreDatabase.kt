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
        MarketplaceListingEntity::class,
        SupplierEntity::class,
        StockPurchaseEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class StoreDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun businessDao(): BusinessDao
    abstract fun shipmentScanDao(): ShipmentScanDao
    abstract fun marketplaceListingDao(): MarketplaceListingDao
    abstract fun supplierDao(): SupplierDao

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

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS suppliers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, contactPerson TEXT NOT NULL, phone TEXT NOT NULL, address TEXT NOT NULL, note TEXT NOT NULL, createdAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_suppliers_name ON suppliers(name)")
                db.execSQL("CREATE TABLE IF NOT EXISTS stock_purchases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, supplierId INTEGER NOT NULL, productId INTEGER NOT NULL, quantity INTEGER NOT NULL, unitCost INTEGER NOT NULL, totalCost INTEGER NOT NULL, note TEXT NOT NULL, createdAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_purchases_supplierId ON stock_purchases(supplierId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_purchases_productId ON stock_purchases(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_purchases_createdAtUtc ON stock_purchases(createdAtUtc)")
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
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
