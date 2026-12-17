package dev.kotodana.android

import android.app.Application
import dev.kotodana.android.data.AppPrefs
import dev.kotodana.android.data.KotodanaRepository
import dev.kotodana.android.service.ClipboardController
import java.io.File

class KotodanaApp : Application() {
    lateinit var repository: KotodanaRepository
        private set
    lateinit var prefs: AppPrefs
        private set
    lateinit var clipboard: ClipboardController
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = KotodanaRepository(File(filesDir, "kotodana"))
        prefs = AppPrefs(this)
        clipboard = ClipboardController(this, repository)
    }

    companion object {
        lateinit var instance: KotodanaApp
            private set
    }
}
