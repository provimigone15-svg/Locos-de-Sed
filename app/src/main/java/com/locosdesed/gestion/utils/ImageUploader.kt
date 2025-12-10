package com.locodesed.gestion.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageUploader {

    private const val TAG = "ImageUploader"
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
    private val storageRef: StorageReference = storage.reference

    // Configuración de compresión
    private const val MAX_IMAGE_WIDTH = 1024
    private const val MAX_IMAGE_HEIGHT = 1024
    private const val JPEG_QUALITY = 85

    /**
     * 🔥 VERSIÓN DEFINITIVA: Maneja Photo Picker URIs correctamente
     */
    suspend fun uploadProductImage(context: Context, localUri: Uri): String? {
        var tempFile: File? = null

        return try {
            Log.d(TAG, "============================================")
            Log.d(TAG, "📤 INICIANDO SUBIDA DE IMAGEN")
            Log.d(TAG, "URI: $localUri")
            Log.d(TAG, "Scheme: ${localUri.scheme}")
            Log.d(TAG, "Authority: ${localUri.authority}")
            Log.d(TAG, "============================================")

            // 1️⃣ CREAR ARCHIVO TEMPORAL
            tempFile = File(context.cacheDir, "temp_upload_${System.currentTimeMillis()}.jpg")
            Log.d(TAG, "📁 Archivo temporal creado: ${tempFile.absolutePath}")

            // 2️⃣ COPIAR CONTENIDO DE LA URI AL ARCHIVO TEMPORAL
            val inputStream = context.contentResolver.openInputStream(localUri)

            if (inputStream == null) {
                Log.e(TAG, "❌ No se pudo abrir InputStream")
                return null
            }

            Log.d(TAG, "✅ InputStream abierto, leyendo datos...")

            // Leer y decodificar bitmap
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            if (originalBitmap == null) {
                Log.e(TAG, "❌ No se pudo decodificar bitmap")
                return null
            }

            Log.d(TAG, "✅ Bitmap decodificado: ${originalBitmap.width}x${originalBitmap.height}")

            // 3️⃣ REDIMENSIONAR Y COMPRIMIR
            val resizedBitmap = resizeBitmap(originalBitmap, MAX_IMAGE_WIDTH, MAX_IMAGE_HEIGHT)
            Log.d(TAG, "✅ Bitmap redimensionado: ${resizedBitmap.width}x${resizedBitmap.height}")

            // 4️⃣ GUARDAR EN ARCHIVO TEMPORAL
            val outputStream = FileOutputStream(tempFile)
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
            outputStream.flush()
            outputStream.close()

            val fileSizeKB = tempFile.length() / 1024
            Log.d(TAG, "✅ Imagen guardada en temp: $fileSizeKB KB")

            // Limpiar bitmaps de memoria
            originalBitmap.recycle()
            resizedBitmap.recycle()

            // 5️⃣ SUBIR ARCHIVO A FIREBASE STORAGE
            val fileName = "product_${UUID.randomUUID()}.jpg"
            val imageRef = storageRef.child("products/$fileName")

            Log.d(TAG, "📤 Subiendo a Firebase Storage: products/$fileName")
            Log.d(TAG, "🔗 Referencia completa: ${imageRef.path}")

            // Usar putFile() para archivos locales
            val fileUri = Uri.fromFile(tempFile)
            Log.d(TAG, "📎 URI del archivo temporal: $fileUri")

            val uploadTask = imageRef.putFile(fileUri)

            // Monitorear progreso
            uploadTask.addOnProgressListener { taskSnapshot ->
                val progress = (100.0 * taskSnapshot.bytesTransferred / taskSnapshot.totalByteCount).toInt()
                Log.d(TAG, "📊 Progreso: $progress% (${taskSnapshot.bytesTransferred}/${taskSnapshot.totalByteCount} bytes)")
            }

            // Esperar resultado
            val taskSnapshot = uploadTask.await()
            Log.d(TAG, "✅ Subida completada: ${taskSnapshot.bytesTransferred} bytes")

            // 6️⃣ OBTENER URL PÚBLICA
            val downloadUrl = imageRef.downloadUrl.await()
            val publicUrl = downloadUrl.toString()

            Log.d(TAG, "")
            Log.d(TAG, "✅✅✅ IMAGEN SUBIDA EXITOSAMENTE ✅✅✅")
            Log.d(TAG, "🌐 URL Pública: $publicUrl")
            Log.d(TAG, "============================================")

            return publicUrl

        } catch (e: Exception) {
            Log.e(TAG, "")
            Log.e(TAG, "❌❌❌ ERROR CRÍTICO ❌❌❌")
            Log.e(TAG, "Tipo de error: ${e.javaClass.simpleName}")
            Log.e(TAG, "Mensaje: ${e.message}")
            Log.e(TAG, "URI problemática: $localUri")
            Log.e(TAG, "StackTrace completo:")
            e.printStackTrace()
            Log.e(TAG, "============================================")
            return null

        } finally {
            // 7️⃣ LIMPIAR ARCHIVO TEMPORAL
            tempFile?.let {
                if (it.exists()) {
                    val deleted = it.delete()
                    Log.d(TAG, "🗑️ Archivo temporal eliminado: $deleted")
                }
            }
        }
    }

    /**
     * Redimensionar bitmap manteniendo aspect ratio
     */
    private fun resizeBitmap(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        if (width <= maxWidth && height <= maxHeight) {
            Log.d(TAG, "⚡ Imagen ya es del tamaño correcto")
            return bitmap
        }

        val aspectRatio = width.toFloat() / height.toFloat()

        val newWidth: Int
        val newHeight: Int

        if (width > height) {
            newWidth = maxWidth
            newHeight = (maxWidth / aspectRatio).toInt()
        } else {
            newHeight = maxHeight
            newWidth = (maxHeight * aspectRatio).toInt()
        }

        Log.d(TAG, "🔄 Redimensionando: ${width}x${height} → ${newWidth}x${newHeight}")

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    /**
     * Detectar si una URI es local
     */
    fun isLocalUri(uri: String): Boolean {
        if (uri.isEmpty()) return false

        val isLocal = uri.startsWith("file://") ||
                uri.startsWith("content://") ||
                uri.contains("picker") ||
                uri.contains("media") ||
                (!uri.startsWith("http://") && !uri.startsWith("https://"))

        Log.d(TAG, "🔍 Análisis de URI:")
        Log.d(TAG, "   URI: $uri")
        Log.d(TAG, "   Es local: $isLocal")

        return isLocal
    }

    /**
     * Subir solo si es necesario
     */
    suspend fun uploadIfNeeded(context: Context, imageUri: String): String? {
        Log.d(TAG, "")
        Log.d(TAG, "🔄 uploadIfNeeded() llamado")
        Log.d(TAG, "   URI recibida: $imageUri")

        if (imageUri.isEmpty()) {
            Log.d(TAG, "⚠️ URI vacía - retornando null")
            return null
        }

        // Verificar si ya es URL de Firebase Storage
        if (imageUri.contains("firebasestorage.googleapis.com") ||
            (imageUri.startsWith("https://") && imageUri.contains("googleapis.com"))) {
            Log.d(TAG, "✅ Ya es URL pública de Firebase Storage")
            return imageUri
        }

        // Si empieza con https pero NO es de Firebase, también retornar
        if (imageUri.startsWith("https://")) {
            Log.d(TAG, "✅ Ya es URL pública (externa)")
            return imageUri
        }

        // Si es URI local, intentar subir
        if (isLocalUri(imageUri)) {
            try {
                Log.d(TAG, "🚀 URI local detectada - iniciando upload...")

                val uri = Uri.parse(imageUri)
                Log.d(TAG, "   URI parseada correctamente")

                // Verificar acceso antes de continuar
                try {
                    val testStream = context.contentResolver.openInputStream(uri)
                    if (testStream == null) {
                        Log.e(TAG, "❌ No se puede acceder a la URI")
                        return null
                    }
                    testStream.close()
                    Log.d(TAG, "   ✅ URI accesible, procediendo...")
                } catch (e: SecurityException) {
                    Log.e(TAG, "❌ Permiso denegado: ${e.message}")
                    return null
                }

                val result = uploadProductImage(context, uri)

                if (result != null) {
                    Log.d(TAG, "🎉 Upload exitoso!")
                } else {
                    Log.e(TAG, "❌ Upload falló - retornó null")
                }

                return result

            } catch (e: Exception) {
                Log.e(TAG, "❌ Error en uploadIfNeeded: ${e.message}", e)
                return null
            }
        } else {
            Log.d(TAG, "❓ URI no reconocida: $imageUri")
            return null
        }
    }
}