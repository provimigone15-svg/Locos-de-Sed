package com.locodesed.gestion.ui.reportes
// AJUSTAR: Asegurá que la ruta del paquete sea correcta para tu proyecto

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.locodesed.gestion.R // AJUSTAR: Importá tu clase R principal

class ReportesFragment : Fragment() {

    private lateinit var viewModel: ReportesViewModel

    // Declaramos las Vistas
    private lateinit var tvCostoTotal: TextView
    private lateinit var tvVentaTotalNormal: TextView
    private lateinit var tvVentaTotalCombo: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflamos el layout fragment_reportes.xml
        return inflater.inflate(R.layout.fragment_reportes, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Inicializamos el ViewModel
        viewModel = ViewModelProvider(this).get(ReportesViewModel::class.java)

        // Conectamos las vistas por ID
        tvCostoTotal = view.findViewById(R.id.CostoTotal)
        tvVentaTotalNormal = view.findViewById(R.id.VentaTotalNormal)
        tvVentaTotalCombo = view.findViewById(R.id.VentaTotalCombo)

        // Empezamos a "observar" los datos del ViewModel
        setupObservers()
    }

    private fun setupObservers() {
        // Observador para el Costo Total
        viewModel.totalCosto.observe(viewLifecycleOwner) { costo ->
            tvCostoTotal.text = String.format("$ %.2f", costo)
        }

        // Observador para la Venta Normal
        viewModel.totalVentaNormal.observe(viewLifecycleOwner) { venta ->
            tvVentaTotalNormal.text = String.format("$ %.2f", venta)
        }

        // Observador para la Venta Combo
        viewModel.totalVentaCombo.observe(viewLifecycleOwner) { combo ->
            tvVentaTotalCombo.text = String.format("$ %.2f", combo)
        }
    }
}