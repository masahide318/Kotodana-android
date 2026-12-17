package dev.kotodana.android.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val monitorEnabled: Boolean = true,
    val edgeHandleEnabled: Boolean = true,
    val edgeHandleOnRight: Boolean = true,
    val edgeHandleYFraction: Float = 0.55f
)

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("kotodana_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings = AppSettings(
        monitorEnabled = prefs.getBoolean(KEY_MONITOR_ENABLED, true),
        edgeHandleEnabled = prefs.getBoolean(KEY_EDGE_HANDLE_ENABLED, true),
        edgeHandleOnRight = prefs.getBoolean(KEY_EDGE_HANDLE_ON_RIGHT, true),
        edgeHandleYFraction = prefs.getFloat(KEY_EDGE_HANDLE_Y_FRACTION, 0.55f).coerceIn(0.15f, 0.85f)
    )

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putBoolean(KEY_MONITOR_ENABLED, next.monitorEnabled)
            .putBoolean(KEY_EDGE_HANDLE_ENABLED, next.edgeHandleEnabled)
            .putBoolean(KEY_EDGE_HANDLE_ON_RIGHT, next.edgeHandleOnRight)
            .putFloat(KEY_EDGE_HANDLE_Y_FRACTION, next.edgeHandleYFraction.coerceIn(0.15f, 0.85f))
            .apply()
    }

    companion object {
        private const val KEY_MONITOR_ENABLED = "monitor_enabled"
        private const val KEY_EDGE_HANDLE_ENABLED = "edge_handle_enabled"
        private const val KEY_EDGE_HANDLE_ON_RIGHT = "edge_handle_on_right"
        private const val KEY_EDGE_HANDLE_Y_FRACTION = "edge_handle_y_fraction"
    }
}
