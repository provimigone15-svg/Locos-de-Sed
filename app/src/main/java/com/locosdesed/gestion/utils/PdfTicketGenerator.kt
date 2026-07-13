package com.locodesed.gestion.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class PdfTicketGenerator(private val context: Context) {

    companion object {
        private const val PAGE_WIDTH = 226 // 80mm en puntos (aprox 226 puntos)
        private const val PAGE_HEIGHT = 500 // Alto inicial, se ajustará según contenido
        private const val MARGIN = 20f
        private const val LINE_SPACING = 25f
    }

    private val paintTitle = Paint().apply {
        color = Color.BLACK
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }

    private val paintBold = Paint().apply {
        color = Color.BLACK
        textSize = 16f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }

    private val paintNormal = Paint().apply {
        color = Color.BLACK
        textSize = 14f
        typeface = Typeface.DEFAULT
        isAntiAlias = true
    }

    private val paintSmall = Paint().apply {
        color = Color.BLACK
        textSize = 12f
        typeface = Typeface.DEFAULT
        isAntiAlias = true
    }

    private val paintLine = Paint().apply {
        color = Color.BLACK
        strokeWidth = 1f
        style = Paint.Style.STROKE
    }

    /**
     * Genera el PDF del ticket y retorna el archivo
     */
    fun generateTicketPdf(order: Order, items: List<OrderItem>): File? {
        return try {
            // Calcular altura necesaria
            val estimatedHeight = calculateRequiredHeight(order, items)

            // Crear documento PDF
            val pdfDocument = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, estimatedHeight, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            var yPosition = MARGIN

            // Logo (si existe)
            try {
                val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_ticket)
                if (logo != null) {
                    val scaledLogo = Bitmap.createScaledBitmap(logo, 200, 200, false)
                    val logoX = (PAGE_WIDTH - scaledLogo.width) / 2f
                    canvas.drawBitmap(scaledLogo, logoX, yPosition, null)
                    yPosition += scaledLogo.height + 10f
                }
            } catch (e: Exception) {
                // Sin logo
            }

            // Título
            val title = "LOCOS DE SED"
            val titleX = (PAGE_WIDTH - paintTitle.measureText(title)) / 2f
            canvas.drawText(title, titleX, yPosition, paintTitle)
            yPosition += LINE_SPACING + 10f

            // Línea separadora
            canvas.drawLine(MARGIN, yPosition, PAGE_WIDTH - MARGIN, yPosition, paintLine)
            yPosition += 15f

            // Número de comanda
            canvas.drawText("COMANDA #${order.id}", MARGIN, yPosition, paintBold)
            yPosition += LINE_SPACING

            // Fecha
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            canvas.drawText("Fecha: ${dateFormat.format(Date(order.date))}", MARGIN, yPosition, paintNormal)
            yPosition += LINE_SPACING

            // Información del cliente
            if (order.customerName.isNotEmpty()) {
                canvas.drawText("CLIENTE:", MARGIN, yPosition, paintBold)
                yPosition += LINE_SPACING

                canvas.drawText(order.customerName, MARGIN, yPosition, paintNormal)
                yPosition += LINE_SPACING

                if (order.customerPhone.isNotEmpty()) {
                    canvas.drawText("Tel: ${order.customerPhone}", MARGIN, yPosition, paintSmall)
                    yPosition += LINE_SPACING
                }

                if (order.customerAddress.isNotEmpty()) {
                    // Dividir dirección larga en múltiples líneas
                    val addressLines = wrapText(order.customerAddress, paintSmall, PAGE_WIDTH - 2 * MARGIN)
                    addressLines.forEach { line ->
                        canvas.drawText(line, MARGIN, yPosition, paintSmall)
                        yPosition += LINE_SPACING - 5f
                    }
                    yPosition += 5f
                }

                if (order.deliveryZone.isNotEmpty()) {
                    canvas.drawText("Zona: ${order.deliveryZone}", MARGIN, yPosition, paintSmall)
                    yPosition += LINE_SPACING
                }

                yPosition += 10f
            }

            // Línea separadora
            canvas.drawLine(MARGIN, yPosition, PAGE_WIDTH - MARGIN, yPosition, paintLine)
            yPosition += 15f

            // Detalle del pedido
            canvas.drawText("DETALLE DEL PEDIDO:", MARGIN, yPosition, paintBold)
            yPosition += LINE_SPACING

            canvas.drawLine(MARGIN, yPosition, PAGE_WIDTH - MARGIN, yPosition, paintLine)
            yPosition += 15f

            // Items
            var subtotal = 0.0
            items.forEach { item ->
                val itemTotal = item.unitPrice * item.quantity
                subtotal += itemTotal

                // Nombre del producto (puede ocupar varias líneas)
                val itemNameLines = wrapText(item.itemName, paintNormal, PAGE_WIDTH - 2 * MARGIN)
                itemNameLines.forEach { line ->
                    canvas.drawText(line, MARGIN, yPosition, paintNormal)
                    yPosition += LINE_SPACING - 5f
                }

                // Cantidad x Precio = Total
                val detailLine = String.format(
                    "%d x $%.2f = $%.2f",
                    item.quantity,
                    item.unitPrice,
                    itemTotal
                )
                canvas.drawText(detailLine, MARGIN + 10f, yPosition, paintSmall)
                yPosition += LINE_SPACING + 10f
            }

            // Línea separadora
            canvas.drawLine(MARGIN, yPosition, PAGE_WIDTH - MARGIN, yPosition, paintLine)
            yPosition += 15f

            // Subtotal
            drawTwoColumns(canvas, "Subtotal:", String.format("$%.2f", subtotal), yPosition, paintNormal)
            yPosition += LINE_SPACING

            // Costo de envío
            if (order.deliveryCost > 0) {
                drawTwoColumns(canvas, "Envío:", String.format("$%.2f", order.deliveryCost), yPosition, paintNormal)
                yPosition += LINE_SPACING
            }

            // Línea separadora
            canvas.drawLine(MARGIN, yPosition, PAGE_WIDTH - MARGIN, yPosition, paintLine)
            yPosition += 15f

            // Total
            drawTwoColumns(canvas, "TOTAL:", String.format("$%.2f", order.totalAmount), yPosition, paintBold)
            yPosition += LINE_SPACING + 10f

            // Línea separadora
            canvas.drawLine(MARGIN, yPosition, PAGE_WIDTH - MARGIN, yPosition, paintLine)
            yPosition += 20f

            // Pie de página
            val footer1 = "¡Gracias por elegirnos!"
            val footer1X = (PAGE_WIDTH - paintNormal.measureText(footer1)) / 2f
            canvas.drawText(footer1, footer1X, yPosition, paintNormal)
            yPosition += LINE_SPACING

            // Finalizar página
            pdfDocument.finishPage(page)

            // Guardar archivo
            val file = File(context.cacheDir, "ticket_${order.id}.pdf")
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            pdfDocument.close()
            outputStream.close()

            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Dibuja texto en dos columnas (izquierda y derecha)
     */
    private fun drawTwoColumns(canvas: Canvas, left: String, right: String, y: Float, paint: Paint) {
        canvas.drawText(left, MARGIN, y, paint)
        val rightX = PAGE_WIDTH - MARGIN - paint.measureText(right)
        canvas.drawText(right, rightX, y, paint)
    }

    /**
     * Divide texto largo en múltiples líneas
     */
    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        val words = text.split(" ")
        var currentLine = ""

        words.forEach { word ->
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            val testWidth = paint.measureText(testLine)

            if (testWidth <= maxWidth) {
                currentLine = testLine
            } else {
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine)
                }
                currentLine = word
            }
        }

        if (currentLine.isNotEmpty()) {
            lines.add(currentLine)
        }

        return lines
    }

    /**
     * Calcula la altura requerida para el PDF
     */
    private fun calculateRequiredHeight(order: Order, items: List<OrderItem>): Int {
        var height = 200 // Header y logo

        height += 150 // Info básica

        if (order.customerName.isNotEmpty()) {
            height += 150 // Info cliente
        }

        // Items
        items.forEach { item ->
            height += 80 // Por cada item
        }

        height += 200 // Totales y footer

        return height.coerceAtLeast(PAGE_HEIGHT)
    }
}