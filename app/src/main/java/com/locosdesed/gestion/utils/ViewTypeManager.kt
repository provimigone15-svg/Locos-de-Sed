package com.locodesed.gestion.utils

import android.content.Context

object ViewTypeManager {
    private const val PREFS_NAME = "view_type_prefs"
    private const val KEY_INVENTORY = "inventory_view_type"
    private const val KEY_COMBOS = "combos_view_type"

    fun getInventoryViewType(context: Context): ViewType {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getString(KEY_INVENTORY, ViewType.CARD.name)
        return try {
            ViewType.valueOf(value ?: ViewType.CARD.name)
        } catch (e: Exception) {
            ViewType.CARD
        }
    }

    fun saveInventoryViewType(context: Context, viewType: ViewType) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_INVENTORY, viewType.name).apply()
    }

    fun getCombosViewType(context: Context): ViewType {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getString(KEY_COMBOS, ViewType.CARD.name)
        return try {
            ViewType.valueOf(value ?: ViewType.CARD.name)
        } catch (e: Exception) {
            ViewType.CARD
        }
    }

    fun saveCombosViewType(context: Context, viewType: ViewType) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_COMBOS, viewType.name).apply()
    }
}