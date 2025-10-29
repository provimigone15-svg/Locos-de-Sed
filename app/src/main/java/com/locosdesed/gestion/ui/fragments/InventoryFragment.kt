package com.locodesed.gestion.ui.fragments

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.activities.AddEditProductActivity
import com.locodesed.gestion.ui.activities.BarcodeScannerActivity
import com.locodesed.gestion.ui.adapters.ProductAdapter
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.launch

class InventoryFragment : Fragment() {

    private lateinit var productViewModel: ProductViewModel
    private lateinit var adapter: ProductAdapter
    private lateinit var searchEditText: TextInputEditText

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

        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        setupRecyclerView(view)
        setupSearch(view)
        setupFilters(view)
        setupFabs(view)

        // Observar productos por defecto
        observeProducts(productViewModel.allProducts)
    }

    private fun setupRecyclerView(view: View) {
        val recyclerView = view.findViewById<RecyclerView>(R.id.recyclerViewProducts)
        adapter = ProductAdapter(
            onAddStock = { product ->
                productViewModel.addStock(product.id, 1)
            },
            onSubtractStock = { product ->
                if (product.stock > 0) {
                    productViewModel.subtractStock(product.id, 1)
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
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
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
            searchEditText.text?.clear()
            observeProducts(productViewModel.allProducts)
        }

        view.findViewById<Chip>(R.id.chipLowStock).setOnClickListener {
            searchEditText.text?.clear()
            observeProducts(productViewModel.lowStockProducts)
        }

        view.findViewById<Chip>(R.id.chipCriticalStock).setOnClickListener {
            searchEditText.text?.clear()
            observeProducts(productViewModel.criticalStockProducts)
        }
    }

    private fun setupFabs(view: View) {
        view.findViewById<FloatingActionButton>(R.id.fabAddProduct).setOnClickListener {
            startActivity(Intent(requireContext(), AddEditProductActivity::class.java))
        }

        view.findViewById<FloatingActionButton>(R.id.fabScanBarcode).setOnClickListener {
            checkCameraPermissionAndScan()
        }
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
            } else {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.product_not_found),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}