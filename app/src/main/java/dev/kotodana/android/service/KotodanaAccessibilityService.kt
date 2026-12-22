package dev.kotodana.android.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

class KotodanaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        updateKeyboardVisibility()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            updateKeyboardVisibility()
        }
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastForegroundPackage = pkg
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) {
            instance = null
            // OFF 後に古いアプリ名が履歴のコピー元として残らないようにする
            lastForegroundPackage = null
        }
        setKeyboardVisible(false)
        super.onDestroy()
    }

    private fun updateKeyboardVisibility() {
        val visible = runCatching {
            windows?.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } == true
        }.getOrDefault(false)
        setKeyboardVisible(visible)
    }

    private fun setKeyboardVisible(visible: Boolean) {
        if (isKeyboardVisible == visible) return
        isKeyboardVisible = visible
        onKeyboardVisibilityChanged?.invoke(visible)
    }

    /**
     * 現在フォーカスされている入力欄に対して ACTION_PASTE を実行する。
     * 成功したら true、入力欄が見つからない・非対応なら false を返す。
     */
    fun performPasteOnFocusedInput(): Boolean {
        val target = findFocusedEditableNode() ?: return false
        return runCatching {
            target.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }.getOrDefault(false)
    }

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        val activeRoot = rootInActiveWindow
        if (activeRoot != null && activeRoot.packageName?.toString() != packageName) {
            activeRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { focused ->
                if (focused.isEditable) return focused
            }
        }

        val allWindows = windows ?: return null
        for (window in allWindows) {
            if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = window.root ?: continue
            if (root.packageName?.toString() == packageName) continue
            root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { focused ->
                if (focused.isEditable) return focused
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: KotodanaAccessibilityService? = null
            private set

        @Volatile
        var lastForegroundPackage: String? = null
            private set

        @Volatile
        var isKeyboardVisible: Boolean = false
            private set

        @Volatile
        var onKeyboardVisibilityChanged: ((Boolean) -> Unit)? = null

        val isConnected: Boolean
            get() = instance != null
    }
}
