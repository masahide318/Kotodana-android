package dev.kotodana.android.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class KotodanaRepository(
    private val dataDir: File,
    private val maxHistoryCount: Int = DEFAULT_MAX_HISTORY
) {
    private val lock = Any()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val historyFile = File(dataDir, "history.json")
    private val snippetsFile = File(dataDir, "snippets.json")

    private val _history = MutableStateFlow<List<ClipItem>>(emptyList())
    val history: StateFlow<List<ClipItem>> = _history.asStateFlow()

    private val _folders = MutableStateFlow<List<SnippetFolder>>(emptyList())
    val folders: StateFlow<List<SnippetFolder>> = _folders.asStateFlow()

    private val _snippets = MutableStateFlow<List<Snippet>>(emptyList())
    val snippets: StateFlow<List<Snippet>> = _snippets.asStateFlow()

    init {
        dataDir.mkdirs()
        loadAll()
    }

    private fun loadAll() {
        synchronized(lock) {
            val loadedHistory = readJson<List<ClipItem>>(historyFile).orEmpty()
            _history.value = loadedHistory.take(maxHistoryCount)

            val loadedSnippets = readJson<SnippetStoreData>(snippetsFile)
            if (loadedSnippets != null) {
                val folders = loadedSnippets.folders.ifEmpty { listOf(defaultFolder()) }
                _folders.value = folders
                _snippets.value = loadedSnippets.snippets
            } else {
                _folders.value = listOf(defaultFolder())
                _snippets.value = emptyList()
                saveSnippetsLocked()
            }
        }
    }

    private fun defaultFolder(): SnippetFolder = SnippetFolder(name = "よく使う", colorIndex = 0)

    // MARK: - History

    fun addHistoryText(
        text: String,
        sourcePackage: String? = null,
        sourceName: String? = null,
        now: Long = System.currentTimeMillis()
    ): ClipItem? {
        if (text.isBlank() || text.length > MAX_TEXT_LENGTH) return null
        val hash = ContentHash.ofText(text)
        synchronized(lock) {
            val current = _history.value.toMutableList()
            val existingIndex = current.indexOfFirst { it.hash == hash }
            val result = if (existingIndex >= 0) {
                val existing = current.removeAt(existingIndex)
                existing.copy(
                    createdAt = now,
                    sourcePackage = sourcePackage ?: existing.sourcePackage,
                    sourceName = sourceName ?: existing.sourceName
                )
            } else {
                ClipItem(
                    text = text,
                    hash = hash,
                    sourcePackage = sourcePackage,
                    sourceName = sourceName,
                    createdAt = now
                )
            }
            current.add(0, result)
            val trimmed = if (current.size > maxHistoryCount) current.take(maxHistoryCount) else current
            _history.value = trimmed
            saveHistoryLocked()
            return result
        }
    }

    fun touchHistory(id: String, now: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val current = _history.value.toMutableList()
            val index = current.indexOfFirst { it.id == id }
            if (index < 0) return
            val item = current.removeAt(index).copy(createdAt = now)
            current.add(0, item)
            _history.value = current
            saveHistoryLocked()
        }
    }

    fun deleteHistory(id: String) {
        synchronized(lock) {
            val next = _history.value.filterNot { it.id == id }
            if (next.size == _history.value.size) return
            _history.value = next
            saveHistoryLocked()
        }
    }

    fun clearHistory() {
        synchronized(lock) {
            _history.value = emptyList()
            saveHistoryLocked()
        }
    }

    // MARK: - Folders & Snippets

    fun createFolder(name: String, colorIndex: Int = 0): SnippetFolder {
        synchronized(lock) {
            val folder = SnippetFolder(name = name.trim().ifEmpty { "名称未設定" }, colorIndex = colorIndex)
            _folders.value = _folders.value + folder
            saveSnippetsLocked()
            return folder
        }
    }

    fun updateFolder(id: String, name: String, colorIndex: Int) {
        synchronized(lock) {
            _folders.value = _folders.value.map {
                if (it.id == id) it.copy(name = name.trim().ifEmpty { "名称未設定" }, colorIndex = colorIndex) else it
            }
            saveSnippetsLocked()
        }
    }

    fun deleteFolder(id: String) {
        synchronized(lock) {
            val remainingFolders = _folders.value.filterNot { it.id == id }
            _folders.value = remainingFolders.ifEmpty { listOf(defaultFolder()) }
            _snippets.value = _snippets.value.filterNot { it.folderId == id }
            saveSnippetsLocked()
        }
    }

    fun createSnippet(
        folderId: String,
        title: String,
        content: String,
        now: Long = System.currentTimeMillis()
    ): Snippet {
        synchronized(lock) {
            val targetFolderId = if (_folders.value.any { it.id == folderId }) {
                folderId
            } else {
                _folders.value.first().id
            }
            val cleanTitle = title.trim().ifEmpty { deriveTitle(content) }
            val snippet = Snippet(
                folderId = targetFolderId,
                title = cleanTitle,
                content = content,
                updatedAt = now
            )
            _snippets.value = listOf(snippet) + _snippets.value
            saveSnippetsLocked()
            return snippet
        }
    }

    fun updateSnippet(
        id: String,
        folderId: String,
        title: String,
        content: String,
        now: Long = System.currentTimeMillis()
    ) {
        synchronized(lock) {
            val cleanTitle = title.trim().ifEmpty { deriveTitle(content) }
            _snippets.value = _snippets.value.map {
                if (it.id == id) {
                    it.copy(
                        folderId = folderId,
                        title = cleanTitle,
                        content = content,
                        updatedAt = now
                    )
                } else {
                    it
                }
            }
            saveSnippetsLocked()
        }
    }

    fun deleteSnippet(id: String) {
        synchronized(lock) {
            val next = _snippets.value.filterNot { it.id == id }
            if (next.size == _snippets.value.size) return
            _snippets.value = next
            saveSnippetsLocked()
        }
    }

    fun promoteHistoryToSnippet(clipId: String, folderId: String, title: String? = null): Snippet? {
        val clip = _history.value.firstOrNull { it.id == clipId } ?: return null
        return createSnippet(
            folderId = folderId,
            title = title ?: deriveTitle(clip.text),
            content = clip.text
        )
    }

    // MARK: - Search

    fun searchAll(query: String): List<ShelfCard> {
        val folderMap = _folders.value.associateBy { it.id }
        val matchedSnippets = _snippets.value.mapNotNull { snippet ->
            val folder = folderMap[snippet.folderId]
            val folderName = folder?.name ?: ""
            if (SearchMatcher.matches(query, snippet.title, snippet.content, folderName)) {
                ShelfCard.SnippetCard(
                    snippet = snippet,
                    folderName = folderName,
                    folderColorIndex = folder?.colorIndex ?: 0
                )
            } else {
                null
            }
        }
        val matchedHistory = _history.value.mapNotNull { clip ->
            if (SearchMatcher.matches(query, clip.text, clip.sourceName.orEmpty())) {
                ShelfCard.HistoryCard(clip)
            } else {
                null
            }
        }
        return matchedSnippets + matchedHistory
    }

    private fun deriveTitle(content: String): String {
        val firstLine = content.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "無題"
        return if (firstLine.length > 32) firstLine.take(32) + "…" else firstLine
    }

    // MARK: - Persistence

    private fun saveHistoryLocked() {
        writeAtomically(historyFile, json.encodeToString(_history.value))
    }

    private fun saveSnippetsLocked() {
        val data = SnippetStoreData(folders = _folders.value, snippets = _snippets.value)
        writeAtomically(snippetsFile, json.encodeToString(data))
    }

    private fun writeAtomically(target: File, content: String) {
        runCatching {
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeText(content, Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
                temp.delete()
            }
        }
    }

    private inline fun <reified T> readJson(file: File): T? {
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<T>(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    companion object {
        const val DEFAULT_MAX_HISTORY = 300
        const val MAX_TEXT_LENGTH = 500_000
    }
}
