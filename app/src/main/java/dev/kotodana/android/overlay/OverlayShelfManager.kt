package dev.kotodana.android.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.kotodana.android.KotodanaApp
import dev.kotodana.android.MainActivity
import dev.kotodana.android.service.KotodanaAccessibilityService
import dev.kotodana.android.ui.theme.KotodanaTheme
import kotlin.math.abs

class OverlayShelfManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var edgeHandleView: View? = null
    private var edgeHandleParams: WindowManager.LayoutParams? = null
    private var edgeHandleShowingOnRight: Boolean? = null

    private var shelfView: ComposeView? = null
    private var shelfParams: WindowManager.LayoutParams? = null
    private var shelfLifecycleOwner: OverlayLifecycleOwner? = null
    private var isCapturingClipboard: Boolean = false

    val isShelfShowing: Boolean
        get() = shelfView != null

    /**
     * Android 10+ のバックグラウンドクリップボード制限を回避するため、
     * 1x1 の透明オーバーレイで一瞬だけフォーカスを取得してクリップボードを読み取る。
     */
    fun captureClipboardWithBriefFocus(onDone: (() -> Unit)? = null) {
        if (!Settings.canDrawOverlays(context)) {
            KotodanaApp.instance.clipboard.captureCurrentClipboard()
            onDone?.invoke()
            return
        }
        if (isCapturingClipboard) {
            onDone?.invoke()
            return
        }
        isCapturingClipboard = true

        val probe = View(context).apply { alpha = 0f }
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        var finished = false
        val finish: (Boolean) -> Unit = { shouldRead ->
            if (!finished) {
                finished = true
                if (shouldRead) {
                    KotodanaApp.instance.clipboard.captureCurrentClipboard()
                }
                runCatching { windowManager.removeView(probe) }
                isCapturingClipboard = false
                onDone?.invoke()
            }
        }

        probe.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
            if (hasFocus && !finished) {
                mainHandler.post { finish(true) }
            }
        }

        runCatching {
            windowManager.addView(probe, params)
            mainHandler.postDelayed({ finish(true) }, 350L)
        }.onFailure {
            finish(false)
        }
    }

    fun toggleShelf() {
        if (isShelfShowing) hideShelf() else showShelf()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showEdgeHandle(onRight: Boolean, yFraction: Float) {
        if (!Settings.canDrawOverlays(context)) return
        if (edgeHandleView != null && edgeHandleShowingOnRight == onRight) return
        hideEdgeHandle()

        val density = context.resources.displayMetrics.density
        val screenHeight = context.resources.displayMetrics.heightPixels
        val widthPx = (18 * density).toInt()
        val heightPx = (68 * density).toInt()
        val pillWidthPx = (6 * density).toInt()
        val pillHeightPx = (48 * density).toInt()

        val container = FrameLayout(context)
        val pill = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 999f
                setColor(0xAA2F5D50.toInt())
            }
        }
        val pillParams = FrameLayout.LayoutParams(pillWidthPx, pillHeightPx).apply {
            gravity = (if (onRight) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            marginEnd = if (onRight) (3 * density).toInt() else 0
            marginStart = if (onRight) 0 else (3 * density).toInt()
        }
        container.addView(pill, pillParams)

        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (onRight) Gravity.END else Gravity.START)
            x = 0
            y = (screenHeight * yFraction.coerceIn(0.15f, 0.85f)).toInt() - (heightPx / 2)
        }

        var downRawY = 0f
        var startY = 0
        var moved = false
        val touchSlop = 10 * density

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawY = event.rawY
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - downRawY
                    if (abs(dy) > touchSlop) moved = true
                    if (moved) {
                        val minY = (screenHeight * 0.12f).toInt()
                        val maxY = (screenHeight * 0.85f).toInt()
                        params.y = (startY + dy.toInt()).coerceIn(minY, maxY)
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        val nextFraction = ((params.y + heightPx / 2f) / screenHeight.toFloat())
                            .coerceIn(0.15f, 0.85f)
                        KotodanaApp.instance.prefs.update { it.copy(edgeHandleYFraction = nextFraction) }
                    } else {
                        toggleShelf()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(container, params)
            edgeHandleView = container
            edgeHandleParams = params
            edgeHandleShowingOnRight = onRight
        }
    }

    fun hideEdgeHandle() {
        edgeHandleView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        edgeHandleView = null
        edgeHandleParams = null
        edgeHandleShowingOnRight = null
    }

    fun showShelf() {
        if (!Settings.canDrawOverlays(context)) {
            Toast.makeText(context, "他のアプリの上に表示する権限を許可してください", Toast.LENGTH_SHORT).show()
            return
        }
        if (isShelfShowing) return

        // 開いた瞬間の最新クリップボードも取り込む（一瞬フォーカスで確実に取得）
        captureClipboardWithBriefFocus {
            if (!isShelfShowing) {
                showShelfInternal()
            }
        }
    }

    private fun showShelfInternal() {
        if (!Settings.canDrawOverlays(context) || isShelfShowing) return

        val lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }
        shelfLifecycleOwner = lifecycleOwner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setContent {
                KotodanaTheme {
                    ShelfOverlayContent(
                        repository = KotodanaApp.instance.repository,
                        onDismiss = { hideShelf() },
                        onRequestFocusable = { focusable -> setShelfFocusable(focusable) },
                        onPasteText = { text, historyId ->
                            handlePaste(text, historyId)
                        },
                        onCopyText = { text, historyId ->
                            handleCopyOnly(text, historyId)
                        },
                        onOpenManager = {
                            hideShelf()
                            val intent = Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    )
                }
            }
        }

        runCatching {
            windowManager.addView(composeView, params)
            shelfView = composeView
            shelfParams = params
        }.onFailure {
            lifecycleOwner.onDestroy()
            shelfLifecycleOwner = null
        }
    }

    fun hideShelf() {
        shelfView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        shelfLifecycleOwner?.onDestroy()
        shelfView = null
        shelfParams = null
        shelfLifecycleOwner = null
    }

    fun destroy() {
        hideShelf()
        hideEdgeHandle()
    }

    private fun setShelfFocusable(focusable: Boolean) {
        val view = shelfView ?: return
        val params = shelfParams ?: return
        val nextFlags = if (focusable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (nextFlags == params.flags) return
        params.flags = nextFlags
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun handlePaste(text: String, historyId: String?) {
        if (historyId != null) {
            KotodanaApp.instance.repository.touchHistory(historyId)
        }
        KotodanaApp.instance.clipboard.writeText(text)
        hideShelf()

        val accessibility = KotodanaAccessibilityService.instance
        if (accessibility == null) {
            Toast.makeText(context, "コピーしました（自動貼り付けにはユーザー補助をON）", Toast.LENGTH_SHORT).show()
            return
        }

        // シェルフが完全に閉じて元のアプリへフォーカスが戻るのを少し待つ
        mainHandler.postDelayed({
            val pasted = accessibility.performPasteOnFocusedInput()
            if (!pasted) {
                Toast.makeText(context, "クリップボードにコピーしました", Toast.LENGTH_SHORT).show()
            }
        }, 120L)
    }

    private fun handleCopyOnly(text: String, historyId: String?) {
        if (historyId != null) {
            KotodanaApp.instance.repository.touchHistory(historyId)
        }
        KotodanaApp.instance.clipboard.writeText(text)
        hideShelf()
        Toast.makeText(context, "コピーしました", Toast.LENGTH_SHORT).show()
    }
}
