package com.locodesed.gestion.data.database

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.locodesed.gestion.data.dao.*
import com.locodesed.gestion.data.model.*

@Database(
    entities = [
        Product::class,
        Combo::class,
        ComboProduct::class,
        Order::class,
        OrderItem::class,
        Supplier::class,
        Purchase::class,
        PurchaseItem::class,
        Waste::class,
        CashRegister::class,
        CashTransaction::class,
        DeliveryZone::class,
    ],
    version = 9,  // ← ACTUALIZADO
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun productDao(): ProductDao
    abstract fun comboDao(): ComboDao
    abstract fun orderDao(): OrderDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun wasteDao(): WasteDao
    abstract fun cashRegisterDao(): CashRegisterDao
    abstract fun deliveryZoneDao(): DeliveryZoneDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // MIGRACIONES 1-7 (iguales que tenías)
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // ... tu código existente ...
                database.execSQL("ALTER TABLE products ADD COLUMN minStock INTEGER NOT NULL DEFAULT 5")
                database.execSQL("ALTER TABLE products ADD COLUMN criticalStock INTEGER NOT NULL DEFAULT 2")
                database.execSQL("ALTER TABLE products ADD COLUMN category TEXT NOT NULL DEFAULT 'General'")
                // ... resto de la migración 1-2 ...
                Log.d("Migration", "1→2 completada")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("DROP TABLE IF EXISTS delivery_zones")
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS delivery_zones (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        isComplex INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                """)
                Log.d("Migration", "2→3 completada")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE combos ADD COLUMN imageUri TEXT NOT NULL DEFAULT ''")
                Log.d("Migration", "3→4 completada")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN firebaseId TEXT NOT NULL DEFAULT ''")
                Log.d("Migration", "4→5 completada")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS products_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        firebaseId TEXT NOT NULL DEFAULT '',
                        name TEXT NOT NULL,
                        imageUri TEXT NOT NULL DEFAULT '',
                        stock INTEGER NOT NULL DEFAULT 0,
                        barcode TEXT NOT NULL DEFAULT '',
                        costPrice REAL NOT NULL DEFAULT 0.0,
                        salePrice REAL NOT NULL DEFAULT 0.0,
                        minStock INTEGER NOT NULL DEFAULT 5,
                        criticalStock INTEGER NOT NULL DEFAULT 2,
                        category TEXT NOT NULL DEFAULT 'General'
                    )
                """)
                db.execSQL("""
                    INSERT INTO products_new (id, firebaseId, name, imageUri, stock, barcode, costPrice, salePrice, minStock, criticalStock, category)
                    SELECT id, CASE WHEN firebaseId = '' THEN CAST(id AS TEXT) ELSE firebaseId END,
                    name, imageUri, stock, barcode, costPrice, salePrice, minStock, criticalStock, category
                    FROM products
                    WHERE id IN (SELECT MIN(id) FROM products GROUP BY CASE WHEN firebaseId = '' THEN CAST(id AS TEXT) ELSE firebaseId END)
                """)
                db.execSQL("DROP TABLE products")
                db.execSQL("ALTER TABLE products_new RENAME TO products")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_products_firebaseId ON products(firebaseId)")
                Log.d("Migration", "5→6 completada")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN firebaseId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE orders ADD COLUMN source TEXT NOT NULL DEFAULT 'app'")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_orders_firebaseId ON orders(firebaseId)")
                Log.d("Migration", "6→7 completada")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS provider_prices (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        providerId TEXT NOT NULL,
                        providerName TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL DEFAULT '',
                        sourceType TEXT NOT NULL DEFAULT 'MANUAL',
                        currentPrice REAL NOT NULL,
                        regularPrice REAL,
                        hasDiscount INTEGER NOT NULL DEFAULT 0,
                        discountPercent REAL NOT NULL DEFAULT 0.0,
                        lastUpdated INTEGER NOT NULL,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        firebaseId TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(productId) REFERENCES products(id) ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS index_provider_prices_productId ON provider_prices(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_provider_prices_providerId ON provider_prices(providerId)")
                Log.d("Migration", "7→8 completada — tabla provider_prices creada")
            }
        }

        // NUEVA MIGRACIÓN 8→9 (para resolver el hash conflict)
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Verificar que provider_prices existe, si no, crearla
                val cursor = db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='provider_prices'")
                val exists = cursor.moveToFirst()
                cursor.close()

                if (!exists) {
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS provider_prices (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            productId INTEGER NOT NULL,
                            providerId TEXT NOT NULL,
                            providerName TEXT NOT NULL,
                            sourceUrl TEXT NOT NULL DEFAULT '',
                            sourceType TEXT NOT NULL DEFAULT 'MANUAL',
                            currentPrice REAL NOT NULL,
                            regularPrice REAL,
                            hasDiscount INTEGER NOT NULL DEFAULT 0,
                            discountPercent REAL NOT NULL DEFAULT 0.0,
                            lastUpdated INTEGER NOT NULL,
                            isActive INTEGER NOT NULL DEFAULT 1,
                            firebaseId TEXT NOT NULL DEFAULT '',
                            FOREIGN KEY(productId) REFERENCES products(id) ON DELETE CASCADE
                        )
                    """)
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_provider_prices_productId ON provider_prices(productId)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_provider_prices_providerId ON provider_prices(providerId)")
                }

                Log.d("Migration", "8→9 completada — verificación de schema")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "locos_de_sed_database"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9  // ← AGREGADA
                    )
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}