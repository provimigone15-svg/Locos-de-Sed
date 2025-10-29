package com.locodesed.gestion.ui.reportes
// AJUSTAR: Asegurá que la ruta del paquete sea correcta para tu proyecto (ej: com.tuapp.ui.reportes)

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.locodesed.gestion.data.dao.ComboDao // Importado de tu proyecto
import com.locodesed.gestion.data.dao.ProductDao // Importado de tu proyecto
import com.locodesed.gestion.data.database.AppDatabase // ASUMO: Esta es tu clase principal de Room Database
import com.locodesed.gestion.data.model.Combo // ASUMO: Tu clase de entidad Combo
import com.locodesed.gestion.data.model.ComboProduct // ASUMO: Tu clase de entidad ComboProduct
import com.locodesed.gestion.data.model.Product // ASUMO: Tu clase de entidad Product
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

class ReportesViewModel(application: Application) : AndroidViewModel(application) {

    private val productDao: ProductDao
    private val comboDao: ComboDao

    // LiveData para los resultados que la UI observará
    private val _totalCosto = MutableLiveData<Double>(0.0)
    val totalCosto: LiveData<Double> = _totalCosto

    private val _totalVentaNormal = MutableLiveData<Double>(0.0)
    val totalVentaNormal: LiveData<Double> = _totalVentaNormal

    private val _totalVentaCombo = MutableLiveData<Double>(0.0)
    val totalVentaCombo: LiveData<Double> = _totalVentaCombo

    init {
        // AJUSTAR: Reemplazá 'AppDatabase' si tu clase de base de datos se llama distinto
        val db = AppDatabase.getDatabase(application)
        productDao = db.productDao() // ASUMO: Tienes un méodo productDao() en AppDatabase
        comboDao = db.comboDao() // ASUMO: Tienes un méodo comboDao() en AppDatabase

        calcularReportes()
    }

    fun calcularReportes() {
        // Lanzamos el trabajo en el hilo de IO para no bloquear la interfaz
        viewModelScope.launch(Dispatchers.IO) {

            // Variables acumuladoras
            var costoSum = 0.0
            var ventaSum = 0.0
            var comboSum = 0.0

            // 1. Obtener y preparar datos de Productos
            val todosLosProductos = productDao.getAllProductsSnapshot()
            // Creamos un mapa (ID de Producto -> Stock) para buscar rápido
            val productStockMap = todosLosProductos.associate {
                // Usamos .id y .stock (nombres de variables identificados)
                it.id to it.stock
            }

            // 2. Calcular Costo Total y Venta Normal Total
            for (p in todosLosProductos) {
                // Costo Total = Stock * Precio de Costo
                costoSum += p.stock * p.costPrice

                // Venta Normal Total = Stock * Precio de Venta
                ventaSum += p.stock * p.salePrice
            }

            // 3. Calcular Venta Combo Total (Máxima Capacidad)
            val todosLosCombos = comboDao.getAllCombosSnapshot()

            for (combo in todosLosCombos) {
                var maxComboCount = Int.MAX_VALUE // Inicializamos al máximo posible

                // Obtenemos los productos que componen este combo específico
                val comboProducts = comboDao.getComboProducts(combo.id)

                // A) Determinar la cantidad LIMITANTE de este combo
                for (comboProd in comboProducts) {
                    // ASUMO: ComboProduct.productId y ComboProduct.quantity
                    val currentStock = productStockMap[comboProd.productId] ?: 0
                    val requiredQuantity = comboProd.quantity

                    if (requiredQuantity > 0) {
                        // Cuántos combos se pueden armar con el stock de ESTE producto
                        val possibleByThisProduct = currentStock / requiredQuantity

                        // El límite de combos es el stock MÍNIMO de sus componentes
                        maxComboCount = min(maxComboCount, possibleByThisProduct)
                    }
                }

                // B) Sumar el Ingreso Potencial de este combo
                if (maxComboCount != Int.MAX_VALUE && maxComboCount > 0) {
                    // Ingreso = Máxima Cantidad * Precio del Combo
                    comboSum += maxComboCount * combo.salePrice
                }
            }

            // 4. Actualizar los LiveData en el hilo principal (Main)
            withContext(Dispatchers.Main) {
                _totalCosto.value = costoSum
                _totalVentaNormal.value = ventaSum
                _totalVentaCombo.value = comboSum
            }
        }
    }
}