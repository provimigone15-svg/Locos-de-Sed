package com.locodesed.gestion.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.locodesed.gestion.R
import com.locodesed.gestion.data.model.Combo
import com.locodesed.gestion.ui.activities.AddEditComboActivity
import com.locodesed.gestion.ui.adapters.ComboAdapter
import com.locodesed.gestion.ui.viewmodel.ComboViewModel

class CombosFragment : Fragment() {

    private lateinit var comboViewModel: ComboViewModel
    private lateinit var adapter: ComboAdapter
    private lateinit var editTextSearch: EditText
    private lateinit var buttonClearSearch: ImageButton
    private lateinit var textViewEmpty: TextView
    private lateinit var textViewNoResults: TextView
    private lateinit var recyclerView: RecyclerView

    private var allCombos = listOf<Combo>()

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

        initViews(view)
        setupRecyclerView()
        setupSearchBar()
        observeData()
        setupFab(view)
    }

    private fun initViews(view: View) {
        recyclerView = view.findViewById(R.id.recyclerViewCombos)
        editTextSearch = view.findViewById(R.id.editTextSearch)
        buttonClearSearch = view.findViewById(R.id.buttonClearSearch)
        textViewEmpty = view.findViewById(R.id.textViewEmpty)
        textViewNoResults = view.findViewById(R.id.textViewNoResults)
    }

    private fun setupRecyclerView() {
        adapter = ComboAdapter(
            comboViewModel = comboViewModel,
            lifecycleOwner = viewLifecycleOwner,
            onEdit = { combo ->
                val intent = Intent(requireContext(), AddEditComboActivity::class.java)
                intent.putExtra("COMBO_ID", combo.id)
                startActivity(intent)
            },
            onDelete = { combo ->
                comboViewModel.delete(combo)
                Toast.makeText(requireContext(), "Combo eliminado", Toast.LENGTH_SHORT).show()
            }
        )

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
    }

    private fun setupSearchBar() {
        editTextSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s.toString()
                filterCombos(query)

                // Mostrar/ocultar botón de limpiar
                buttonClearSearch.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        buttonClearSearch.setOnClickListener {
            editTextSearch.text.clear()
        }
    }

    private fun observeData() {
        comboViewModel.allCombos.observe(viewLifecycleOwner) { combos ->
            allCombos = combos

            // Si hay búsqueda activa, filtrar
            val query = editTextSearch.text.toString()
            if (query.isNotEmpty()) {
                filterCombos(query)
            } else {
                adapter.submitList(combos)
                updateEmptyView(combos.isEmpty(), false)
            }
        }
    }

    private fun filterCombos(query: String) {
        if (query.isEmpty()) {
            adapter.submitList(allCombos)
            updateEmptyView(allCombos.isEmpty(), false)
            return
        }

        val filteredList = allCombos.filter { combo ->
            combo.name.contains(query, ignoreCase = true)
        }

        adapter.submitList(filteredList)
        updateEmptyView(allCombos.isEmpty(), filteredList.isEmpty() && query.isNotEmpty())
    }

    private fun updateEmptyView(isListEmpty: Boolean, isSearchEmpty: Boolean) {
        when {
            isSearchEmpty -> {
                // Hay búsqueda pero no hay resultados
                textViewEmpty.visibility = View.GONE
                textViewNoResults.visibility = View.VISIBLE
                recyclerView.visibility = View.GONE
            }
            isListEmpty -> {
                // No hay combos en total
                textViewEmpty.visibility = View.VISIBLE
                textViewNoResults.visibility = View.GONE
                recyclerView.visibility = View.GONE
            }
            else -> {
                // Hay resultados
                textViewEmpty.visibility = View.GONE
                textViewNoResults.visibility = View.GONE
                recyclerView.visibility = View.VISIBLE
            }
        }
    }

    private fun setupFab(view: View) {
        view.findViewById<FloatingActionButton>(R.id.fabAddCombo).setOnClickListener {
            startActivity(Intent(requireContext(), AddEditComboActivity::class.java))
        }
    }
}