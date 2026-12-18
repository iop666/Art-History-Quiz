package com.arthistoryquiz.app

import android.app.Application

class ArtHistoryQuizApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}
