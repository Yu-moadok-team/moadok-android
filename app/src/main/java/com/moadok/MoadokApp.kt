package com.moadok

import android.app.Application
import com.moadok.di.AppContainer

class MoadokApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
