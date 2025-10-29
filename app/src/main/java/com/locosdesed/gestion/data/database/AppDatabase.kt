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
    version = 3,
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

        // Migración de versión 1 a 2
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Agregar nuevas columnas a products
                database.execSQL("ALTER TABLE products ADD COLUMN minStock INTEGER NOT NULL DEFAULT 5")
                database.execSQL("ALTER TABLE products ADD COLUMN criticalStock INTEGER NOT NULL DEFAULT 2")
                database.execSQL("ALTER TABLE products ADD COLUMN category TEXT NOT NULL DEFAULT 'General'")

                // Agregar nuevas columnas a orders
                database.execSQL("ALTER TABLE orders ADD COLUMN totalAmount REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN deliveryCost REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN status TEXT NOT NULL DEFAULT 'PENDIENTE'")
                database.execSQL("ALTER TABLE orders ADD COLUMN customerName TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE orders ADD COLUMN customerAddress TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE orders ADD COLUMN customerPhone TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE orders ADD COLUMN latitude REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN longitude REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE orders ADD COLUMN deliveryZone TEXT NOT NULL DEFAULT ''")

                // Crear nuevas tablas
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS suppliers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        phone TEXT NOT NULL DEFAULT '',
                        email TEXT NOT NULL DEFAULT '',
                        address TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT ''
                    )
                """
                )

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS purchases (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        supplierId INTEGER,
                        date INTEGER NOT NULL,
                        totalAmount REAL NOT NULL DEFAULT 0.0,
                        notes TEXT NOT NULL DEFAULT '',
                        invoiceNumber TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(supplierId) REFERENCES suppliers(id) ON DELETE SET NULL
                    )
                """
                )

                database.execSQL(
                    """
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
                """
                )

                database.execSQL(
                    """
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
                """
                )

                database.execSQL(
                    """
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
                """
                )

                database.execSQL(
                    """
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
                """
                )

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS delivery_zones (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        baseCost REAL NOT NULL,
                        maxDistance REAL NOT NULL,
                        isActive INTEGER NOT NULL DEFAULT 1
                    )
                """
                )

                // Crear índices
                database.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_supplierId ON purchases(supplierId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_items_purchaseId ON purchase_items(purchaseId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_items_productId ON purchase_items(productId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_wastes_productId ON wastes(productId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_cash_transactions_registerId ON cash_transactions(registerId)")
            }
        }

        // Migración de versión 2 a 3 (para el mapa)
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Eliminar tabla antigua de delivery_zones si existe
                database.execSQL("DROP TABLE IF EXISTS delivery_zones")

                // Crear nueva tabla de delivery_zones para el sistema de mapa
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS delivery_zones (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        isComplex INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                """
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "locos_de_sed_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}