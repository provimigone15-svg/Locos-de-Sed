package com.locodesed.gestion.ui.activities

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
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
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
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

    private var comboId: Long = -1L
    private var currentCombo: Combo? = null

    // ── Vistas ────────────────────────────────────────────────────────
    private lateinit var imageViewComboPreview: ImageView
    private lateinit var editTextComboName: TextInputEditText
    private lateinit var editTextComboDesc: TextInputEditText
    private lateinit var editTextComboPrice: TextInputEditText
    private lateinit var editTextComboStock: TextInputEditText
    private lateinit var textViewComboProfitValue: TextView
    private lateinit var textViewComboProfitPct: TextView
    private lateinit var recyclerViewComboProducts: RecyclerView

    private val selectedProducts = mutableListOf<ComboProductItem>()
    private lateinit var comboProductAdapter: ComboProductAdapter
    private var availableProducts = listOf<Product>()
    private var selectedImageUri: Uri? = null

    // ── Launchers de imagen ───────────────────────────────────────────
    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                selectedImageUri = it
                cargarImagenEnVista(it)
                recalcularGanancia()
            }
        }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) pickImageLauncher.launch("image/*")
            else Toast.makeText(this, "Permiso denegado", Toast.LENGTH_SHORT).show()
        }

    // ════════════════════════════════════════════════════════════════
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_combo)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        comboViewModel   = ViewModelProvider(this)[ComboViewModel::class.java]
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        initVistas()
        setupRecyclerView()
        setupListeners()
        cargarProductosDisponibles()

        comboId = intent.getLongExtra("COMBO_ID", -1L)
        if (comboId != -1L) {
            supportActionBar?.title = "Editar combo"
            cargarComboExistente()
        } else {
            supportActionBar?.title = "Nuevo combo"
        }
    }

    // ── Referencias de vistas ─────────────────────────────────────────
    private fun initVistas() {
        imageViewComboPreview   = findViewById(R.id.imageViewComboPreview)
        editTextComboName       = findViewById(R.id.editTextComboName)
        editTextComboPrice      = findViewById(R.id.editTextComboPrice)
        textViewComboProfitValue = findViewById(R.id.textViewComboProfitValue)
        textViewComboProfitPct  = findViewById(R.id.textViewComboProfitPct)
        recyclerViewComboProducts = findViewById(R.id.recyclerViewComboProducts)
    }

    // ── RecyclerView de productos del combo ───────────────────────────
    private fun setupRecyclerView() {
        comboProductAdapter = ComboProductAdapter(
            products = selectedProducts,
            onRemove = { position ->
                selectedProducts.removeAt(position)
                comboProductAdapter.notifyItemRemoved(position)
                recalcularGanancia()
            }
        )
        recyclerViewComboProducts.adapter = comboProductAdapter
        recyclerViewComboProducts.layoutManager = LinearLayoutManager(this)
        recyclerViewComboProducts.isNestedScrollingEnabled = false
    }

    // ── Listeners de botones ──────────────────────────────────────────
    private fun setupListeners() {
        // Elegir foto de la galería
        findViewById<MaterialButton>(R.id.buttonSelectPhotoCombo).setOnClickListener {
            pedirPermisoYAbrirGaleria()
        }

        // Agregar producto al combo
        findViewById<MaterialButton>(R.id.buttonAddProductToCombo).setOnClickListener {
            mostrarDialogoSeleccionProducto()
        }

        // Guardar combo
        findViewById<MaterialButton>(R.id.buttonSaveCombo).setOnClickListener {
            guardarCombo()
        }

        // Recalcular ganancia cada vez que cambia el precio
        editTextComboPrice.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                recalcularGanancia()
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
    }

    // ── Cargar lista de productos disponibles ─────────────────────────
    private fun cargarProductosDisponibles() {
        productViewModel.allProducts.observe(this) { products ->
            availableProducts = products
        }
    }

    // ── Cargar combo existente para editar ────────────────────────────
    private fun cargarComboExistente() {
        lifecycleScope.launch {
            currentCombo = comboViewModel.getComboById(comboId)
            currentCombo?.let { combo ->

                withContext(Dispatchers.Main) {
                    editTextComboName.setText(combo.name)
                    editTextComboPrice.setText(combo.salePrice.toString())

                    if (combo.imageUri.isNotEmpty()) {
                        Glide.with(this@AddEditComboActivity)
                            .load(combo.imageUri)
                            .placeholder(R.drawable.ic_placeholder)
                            .error(R.drawable.ic_placeholder)
                            .centerCrop()
                            .into(imageViewComboPreview)
                        selectedImageUri = Uri.parse(combo.imageUri)
                    }
                }

                // Cargar productos del combo
                val comboProducts = comboViewModel.getComboProducts(combo.id)
                selectedProducts.clear()

                for (cp in comboProducts) {
                    var producto = productViewModel.getProductById(cp.productId)

                    // Fallback por firebaseId si el ID local cambió
                    if (producto == null) {
                        val fbId = productViewModel.getFirebaseIdByProductId(cp.productId)
                        if (!fbId.isNullOrEmpty()) {
                            producto = productViewModel.getProductByFirebaseId(fbId)
                        }
                    }

                    producto?.let {
                        selectedProducts.add(ComboProductItem(it, cp.quantity))
                    }
                }

                withContext(Dispatchers.Main) {
                    comboProductAdapter.notifyDataSetChanged()
                    recalcularGanancia()
                }
            }
        }
    }

    // ── Diálogo para agregar producto al combo ────────────────────────
    private fun mostrarDialogoSeleccionProducto() {
        if (availableProducts.isEmpty()) {
            Toast.makeText(this, "No hay productos disponibles", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_select_product, null)
        val spinner = dialogView.findViewById<Spinner>(R.id.spinnerProducts)
        val editTextQuantity = dialogView.findViewById<TextInputEditText>(R.id.editTextQuantity)

        val nombres = availableProducts.map { it.name }
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, nombres)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.buttonCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<MaterialButton>(R.id.buttonAdd).setOnClickListener {
            val pos      = spinner.selectedItemPosition
            val cantidad = editTextQuantity.text.toString().toIntOrNull() ?: 1

            if (cantidad <= 0) {
                Toast.makeText(this, "La cantidad debe ser mayor a 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val productoSeleccionado = availableProducts[pos]
            val existeIndex = selectedProducts.indexOfFirst { it.product.id == productoSeleccionado.id }

            if (existeIndex != -1) {
                selectedProducts[existeIndex] = selectedProducts[existeIndex].copy(quantity = cantidad)
                comboProductAdapter.notifyItemChanged(existeIndex)
            } else {
                selectedProducts.add(ComboProductItem(productoSeleccionado, cantidad))
                comboProductAdapter.notifyItemInserted(selectedProducts.size - 1)
            }

            recalcularGanancia()
            dialog.dismiss()
        }

        dialog.show()
    }

    // ── Calcular y mostrar ganancia estimada ──────────────────────────
    private fun recalcularGanancia() {
        val precioVenta = editTextComboPrice.text.toString().toDoubleOrNull() ?: 0.0

        // Costo = suma de (costPrice * cantidad) de cada producto del combo
        val costoTotal = selectedProducts.sumOf { item ->
            item.product.costPrice * item.quantity
        }

        val ganancia    = precioVenta - costoTotal
        val porcentaje  = if (costoTotal > 0) (ganancia / costoTotal * 100) else 0.0

        textViewComboProfitValue.text = "$${String.format("%,.2f", ganancia)}"
        textViewComboProfitPct.text   = "${String.format("%.1f", porcentaje)}%"

        // Color: positivo = cian, negativo = rojo
        val color = if (ganancia >= 0) Color.parseColor("#00D4FF") else Color.parseColor("#FF3D3D")
        textViewComboProfitValue.setTextColor(color)
        textViewComboProfitPct.setTextColor(color)
    }

    // ── Guardar combo ─────────────────────────────────────────────────
    private fun guardarCombo() {
        val nombre = editTextComboName.text.toString().trim()
        val precio = editTextComboPrice.text.toString().toDoubleOrNull() ?: 0.0

        if (nombre.isEmpty()) {
            Toast.makeText(this, "El nombre es obligatorio", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedProducts.isEmpty()) {
            Toast.makeText(this, "Agregá al menos un producto al combo", Toast.LENGTH_SHORT).show()
            return
        }

        // Si no se eligió imagen nueva, conservar la imagen anterior
        val imagenAGuardar = selectedImageUri?.toString() ?: currentCombo?.imageUri ?: ""

        val combo = Combo(
            id        = if (comboId != -1L) comboId else 0L,
            name      = nombre,
            salePrice = precio,
            imageUri  = imagenAGuardar
        )

        val comboProducts = selectedProducts.map { item ->
            ComboProduct(
                comboId   = 0L,
                productId = item.product.id,
                quantity  = item.quantity
            )
        }

        lifecycleScope.launch {
            try {
                Log.d("AddEditComboActivity", "💾 Guardando combo: $nombre")
                val finalId = comboViewModel.saveComboWithImageAndSync(
                    this@AddEditComboActivity, combo, comboProducts
                )
                Log.d("AddEditComboActivity", "✅ Guardado con ID: $finalId")

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddEditComboActivity, "✅ Combo guardado", Toast.LENGTH_SHORT).show()
                    finish()
                }

            } catch (e: Exception) {
                Log.e("AddEditComboActivity", "❌ Error guardando: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddEditComboActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ── Permiso + abrir galería ───────────────────────────────────────
    private fun pedirPermisoYAbrirGaleria() {
        when {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED -> pickImageLauncher.launch("image/*")

            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED -> pickImageLauncher.launch("image/*")

            else -> requestPermissionLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES)
        }
    }

    // ── Mostrar imagen elegida ────────────────────────────────────────
    private fun cargarImagenEnVista(uri: Uri) {
        Glide.with(this)
            .load(uri)
            .placeholder(R.drawable.ic_placeholder)
            .error(R.drawable.ic_placeholder)
            .centerCrop()
            .into(imageViewComboPreview)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    // ── Data class de ítem del combo ──────────────────────────────────
    data class ComboProductItem(
        val product: Product,
        val quantity: Int
    )
}