package com.daisuco.co

import android.app.Application
import com.daisuco.co.adapt.Learning
import com.daisuco.co.util.CrashLog
import com.daisuco.co.util.Prefs

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        CrashLog.init(this)
        Learning.init(this)
        CrashLog.installDefaultHandler()
    }
}
