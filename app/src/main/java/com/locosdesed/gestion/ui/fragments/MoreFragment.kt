package com.locodesed.gestion.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.android.material.card.MaterialCardView
import com.locodesed.gestion.R
import com.locodesed.gestion.ui.activities.*
import com.locodesed.gestion.ui.activities.PriceComparisonActivity // Asegurate de que la ruta sea correcta
import com.locodesed.gestion.utils.AnimationUtils.animatePress

class MoreFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_more, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // --- BOTÓN DEL COMPARADOR (SCRAPER) ---
        view.findViewById<MaterialCardView>(R.id.cardPriceProduct).setOnClickListener {
            it.animatePress()
            val intent = Intent(requireContext(), PriceComparisonActivity::class.java)
            startActivity(intent)
            requireActivity().overridePendingTransition(
                R.anim.slide_in_right,
                R.anim.slide_out_left
            )
        }

        // --- TUS BOTONES ANTERIORES ---
        view.findViewById<MaterialCardView>(R.id.cardCashRegister).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), CashRegisterActivity::class.java))
            requireActivity().overridePendingTransition(
                R.anim.slide_in_right,
                R.anim.slide_out_left
            )
        }

        view.findViewById<MaterialCardView>(R.id.cardSuppliers).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), SuppliersActivity::class.java))
            requireActivity().overridePendingTransition(
                R.anim.slide_in_right,
                R.anim.slide_out_left
            )
        }

        view.findViewById<MaterialCardView>(R.id.cardPurchases).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), PurchasesActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardWastes).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), WastesActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardValuation).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), InventoryValuationActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardComboSimulator).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), ComboSimulatorActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardDeliveryZones).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), DeliveryZonesActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardSettings).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }
    }
}