package com.sensupie.app

import android.app.Application
import com.sensupie.app.data.PieStateRepository

class SensuApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PieStateRepository.init(this)
    }
}
