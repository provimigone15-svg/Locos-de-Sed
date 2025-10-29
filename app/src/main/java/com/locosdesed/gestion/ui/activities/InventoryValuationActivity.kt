package com.locodesed.gestion.ui.activities

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Product
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.launch

class InventoryValuationActivity : AppCompatActivity() {

    private lateinit var productViewModel: ProductViewModel
    private lateinit var comboViewModel: ComboViewModel

    // TextViews para productos
    private lateinit var textProductsCost: TextView
    private lateinit var textProductsSale: TextView
    private lateinit var textProductsProfit: TextView
    private lateinit var textProductsProfitPercent: TextView

    // TextViews para combos
    private lateinit var textCombosCost: TextView
    private lateinit var textCombosSale: TextView
    private lateinit var textCombosProfit: TextView
    private lateinit var textCombosProfitPercent: TextView

    // TextViews para capital real
    private lateinit var textRealCapital: TextView

    // TextViews para comparación
    private lateinit var textComparison: TextView
    private lateinit var textBestOption: TextView
    private lateinit var iconBestOption: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_inventory_valuation)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Valorización de Inventario"

        initViews()
        initViewModels()
        observeData()
    }

    private fun initViews() {
        // Productos
        textProductsCost = findViewById(R.id.textProductsCost)
        textProductsSale = findViewById(R.id.textProductsSale)
        textProductsProfit = findViewById(R.id.textProductsProfit)
        textProductsProfitPercent = findViewById(R.id.textProductsProfitPercent)

        // Combos
        textCombosCost = findViewById(R.id.textCombosCost)
        textCombosSale = findViewById(R.id.textCombosSale)
        textCombosProfit = findViewById(R.id.textCombosProfit)
        textCombosProfitPercent = findViewById(R.id.textCombosProfitPercent)

        // Capital real
        textRealCapital = findViewById(R.id.textRealCapital)

        // Comparación
        textComparison = findViewById(R.id.textComparison)
        textBestOption = findViewById(R.id.textBestOption)
        iconBestOption = findViewById(R.id.iconBestOption)
    }

    private fun initViewModels() {
        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]
        comboViewModel = ViewModelProvider(this)[ComboViewModel::class.java]
    }

    private fun observeData() {
        var products: List<Product>? = null
        var combos: List<Combo>? = null

        productViewModel.allProducts.observe(this) { productList ->
            products = productList
            if (combos != null) {
                calculateValuation(products!!, combos!!)
            }
        }

        comboViewModel.allCombos.observe(this) { comboList ->
            combos = comboList
            if (products != null) {
                calculateValuation(products!!, combos!!)
            }
        }
    }

    private fun calculateValuation(products: List<Product>, combos: List<Combo>) {
        lifecycleScope.launch {
            // ESCENARIO 1: Vender todo como productos sueltos
            val productsValuation = calculateProductsValuation(products)

            // ESCENARIO 2: Vender todo en combos
            val combosValuation = calculateCombosValuation(combos, products)

            // Capital real invertido (es el mismo en ambos escenarios)
            val realCapital = calculateRealCapital(products)

            // Actualizar UI
            updateProductsUI(productsValuation)
            updateCombosUI(combosValuation)
            updateCapitalUI(realCapital)
            updateComparisonUI(productsValuation, combosValuation)
        }
    }

    private fun calculateRealCapital(products: List<Product>): Double {
        var totalCost = 0.0
        products.forEach { product ->
            totalCost += product.costPrice * product.stock
        }
        return totalCost
    }

    private fun calculateProductsValuation(products: List<Product>): ValuationData {
        var totalCost = 0.0
        var totalSale = 0.0

        products.forEach { product ->
            totalCost += product.costPrice * product.stock
            totalSale += product.salePrice * product.stock
        }

        val profit = totalSale - totalCost
        val profitPercent = if (totalCost > 0) (profit / totalCost) * 100 else 0.0

        return ValuationData(totalCost, totalSale, profit, profitPercent)
    }

    private suspend fun calculateCombosValuation(combos: List<Combo>, products: List<Product>): ValuationData {
        var totalCost = 0.0
        var totalSale = 0.0

        combos.forEach { combo ->
            val availableUnits = comboViewModel.calculateAvailableComboUnits(combo.id)

            if (availableUnits > 0) {
                val comboProducts = comboViewModel.getComboProducts(combo.id)
                var comboCost = 0.0

                for (comboProduct in comboProducts) {
                    val product = products.find { it.id == comboProduct.productId }
                    product?.let {
                        comboCost += it.costPrice * comboProduct.quantity
                    }
                }

                totalCost += comboCost * availableUnits
                totalSale += combo.salePrice * availableUnits
            }
        }

        val profit = totalSale - totalCost
        val profitPercent = if (totalCost > 0) (profit / totalCost) * 100 else 0.0

        return ValuationData(totalCost, totalSale, profit, profitPercent)
    }

    private fun updateProductsUI(data: ValuationData) {
        textProductsCost.text = "$${formatMoney(data.cost)}"
        textProductsSale.text = "$${formatMoney(data.sale)}"
        textProductsProfit.text = "$${formatMoney(data.profit)}"
        textProductsProfitPercent.text = "${String.format("%.1f", data.profitPercent)}%"
    }

    private fun updateCombosUI(data: ValuationData) {
        textCombosCost.text = "$${formatMoney(data.cost)}"
        textCombosSale.text = "$${formatMoney(data.sale)}"
        textCombosProfit.text = "$${formatMoney(data.profit)}"
        textCombosProfitPercent.text = "${String.format("%.1f", data.profitPercent)}%"
    }

    private fun updateCapitalUI(capital: Double) {
        textRealCapital.text = "$${formatMoney(capital)}"
    }

    private fun updateComparisonUI(products: ValuationData, combos: ValuationData) {
        val difference = combos.profit - products.profit
        val absDifference = Math.abs(difference)

        if (combos.profit > products.profit) {
            // Los combos son más rentables
            textComparison.text = "$${formatMoney(absDifference)} más de ganancia"
            textBestOption.text = "Vender en COMBOS es más rentable"
            iconBestOption.text = "🎁"
            textBestOption.setTextColor(getColor(R.color.profit_positive))
        } else if (products.profit > combos.profit) {
            // Los productos sueltos son más rentables
            textComparison.text = "$${formatMoney(absDifference)} más de ganancia"
            textBestOption.text = "Vender PRODUCTOS SUELTOS es más rentable"
            iconBestOption.text = "📦"
            textBestOption.setTextColor(getColor(R.color.profit_positive))
        } else {
            // Igual rentabilidad
            textComparison.text = "Misma ganancia en ambos casos"
            textBestOption.text = "Ambas opciones son igualmente rentables"
            iconBestOption.text = "⚖️"
            textBestOption.setTextColor(getColor(R.color.text_primary))
        }
    }

    private fun formatMoney(value: Double): String {
        return String.format("%,.2f", value)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    data class ValuationData(
        val cost: Double,
        val sale: Double,
        val profit: Double,
        val profitPercent: Double
    )
}