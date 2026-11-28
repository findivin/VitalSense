package com.example.chs

import android.app.Application
import com.example.chs.di.AppContainer
import com.example.chs.di.DefaultAppContainer

class CHSApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
