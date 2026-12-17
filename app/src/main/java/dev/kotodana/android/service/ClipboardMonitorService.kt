package dev.kotodana.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.kotodana.android.KotodanaApp
import dev.kotodana.android.MainActivity
import dev.kotodana.android.R
import dev.kotodana.android.overlay.OverlayShelfManager

import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicBoolean

class ClipboardMonitorService : Service() {

    private lateinit var clipboardManager: ClipboardManager
    private lateinit var overlayManager: OverlayShelfManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val logWatcherRunning = AtomicBoolean(false)
    private var logWatcherThread: Thread? = null
    private var logcatProcess: Process? = null

    @Volatile
    private var lastTriggerAt: Long = 0L

    private val clipChangedListener = ClipboardManager.OnPrimaryClipChangedListener {
        mainHandler.post {
            KotodanaApp.instance.clipboard.captureCurrentClipboard()
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        overlayManager = OverlayShelfManager(this)
        createNotificationChannel()
        startAsForeground()
        clipboardManager.addPrimaryClipChangedListener(clipChangedListener)
        KotodanaApp.instance.clipboard.captureCurrentClipboard()
        KotodanaAccessibilityService.onKeyboardVisibilityChanged = {
            mainHandler.post { syncOverlayHandle() }
        }
        startLogcatClipboardWatcherIfPermitted()
        syncOverlayHandle()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startLogcatClipboardWatcherIfPermitted()
        when (intent?.action) {
            ACTION_TOGGLE_SHELF -> overlayManager.toggleShelf()
            ACTION_OPEN_SHELF -> overlayManager.showShelf()
            ACTION_CLOSE_SHELF -> overlayManager.hideShelf()
            ACTION_SYNC_SETTINGS -> syncOverlayHandle()
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            else -> syncOverlayHandle()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        stopLogcatClipboardWatcher()
        KotodanaAccessibilityService.onKeyboardVisibilityChanged = null
        runCatching { clipboardManager.removePrimaryClipChangedListener(clipChangedListener) }
        overlayManager.destroy()
        super.onDestroy()
    }

    /**
     * Android 10+ ではバックグラウンドの OnPrimaryClipChangedListener がブロックされ、
     * ClipboardService が logcat に拒否ログを出力する。
     * READ_LOGS が許可されていればその瞬間を検知し、一瞬フォーカスを取得して履歴を保存する。
     */
    private fun startLogcatClipboardWatcherIfPermitted() {
        if (!PermissionHelper.hasReadLogsPermission(this)) return
        if (!logWatcherRunning.compareAndSet(false, true)) return

        val denialMarker = "Denying clipboard access to $packageName"
        logWatcherThread = Thread {
            try {
                val process = ProcessBuilder("logcat", "-T", "1", "ClipboardService:E", "*:S")
                    .redirectErrorStream(true)
                    .start()
                logcatProcess = process
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    while (logWatcherRunning.get()) {
                        val line = reader.readLine() ?: break
                        if (line.contains(denialMarker)) {
                            val now = System.currentTimeMillis()
                            if (now - lastTriggerAt >= TRIGGER_DEBOUNCE_MS) {
                                lastTriggerAt = now
                                mainHandler.post {
                                    overlayManager.captureClipboardWithBriefFocus()
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // プロセス停止・権限なし時は静かに終了
            } finally {
                logWatcherRunning.set(false)
            }
        }.apply {
            name = "KotodanaClipboardLogWatcher"
            isDaemon = true
            start()
        }
    }

    private fun stopLogcatClipboardWatcher() {
        logWatcherRunning.set(false)
        runCatching { logcatProcess?.destroy() }
        logcatProcess = null
        logWatcherThread?.interrupt()
        logWatcherThread = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun syncOverlayHandle() {
        val settings = KotodanaApp.instance.prefs.settings.value
        val keyboardOk = !settings.edgeHandleOnlyWithKeyboard || KotodanaAccessibilityService.isKeyboardVisible
        if (settings.edgeHandleEnabled && keyboardOk && Settings.canDrawOverlays(this)) {
            overlayManager.showEdgeHandle(
                onRight = settings.edgeHandleOnRight,
                yFraction = settings.edgeHandleYFraction
            )
        } else {
            overlayManager.hideEdgeHandle()
        }
    }

    private fun startAsForeground() {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openShelfIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ClipboardMonitorService::class.java).setAction(ACTION_OPEN_SHELF),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.kotodana_notification)
            .setContentTitle("Kotodana 常駐中")
            .setContentText("クリップボード履歴の記録とシェルフ呼び出し待機中")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(R.drawable.kotodana_notification, "シェルフを開く", openShelfIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "kotodana_monitor"
        private const val NOTIFICATION_ID = 1001
        private const val TRIGGER_DEBOUNCE_MS = 500L

        const val ACTION_START = "dev.kotodana.android.action.START"
        const val ACTION_STOP = "dev.kotodana.android.action.STOP"
        const val ACTION_TOGGLE_SHELF = "dev.kotodana.android.action.TOGGLE_SHELF"
        const val ACTION_OPEN_SHELF = "dev.kotodana.android.action.OPEN_SHELF"
        const val ACTION_CLOSE_SHELF = "dev.kotodana.android.action.CLOSE_SHELF"
        const val ACTION_SYNC_SETTINGS = "dev.kotodana.android.action.SYNC_SETTINGS"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, action: String = ACTION_START) {
            val intent = Intent(context, ClipboardMonitorService::class.java).setAction(action)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ClipboardMonitorService::class.java))
        }
    }
}
