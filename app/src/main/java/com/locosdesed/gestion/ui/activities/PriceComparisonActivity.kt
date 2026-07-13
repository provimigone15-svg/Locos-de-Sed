package com.locodesed.gestion.ui.activities

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.locodesed.gestion.R
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.*

class PriceComparisonActivity : AppCompatActivity() {

    // Configuración de URLs del Scraper
    private val SCRAPER_URLS = listOf(
        "http://10.0.2.2:3000",           // Emulador
        "http://192.168.0.202:3000",      // WiFi local
        "http://100.100.69.28:3000",      // Tailscale
        "https://tu-ngrok.ngrok.io"       // ngrok
    )

    private var activeScraperUrl = SCRAPER_URLS[0]
    private var currentQuery = ""

    private lateinit var etSearchProduct: EditText
    private lateinit var btnSearch: MaterialButton
    private lateinit var tvProductSearched: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: LinearProgressIndicator
    private lateinit var btnRefresh: Chip
    private lateinit var btnAddSource: Chip
    private lateinit var emptyStateContainer: View
    private lateinit var tvEmptyState: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_price_comparison)

        initViews()
        setupListeners()
        testConnections()
    }

    private fun initViews() {
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            finish()
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
        }

        etSearchProduct = findViewById(R.id.etSearchProduct)
        btnSearch = findViewById(R.id.btnSearch)
        tvProductSearched = findViewById(R.id.tvProductSearched)
        recyclerView = findViewById(R.id.recyclerViewPrices)
        progressBar = findViewById(R.id.progressBar)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnAddSource = findViewById(R.id.btnAddSource)
        emptyStateContainer = findViewById(R.id.emptyStateContainer)
        tvEmptyState = findViewById(R.id.tvEmptyState)

        recyclerView.layoutManager = LinearLayoutManager(this)

        val prefs = getSharedPreferences("price_comparator", MODE_PRIVATE)
        val lastSearch = prefs.getString("last_search", "")
        if (!lastSearch.isNullOrEmpty()) {
            etSearchProduct.setText(lastSearch)
        }
    }

    private fun setupListeners() {
        btnSearch.setOnClickListener {
            val query = etSearchProduct.text.toString().trim()
            if (query.isNotEmpty()) {
                currentQuery = query
                getSharedPreferences("price_comparator", MODE_PRIVATE).edit()
                    .putString("last_search", query).apply()
                buscarPrecios(query)
            } else {
                Toast.makeText(this, "Ingresá un producto (ej: fernet)", Toast.LENGTH_SHORT).show()
            }
        }

        btnRefresh.setOnClickListener {
            if (currentQuery.isNotEmpty()) buscarPrecios(currentQuery)
        }

        etSearchProduct.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                btnSearch.performClick()
                true
            } else false
        }
    }

    private fun testConnections() {
        CoroutineScope(Dispatchers.IO).launch {
            for (url in SCRAPER_URLS) {
                try {
                    val conn = URL("$url/health").openConnection() as HttpURLConnection
                    conn.connectTimeout = 3000
                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        activeScraperUrl = url
                        withContext(Dispatchers.Main) {
                            Snackbar.make(recyclerView, "✅ Conectado al Scraper", Snackbar.LENGTH_SHORT).show()
                        }
                        break
                    }
                } catch (e: Exception) { /* Seguir probando */ }
            }
        }
    }

    private fun buscarPrecios(producto: String) {
        setLoadingState(true)
        tvProductSearched.text = "Buscando: $producto..."
        tvProductSearched.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val encodedQuery = producto.lowercase().replace(" ", "%20")
                val url = URL("$activeScraperUrl/?q=$encodedQuery")

                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 45000
                connection.readTimeout = 45000

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val response = connection.inputStream.bufferedReader().readText()
                    val resultados = procesarRespuestaGo(response)

                    withContext(Dispatchers.Main) {
                        setLoadingState(false)
                        if (resultados.isEmpty()) {
                            showEmptyState("No encontramos precios para \"$producto\".")
                        } else {
                            try {
                                recyclerView.adapter = PriceComparisonAdapter(resultados)
                                recyclerView.visibility = View.VISIBLE
                                emptyStateContainer.visibility = View.GONE
                            } catch (e: Exception) {
                                // Si la app crasheaba acá, ahora va a mostrar el error en pantalla
                                showEmptyState("Error al mostrar los resultados:\n\n${e.message}\n\nCausa: ${e.cause}")
                            }
                        }
                    }
                } else {
                    throw Exception("Servidor respondió con código: ${connection.responseCode}")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    setLoadingState(false)
                    showEmptyState("Error de conexión: Verificá que el servidor de Go esté corriendo.\n\nDetalle: ${e.localizedMessage}")
                }
            }
        }
    }

    private fun setLoadingState(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnSearch.isEnabled = !isLoading
        btnRefresh.isEnabled = !isLoading
        if (isLoading) {
            recyclerView.visibility = View.GONE
            emptyStateContainer.visibility = View.GONE
        }
    }

    private fun showEmptyState(mensaje: String) {
        recyclerView.visibility = View.GONE
        emptyStateContainer.visibility = View.VISIBLE
        tvEmptyState.text = mensaje
    }

    private fun procesarRespuestaGo(response: String): List<PriceSource> {
        val preciosList = mutableListOf<PriceSource>()
        try {
            val jsonResponse = JSONObject(response)
            val productsArray = jsonResponse.getJSONArray("products")

            for (i in 0 until productsArray.length()) {
                val item = productsArray.getJSONObject(i)

                val precio = item.optDouble("price", 0.0)
                val precioOriginal = item.optDouble("listPrice", precio)

                val tieneDesc = precioOriginal > precio
                val porcDesc = if (tieneDesc) ((1 - precio / precioOriginal) * 100).toInt() else 0

                preciosList.add(PriceSource(
                    nombre = item.optString("source", "Market").lowercase(),
                    subtitulo = item.optString("name", ""),
                    precio = precio,
                    tieneDescuento = tieneDesc,
                    porcentajeDescuento = porcDesc,
                    url = item.optString("link", ""),
                    imagen = item.optString("image", "")
                ))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return preciosList.sortedBy { it.precio }
    }

    // --- MODELO DE DATOS ---
    data class PriceSource(
        val nombre: String,
        val subtitulo: String,
        val precio: Double,
        val tieneDescuento: Boolean,
        val porcentajeDescuento: Int,
        val url: String,
        val imagen: String
    )

    // --- ADAPTADOR PREMIUM ---
    inner class PriceComparisonAdapter(private val precios: List<PriceSource>) :
        RecyclerView.Adapter<PriceComparisonAdapter.ViewHolder>() {

        private val tiendaColores = mapOf(
            "carrefour" to "#1565C0",
            "coto" to "#E53935",
            "jumbo" to "#2E7D32",
            "disco" to "#F57C00",
            "vea" to "#FBC02D",
            "arcoiris" to "#8E24AA",
            "krow" to "#5D4037",
            "distribuidora" to "#5D4037"
        )

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = layoutInflater.inflate(R.layout.item_price_comparison, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(precios[position], position == 0, position == precios.size - 1)
        }

        override fun getItemCount() = precios.size

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            private val card: MaterialCardView = view.findViewById(R.id.priceCard)
            private val imgLogo: ImageView = view.findViewById(R.id.imgLogo)
            private val badgeTienda: TextView = view.findViewById(R.id.badgeTienda)
            private val tvFuente: TextView = view.findViewById(R.id.tvFuente)
            private val imgProducto: ImageView = view.findViewById(R.id.imgProducto)
            private val tvSubtitulo: TextView = view.findViewById(R.id.tvSubtitulo)
            private val tvPrecio: TextView = view.findViewById(R.id.tvPrecio)
            private val badgeDescuento: TextView = view.findViewById(R.id.badgeDescuento)
            private val badgeMejor: TextView = view.findViewById(R.id.badgeMejorPrecio)
            private val btnAbrir: MaterialButton = view.findViewById(R.id.btnAbrirFuente)

            fun bind(item: PriceSource, esMejor: Boolean, esPeor: Boolean) {
                try {
                    tvFuente.text = item.nombre.replaceFirstChar { it.uppercase() }
                    tvSubtitulo.text = item.subtitulo

                    // 1. Logo o Letra
                    val logoResId = getLogoResource(item.nombre)
                    if (logoResId != 0) {
                        imgLogo.visibility = View.VISIBLE
                        badgeTienda.visibility = View.GONE
                        com.bumptech.glide.Glide.with(itemView.context)
                            .load(logoResId)
                            .override(200)
                            .into(imgLogo)
                    } else {
                        imgLogo.visibility = View.GONE
                        badgeTienda.visibility = View.VISIBLE

                        val inicial = item.nombre.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                        badgeTienda.text = inicial
                        val colorHex = tiendaColores[item.nombre] ?: "#757575"

                        val drawable = android.graphics.drawable.GradientDrawable()
                        drawable.shape = android.graphics.drawable.GradientDrawable.OVAL
                        drawable.setColor(android.graphics.Color.parseColor(colorHex))
                        badgeTienda.background = drawable
                    }

                    // 2. IMAGEN DEL PRODUCTO (La novedad)
                    if (item.imagen.isNotBlank()) {
                        imgProducto.visibility = View.VISIBLE
                        com.bumptech.glide.Glide.with(itemView.context)
                            .load(item.imagen)
                            .override(300) // Achicamos para no llenar memoria
                            .centerCrop()
                            .placeholder(R.drawable.bg_product_image_circle) // Fondo gris mientras carga
                            .into(imgProducto)
                    } else {
                        imgProducto.visibility = View.GONE // Si es Krow y no hay imagen, se oculta
                    }

                    // 3. Precio
                    val formato = NumberFormat.getCurrencyInstance(Locale("es", "AR")).apply {
                        maximumFractionDigits = 0
                    }
                    tvPrecio.text = formato.format(item.precio)

                    // 4. Descuento (Píldora roja)
                    if (item.tieneDescuento && item.porcentajeDescuento > 0) {
                        badgeDescuento.visibility = View.VISIBLE
                        badgeDescuento.text = "-${item.porcentajeDescuento}%"
                        val bgDesc = android.graphics.drawable.GradientDrawable()
                        bgDesc.cornerRadius = 50f // Forma de píldora
                        bgDesc.setColor(android.graphics.Color.parseColor("#FF1744")) // Rojo vibrante
                        badgeDescuento.background = bgDesc
                    } else {
                        badgeDescuento.visibility = View.GONE
                    }

                    // 5. Mejor / Peor Precio (Flotante)
                    val bgMejor = android.graphics.drawable.GradientDrawable()
                    bgMejor.cornerRadius = 50f

                    when {
                        esMejor -> {
                            badgeMejor.visibility = View.VISIBLE
                            bgMejor.setColor(android.graphics.Color.parseColor("#00C853")) // Verde esmeralda
                            badgeMejor.background = bgMejor
                            card.strokeColor = android.graphics.Color.parseColor("#00C853")
                            card.strokeWidth = 2
                            card.elevation = 8f // Más sombra para el ganador
                        }
                        esPeor -> {
                            badgeMejor.visibility = View.GONE
                            card.strokeWidth = 0
                            card.strokeColor = androidx.core.content.ContextCompat.getColor(itemView.context, R.color.card_stroke)
                        }
                        else -> {
                            badgeMejor.visibility = View.GONE
                            card.strokeWidth = 0
                            card.strokeColor = androidx.core.content.ContextCompat.getColor(itemView.context, R.color.card_stroke)
                        }
                    }

                    // 6. Click seguro
                    btnAbrir.setOnClickListener {
                        if (item.url.isNotBlank()) {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                itemView.context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(itemView.context, "No se pudo abrir", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            private fun getLogoResource(nombre: String): Int {
                return try {
                    val fieldName = "logo_$nombre"
                    R.drawable::class.java.getField(fieldName).getInt(null)
                } catch (e: Exception) { 0 }
            }
        }
    }
}