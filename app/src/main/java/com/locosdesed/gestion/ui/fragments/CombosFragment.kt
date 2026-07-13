package com.locodesed.gestion.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.ui.activities.AddEditComboActivity
import com.locodesed.gestion.ui.adapters.ComboAdapter
import com.locodesed.gestion.ui.viewmodel.ComboViewModel
import com.locodesed.gestion.ui.viewmodel.OrderViewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class CombosFragment : Fragment() {

    private lateinit var comboViewModel: ComboViewModel
    private lateinit var orderViewModel: OrderViewModel
    private lateinit var adapter: ComboAdapter

    private lateinit var searchEditText: TextInputEditText
    private lateinit var chipGroup: ChipGroup
    private lateinit var recyclerView: RecyclerView
    private lateinit var textViewEmpty: TextView

    private var allCombos = listOf<Combo>()

    // Guardamos el stock calculado de cada combo para poder filtrar por chip
    // clave = combo.id, valor = unidades disponibles
    private val stockCache = mutableMapOf<Long, Int>()

    // Chip seleccionado actualmente
    private var chipActual = CHIP_TODOS

    companion object {
        private const val CHIP_TODOS    = "Todos"
        private const val CHIP_OK       = "Disponibles"
        private const val CHIP_BAJO     = "Stock Bajo"
        private const val CHIP_CRITICO  = "Stock Crítico"
    }

    // ══════════════════════════════════════════════════════════════════
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_combos, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        comboViewModel = ViewModelProvider(this)[ComboViewModel::class.java]
        orderViewModel = ViewModelProvider(this)[OrderViewModel::class.java]

        initViews(view)
        setupRecyclerView()
        setupSearchBar()
        observeData()
        setupFab(view)
    }

    // ── Referencias ───────────────────────────────────────────────────
    private fun initViews(view: View) {
        recyclerView   = view.findViewById(R.id.recyclerViewCombos)
        searchEditText = view.findViewById(R.id.searchEditTextCombos)
        textViewEmpty  = view.findViewById(R.id.textViewEmptyCombos)
    }

    // ── Adapter ───────────────────────────────────────────────────────
    private fun setupRecyclerView() {
        adapter = ComboAdapter(
            comboViewModel = comboViewModel,
            orderViewModel = orderViewModel,
            lifecycleOwner = viewLifecycleOwner,
            onEdit = { combo ->
                val intent = Intent(requireContext(), AddEditComboActivity::class.java)
                intent.putExtra("COMBO_ID", combo.id)
                startActivity(intent)
            },
            onDelete = { combo ->
                androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle("Eliminar combo")
                    .setMessage("¿Seguro que querés eliminar \"${combo.name}\"?")
                    .setPositiveButton("Eliminar") { _, _ ->
                        comboViewModel.delete(combo)
                        Toast.makeText(requireContext(), "Combo eliminado", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
        )
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
    }

    // ── Buscador ──────────────────────────────────────────────────────
    private fun setupSearchBar() {
        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                aplicarFiltros()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }


    // ── Observar lista de combos ──────────────────────────────────────
    private fun observeData() {
        comboViewModel.allCombos.observe(viewLifecycleOwner) { combos ->
            allCombos = combos

            // Calculamos el stock de cada combo en background y guardamos en caché
            lifecycleScope.launch {
                for (combo in combos) {
                    val disponibles = comboViewModel.calculateAvailableComboUnits(combo.id)
                    stockCache[combo.id] = disponibles
                }
                aplicarFiltros()
            }
        }
    }

    // ── Aplica búsqueda + chip al mismo tiempo ────────────────────────
    private fun aplicarFiltros() {
        val query = searchEditText.text.toString().trim()

        val resultado = allCombos
            // 1. Filtro por texto de búsqueda
            .filter { combo ->
                query.isEmpty() || combo.name.contains(query, ignoreCase = true)
            }
            // 2. Filtro por chip de stock
            .filter { combo ->
                val disponibles = stockCache[combo.id] ?: 0
                when (chipActual) {
                    CHIP_OK      -> disponibles >= 5
                    CHIP_BAJO    -> disponibles in 2..4
                    CHIP_CRITICO -> disponibles <= 1
                    else         -> true   // CHIP_TODOS
                }
            }

        adapter.submitList(resultado)

        textViewEmpty.visibility  = if (resultado.isEmpty()) View.VISIBLE else View.GONE
        recyclerView.visibility   = if (resultado.isEmpty()) View.GONE    else View.VISIBLE
        textViewEmpty.text = if (allCombos.isEmpty()) {
            "No hay combos creados aún"
        } else {
            "Sin resultados para el filtro aplicado"
        }
    }

    // ── FAB nuevo combo ───────────────────────────────────────────────
    private fun setupFab(view: View) {
        view.findViewById<FloatingActionButton>(R.id.fabAddCombo).setOnClickListener {
            startActivity(Intent(requireContext(), AddEditComboActivity::class.java))
        }
    }
}