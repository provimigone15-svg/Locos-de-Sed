package com.locodesed.gestion

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Bundle
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.view.animation.AnticipateOvershootInterpolator
import android.view.HapticFeedbackConstants
import android.graphics.drawable.GradientDrawable
import androidx.appcompat.app.AppCompatActivity
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.firebase.FirebaseApp
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.ui.fragments.*
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.utils.BotOrderProcessor
import com.locodesed.gestion.utils.FirebaseManager
import com.locodesed.gestion.utils.ImageUploader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView
    private lateinit var toolbar: MaterialToolbar
    private lateinit var productViewModel: ProductViewModel
    private var firebaseManager: FirebaseManager? = null
    private var botOrderProcessor: BotOrderProcessor? = null

    // Badge para órdenes pendientes
    private var ordersBadge: com.google.android.material.badge.BadgeDrawable? = null

    // Animador del indicador flotante
    private var indicatorAnimator: ValueAnimator? = null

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

            setupViews()
            setupEdgeToEdge()
            setupViewModel()
            initializeFirebase()

            if (savedInstanceState == null) {
                loadFragment(HomeFragment())
                bottomNav.selectedItemId = R.id.navigation_home
                highlightSelectedItem(R.id.navigation_home)
                android.util.Log.d(TAG, "✅ Fragment inicial cargado")
            }

            setupNavigation()
            setupToolbar()
            setupBadges()
            startBotOrderProcessor()
            performSmartSync()

            android.util.Log.d(TAG, "✅ MainActivity inicializada correctamente")

        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ ERROR CRÍTICO: ${e.message}", e)
            e.printStackTrace()
        }
    }

    private fun setupViews() {
        toolbar = findViewById(R.id.toolbar)
        bottomNav = findViewById(R.id.bottom_navigation)
        setSupportActionBar(toolbar)

        // Configurar elevación dinámica del toolbar
        toolbar.post {
            animateToolbarElevation()
        }
    }

    private fun setupEdgeToEdge() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.nav_host_fragment)) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                top = insets.top,
                bottom = insets.bottom
            )
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun animateToolbarElevation() {
        val cardView = findViewById<MaterialCardView>(R.id.toolbar_card)
        cardView?.let {
            ObjectAnimator.ofFloat(it, "cardElevation", 0f, 12f).apply {
                duration = 500
                interpolator = OvershootInterpolator()
                start()
            }
        }
    }

    private fun setupViewModel() {
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]
        android.util.Log.d(TAG, "✅ ViewModel creado")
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
     */
    private fun performSmartSync() {
        firebaseManager?.let { manager ->
            lifecycleScope.launch {
                try {
                    val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    val lastSync = prefs.getLong(KEY_LAST_SYNC, 0L)
                    val now = System.currentTimeMillis()
                    val sixHours = 6 * 60 * 60 * 1000L

                    val needsSync = (now - lastSync) > sixHours || lastSync == 0L

                    if (needsSync) {
                        android.util.Log.d(TAG, "🔄 Necesita sincronización")
                        showSyncIndicator()
                        toolbar.subtitle = "Sincronizando con Firebase..."

                        manager.syncProductsFromFirebase()
                        manager.syncCombosFromFirebase()
                        manager.syncOrdersFromFirebase()

                        prefs.edit().putLong(KEY_LAST_SYNC, now).apply()

                        val database = AppDatabase.getDatabase(this@MainActivity)
                        val productCount = database.productDao().getAllProductsSnapshot().size

                        android.util.Log.d(TAG, "✅ Sincronización completada: $productCount productos")
                        showSyncMessage("✅ Sincronizado: $productCount productos", false)

                        // Animar badge de órdenes si hay pedidos nuevos
                        checkForNewOrders()

                        hideSyncIndicator()
                    } else {
                        android.util.Log.d(TAG, "⏭️ Sincronización omitida")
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

    private fun setupBadges() {
        // Badge para órdenes - inicialmente oculto
        ordersBadge = bottomNav.getOrCreateBadge(R.id.navigation_orders)
        ordersBadge?.apply {
            isVisible = false
            backgroundColor = ContextCompat.getColor(this@MainActivity, R.color.error)
            badgeTextColor = ContextCompat.getColor(this@MainActivity, R.color.on_error)
            maxCharacterCount = 3
        }
    }

    private fun checkForNewOrders() {
        lifecycleScope.launch {
            try {
                val database = AppDatabase.getDatabase(this@MainActivity)
                val pendingOrders = database.orderDao().getPendingOrdersCount()

                withContext(Dispatchers.Main) {
                    updateOrdersBadge(pendingOrders)
                }
            } catch (e: Exception) {
                android.util.Log.w(TAG, "⚠️ Error verificando órdenes: ${e.message}")
            }
        }
    }

    fun updateOrdersBadge(count: Int) {
        ordersBadge?.apply {
            if (count > 0) {
                isVisible = true
                number = count

                // Animar aparición del badge
                val scaleX = ObjectAnimator.ofFloat(this, "scaleX", 0f, 1.2f, 1f)
                val scaleY = ObjectAnimator.ofFloat(this, "scaleY", 0f, 1.2f, 1f)

                AnimatorSet().apply {
                    playTogether(scaleX, scaleY)
                    duration = 400
                    interpolator = OvershootInterpolator(2f)
                    start()
                }
            } else {
                isVisible = false
            }
        }
    }

    private fun setupNavigation() {
        bottomNav.setOnItemSelectedListener { item ->
            // Haptic feedback moderno
            bottomNav.performHapticFeedback(HapticFeedbackConstants.CONFIRM)

            // Animar selección
            animateNavItemSelection(item.itemId)
            highlightSelectedItem(item.itemId)

            // Transición suave entre fragments
            val fragment = when (item.itemId) {
                R.id.navigation_home      -> HomeFragment()
                R.id.navigation_inventory -> InventoryFragment()
                R.id.navigation_combos    -> CombosFragment()
                R.id.navigation_orders    -> OrdersFragment()
                R.id.navigation_more      -> MoreFragment()
                else -> null
            }

            fragment?.let {
                loadFragmentWithAnimation(it, item.itemId)
                true
            } ?: false
        }

        // Animación de re-selección (double tap)
        bottomNav.setOnItemReselectedListener { item ->
            // Efecto de "refresh" o scroll to top
            pulseAnimation(item.itemId)
        }
    }

    /**
     * Animación avanzada de selección con escala y rotación sutil
     */
    private fun animateNavItemSelection(itemId: Int) {
        val order = listOf(
            R.id.navigation_home,
            R.id.navigation_inventory,
            R.id.navigation_combos,
            R.id.navigation_orders,
            R.id.navigation_more
        )
        val index = order.indexOf(itemId)
        if (index < 0) return

        val menuView = bottomNav.getChildAt(0) as? ViewGroup ?: return
        val itemView = menuView.getChildAt(index) as? ViewGroup ?: return
        val iconView = itemView.getChildAt(0) ?: return

        // Animación de escala con rebote
        val scaleX = ObjectAnimator.ofFloat(iconView, "scaleX", 1f, 1.4f, 1f)
        val scaleY = ObjectAnimator.ofFloat(iconView, "scaleY", 1f, 1.4f, 1f)
        val rotation = ObjectAnimator.ofFloat(iconView, "rotation", 0f, -10f, 10f, 0f)

        AnimatorSet().apply {
            playTogether(scaleX, scaleY, rotation)
            duration = 400
            interpolator = AnticipateOvershootInterpolator(2f)
            start()
        }

        // Efecto de onda en el ítem
        createRippleEffect(itemView)
    }

    /**
     * Efecto de onda personalizado
     */
    private fun createRippleEffect(view: View) {
        val ripple = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(this@MainActivity, R.color.primary_container))
            }
            alpha = 0.3f
        }

        (view as ViewGroup).addView(ripple, 0)

        val size = view.width.coerceAtMost(view.height)

        ripple.layoutParams = ripple.layoutParams.apply {
            width = size
            height = size
        }

        ripple.x = (view.width - size) / 2f
        ripple.y = (view.height - size) / 2f

        val scale = ObjectAnimator.ofFloat(ripple, "scaleX", 0f, 2f)
        val scaleY = ObjectAnimator.ofFloat(ripple, "scaleY", 0f, 2f)
        val alpha = ObjectAnimator.ofFloat(ripple, "alpha", 0.3f, 0f)

        AnimatorSet().apply {
            playTogether(scale, scaleY, alpha)
            duration = 400
            doOnEnd {
                (view as ViewGroup).removeView(ripple)
            }
            start()
        }
    }

    /**
     * Destaca el ítem seleccionado con indicador flotante
     */
    private fun highlightSelectedItem(itemId: Int) {
        // Actualizar colores de iconos - Material3 lo hace automáticamente
        // pero podemos agregar efectos adicionales aquí
    }

    /**
     * Animación de pulso para re-selección
     */
    private fun pulseAnimation(itemId: Int) {
        val order = listOf(
            R.id.navigation_home,
            R.id.navigation_inventory,
            R.id.navigation_combos,
            R.id.navigation_orders,
            R.id.navigation_more
        )
        val index = order.indexOf(itemId)
        if (index < 0) return

        val menuView = bottomNav.getChildAt(0) as? ViewGroup ?: return
        val itemView = menuView.getChildAt(index) as? ViewGroup ?: return

        val pulse = ObjectAnimator.ofFloat(itemView, "alpha", 1f, 0.6f, 1f)
        pulse.apply {
            duration = 200
            repeatCount = 1
            start()
        }
    }

    /**
     * Carga de fragment con animación direccional
     */
    private fun loadFragmentWithAnimation(fragment: Fragment, itemId: Int) {
        val currentFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment)

        // Determinar dirección de la animación basada en el orden de los tabs
        val order = listOf(
            R.id.navigation_home,
            R.id.navigation_inventory,
            R.id.navigation_combos,
            R.id.navigation_orders,
            R.id.navigation_more
        )

        val currentIndex = currentFragment?.let {
            order.indexOf(bottomNav.selectedItemId)
        } ?: -1
        val newIndex = order.indexOf(itemId)

        val (enterAnim, exitAnim) = if (newIndex > currentIndex) {
            // Moviéndose a la derecha
            Pair(R.anim.slide_in_right, R.anim.slide_out_left)
        } else {
            // Moviéndose a la izquierda
            Pair(R.anim.slide_in_left, R.anim.slide_out_right)
        }

        supportFragmentManager.beginTransaction()
            .setCustomAnimations(enterAnim, exitAnim, enterAnim, exitAnim)
            .replace(R.id.nav_host_fragment, fragment)
            .commit()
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

                            if (product.imageUri.isNotEmpty() && ImageUploader.isLocalUri(product.imageUri)) {
                                val publicUrl = ImageUploader.uploadIfNeeded(
                                    this@MainActivity,
                                    product.imageUri
                                )
                                if (publicUrl != null && publicUrl.startsWith("https://")) {
                                    finalImageUri = publicUrl
                                    imagesUploaded++

                                    val updatedProduct = product.copy(imageUri = publicUrl)
                                    database.productDao().update(updatedProduct)
                                }
                            }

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

    private fun performManualSync() {
        firebaseManager?.let { manager ->
            lifecycleScope.launch {
                try {
                    showSyncIndicator()
                    toolbar.subtitle = "Sincronizando..."

                    manager.syncProductsFromFirebase()
                    manager.syncOrdersFromFirebase()
                    manager.syncCombosFromFirebase()
                    manager.processSyncQueue()

                    val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()

                    showSyncMessage("✅ Sincronización completada", false)
                    hideSyncIndicator()

                    checkForNewOrders()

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
        firebaseManager?.let { manager ->
            lifecycleScope.launch {
                try {
                    manager.processSyncQueue()
                    checkForNewOrders()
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
        indicatorAnimator?.cancel()
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.fade_in, R.anim.fade_out)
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
        Snackbar.make(rootView, message, Snackbar.LENGTH_SHORT).apply {
            if (isError) {
                setBackgroundTint(ContextCompat.getColor(this@MainActivity, R.color.profit_negative))
            } else {
                setBackgroundTint(ContextCompat.getColor(this@MainActivity, R.color.profit_positive))
            }
            // Animación de entrada del Snackbar
            animationMode = Snackbar.ANIMATION_MODE_SLIDE
            show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }
}