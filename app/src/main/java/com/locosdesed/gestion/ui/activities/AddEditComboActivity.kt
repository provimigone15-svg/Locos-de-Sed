package com.locodesed.gestion.ui.activities

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
// 🔥 Importación corregida: Usar android.util.Log
import android.util.Log
// import com.google.firebase.crashlytics.buildtools.reloc.org.apache.commons.logging.Log // <-- Línea eliminada/comentada
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.ui.adapters.ComboProductAdapter
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AddEditComboActivity : AppCompatActivity() {



    private lateinit var comboViewModel: ComboViewModel
    private lateinit var productViewModel: ProductViewModel
    private var comboId: Long = -1
    private var currentCombo: Combo? = null

    private lateinit var editTextName: TextInputEditText
    private lateinit var editTextPrice: TextInputEditText
    private lateinit var imageViewCombo: ImageView
    private lateinit var buttonSelectImage: MaterialButton
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View

    private val selectedProducts = mutableListOf<ComboProductItem>()
    private lateinit var adapter: ComboProductAdapter
    private var availableProducts = listOf<Product>()
    private var selectedImageUri: Uri? = null


    // Launcher para seleccionar imagen
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it
            loadImage(it)
        }
    }

    // Launcher para permisos
    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) {
            pickImageLauncher.launch("image/*")
        } else {
            Toast.makeText(this, "Permiso denegado", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_combo)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        comboViewModel = ViewModelProvider(this)[ComboViewModel::class.java]
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        initViews()
        setupRecyclerView()
        loadProducts()

        comboId = intent.getLongExtra("COMBO_ID", -1)

        if (comboId != -1L) {
            supportActionBar?.title = getString(R.string.edit_combo)
            loadCombo()
        } else {
            supportActionBar?.title = getString(R.string.add_combo)
        }

        setupListeners()
    }

    private fun initViews() {
        editTextName = findViewById(R.id.editTextComboName)
        editTextPrice = findViewById(R.id.editTextComboPrice)
        imageViewCombo = findViewById(R.id.imageViewCombo)
        buttonSelectImage = findViewById(R.id.buttonSelectImage)
        recyclerView = findViewById(R.id.recyclerViewSelectedProducts)
        emptyView = findViewById(R.id.textViewEmptyProducts)
    }

    private fun setupRecyclerView() {
        adapter = ComboProductAdapter(
            products = selectedProducts,
            onRemove = { position ->
                selectedProducts.removeAt(position)
                adapter.notifyItemRemoved(position)
                updateEmptyView()
            }
        )
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
        updateEmptyView()
    }

    private fun loadProducts() {
        productViewModel.allProducts.observe(this) { products ->
            availableProducts = products
        }
    }

    /**
     * 🔥 FUNCIÓN CORREGIDA: Incluye la lógica para manejar IDs de productos rotos.
     */
    private fun loadCombo() {
        lifecycleScope.launch {
            currentCombo = comboViewModel.getComboById(comboId)
            currentCombo?.let { combo ->
                // ... (código para cargar nombre, precio e imagen)

                // Cargar componentes del combo
                val comboProducts = comboViewModel.getComboProducts(combo.id)
                selectedProducts.clear() // Limpiar antes de recargar

                for (comboProduct in comboProducts) {

                    // 1. Intentar obtener el producto por el ID local almacenado (el ID viejo/roto)
                    var product = productViewModel.getProductById(comboProduct.productId)

                    // 🔥 2. Si el producto NO se encuentra (ID roto por sincronización/reemplazo)
                    if (product == null) {
                        // 3. Obtener el firebaseId (estable) usando el ID local viejo como PUENTE
                        val productFirebaseId = productViewModel.getFirebaseIdByProductId(comboProduct.productId)

                        if (!productFirebaseId.isNullOrEmpty()) {
                            // 4. Usar el firebaseId para obtener el producto con el ID local NUEVO
                            product = productViewModel.getProductByFirebaseId(productFirebaseId)
                            if (product != null) {
                                Log.d("AddEditCombo", "✅ Producto de combo recuperado por firebaseId: ${product.name}")
                            } else {
                                Log.w("AddEditCombo", "⚠️ Producto de combo no encontrado por firebaseId: $productFirebaseId")
                            }
                        } else {
                            Log.w("AddEditCombo", "⚠️ No se encontró firebaseId para el ID roto: ${comboProduct.productId}")
                        }
                    }

                    // 5. Agregar el producto (nuevo o recuperado)
                    product?.let {
                        selectedProducts.add(
                            ComboProductItem(
                                product = it,
                                quantity = comboProduct.quantity
                            )
                        )
                    }
                }
                adapter.notifyDataSetChanged()
                updateEmptyView()
            }
        }
    }

    private fun setupListeners() {
        buttonSelectImage.setOnClickListener {
            checkPermissionAndSelectImage()
        }

        findViewById<MaterialButton>(R.id.buttonAddProduct).setOnClickListener {
            showProductSelectionDialog()
        }

        findViewById<MaterialButton>(R.id.buttonSaveCombo).setOnClickListener {
            saveCombo()
        }
    }

    private fun checkPermissionAndSelectImage() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED -> {
                pickImageLauncher.launch("image/*")
            }
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED -> {
                pickImageLauncher.launch("image/*")
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES)
            }
        }
    }

    private fun loadImage(uri: Uri) {
        Glide.with(this)
            .load(uri)
            .placeholder(R.drawable.ic_placeholder)
            .error(R.drawable.ic_placeholder)
            .centerCrop()
            .into(imageViewCombo)

        imageViewCombo.visibility = View.VISIBLE
    }

    private fun showProductSelectionDialog() {
        if (availableProducts.isEmpty()) {
            Toast.makeText(this, "No hay productos disponibles", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_select_product, null)
        val spinner = dialogView.findViewById<Spinner>(R.id.spinnerProducts)
        val editTextQuantity = dialogView.findViewById<TextInputEditText>(R.id.editTextQuantity)

        val productNames = availableProducts.map { it.name }
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, productNames)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonAdd).setOnClickListener {
            val selectedPosition = spinner.selectedItemPosition
            val quantity = editTextQuantity.text.toString().toIntOrNull() ?: 1

            if (quantity <= 0) {
                Toast.makeText(this, "La cantidad debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedProduct = availableProducts[selectedPosition]

            val existingIndex = selectedProducts.indexOfFirst { it.product.id == selectedProduct.id }
            if (existingIndex != -1) {
                selectedProducts[existingIndex] = selectedProducts[existingIndex].copy(quantity = quantity)
                adapter.notifyItemChanged(existingIndex)
            } else {
                selectedProducts.add(ComboProductItem(selectedProduct, quantity))
                adapter.notifyItemInserted(selectedProducts.size - 1)
            }

            updateEmptyView()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun saveCombo() {
        val name = editTextName.text.toString().trim()
        val priceText = editTextPrice.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, "El nombre es obligatorio", Toast.LENGTH_SHORT).show()
            return
        }

        if (selectedProducts.isEmpty()) {
            Toast.makeText(this, "Debes agregar al menos un producto", Toast.LENGTH_SHORT).show()
            return
        }

        val price = priceText.toDoubleOrNull() ?: 0.0

        val combo = Combo(
            id = if (comboId != -1L) comboId else 0,
            name = name,
            salePrice = price,
            imageUri = selectedImageUri?.toString() ?: ""
        )

        // Mapear los productos
        val comboProducts = selectedProducts.map { item ->
            ComboProduct(
                comboId = 0, // Se actualizará automáticamente en el DAO
                productId = item.product.id, // ID local ACTUAL
                quantity = item.quantity
            )
        }

        lifecycleScope.launch {
            try {
                android.util.Log.d("AddEditComboActivity", "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                android.util.Log.d("AddEditComboActivity", "💾 Guardando combo: $name")
                android.util.Log.d("AddEditComboActivity", "   Productos: ${comboProducts.size}")

                // 🔥 USAR LA FUNCIÓN TRANSACCIONAL QUE GUARDA TODO DE UNA VEZ
                val finalComboId = comboViewModel.saveComboWithImageAndSync(this@AddEditComboActivity, combo, comboProducts)

                android.util.Log.d("AddEditComboActivity", "✅ Combo guardado con ID: $finalComboId")

                // ✅ AHORA SÍ mostrar mensaje y cerrar
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@AddEditComboActivity,
                        getString(R.string.success_saved),
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }

            } catch (e: Exception) {
                android.util.Log.e("AddEditComboActivity", "❌ Error guardando: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@AddEditComboActivity,
                        "Error: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }



    private fun updateEmptyView() {
        emptyView.visibility = if (selectedProducts.isEmpty()) View.VISIBLE else View.GONE
        recyclerView.visibility = if (selectedProducts.isEmpty()) View.GONE else View.VISIBLE
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    data class ComboProductItem(
        val product: Product,
        val quantity: Int
    )
}