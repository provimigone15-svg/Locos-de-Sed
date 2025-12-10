package com.locodesed.gestion.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.locodesed.gestion.data.model.Product
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

object CsvExporter {

    private const val SEPARATOR = ";" // 🔥 CAMBIO CLAVE: Usamos punto y coma para alta compatibilidad

    fun exportProductsToCsv(context: Context, products: List<Product>): Intent? {
        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "LocosDeSed_Inventario_$timestamp.csv"
            val file = File(context.cacheDir, fileName)

            FileWriter(file).use { writer ->
                // Encabezados con punto y coma
                writer.append("Nombre${SEPARATOR}Stock${SEPARATOR}Costo${SEPARATOR}Precio Venta${SEPARATOR}Ganancia${SEPARATOR}% Ganancia${SEPARATOR}Código de Barras${SEPARATOR}Categoría${SEPARATOR}Estado${SEPARATOR}ImageURL\n")

                // Datos con punto y coma
                products.forEach { product ->
                    val profit = product.calculateProfit()
                    val profitPercentage = product.calculateProfitPercentage()
                    val status = when {
                        product.isCriticalStock() -> "CRÍTICO"
                        product.isLowStock() -> "BAJO"
                        else -> "OK"
                    }

                    val imageUrl = if (product.imageUri.startsWith("http")) product.imageUri else ""

                    // Uso del separador en los datos
                    writer.append("${escapeCsv(product.name)}${SEPARATOR}")
                    writer.append("${product.stock}${SEPARATOR}")
                    writer.append("${product.costPrice}${SEPARATOR}")
                    writer.append("${product.salePrice}${SEPARATOR}")
                    writer.append("${String.format("%.2f", profit)}${SEPARATOR}")
                    writer.append("${String.format("%.1f", profitPercentage)}%${SEPARATOR}")
                    writer.append("${escapeCsv(product.barcode)}${SEPARATOR}")
                    writer.append("${escapeCsv(product.category)}${SEPARATOR}")
                    writer.append("$status${SEPARATOR}")
                    writer.append("${escapeCsv(imageUrl)}\n")
                }
            }

            // Compartir archivo
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            // Intent de Visualización (ACTION_VIEW funciona mejor con Sheets)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                type = "text/csv"
                setDataAndType(uri, "text/csv")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            return Intent.createChooser(viewIntent, "1. Toca y selecciona 'Hojas de Cálculo' (Google Sheets)")

        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    private fun escapeCsv(value: String): String {
        // Escapamos comillas, saltos de línea y el separador (;)
        return if (value.contains(SEPARATOR) || value.contains("\"") || value.contains("\n")) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}