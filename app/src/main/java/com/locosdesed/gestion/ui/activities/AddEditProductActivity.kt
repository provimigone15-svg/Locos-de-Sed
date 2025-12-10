package com.locodesed.gestion.ui.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.launch
import java.io.File

class AddEditProductActivity : AppCompatActivity() {

    private lateinit var productViewModel: ProductViewModel
    private var productId: Long = -1
    private var currentProduct: Product? = null
    private var selectedImageUri: Uri? = null
    private var tempPhotoUri: Uri? = null

    private lateinit var imagePreview: ImageView
    private lateinit var editTextName: TextInputEditText
    private lateinit var editTextBarcode: TextInputEditText
    private lateinit var editTextStock: TextInputEditText
    private lateinit var editTextMinStock: TextInputEditText
    private lateinit var editTextCriticalStock: TextInputEditText
    private lateinit var editTextCostPrice: TextInputEditText
    private lateinit var editTextSalePrice: TextInputEditText
    private lateinit var textViewProfitValue: TextView
    private lateinit var textViewProfitPercentage: TextView

    companion object {
        private const val TAG = "AddEditProductActivity"
    }

    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            takePhoto()
        } else {
            Toast.makeText(this, getString(R.string.camera_permission_required), Toast.LENGTH_SHORT).show()
        }
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoUri != null) {
            selectedImageUri = tempPhotoUri
            Glide.with(this).load(selectedImageUri).into(imagePreview)
        }
    }

    // 🔥 VERSIÓN CORREGIDA: Persiste los permisos de la URI
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            Log.d(TAG, "============================================")
            Log.d(TAG, "📸 Imagen seleccionada del picker")
            Log.d(TAG, "URI: $it")
            Log.d(TAG, "Scheme: ${it.scheme}")

            try {
                // 🔥 CRÍTICO: Persistir permisos de lectura de la URI
                // Esto permite que la app acceda a la URI incluso después de que el proceso termine
                contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                Log.d(TAG, "✅ Permisos persistidos exitosamente")

            } catch (e: SecurityException) {
                // Si falla (ej: URI de file://, no de content://)
                Log.w(TAG, "⚠️ No se pudieron persistir permisos: ${e.message}")
                // No es crítico, continuar de todos modos
            }

            selectedImageUri = it

            Log.d(TAG, "✅ URI guardada: $selectedImageUri")
            Log.d(TAG, "============================================")

            // Cargar imagen en preview
            Glide.with(this).load(selectedImageUri).into(imagePreview)
        }
    }

    private val barcodeScannerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val barcode = result.data?.getStringExtra("barcode")
            if (!barcode.isNullOrEmpty()) {
                editTextBarcode.setText(barcode)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_product)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        initViews()

        productId = intent.getLongExtra("PRODUCT_ID", -1)

        if (productId != -1L) {
            supportActionBar?.title = getString(R.string.edit_product)
            loadProduct()
        } else {
            supportActionBar?.title = getString(R.string.add_product)
        }

        setupListeners()
    }

    private fun initViews() {
        imagePreview = findViewById(R.id.imageViewProductPreview)
        editTextName = findViewById(R.id.editTextName)
        editTextBarcode = findViewById(R.id.editTextBarcode)
        editTextStock = findViewById(R.id.editTextStock)
        editTextMinStock = findViewById(R.id.editTextMinStock)
        editTextCriticalStock = findViewById(R.id.editTextCriticalStock)
        editTextCostPrice = findViewById(R.id.editTextCostPrice)
        editTextSalePrice = findViewById(R.id.editTextSalePrice)
        textViewProfitValue = findViewById(R.id.textViewProfitValue)
        textViewProfitPercentage = findViewById(R.id.textViewProfitPercentage)
    }

    private fun setupListeners() {
        findViewById<MaterialButton>(R.id.buttonTakePhoto).setOnClickListener {
            checkCameraPermissionAndTakePhoto()
        }

        findViewById<MaterialButton>(R.id.buttonSelectPhoto).setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        findViewById<TextInputLayout>(R.id.textInputLayoutBarcode).setEndIconOnClickListener {
            val intent = Intent(this, BarcodeScannerActivity::class.java)
            barcodeScannerLauncher.launch(intent)
        }

        findViewById<MaterialButton>(R.id.buttonSave).setOnClickListener {
            saveProduct()
        }

        val profitWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                calculateProfit()
            }
        }

        editTextCostPrice.addTextChangedListener(profitWatcher)
        editTextSalePrice.addTextChangedListener(profitWatcher)
    }

    private fun checkCameraPermissionAndTakePhoto() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                takePhoto()
            }
            else -> {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private fun takePhoto() {
        val photoFile = File(cacheDir, "product_${System.currentTimeMillis()}.jpg")
        tempPhotoUri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            photoFile
        )
        takePictureLauncher.launch(tempPhotoUri)
    }

    private fun loadProduct() {
        lifecycleScope.launch {
            currentProduct = productViewModel.getProductById(productId)
            currentProduct?.let { product ->
                editTextName.setText(product.name)
                editTextBarcode.setText(product.barcode)
                editTextStock.setText(product.stock.toString())
                editTextMinStock.setText(product.minStock.toString())
                editTextCriticalStock.setText(product.criticalStock.toString())
                editTextCostPrice.setText(product.costPrice.toString())
                editTextSalePrice.setText(product.salePrice.toString())

                if (product.imageUri.isNotEmpty()) {
                    selectedImageUri = Uri.parse(product.imageUri)
                    Glide.with(this@AddEditProductActivity)
                        .load(selectedImageUri)
                        .into(imagePreview)
                }

                calculateProfit()
            }
        }
    }

    private fun calculateProfit() {
        val costText = editTextCostPrice.text.toString()
        val saleText = editTextSalePrice.text.toString()

        if (costText.isNotEmpty() && saleText.isNotEmpty()) {
            try {
                val cost = costText.toDouble()
                val sale = saleText.toDouble()
                val profit = sale - cost
                val profitPercentage = if (cost > 0) ((profit / cost) * 100) else 0.0

                textViewProfitValue.text = "$${String.format("%.2f", profit)}"
                textViewProfitPercentage.text = "${String.format("%.1f", profitPercentage)}%"

                textViewProfitValue.setTextColor(
                    if (profit >= 0) getColor(R.color.profit_positive)
                    else getColor(R.color.profit_negative)
                )
            } catch (e: NumberFormatException) {
                textViewProfitValue.text = "$0.00"
                textViewProfitPercentage.text = "0%"
            }
        }
    }

    private fun saveProduct() {
        val name = editTextName.text.toString().trim()
        val barcode = editTextBarcode.text.toString().trim()
        val stockText = editTextStock.text.toString().trim()
        val minStockText = editTextMinStock.text.toString().trim()
        val criticalStockText = editTextCriticalStock.text.toString().trim()
        val costText = editTextCostPrice.text.toString().trim()
        val saleText = editTextSalePrice.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, "El nombre es obligatorio", Toast.LENGTH_SHORT).show()
            return
        }

        val stock = stockText.toIntOrNull() ?: 0
        val minStock = minStockText.toIntOrNull() ?: 5
        val criticalStock = criticalStockText.toIntOrNull() ?: 2
        val costPrice = costText.toDoubleOrNull() ?: 0.0
        val salePrice = saleText.toDoubleOrNull() ?: 0.0

        val imageUriString = selectedImageUri?.toString() ?: currentProduct?.imageUri ?: ""

        Log.d(TAG, "💾 Guardando producto:")
        Log.d(TAG, "   Nombre: $name")
        Log.d(TAG, "   imageUri: $imageUriString")

        // 🔥 PRESERVAR firebaseId si estamos editando
        val firebaseId = currentProduct?.firebaseId ?: ""

        val product = Product(
            id = if (productId != -1L) productId else 0,
            firebaseId = firebaseId, // 🔥 USAR EL firebaseId EXISTENTE
            name = name,
            imageUri = imageUriString,
            stock = stock,
            barcode = barcode,
            costPrice = costPrice,
            salePrice = salePrice,
            minStock = minStock,
            criticalStock = criticalStock,
            category = "General" // 🔥 AGREGAR ESTE CAMPO QUE FALTABA
        )

        if (productId != -1L) {
            productViewModel.update(product)
        } else {
            productViewModel.insert(product)
        }

        Toast.makeText(this, getString(R.string.success_saved), Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}