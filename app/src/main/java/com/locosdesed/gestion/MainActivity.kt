package com.locodesed.gestion

import android.os.Bundle
import android.view.Menu
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.FirebaseApp
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.ui.fragments.*
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.utils.BotOrderProcessor
import com.locodesed.gestion.utils.FirebaseManager
import com.locodesed.gestion.utils.ImageUploader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView
    private lateinit var toolbar: MaterialToolbar
    private lateinit var productViewModel: ProductViewModel
    private var firebaseManager: FirebaseManager? = null

    private var botOrderProcessor: BotOrderProcessor? = null

    companion object {
        private const val TAG = "MainActivity"
        private const val PREFS_NAME = "app_prefs"
        private const val KEY_LAST_SYNC = "last_sync_time"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            setContentView(R.layout.activity_main)
            android.util.Log.d(TAG, "✅ Layout cargado")

            toolbar = findViewById(R.id.toolbar)
            bottomNav = findViewById(R.id.bottom_navigation)

            setSupportActionBar(toolbar)

            productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]
            android.util.Log.d(TAG, "✅ ViewModel creado")

            initializeFirebase()

            if (savedInstanceState == null) {
                loadFragment(InventoryFragment())
                bottomNav.selectedItemId = R.id.navigation_inventory
                android.util.Log.d(TAG, "✅ Fragment inicial cargado")
            }

            setupNavigation()
            setupToolbar()
            startBotOrderProcessor()

            // 🔥 SINCRONIZACIÓN INTELIGENTE
            performSmartSync()

            android.util.Log.d(TAG, "✅ MainActivity inicializada correctamente")

        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ ERROR CRÍTICO: ${e.message}", e)
            e.printStackTrace()
        }
    }

    private fun initializeFirebase() {
        try {
            FirebaseApp.initializeApp(this)
            val database = AppDatabase.getDatabase(this)
            firebaseManager = FirebaseManager(database)
            android.util.Log.d(TAG, "✅ FirebaseManager creado")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Firebase no disponible: ${e.message}")
            firebaseManager = null
        }
    }

    /**
     * 🔥 SINCRONIZACIÓN INTELIGENTE
     * - Solo descarga si han pasado más de 6 horas desde la última sync
     * - O si es la primera vez
     */
    private fun performSmartSync() {
        firebaseManager?.let { manager ->
            lifecycleScope.launch {
                try {
                    val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    val lastSync = prefs.getLong(KEY_LAST_SYNC, 0L)
                    val now = System.currentTimeMillis()
                    val sixHours = 6 * 60 * 60 * 1000L // 6 horas en milisegundos

                    // Verificar si necesitamos sincronizar
                    val needsSync = (now - lastSync) > sixHours || lastSync == 0L

                    if (needsSync) {
                        android.util.Log.d(TAG, "🔄 Necesita sincronización (última: ${(now - lastSync) / 1000 / 60} minutos atrás)")

                        showSyncIndicator()
                        toolbar.subtitle = "Sincronizando con Firebase..."

                        // Descargar datos
                        manager.syncProductsFromFirebase()
                        manager.syncOrdersFromFirebase()

                        // Guardar timestamp
                        prefs.edit().putLong(KEY_LAST_SYNC, now).apply()

                        // Verificar cuántos productos se descargaron
                        val database = AppDatabase.getDatabase(this@MainActivity)
                        val productCount = database.productDao().getAllProductsSnapshot().size

                        android.util.Log.d(TAG, "✅ Sincronización completada: $productCount productos")
                        showSyncMessage("✅ Sincronizado: $productCount productos", false)

                        hideSyncIndicator()
                    } else {
                        android.util.Log.d(TAG, "⏭️ Sincronización omitida (última hace ${(now - lastSync) / 1000 / 60} minutos)")

                        // Solo procesar cola pendiente
                        manager.processSyncQueue()
                    }

                } catch (e: Exception) {
                    android.util.Log.e(TAG, "❌ Error en sincronización: ${e.message}", e)
                    showSyncMessage("⚠️ Error: ${e.message}", true)
                    hideSyncIndicator()
                }
            }
        } ?: run {
            android.util.Log.d(TAG, "📱 Modo local (sin Firebase)")
        }
    }

    private fun setupNavigation() {
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_inventory -> {
                    loadFragment(InventoryFragment())
                    true
                }
                R.id.navigation_combos -> {
                    loadFragment(CombosFragment())
                    true
                }
                R.id.navigation_orders -> {
                    loadFragment(OrdersFragment())
                    true
                }
                R.id.navigation_cash -> {
                    loadFragment(CashFragment())
                    true
                }
                R.id.navigation_more -> {
                    loadFragment(MoreFragment())
                    true
                }
                else -> false
            }
        }
    }

    private fun setupToolbar() {
        toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_sync -> {
                    performManualSync()
                    true
                }
                R.id.action_upload_all -> {
                    uploadAllDataToFirebase()
                    true
                }
                R.id.action_export_csv -> {
                    exportInventoryToCsv()
                    true
                }
                else -> false
            }
        }
    }

    /**
     * 🔥 SUBIR TODOS LOS DATOS A FIREBASE
     */
    private fun uploadAllDataToFirebase() {
        firebaseManager?.let { manager ->
            lifecycleScope.launch {
                try {
                    showSyncIndicator()
                    toolbar.subtitle = "Subiendo datos..."

                    val database = AppDatabase.getDatabase(this@MainActivity)
                    val allProducts = database.productDao().getAllProductsSnapshot()

                    if (allProducts.isEmpty()) {
                        showSyncMessage("⚠️ No hay productos", true)
                        hideSyncIndicator()
                        return@launch
                    }

                    var uploaded = 0
                    var imagesUploaded = 0

                    for ((index, product) in allProducts.withIndex()) {
                        try {
                            withContext(Dispatchers.Main) {
                                toolbar.subtitle = "Subiendo ${index + 1}/${allProducts.size}"
                            }

                            var finalImageUri = product.imageUri

                            // Subir imagen si es local
                            if (product.imageUri.isNotEmpty() && ImageUploader.isLocalUri(product.imageUri)) {
                                val publicUrl = ImageUploader.uploadIfNeeded(
                                    this@MainActivity,
                                    product.imageUri
                                )
                                if (publicUrl != null && publicUrl.startsWith("https://")) {
                                    finalImageUri = publicUrl
                                    imagesUploaded++

                                    // Actualizar en Room
                                    val updatedProduct = product.copy(imageUri = publicUrl)
                                    database.productDao().update(updatedProduct)
                                }
                            }

                            // Subir a Firebase
                            val productToUpload = product.copy(imageUri = finalImageUri)
                            manager.saveProduct(productToUpload)
                            uploaded++

                        } catch (e: Exception) {
                            android.util.Log.e(TAG, "❌ Error con ${product.name}: ${e.message}")
                        }
                    }

                    val message = "✅ Subidos: $uploaded productos, $imagesUploaded imágenes"
                    showSyncMessage(message, false)
                    hideSyncIndicator()

                } catch (e: Exception) {
                    showSyncMessage("❌ Error: ${e.message}", true)
                    hideSyncIndicator()
                }
            }
        } ?: run {
            showSyncMessage("⚠️ Firebase no disponible", true)
        }
    }

    private fun startBotOrderProcessor() {
        try {
            botOrderProcessor = BotOrderProcessor(this)
            botOrderProcessor?.startListening()
            android.util.Log.d(TAG, "🤖 Procesador de pedidos del bot iniciado")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Error iniciando procesador del bot: ${e.message}")
        }
    }

    /**
     * 📊 EXPORTAR A CSV
     */
    private fun exportInventoryToCsv() {
        lifecycleScope.launch {
            try {
                showSyncIndicator()

                val database = AppDatabase.getDatabase(this@MainActivity)
                val products = database.productDao().getAllProductsSnapshot()

                if (products.isEmpty()) {
                    showSyncMessage("⚠️ No hay productos", true)
                    hideSyncIndicator()
                    return@launch
                }

                val shareIntent = com.locodesed.gestion.utils.CsvExporter.exportProductsToCsv(
                    this@MainActivity,
                    products
                )

                hideSyncIndicator()

                if (shareIntent != null) {
                    startActivity(shareIntent)
                } else {
                    showSyncMessage("❌ Error generando CSV", true)
                }

            } catch (e: Exception) {
                showSyncMessage("❌ Error: ${e.message}", true)
                hideSyncIndicator()
            }
        }
    }

    /**
     * 🔄 SINCRONIZACIÓN MANUAL (FORZADA)
     */
    private fun performManualSync() {
        firebaseManager?.let { manager ->
            lifecycleScope.launch {
                try {
                    showSyncIndicator()
                    toolbar.subtitle = "Sincronizando..."

                    // Forzar descarga desde Firebase
                    manager.syncProductsFromFirebase()
                    manager.syncOrdersFromFirebase()
                    manager.syncCombosFromFirebase()
                    manager.processSyncQueue()

                    // Actualizar timestamp
                    val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()

                    showSyncMessage("✅ Sincronización completada", false)
                    hideSyncIndicator()
                } catch (e: Exception) {
                    showSyncMessage("⚠️ Error: ${e.message}", true)
                    hideSyncIndicator()
                }
            }
        } ?: run {
            showSyncMessage("⚠️ Firebase no disponible", true)
        }
    }

    override fun onResume() {
        super.onResume()

        // Solo procesar cola pendiente (no descargar)
        firebaseManager?.let { manager ->
            lifecycleScope.launch {
                try {
                    manager.processSyncQueue()
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "⚠️ Error procesando cola: ${e.message}")
                }
                if (botOrderProcessor == null) {
                    startBotOrderProcessor()
                }
            }
        }
    }
    override fun onDestroy() {
        super.onDestroy()
        botOrderProcessor?.stopListening()
    }
    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                R.anim.fade_in,
                R.anim.fade_out,
                R.anim.fade_in,
                R.anim.fade_out
            )
            .replace(R.id.nav_host_fragment, fragment)
            .commit()
    }

    private fun showSyncIndicator() {
        findViewById<View>(R.id.syncIndicator)?.visibility = View.VISIBLE
    }

    private fun hideSyncIndicator() {
        findViewById<View>(R.id.syncIndicator)?.visibility = View.GONE
        toolbar.subtitle = null
    }

    private fun showSyncMessage(message: String, isError: Boolean = false) {
        val rootView = findViewById<View>(android.R.id.content)
        Snackbar.make(
            rootView,
            message,
            Snackbar.LENGTH_SHORT
        ).apply {
            if (isError) {
                setBackgroundTint(ContextCompat.getColor(this@MainActivity, R.color.profit_negative))
            } else {
                setBackgroundTint(ContextCompat.getColor(this@MainActivity, R.color.profit_positive))
            }
            show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }
}