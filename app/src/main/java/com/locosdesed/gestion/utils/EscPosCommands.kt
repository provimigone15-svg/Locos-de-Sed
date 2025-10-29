package com.locodesed.gestion.utils

object EscPosCommands {

    // Comandos básicos ESC/POS
    val INIT = byteArrayOf(0x1B, 0x40) // Inicializar impresora
    val LINE_FEED = byteArrayOf(0x0A) // Salto de línea
    val CUT_PAPER = byteArrayOf(0x1D, 0x56, 0x00) // Cortar papel

    // Alineación
    val ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    val ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    val ALIGN_RIGHT = byteArrayOf(0x1B, 0x61, 0x02)

    // Tamaños de texto
    val TEXT_NORMAL = byteArrayOf(0x1B, 0x21, 0x00)
    val TEXT_BOLD = byteArrayOf(0x1B, 0x21, 0x08)
    val TEXT_DOUBLE_HEIGHT = byteArrayOf(0x1B, 0x21, 0x10)
    val TEXT_DOUBLE_WIDTH = byteArrayOf(0x1B, 0x21, 0x20)
    val TEXT_LARGE = byteArrayOf(0x1B, 0x21, 0x30) // Doble ancho y alto

    // Énfasis
    val BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    val BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)

    val UNDERLINE_ON = byteArrayOf(0x1B, 0x2D, 0x01)
    val UNDERLINE_OFF = byteArrayOf(0x1B, 0x2D, 0x00)

    /**
     * Genera una línea separadora
     */
    fun getSeparatorLine(width: Int = 32): ByteArray {
        return ("-".repeat(width) + "\n").toByteArray(Charsets.UTF_8)
    }

    /**
     * Genera una línea de texto centrada con relleno
     */
    fun getCenteredText(text: String, width: Int = 32): ByteArray {
        val padding = (width - text.length) / 2
        val centeredText = " ".repeat(maxOf(0, padding)) + text + "\n"
        return centeredText.toByteArray(Charsets.UTF_8)
    }

    /**
     * Genera una línea con dos columnas (izquierda y derecha)
     */
    fun getTwoColumnLine(left: String, right: String, width: Int = 32): ByteArray {
        val spaces = width - left.length - right.length
        val line = left + " ".repeat(maxOf(1, spaces)) + right + "\n"
        return line.toByteArray(Charsets.UTF_8)
    }

    /**
     * Genera múltiples saltos de línea
     */
    fun getLineFeeds(count: Int): ByteArray {
        return LINE_FEED.copyOf(LINE_FEED.size * count)
    }
}