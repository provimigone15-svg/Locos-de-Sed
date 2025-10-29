package com.locodesed.gestion

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

class LocosDeSedApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Cargar tema guardado
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val themeMode = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(themeMode)
    }
}