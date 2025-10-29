package com.locodesed.gestion.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Order
import com.locodesed.gestion.data.model.OrderItem
import java.text.SimpleDateFormat
import java.util.*

class TicketPrinter(private val context: Context, private val paperWidth: Int = 32) {

    companion object {
        const val PAPER_WIDTH_58MM = 32  // Caracteres por línea para 58mm
        const val PAPER_WIDTH_80MM = 48  // Caracteres por línea para 80mm
    }

    /**
     * Genera el ticket completo para una orden
     */
    fun generateTicket(order: Order, items: List<OrderItem>): List<ByteArray> {
        val commands = mutableListOf<ByteArray>()

        // Inicializar impresora
        commands.add(EscPosCommands.INIT)

        // Logo (si existe)
        try {
            val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.logo_ticket)
            if (logoBitmap != null) {
                commands.addAll(printBitmap(logoBitmap))
                commands.add(EscPosCommands.LINE_FEED)
            }
        } catch (e: Exception) {
            // Si no hay logo, continuar sin él
        }

        // Encabezado
        commands.add(EscPosCommands.ALIGN_CENTER)
        commands.add(EscPosCommands.TEXT_LARGE)
        commands.add(EscPosCommands.BOLD_ON)
        commands.add("LOCOS DE SED\n".toByteArray(Charsets.UTF_8))
        commands.add(EscPosCommands.BOLD_OFF)
        commands.add(EscPosCommands.TEXT_NORMAL)
        commands.add(EscPosCommands.LINE_FEED)

        // Información de la orden
        commands.add(EscPosCommands.ALIGN_LEFT)
        commands.add(EscPosCommands.TEXT_BOLD)
        commands.add("COMANDA #${order.id}\n".toByteArray(Charsets.UTF_8))
        commands.add(EscPosCommands.TEXT_NORMAL)

        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        commands.add("Fecha: ${dateFormat.format(Date(order.date))}\n".toByteArray(Charsets.UTF_8))
        commands.add("Estado: ${order.status}\n".toByteArray(Charsets.UTF_8))

        // Información del cliente (si existe)
        if (order.customerName.isNotEmpty()) {
            commands.add(EscPosCommands.LINE_FEED)
            commands.add(EscPosCommands.TEXT_BOLD)
            commands.add("CLIENTE:\n".toByteArray(Charsets.UTF_8))
            commands.add(EscPosCommands.TEXT_NORMAL)
            commands.add("${order.customerName}\n".toByteArray(Charsets.UTF_8))

            if (order.customerPhone.isNotEmpty()) {
                commands.add("Tel: ${order.customerPhone}\n".toByteArray(Charsets.UTF_8))
            }

            if (order.customerAddress.isNotEmpty()) {
                commands.add("Dir: ${order.customerAddress}\n".toByteArray(Charsets.UTF_8))
            }

            if (order.deliveryZone.isNotEmpty()) {
                commands.add("Zona: ${order.deliveryZone}\n".toByteArray(Charsets.UTF_8))
            }
        }

        // Separador
        commands.add(EscPosCommands.LINE_FEED)
        commands.add(EscPosCommands.getSeparatorLine(paperWidth))

        // Items del pedido
        commands.add(EscPosCommands.TEXT_BOLD)
        commands.add("DETALLE DEL PEDIDO:\n".toByteArray(Charsets.UTF_8))
        commands.add(EscPosCommands.TEXT_NORMAL)
        commands.add(EscPosCommands.getSeparatorLine(paperWidth))

        var subtotal = 0.0
        items.forEach { item ->
            val itemTotal = item.unitPrice * item.quantity
            subtotal += itemTotal

            // Nombre del producto (puede ocupar varias líneas)
            val itemName = wrapText(item.itemName, paperWidth - 2)
            commands.add("${itemName}\n".toByteArray(Charsets.UTF_8))

            // Cantidad x Precio = Total
            val detailLine = String.format(
                "%2d x $%6.2f = $%7.2f",
                item.quantity,
                item.unitPrice,
                itemTotal
            )
            commands.add("$detailLine\n".toByteArray(Charsets.UTF_8))
            commands.add(EscPosCommands.LINE_FEED)
        }

        // Totales
        commands.add(EscPosCommands.getSeparatorLine(paperWidth))

        // Subtotal
        commands.add(EscPosCommands.getTwoColumnLine("Subtotal:", String.format("$%.2f", subtotal), paperWidth))

        // Costo de envío
        if (order.deliveryCost > 0) {
            commands.add(EscPosCommands.getTwoColumnLine("Envío:", String.format("$%.2f", order.deliveryCost), paperWidth))
        }

        // Total
        commands.add(EscPosCommands.getSeparatorLine(paperWidth))
        commands.add(EscPosCommands.TEXT_DOUBLE_HEIGHT)
        commands.add(EscPosCommands.BOLD_ON)
        commands.add(EscPosCommands.getTwoColumnLine("TOTAL:", String.format("$%.2f", order.totalAmount), paperWidth))
        commands.add(EscPosCommands.BOLD_OFF)
        commands.add(EscPosCommands.TEXT_NORMAL)
        commands.add(EscPosCommands.getSeparatorLine(paperWidth))

        // Pie de página
        commands.add(EscPosCommands.LINE_FEED)
        commands.add(EscPosCommands.ALIGN_CENTER)
        commands.add("¡Gracias por su compra!\n".toByteArray(Charsets.UTF_8))
        commands.add("Vuelva pronto\n".toByteArray(Charsets.UTF_8))

        // Espacios finales y corte
        commands.add(EscPosCommands.getLineFeeds(3))
        commands.add(EscPosCommands.CUT_PAPER)

        return commands
    }

    /**
     * Envuelve texto largo en múltiples líneas
     */
    private fun wrapText(text: String, maxWidth: Int): String {
        if (text.length <= maxWidth) return text

        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = ""

        words.forEach { word ->
            if (currentLine.length + word.length + 1 <= maxWidth) {
                currentLine += if (currentLine.isEmpty()) word else " $word"
            } else {
                if (currentLine.isNotEmpty()) lines.add(currentLine)
                currentLine = word
            }
        }

        if (currentLine.isNotEmpty()) lines.add(currentLine)

        return lines.joinToString("\n")
    }

    /**
     * Convierte un bitmap a comandos ESC/POS para impresión
     * (Simplificado para impresoras térmicas básicas)
     */
    private fun printBitmap(bitmap: Bitmap): List<ByteArray> {
        val commands = mutableListOf<ByteArray>()

        // Escalar bitmap al ancho del papel (aproximado)
        val targetWidth = if (paperWidth == PAPER_WIDTH_58MM) 384 else 576
        val scaledBitmap = Bitmap.createScaledBitmap(
            bitmap,
            targetWidth,
            (bitmap.height * targetWidth) / bitmap.width,
            false
        )

        // Centrar imagen
        commands.add(EscPosCommands.ALIGN_CENTER)

        // Nota: La implementación completa de impresión de bitmap requiere
        // conversión a comandos ESC/POS específicos de imagen.
        // Para simplificar, aquí solo agregamos el comando básico.
        // Si tu impresora soporta GS v 0, puedes implementar la conversión completa.

        commands.add(EscPosCommands.ALIGN_LEFT)

        return commands
    }
}