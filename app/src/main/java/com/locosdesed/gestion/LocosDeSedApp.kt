package com.locodesed.gestion

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class LocosDeSedApp : Application() {

    companion object {
        private const val TAG = "LocosDeSedApp"
    }

    override fun onCreate() {
        super.onCreate()

        try {
            // 🔥 INICIALIZAR FIREBASE
            FirebaseApp.initializeApp(this)
            Log.d(TAG, "✅ Firebase inicializado en Application")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error inicializando Firebase: ${e.message}", e)
        }
    }
}