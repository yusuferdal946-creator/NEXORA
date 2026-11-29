package dev.zeka.app

import android.app.Application

/** Uygulama giriş noktası; bağımlılık kabını oluşturur. */
class NEXORAApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
