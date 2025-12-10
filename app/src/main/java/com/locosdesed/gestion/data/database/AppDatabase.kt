package com.locodesed.gestion.data.database

import android.content.Context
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
        DeliveryZone::class
    ],
    version = 7, // 🔥 INCREMENTAR VERSIÓN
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

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE products ADD COLUMN minStock INTEGER NOT NULL DEFAULT 5")
                database.execSQL("ALTER TABLE products ADD COLUMN criticalStock INTEGER NOT NULL DEFAULT 2")
                database.execSQL("ALTER TABLE products ADD COLUMN category TEXT NOT NULL DEFAULT 'General'")
                database.execSQL("ALTER TABLE orders ADD COLUMN totalAmount REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN deliveryCost REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN status TEXT NOT NULL DEFAULT 'PENDIENTE'")
                database.execSQL("ALTER TABLE orders ADD COLUMN customerName TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE orders ADD COLUMN customerAddress TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE orders ADD COLUMN customerPhone TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE orders ADD COLUMN latitude REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN longitude REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN deliveryZone TEXT NOT NULL DEFAULT ''")
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS suppliers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        phone TEXT NOT NULL DEFAULT '',
                        email TEXT NOT NULL DEFAULT '',
                        address TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT ''
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS purchases (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        supplierId INTEGER,
                        date INTEGER NOT NULL,
                        totalAmount REAL NOT NULL DEFAULT 0.0,
                        notes TEXT NOT NULL DEFAULT '',
                        invoiceNumber TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(supplierId) REFERENCES suppliers(id) ON DELETE SET NULL
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS purchase_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        purchaseId INTEGER NOT NULL,
                        productId INTEGER NOT NULL,
                        quantity INTEGER NOT NULL,
                        unitCost REAL NOT NULL,
                        productName TEXT NOT NULL,
                        FOREIGN KEY(purchaseId) REFERENCES purchases(id) ON DELETE CASCADE,
                        FOREIGN KEY(productId) REFERENCES products(id) ON DELETE CASCADE
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS wastes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        quantity INTEGER NOT NULL,
                        reason TEXT NOT NULL,
                        date INTEGER NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        costLoss REAL NOT NULL DEFAULT 0.0,
                        FOREIGN KEY(productId) REFERENCES products(id) ON DELETE CASCADE
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS cash_register (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        date INTEGER NOT NULL,
                        openingBalance REAL NOT NULL DEFAULT 0.0,
                        closingBalance REAL NOT NULL DEFAULT 0.0,
                        totalCash REAL NOT NULL DEFAULT 0.0,
                        totalCard REAL NOT NULL DEFAULT 0.0,
                        totalTransfer REAL NOT NULL DEFAULT 0.0,
                        totalExpenses REAL NOT NULL DEFAULT 0.0,
                        notes TEXT NOT NULL DEFAULT '',
                        isClosed INTEGER NOT NULL DEFAULT 0
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS cash_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        registerId INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        amount REAL NOT NULL,
                        description TEXT NOT NULL,
                        date INTEGER NOT NULL,
                        orderId INTEGER,
                        FOREIGN KEY(registerId) REFERENCES cash_register(id) ON DELETE CASCADE
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS delivery_zones (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        baseCost REAL NOT NULL,
                        maxDistance REAL NOT NULL,
                        isActive INTEGER NOT NULL DEFAULT 1
                    )
                """)
                database.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_supplierId ON purchases(supplierId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_items_purchaseId ON purchase_items(purchaseId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_items_productId ON purchase_items(productId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_wastes_productId ON wastes(productId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_cash_transactions_registerId ON cash_transactions(registerId)")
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
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE combos ADD COLUMN imageUri TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN firebaseId TEXT NOT NULL DEFAULT ''")
            }
        }

        // 🔥 NUEVA MIGRACIÓN: Hacer firebaseId UNIQUE
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Crear tabla temporal con la nueva estructura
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

                // 2. Copiar datos únicos (sin duplicados) a la nueva tabla
                // Asignar firebaseId = id para productos sin firebaseId
                db.execSQL("""
                    INSERT INTO products_new (id, firebaseId, name, imageUri, stock, barcode, costPrice, salePrice, minStock, criticalStock, category)
                    SELECT 
                        id,
                        CASE 
                            WHEN firebaseId = '' THEN CAST(id AS TEXT)
                            ELSE firebaseId
                        END,
                        name,
                        imageUri,
                        stock,
                        barcode,
                        costPrice,
                        salePrice,
                        minStock,
                        criticalStock,
                        category
                    FROM products
                    WHERE id IN (
                        SELECT MIN(id) 
                        FROM products 
                        GROUP BY CASE 
                            WHEN firebaseId = '' THEN CAST(id AS TEXT)
                            ELSE firebaseId
                        END
                    )
                """)

                // 3. Eliminar tabla antigua
                db.execSQL("DROP TABLE products")

                // 4. Renombrar la nueva tabla
                db.execSQL("ALTER TABLE products_new RENAME TO products")

                // 5. Crear índice UNIQUE en firebaseId
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_products_firebaseId ON products(firebaseId)")

                android.util.Log.d("Migration", "✅ Migración 5→6 completada. firebaseId ahora es UNIQUE")
            }
        }
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Agregar campos a orders
                db.execSQL("ALTER TABLE orders ADD COLUMN firebaseId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE orders ADD COLUMN source TEXT NOT NULL DEFAULT 'app'")

                // Crear índice único en firebaseId
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_orders_firebaseId ON orders(firebaseId)")

                android.util.Log.d("Migration", "✅ Migración 6→7 completada")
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
                        MIGRATION_6_7// 🔥 AGREGAR NUEVA MIGRACIÓN
                    )
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}