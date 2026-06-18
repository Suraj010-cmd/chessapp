package com.openchess

import android.app.Application
import android.content.Context
import com.openchess.app.util.Sfx

class AppContext : Application() {
    companion object {
        lateinit var app: Context
            private set
    }

    override fun onCreate() {
        super.onCreate()
        app = applicationContext
        Sfx.load(this)
    }
}
