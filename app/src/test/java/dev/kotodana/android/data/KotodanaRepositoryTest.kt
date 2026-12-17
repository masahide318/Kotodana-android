package dev.kotodana.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class KotodanaRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addHistoryDeduplicatesAndMovesToTop() {
        val repo = KotodanaRepository(tempFolder.newFolder("data1"), maxHistoryCount = 3)
        repo.addHistoryText("first", now = 1000)
        repo.addHistoryText("second", now = 2000)
        repo.addHistoryText("first", now = 3000)

        val items = repo.history.value
        assertEquals(2, items.size)
        assertEquals("first", items[0].text)
        assertEquals(3000, items[0].createdAt)
        assertEquals("second", items[1].text)
    }

    @Test
    fun addHistorySkipsBlankAndRespectsMaxCount() {
        val repo = KotodanaRepository(tempFolder.newFolder("data2"), maxHistoryCount = 2)
        assertNull(repo.addHistoryText("   \n\t "))
        repo.addHistoryText("one", now = 1)
        repo.addHistoryText("two", now = 2)
        repo.addHistoryText("three", now = 3)

        assertEquals(listOf("three", "two"), repo.history.value.map { it.text })
    }

    @Test
    fun searchMatchesCaseAndWidthInsensitiveWithSnippetsFirst() {
        val repo = KotodanaRepository(tempFolder.newFolder("data3"))
        val folder = repo.folders.value.first()
        repo.createSnippet(folder.id, "挨拶メール", "お世話になっております。ＡＢＣ株式会社です。")
        repo.addHistoryText("abc テスト メモ")

        val results = repo.searchAll("ＡＢＣ")
        assertEquals(2, results.size)
        assertTrue(results[0] is ShelfCard.SnippetCard)
        assertTrue(results[1] is ShelfCard.HistoryCard)

        val multiToken = repo.searchAll("挨拶 abc")
        assertEquals(1, multiToken.size)
        assertTrue(multiToken[0] is ShelfCard.SnippetCard)
    }

    @Test
    fun persistsAndReloadsFromDisk() {
        val dir = tempFolder.newFolder("data4")
        val repo1 = KotodanaRepository(dir)
        val workFolder = repo1.createFolder("仕事", colorIndex = 2)
        val snippet = repo1.createSnippet(workFolder.id, "署名", "高畑")
        val clip = repo1.addHistoryText("コピーしたテキスト")
        assertNotNull(clip)

        val repo2 = KotodanaRepository(dir)
        assertEquals(2, repo2.folders.value.size)
        assertEquals(1, repo2.snippets.value.size)
        assertEquals(snippet.id, repo2.snippets.value.first().id)
        assertEquals(1, repo2.history.value.size)
        assertEquals("コピーしたテキスト", repo2.history.value.first().text)
    }
}
