package dev.kotodana.android.service

import android.app.Activity
import android.os.Bundle

/**
 * クイック設定タイルからシェルフを開くための、何も表示しない中継用 Activity。
 * パネルを閉じるには TileService から Activity を起動する必要があるため、これを経由する。
 */
class OpenShelfActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ClipboardMonitorService.start(this, ClipboardMonitorService.ACTION_OPEN_SHELF)
        finish()
    }
}
