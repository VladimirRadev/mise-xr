package com.vladimirradev.mise.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.vladimirradev.mise.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
