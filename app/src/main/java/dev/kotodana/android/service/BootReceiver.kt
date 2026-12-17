package dev.kotodana.android.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.kotodana.android.KotodanaApp

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (KotodanaApp.instance.prefs.settings.value.monitorEnabled) {
            ClipboardMonitorService.start(context)
        }
    }
}
