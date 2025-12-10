package com.locodesed.gestion.ui.fragments

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.ui.activities.AddEditProductActivity
import com.locodesed.gestion.ui.activities.BarcodeScannerActivity
import com.locodesed.gestion.ui.adapters.ProductAdapter
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import com.locodesed.gestion.utils.AnimationUtils.animateBounce
import com.locodesed.gestion.utils.AnimationUtils.animatePress
import com.locodesed.gestion.utils.FirebaseManager
import com.locodesed.gestion.utils.ViewType
import com.locodesed.gestion.utils.ViewTypeManager
import kotlinx.coroutines.launch

class InventoryFragment : Fragment() {

    private lateinit var productViewModel: ProductViewModel
    private var firebaseManager: FirebaseManager? = null
    private lateinit var adapter: ProductAdapter
    private lateinit var searchEditText: TextInputEditText
    private lateinit var recyclerView: RecyclerView
    private lateinit var buttonToggleView: MaterialButton

    // 🔥 ELEMENTOS DE SINCRONIZACIÓN (opcionales)
    private var syncBadge: MaterialCardView? = null
    private var textPendingSync: TextView? = null

    private var currentViewType = ViewType.CARD

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openBarcodeScanner()
        } else {
            Toast.makeText(
                requireContext(),
                getString(R.string.camera_permission_required),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private val barcodeScannerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val barcode = result.data?.getStringExtra("barcode")
            if (!barcode.isNullOrEmpty()) {
                handleScannedBarcode(barcode)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_inventory, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        try {
            android.util.Log.d("InventoryFragment", "🚀 Iniciando fragment...")

            // Cargar vista guardada
            currentViewType = ViewTypeManager.getInventoryViewType(requireContext())

            productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]
            android.util.Log.d("InventoryFragment", "✅ ViewModel creado")

            // 🔥 INICIALIZAR FIREBASE MANAGER (opcional)
            initializeFirebase()

            setupRecyclerView(view)
            setupToggleButton(view)
            setupSearch(view)
            setupFilters(view)
            setupFabs(view)
            setupSyncBadge(view)

            // Observar productos por defecto
            observeProducts(productViewModel.allProducts)

            // 🔥 OBSERVAR ESTADO DE SINCRONIZACIÓN
            observeSyncStatus()

            // 🔄 SINCRONIZAR AL INICIAR (si Firebase está disponible)
            performInitialSync()

            android.util.Log.d("InventoryFragment", "✅ Fragment inicializado")

        } catch (e: Exception) {
            android.util.Log.e("InventoryFragment", "❌ ERROR: ${e.message}", e)
            e.printStackTrace()
        }
    }

    /**
     * 🔥 Inicializar Firebase de forma SEGURA
     */
    private fun initializeFirebase() {
        try {
            val database = AppDatabase.getDatabase(requireContext())
            firebaseManager = FirebaseManager(database)
            android.util.Log.d("InventoryFragment", "✅ FirebaseManager inicializado")
        } catch (e: Exception) {
            android.util.Log.w("InventoryFragment", "⚠️ Firebase no disponible: ${e.message}")
            firebaseManager = null
        }
    }

    private fun setupRecyclerView(view: View) {
        recyclerView = view.findViewById(R.id.recyclerViewProducts)

        adapter = ProductAdapter(
            viewType = currentViewType,
            onAddStock = { product ->
                productViewModel.addStock(product.id, 1)
                Toast.makeText(requireContext(), "Stock agregado", Toast.LENGTH_SHORT).show()

                // 🔥 La sincronización se hace automáticamente en ProductViewModel
            },
            onSubtractStock = { product ->
                if (product.stock > 0) {
                    productViewModel.subtractStock(product.id, 1)
                    Toast.makeText(requireContext(), "Stock restado", Toast.LENGTH_SHORT).show()

                    // 🔥 La sincronización se hace automáticamente en ProductViewModel
                }
            },
            onEdit = { product ->
                val intent = Intent(requireContext(), AddEditProductActivity::class.java)
                intent.putExtra("PRODUCT_ID", product.id)
                startActivity(intent)
            },
            onDelete = { product ->
                productViewModel.delete(product)
                Toast.makeText(requireContext(), "Producto eliminado", Toast.LENGTH_SHORT).show()
            }
        )

        recyclerView.adapter = adapter
        updateLayoutManager()
    }

    private fun updateLayoutManager() {
        recyclerView.layoutManager = when (currentViewType) {
            ViewType.GRID -> GridLayoutManager(requireContext(), 2)
            ViewType.CARD -> LinearLayoutManager(requireContext())
        }
    }

    private fun setupToggleButton(view: View) {
        buttonToggleView = view.findViewById(R.id.buttonToggleView)
        updateToggleIcon()

        buttonToggleView.setOnClickListener {
            it.animatePress()

            // Cambiar tipo de vista
            currentViewType = if (currentViewType == ViewType.CARD) ViewType.GRID else ViewType.CARD

            // Guardar preferencia
            ViewTypeManager.saveInventoryViewType(requireContext(), currentViewType)

            // Actualizar UI
            updateToggleIcon()
            adapter.setViewType(currentViewType)
            updateLayoutManager()
        }
    }

    private fun updateToggleIcon() {
        buttonToggleView.setIconResource(
            when (currentViewType) {
                ViewType.CARD -> android.R.drawable.ic_dialog_dialer
                ViewType.GRID -> android.R.drawable.ic_menu_view
            }
        )
    }

    private fun setupSearch(view: View) {
        searchEditText = view.findViewById(R.id.searchEditText)

        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s.toString().trim()
                if (query.isEmpty()) {
                    observeProducts(productViewModel.allProducts)
                } else {
                    observeProducts(productViewModel.searchProducts(query))
                }
            }
        })
    }

    private fun setupFilters(view: View) {
        view.findViewById<Chip>(R.id.chipAll).setOnClickListener {
            it.animatePress()
            searchEditText.text?.clear()
            observeProducts(productViewModel.allProducts)
        }

        view.findViewById<Chip>(R.id.chipLowStock).setOnClickListener {
            it.animatePress()
            searchEditText.text?.clear()
            observeProducts(productViewModel.lowStockProducts)
        }

        view.findViewById<Chip>(R.id.chipCriticalStock).setOnClickListener {
            it.animatePress()
            searchEditText.text?.clear()
            observeProducts(productViewModel.criticalStockProducts)
        }
    }

    private fun setupFabs(view: View) {
        view.findViewById<FloatingActionButton>(R.id.fabAddProduct).setOnClickListener {
            it.animateBounce()
            startActivity(Intent(requireContext(), AddEditProductActivity::class.java))
        }

        view.findViewById<FloatingActionButton>(R.id.fabScanBarcode).setOnClickListener {
            it.animateBounce()
            checkCameraPermissionAndScan()
        }
    }

    // 🔥 CONFIGURAR BADGE DE SINCRONIZACIÓN (opcional - si existe en el layout)
    private fun setupSyncBadge(view: View) {
        try {
            syncBadge = view.findViewById(R.id.syncBadge)
            textPendingSync = view.findViewById(R.id.textPendingSync)

            // Click en el badge para sincronizar manualmente
            syncBadge?.setOnClickListener {
                it.animatePress()
                performManualSync()
            }
        } catch (e: Exception) {
            // El badge no existe en el layout - no pasa nada
            android.util.Log.d("InventoryFragment", "Badge de sync no disponible en el layout")
        }
    }

    // 🔥 OBSERVAR ESTADO DE SINCRONIZACIÓN
    private fun observeSyncStatus() {
        productViewModel.syncStatus.observe(viewLifecycleOwner) { status ->
            when (status) {
                is ProductViewModel.SyncStatus.Idle -> {
                    hideSyncBadge()
                }
                is ProductViewModel.SyncStatus.Syncing -> {
                    showSyncBadge("Sincronizando...")
                }
                is ProductViewModel.SyncStatus.Success -> {
                    hideSyncBadge()
                    saveLastSyncTime()
                }
                is ProductViewModel.SyncStatus.Error -> {
                    showSyncBadge("Error - Toca para reintentar")
                }
            }
        }
    }

    // 🔥 SINCRONIZACIÓN INICIAL
    private fun performInitialSync() {
        firebaseManager?.let {
            lifecycleScope.launch {
                try {
                    showSyncBadge("Sincronizando...")
                    productViewModel.syncFromFirebase()
                    android.util.Log.d("InventoryFragment", "✅ Sincronización inicial completada")
                } catch (e: Exception) {
                    android.util.Log.w("InventoryFragment", "⚠️ Error en sync inicial: ${e.message}")
                }
            }
        }
    }

    // 🔥 SINCRONIZACIÓN MANUAL
    private fun performManualSync() {
        firebaseManager?.let {
            lifecycleScope.launch {
                try {
                    showSyncBadge("Sincronizando...")
                    productViewModel.processPendingSync()
                    productViewModel.syncFromFirebase()

                    showSyncMessage("✅ Sincronización completada", false)
                    hideSyncBadge()
                    saveLastSyncTime()
                } catch (e: Exception) {
                    showSyncMessage("⚠️ Error: ${e.message}", true)
                    showSyncBadge("Error - Toca para reintentar")
                }
            }
        } ?: run {
            showSyncMessage("⚠️ Firebase no disponible", true)
        }
    }

    // 🔥 MOSTRAR/OCULTAR BADGE DE SYNC
    private fun showSyncBadge(message: String) {
        syncBadge?.visibility = View.VISIBLE
        textPendingSync?.text = message
    }

    private fun hideSyncBadge() {
        syncBadge?.visibility = View.GONE
    }

    // 🔥 MOSTRAR MENSAJES DE SYNC CON SNACKBAR
    private fun showSyncMessage(message: String, isError: Boolean) {
        view?.let { rootView ->
            Snackbar.make(rootView, message, Snackbar.LENGTH_SHORT).apply {
                if (isError) {
                    setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.profit_negative))
                } else {
                    setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.profit_positive))
                }
                show()
            }
        }
    }

    // 🔥 GUARDAR/OBTENER ÚLTIMA SINCRONIZACIÓN
    private fun saveLastSyncTime() {
        val prefs = requireContext().getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)
        prefs.edit().putLong("last_sync_time", System.currentTimeMillis()).apply()
    }

    private fun observeProducts(liveData: androidx.lifecycle.LiveData<List<com.locodesed.gestion.data.model.Product>>) {
        liveData.observe(viewLifecycleOwner) { products ->
            adapter.submitList(products)
            view?.findViewById<View>(R.id.textViewEmpty)?.visibility =
                if (products.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun checkCameraPermissionAndScan() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                openBarcodeScanner()
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private fun openBarcodeScanner() {
        val intent = Intent(requireContext(), BarcodeScannerActivity::class.java)
        barcodeScannerLauncher.launch(intent)
    }

    private fun handleScannedBarcode(barcode: String) {
        lifecycleScope.launch {
            val product = productViewModel.getProductByBarcode(barcode)
            if (product != null) {
                productViewModel.addStock(product.id, 1)
                Toast.makeText(
                    requireContext(),
                    "Stock agregado a ${product.name}",
                    Toast.LENGTH_SHORT
                ).show()

                // 🔥 La sincronización se hace automáticamente en ProductViewModel
            } else {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.product_not_found),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()

        // 🔥 PROCESAR COLA AL VOLVER AL FRAGMENT
        firebaseManager?.let {
            lifecycleScope.launch {
                try {
                    productViewModel.processPendingSync()
                } catch (e: Exception) {
                    android.util.Log.w("InventoryFragment", "⚠️ Error procesando cola: ${e.message}")
                }
            }
        }
    }
}