package com.locodesed.gestion

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.locodesed.gestion.ui.activities.CashRegisterActivity
import com.locodesed.gestion.ui.activities.SettingsActivity
import com.locodesed.gestion.ui.fragments.CashFragment
import com.locodesed.gestion.ui.fragments.CombosFragment
import com.locodesed.gestion.ui.fragments.InventoryFragment
import com.locodesed.gestion.ui.fragments.MoreFragment
import com.locodesed.gestion.ui.fragments.OrdersFragment
import com.locodesed.gestion.ui.viewmodel.ProductViewModel

class MainActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView
    private lateinit var toolbar: MaterialToolbar
    private lateinit var productViewModel: ProductViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        toolbar = findViewById(R.id.toolbar)
        bottomNav = findViewById(R.id.bottom_navigation)

        setSupportActionBar(toolbar)

        productViewModel = ViewModelProvider(this)[ProductViewModel::class.java]

        if (savedInstanceState == null) {
            loadFragment(InventoryFragment())
        }

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_inventory -> {
                    loadFragment(InventoryFragment())
                    true
                }
                R.id.navigation_combos -> {
                    loadFragment(CombosFragment())
                    true
                }
                R.id.navigation_orders -> {
                    loadFragment(OrdersFragment())
                    true
                }
                R.id.navigation_cash -> {
                    loadFragment(CashFragment())
                    true
                }
                R.id.navigation_more -> {
                    loadFragment(MoreFragment())
                    true
                }
                else -> false
            }
        }

        toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    true
                }
                R.id.action_alerts -> {
                    showStockAlerts()
                    true
                }
                else -> false
            }
        }

        // Observar alertas de stock
        observeStockAlerts()
    }
    override fun onResume() {
        super.onResume()
        // Reseleccionar el item correcto si venimos de Caja
        if (supportFragmentManager.findFragmentById(R.id.nav_host_fragment) is OrdersFragment) {
            bottomNav.selectedItemId = R.id.navigation_orders
        }
    }
    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.nav_host_fragment, fragment)
            .commit()
    }

    private fun observeStockAlerts() {
        productViewModel.criticalStockProducts.observe(this) { products ->
            if (products.isNotEmpty()) {
                // Mostrar badge o notificación
                toolbar.menu.findItem(R.id.action_alerts)?.let { item ->
                    item.icon = getDrawable(android.R.drawable.ic_dialog_alert)
                }
            }
        }
    }

    private fun showStockAlerts() {
        val criticalProducts = productViewModel.criticalStockProducts.value ?: emptyList()
        val lowProducts = productViewModel.lowStockProducts.value ?: emptyList()

        if (criticalProducts.isEmpty() && lowProducts.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Stock OK")
                .setMessage("No hay productos con stock bajo o crítico")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        val message = StringBuilder()

        if (criticalProducts.isNotEmpty()) {
            message.append("⚠️ STOCK CRÍTICO:\n")
            criticalProducts.forEach {
                message.append("• ${it.name}: ${it.stock} unidades\n")
            }
            message.append("\n")
        }

        if (lowProducts.isNotEmpty()) {
            message.append("⚡ STOCK BAJO:\n")
            lowProducts.forEach {
                message.append("• ${it.name}: ${it.stock} unidades\n")
            }
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.stock_alert))
            .setMessage(message.toString())
            .setPositiveButton("OK", null)
            .show()
    }
}