package dev.kotodana.android.data

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.text.Normalizer
import java.util.UUID

@Serializable
data class ClipItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val hash: String,
    val sourcePackage: String? = null,
    val sourceName: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SnippetFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorIndex: Int = 0
)

@Serializable
data class Snippet(
    val id: String = UUID.randomUUID().toString(),
    val folderId: String,
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class SnippetStoreData(
    val folders: List<SnippetFolder> = emptyList(),
    val snippets: List<Snippet> = emptyList()
)

object ContentHash {
    fun ofText(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("text:".toByteArray(Charsets.UTF_8))
        digest.update(text.toByteArray(Charsets.UTF_8))
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

object SearchMatcher {
    private val whitespaceRegex = Regex("\\s+")

    private fun normalize(value: String): String {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase()
    }

    /**
     * 空白区切りの全トークンを含むか（大文字小文字・全角半角を区別しない）。
     */
    fun matches(query: String, vararg fields: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val tokens = normalize(trimmed).split(whitespaceRegex).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        val combined = fields.joinToString("\n") { normalize(it) }
        return tokens.all { token -> combined.contains(token) }
    }
}

sealed interface ShelfCard {
    val stableId: String
    val textToPaste: String

    data class SnippetCard(
        val snippet: Snippet,
        val folderName: String,
        val folderColorIndex: Int
    ) : ShelfCard {
        override val stableId: String = "snippet:${snippet.id}"
        override val textToPaste: String = snippet.content
    }

    data class HistoryCard(
        val clip: ClipItem
    ) : ShelfCard {
        override val stableId: String = "clip:${clip.id}"
        override val textToPaste: String = clip.text
    }
}
