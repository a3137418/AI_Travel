package com.example.gemini_travel

import android.app.Application
import androidx.multidex.MultiDexApplication
import com.google.firebase.FirebaseApp

class MyApplication : MultiDexApplication() {
    override fun onCreate() {
        super.onCreate()
        // Firebase 自動初始化
        FirebaseApp.initializeApp(this)
    }
}