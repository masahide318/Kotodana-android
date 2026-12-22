package dev.kotodana.android.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val monitorEnabled: Boolean = true
)

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("kotodana_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings = AppSettings(
        monitorEnabled = prefs.getBoolean(KEY_MONITOR_ENABLED, true)
    )

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putBoolean(KEY_MONITOR_ENABLED, next.monitorEnabled)
            .apply()
    }

    companion object {
        private const val KEY_MONITOR_ENABLED = "monitor_enabled"
    }
}
