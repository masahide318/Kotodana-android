package dev.kotodana.android.ime

import android.app.KeyguardManager
import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.kotodana.android.KotodanaApp
import dev.kotodana.android.MainActivity
import dev.kotodana.android.overlay.OverlayLifecycleOwner
import dev.kotodana.android.ui.theme.KotodanaTheme

/**
 * 履歴・スニペットを並べるだけのキーボード。
 * ユーザー補助を使わずに、選んだテキストを入力欄へ直接入力して元のキーボードへ戻る。
 */
class KotodanaInputMethodService : InputMethodService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val returnRunnable = Runnable { returnToPreviousKeyboard() }
    private lateinit var lifecycleOwner: OverlayLifecycleOwner

    /** 入力してから元のキーボードへ戻るまでの間の連続タップによる二重入力を防ぐ */
    private var isReturning = false

    /** 端末のロック中は、認証前に履歴やスニペットを見せない */
    private var isDeviceLocked by mutableStateOf(true)

    override fun onCreate() {
        super.onCreate()
        lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }
    }

    override fun onCreateInputView(): View {
        // Compose はウィンドウのルートから Owner を探すため、decorView にも設定する
        window.window?.let { imeWindow ->
            val decor = imeWindow.decorView
            decor.setViewTreeLifecycleOwner(lifecycleOwner)
            decor.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            // ナビゲーションバーの切り替えボタンが背景に埋もれないよう明暗を合わせる
            val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            WindowCompat.getInsetsController(imeWindow, decor).isAppearanceLightNavigationBars =
                nightMode != Configuration.UI_MODE_NIGHT_YES
        }
        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                KotodanaTheme {
                    KeyboardShelfContent(
                        repository = KotodanaApp.instance.repository,
                        isDeviceLocked = isDeviceLocked,
                        onReturn = { returnToPreviousKeyboard() },
                        onOpenManager = { openManager() },
                        onInputText = { text, historyId -> inputText(text, historyId) },
                        onCopyText = { text, historyId -> copyText(text, historyId) }
                    )
                }
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        isDeviceLocked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (restarting) return
        mainHandler.removeCallbacks(returnRunnable)
        isReturning = false
        // 選択中のキーボードはクリップボードを読めるので、最新のコピーを取り込む
        val clipboard = KotodanaApp.instance.clipboard
        val isPrivate = info != null && isPrivateInputField(info.inputType, info.imeOptions)
        when {
            isPrivate -> clipboard.excludeCurrentClipboard()
            !isDeviceLocked -> clipboard.captureCurrentClipboard()
        }
    }

    // 文字を打つ代わりではなく棚なので、物理キーボードの接続中でも表示する
    override fun onEvaluateInputViewShown(): Boolean {
        super.onEvaluateInputViewShown()
        return true
    }

    // 横画面でも入力先のアプリを隠さない
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onDestroy() {
        mainHandler.removeCallbacks(returnRunnable)
        lifecycleOwner.onDestroy()
        super.onDestroy()
    }

    private fun inputText(text: String, historyId: String?) {
        if (isReturning) return
        val committed = currentInputConnection?.commitText(text, 1) == true
        if (!committed) {
            copyText(text, historyId)
            return
        }
        isReturning = true
        historyId?.let { KotodanaApp.instance.repository.touchHistory(it) }
        // commitText は非同期で届くため、入力先が受け取るのを少し待ってから切り替える
        mainHandler.postDelayed(returnRunnable, RETURN_DELAY_MS)
    }

    private fun copyText(text: String, historyId: String?) {
        historyId?.let { KotodanaApp.instance.repository.touchHistory(it) }
        KotodanaApp.instance.clipboard.writeText(text)
        Toast.makeText(this, "コピーしました", Toast.LENGTH_SHORT).show()
    }

    private fun returnToPreviousKeyboard() {
        mainHandler.removeCallbacks(returnRunnable)
        // 切り替えが済むまでのタップを無視する。解除は次の onStartInputView で行う
        isReturning = true
        if (switchToPreviousInputMethod()) return
        if (switchToNextInputMethod(false)) return
        isReturning = false
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    private fun openManager() {
        requestHideSelf(0)
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private companion object {
        const val RETURN_DELAY_MS = 100L
    }
}
