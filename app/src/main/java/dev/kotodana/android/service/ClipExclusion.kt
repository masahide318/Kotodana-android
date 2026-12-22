package dev.kotodana.android.service

/** 履歴に残さないと決めたコピーを、クリップボードが別の内容に変わるまで除外し続ける。 */
internal class ClipExclusion {
    private var excludedHash: String? = null

    @Synchronized
    fun exclude(hash: String) {
        excludedHash = hash
    }

    @Synchronized
    fun shouldSkip(hash: String): Boolean {
        if (hash == excludedHash) return true
        excludedHash = null
        return false
    }
}
