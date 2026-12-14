package com.example.musicplayer

import android.app.Application
import com.example.musicplayer.di.AppContainer

class MusicPlayerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
