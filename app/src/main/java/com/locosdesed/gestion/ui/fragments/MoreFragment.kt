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

        view.findViewById<MaterialCardView>(R.id.cardSuppliers).setOnClickListener {
            startActivity(Intent(requireContext(), SuppliersActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardPurchases).setOnClickListener {
            startActivity(Intent(requireContext(), PurchasesActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardWastes).setOnClickListener {
            startActivity(Intent(requireContext(), WastesActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardValuation).setOnClickListener {
            startActivity(Intent(requireContext(), InventoryValuationActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardDeliveryZones).setOnClickListener {
            startActivity(Intent(requireContext(), DeliveryZonesActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardSettings).setOnClickListener {
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }
        view.findViewById<MaterialCardView>(R.id.cardComboSimulator).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), ComboSimulatorActivity::class.java))
        }
        view.findViewById<MaterialCardView>(R.id.cardSuppliers).setOnClickListener {
            it.animatePress()
            startActivity(Intent(requireContext(), SuppliersActivity::class.java))
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
        }
    }
}