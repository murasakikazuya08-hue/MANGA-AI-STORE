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
        StockPurchaseEntity::class,
        AuditLogEntity::class,
        EmployeeEntity::class,
        AttendanceEntity::class,
        KpiEntity::class,
        WarehouseLocationEntity::class,
        ProductRackAssignmentEntity::class,
        StockOpnameEntity::class,
        PurchaseOrderChecklistEntity::class,
        FaceProfileEntity::class
    ],
    version = 19,
    exportSchema = false
)
abstract class StoreDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun businessDao(): BusinessDao
    abstract fun shipmentScanDao(): ShipmentScanDao
    abstract fun marketplaceListingDao(): MarketplaceListingDao
    abstract fun supplierDao(): SupplierDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun hrdDao(): HrdDao
    abstract fun faceProfileDao(): FaceProfileDao
    abstract fun purchaseOrderChecklistDao(): PurchaseOrderChecklistDao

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
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS audit_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entityType TEXT NOT NULL, entityId TEXT NOT NULL, action TEXT NOT NULL, summary TEXT NOT NULL, createdAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audit_logs_createdAtUtc ON audit_logs(createdAtUtc)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audit_logs_entityType ON audit_logs(entityType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audit_logs_action ON audit_logs(action)")
            }
        }
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN photoUri TEXT")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stock_purchases ADD COLUMN receiptPhotoUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE finance_entries ADD COLUMN receiptPhotoUri TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS hrd_employees (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, employeeCode TEXT NOT NULL, fullName TEXT NOT NULL, position TEXT NOT NULL, phone TEXT NOT NULL, joinedAtUtc INTEGER NOT NULL, isActive INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_hrd_employees_employeeCode ON hrd_employees(employeeCode)")
                db.execSQL("CREATE TABLE IF NOT EXISTS hrd_attendance (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, employeeId INTEGER NOT NULL, dateKey TEXT NOT NULL, status TEXT NOT NULL, checkIn TEXT NOT NULL, checkOut TEXT NOT NULL, note TEXT NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_hrd_attendance_employeeId_dateKey ON hrd_attendance(employeeId, dateKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_hrd_attendance_dateKey ON hrd_attendance(dateKey)")
                db.execSQL("CREATE TABLE IF NOT EXISTS hrd_kpi (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, employeeId INTEGER NOT NULL, periodKey TEXT NOT NULL, indicator TEXT NOT NULL, targetValue REAL NOT NULL, actualValue REAL NOT NULL, score REAL NOT NULL, note TEXT NOT NULL, createdAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_hrd_kpi_employeeId ON hrd_kpi(employeeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_hrd_kpi_periodKey ON hrd_kpi(periodKey)")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS warehouse_locations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, warehouseId INTEGER NOT NULL, rackCode TEXT NOT NULL, description TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_warehouse_locations_warehouseId ON warehouse_locations(warehouseId)")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS product_rack_assignments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER NOT NULL, locationId INTEGER NOT NULL, quantity INTEGER NOT NULL, updatedAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_product_rack_assignments_productId ON product_rack_assignments(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_rack_assignments_locationId ON product_rack_assignments(locationId)")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE product_rack_assignments RENAME TO product_rack_assignments_old")
                db.execSQL("CREATE TABLE IF NOT EXISTS product_rack_assignments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER NOT NULL, locationId INTEGER NOT NULL, quantity INTEGER NOT NULL, updatedAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_product_rack_assignments_productId_locationId ON product_rack_assignments(productId, locationId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_rack_assignments_locationId ON product_rack_assignments(locationId)")
                db.execSQL("INSERT INTO product_rack_assignments (id, productId, locationId, quantity, updatedAtUtc) SELECT id, productId, locationId, quantity, updatedAtUtc FROM product_rack_assignments_old")
                db.execSQL("DROP TABLE product_rack_assignments_old")
            }
        }


        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS stock_opname_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER NOT NULL, locationId INTEGER, systemQty INTEGER NOT NULL, countedQty INTEGER NOT NULL, difference INTEGER NOT NULL, note TEXT NOT NULL, createdAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_opname_records_productId ON stock_opname_records(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_opname_records_createdAtUtc ON stock_opname_records(createdAtUtc)")
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN barcode TEXT")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_products_barcode ON products(barcode)")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS purchase_order_checklists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, poNumber TEXT NOT NULL, supplierName TEXT NOT NULL, itemSummary TEXT NOT NULL, quantity INTEGER NOT NULL, estimatedTotal INTEGER NOT NULL, orderDateUtc INTEGER NOT NULL, expectedDateUtc INTEGER NOT NULL, supplierConfirmed INTEGER NOT NULL, invoiceReceived INTEGER NOT NULL, goodsReceived INTEGER NOT NULL, quantityChecked INTEGER NOT NULL, qualityChecked INTEGER NOT NULL, stockPosted INTEGER NOT NULL, note TEXT NOT NULL, createdAtUtc INTEGER NOT NULL, updatedAtUtc INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_purchase_order_checklists_poNumber ON purchase_order_checklists(poNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_order_checklists_updatedAtUtc ON purchase_order_checklists(updatedAtUtc)")
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE warehouse_locations ADD COLUMN capacity INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE hrd_attendance ADD COLUMN evidencePhotoUri TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS hrd_face_profiles (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, employeeId INTEGER NOT NULL, photoPath TEXT NOT NULL, enrolledAtUtc INTEGER NOT NULL, isActive INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_hrd_face_profiles_employeeId ON hrd_face_profiles(employeeId)")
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
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
