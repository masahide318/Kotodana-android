package dev.kotodana.android.service

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import dev.kotodana.android.data.ClipItem
import dev.kotodana.android.data.ContentHash
import dev.kotodana.android.data.KotodanaRepository

class ClipboardController(
    private val context: Context,
    private val repository: KotodanaRepository
) {
    private val clipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    @Volatile
    private var lastSelfWriteHash: String? = null

    @Volatile
    private var lastSelfWriteAt: Long = 0L

    private val exclusion = ClipExclusion()

    fun writeText(text: String, label: String = "Kotodana") {
        lastSelfWriteHash = ContentHash.ofText(text)
        lastSelfWriteAt = System.currentTimeMillis()
        val clip = ClipData.newPlainText(label, text)
        clipboardManager.setPrimaryClip(clip)
    }

    /**
     * 現在のクリップボード内容を読み取り、履歴へ追加する。
     * 機密データや直前の自アプリ書き込みはスキップする。
     */
    fun captureCurrentClipboard(): ClipItem? {
        val text = readCurrentText() ?: return null
        val hash = ContentHash.ofText(text)
        if (exclusion.shouldSkip(hash)) return null
        val now = System.currentTimeMillis()
        if (hash == lastSelfWriteHash && (now - lastSelfWriteAt) < SELF_WRITE_IGNORE_MS) {
            return null
        }

        val sourcePkg = KotodanaAccessibilityService.lastForegroundPackage
            ?.takeIf { it != context.packageName }
        val sourceName = sourcePkg?.let { resolveAppName(it) }

        return repository.addHistoryText(
            text = text,
            sourcePackage = sourcePkg,
            sourceName = sourceName,
            now = now
        )
    }

    /**
     * 現在のクリップボード内容を、別の内容に変わるまで履歴へ追加しないようにする。
     * パスワード欄などで使われたコピーが、あとで別の画面を開いたときに保存されるのを防ぐ。
     */
    fun excludeCurrentClipboard() {
        readCurrentText()?.let { exclusion.exclude(ContentHash.ofText(it)) }
    }

    private fun readCurrentText(): String? {
        val clip = runCatching { clipboardManager.primaryClip }.getOrNull() ?: return null
        if (clip.itemCount == 0 || isSensitive(clip.description)) return null
        return runCatching { clip.getItemAt(0).coerceToText(context)?.toString() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    private fun isSensitive(description: ClipDescription?): Boolean {
        val extras = description?.extras ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)) return true
        }
        return extras.getBoolean("android.content.extra.IS_SENSITIVE", false)
    }

    private fun resolveAppName(packageName: String): String? {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info)?.toString()
        }.getOrNull()
    }

    companion object {
        private const val SELF_WRITE_IGNORE_MS = 1500L
    }
}
