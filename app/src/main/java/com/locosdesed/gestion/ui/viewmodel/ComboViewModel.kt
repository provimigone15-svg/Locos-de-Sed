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

    suspend fun saveComboWithProducts(
        combo: Combo,
        components: List<ComboProduct>
    ): Long = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "💾 Iniciando guardado de Combo...")

            val finalComboId = repository.saveComboWithProducts(combo, components)

            Log.d(TAG, "✅ Guardado local OK. ID: $finalComboId. Iniciando Sync...")

            firebaseManager?.let { manager ->
                try {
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

    fun delete(combo: Combo) = viewModelScope.launch(Dispatchers.IO) {
        // Borra en Room Y marca como borrado en Firebase para que la sync no lo restaure
        try {
            firebaseManager?.deleteCombo(combo) ?: repository.delete(combo)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error borrando combo: ${e.message}", e)
            // Fallback: borrar solo local si Firebase falla
            repository.delete(combo)
        }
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
            val finalComboId = saveComboWithProducts(combo, components)
            val comboWithId = combo.copy(id = finalComboId)
            firebaseManager?.uploadComboWithImage(context, comboWithId, components)
            return@withContext finalComboId
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error guardando combo con imagen: ${e.message}", e)
            throw e
        }
    }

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