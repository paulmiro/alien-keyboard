package de.paulmiro.alienkeyboard

import android.app.Application
import de.paulmiro.alienkeyboard.util.ErrorLog

class AlienKeyboardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ErrorLog.init(this)
    }
}
