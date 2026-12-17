package dev.kotodana.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.kotodana.android.service.ClipboardMonitorService
import dev.kotodana.android.service.PermissionHelper
import dev.kotodana.android.ui.MainScreen
import dev.kotodana.android.ui.theme.KotodanaTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KotodanaTheme {
                MainScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = KotodanaApp.instance
        app.clipboard.captureCurrentClipboard()
        if (app.prefs.settings.value.monitorEnabled && PermissionHelper.hasNotificationPermission(this)) {
            ClipboardMonitorService.start(this)
        }
    }
}
