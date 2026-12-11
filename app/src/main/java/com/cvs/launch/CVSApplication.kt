package com.cvs.launch

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

class CVSApplication : Application() {

    override fun attachBaseContext(base: Context) {
        // Do NOT access AppPrefs here - it requires a fully initialized Context
        // Language will be applied in MainActivity.attachBaseContext instead
        super.attachBaseContext(base)
    }

    override fun onCreate() {
        super.onCreate()
        // AppPrefs can be safely initialized here if needed
    }
}
