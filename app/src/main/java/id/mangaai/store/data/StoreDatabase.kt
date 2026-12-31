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
        ShipmentScanEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class StoreDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun businessDao(): BusinessDao
    abstract fun shipmentScanDao(): ShipmentScanDao

    companion object {
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS shipment_scans (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, trackingNumber TEXT NOT NULL, orderId INTEGER, marketplace TEXT NOT NULL, carrier TEXT NOT NULL, scanSource TEXT NOT NULL, createdAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_shipment_scans_trackingNumber ON shipment_scans(trackingNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shipment_scans_createdAtUtc ON shipment_scans(createdAtUtc)")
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
                    .addMigrations(MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
