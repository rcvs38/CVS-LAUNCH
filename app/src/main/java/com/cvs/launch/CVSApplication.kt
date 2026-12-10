package com.cvs.launch

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

class CVSApplication : Application() {

    override fun attachBaseContext(base: Context) {
        val language = base.getSharedPreferences("cvs_launcher_prefs", Context.MODE_PRIVATE)
            .getString("language", "tr") ?: "tr"
        val locale = if (language == "de") Locale.GERMANY else Locale("tr", "TR")
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        super.attachBaseContext(base.createConfigurationContext(config))
    }
}
