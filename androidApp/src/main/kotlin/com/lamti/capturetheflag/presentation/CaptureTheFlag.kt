package com.lamti.capturetheflag.presentation

import android.app.Application
import android.content.pm.ApplicationInfo
import com.lamti.capturetheflag.di.initKoin
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import org.koin.android.ext.koin.androidContext

class CaptureTheFlag : Application() {

    override fun onCreate() {
        super.onCreate()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) Napier.base(DebugAntilog())
        initKoin { androidContext(this@CaptureTheFlag) }
    }
}
