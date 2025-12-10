package com.locodesed.gestion.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.database.AppDatabase
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.data.model.ComboProduct
import com.locodesed.gestion.data.repository.ComboRepository
import com.locodesed.gestion.utils.FirebaseManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ComboViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ComboRepository
    val allCombos: LiveData<List<Combo>>
    private var firebaseManager: FirebaseManager? = null

    companion object {
        private const val TAG = "ComboViewModel"
    }

    init {
        val database = AppDatabase.getDatabase(application)
        repository = ComboRepository(database.comboDao(), database.productDao())
        allCombos = repository.allCombos

        try {
            firebaseManager = FirebaseManager(database)
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ Firebase no disponible")
        }
    }

    /**
     * 🔥 FUNCIÓN CORREGIDA
     */
    suspend fun saveComboWithProducts(
        combo: Combo,
        components: List<ComboProduct>
    ): Long = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "💾 Iniciando guardado de Combo...")

            // 1️⃣ GUARDAR EN ROOM (El repositorio ahora se encarga de asignar los IDs correctos)
            val finalComboId = repository.saveComboWithProducts(combo, components)

            Log.d(TAG, "✅ Guardado local OK. ID: $finalComboId. Iniciando Sync...")

            // 2️⃣ SINCRONIZAR CON FIREBASE (Solo subida, sin re-guardar en Room)
            firebaseManager?.let { manager ->
                try {
                    // Creamos copias con el ID correcto para enviar a la nube
                    val comboForCloud = combo.copy(id = finalComboId)
                    val componentsForCloud = components.map { it.copy(comboId = finalComboId) }

                    manager.uploadComboToCloud(comboForCloud, componentsForCloud)
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Error sync Firebase: ${e.message}")
                }
            }

            return@withContext finalComboId

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error fatal guardando combo: ${e.message}", e)
            throw e
        }
    }

    // Funciones auxiliares mantenidas
    fun delete(combo: Combo) = viewModelScope.launch(Dispatchers.IO) {
        repository.delete(combo)
    }

    suspend fun getComboById(id: Long): Combo? {
        return repository.getComboById(id)
    }

    suspend fun getComboProducts(comboId: Long): List<ComboProduct> {
        return repository.getComboProducts(comboId)
    }

    suspend fun calculateAvailableComboUnits(comboId: Long): Int {
        return repository.calculateAvailableComboUnits(comboId)
    }
    suspend fun saveComboWithImageAndSync(
        context: android.content.Context,
        combo: Combo,
        components: List<ComboProduct>
    ): Long = withContext(Dispatchers.IO) {
        try {
            // 1. Guardar localmente
            val finalComboId = saveComboWithProducts(combo, components)

            // 2. Subir a Firebase con imagen
            val comboWithId = combo.copy(id = finalComboId)
            firebaseManager?.uploadComboWithImage(context, comboWithId, components)

            return@withContext finalComboId

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error guardando combo con imagen: ${e.message}", e)
            throw e
        }
    }

    /**
     * 🔥 DESCARGAR COMBOS DESDE FIREBASE
     */
    fun syncCombosFromFirebase() = viewModelScope.launch {
        firebaseManager?.let {
            try {
                it.syncCombosFromFirebase()
                Log.d(TAG, "✅ Combos sincronizados desde Firebase")
            } catch (e: Exception) {
                Log.e(TAG, "⚠️ Error sincronizando combos: ${e.message}")
            }
        }
    }
}