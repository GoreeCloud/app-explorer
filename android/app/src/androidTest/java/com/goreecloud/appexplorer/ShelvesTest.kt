package com.goreecloud.appexplorer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.goreecloud.appexplorer.engine.Entry
import com.goreecloud.appexplorer.engine.Languages
import com.goreecloud.appexplorer.engine.Listed
import com.goreecloud.appexplorer.engine.RecordReader
import com.goreecloud.appexplorer.engine.StrictJson
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The real database of Android, with made-up apps. It never touches the lists of an installed App Explorer. */
class ShelvesTest {
    private val outside = ApplicationProvider.getApplicationContext<Context>()
    private val context = object : android.content.ContextWrapper(outside) {
        override fun getDatabasePath(name: String) = outside.getDatabasePath("test-$name")
    }
    private val languages = Languages(listOf("en-US"))
    private val now = System.currentTimeMillis()
    private lateinit var shelves: Shelves

    @Before fun begin() { outside.deleteDatabase("test-lists.db"); shelves = Shelves(context, PhoneKind(36, listOf("arm64-v8a"), languages)) }
    @After fun end() { shelves.close(); outside.deleteDatabase("test-lists.db") }

    private fun entry(time: Long) = Entry(time, 0, Listed("/index-v2.json", 1, "0".repeat(64), 1), emptyMap(), "a".repeat(64))
    private fun app(name: String, code: Long, hash: Char, more: String = "", permissions: String = "", group: String = "Internet") = StrictJson.parse(
        ("""{"metadata":{"added":${now - 1000},"lastUpdated":${now - 1000},"name":{"en-US":"$name"},"summary":{"en-US":"Does $name things"},"categories":["$group"]},"versions":{"${hash.toString().repeat(64)}":{"added":1,"file":{"name":"/a.apk","sha256":"${hash.toString().repeat(64)}","size":1000},""" +
            """"manifest":{"versionName":"$code","versionCode":$code,"signer":{"sha256":["${"e".repeat(64)}"]}$permissions}$more}}}""").toByteArray())
    private fun put(source: String, id: String, json: com.google.gson.JsonObject, time: Long = now - 5000, fresh: Boolean = true) =
        shelves.change(source, fresh, entry(time)) { it.put(id, json, RecordReader(languages).read(id, json)) }

    @Test fun showsOneAppOnceAndTheBestSourceFirst() {
        put("IzzyOnDroid", "a.one", app("Lantern", 2, '1'))
        put("FDroid", "a.one", app("Lantern", 1, '2'))
        val card = shelves.search("lant", Filters(), now).single()
        assertEquals("FDroid", card.source)
        assertEquals(1, card.others)
        assertEquals(listOf("FDroid", "IzzyOnDroid"), shelves.everywhere("a.one", now).map { it.first })
        assertEquals(1, shelves.count(now))
        assertEquals("a.one", shelves.group(listOf("Internet"), now).single().id)
        assertTrue(shelves.group(listOf("Games"), now).isEmpty())
    }

    @Test fun hidesQuietSourcesSourcesThatAreOffAndContradictions() {
        put("KDE", "a.one", app("Lantern", 1, '1'), now - 31 * 86_400_000L)
        assertEquals("quiet for more than 30 days", 0, shelves.count(now))
        put("KDE", "a.one", app("Lantern", 1, '1'), now - 29 * 86_400_000L)
        assertEquals(1, shelves.count(now))
        shelves.use("KDE", false)
        assertEquals(0, shelves.count(now))
        shelves.use("KDE", true)
        shelves.problem("KDE", "CONTRADICTION")
        assertEquals(0, shelves.count(now))
        shelves.checked("KDE", now)
        assertEquals(1, shelves.count(now))
    }

    @Test fun nothingStaysWhenAChangeFails() {
        put("KDE", "a.one", app("Lantern", 1, '1'))
        try { shelves.change("KDE", true, entry(now)) { it.put("a.two", app("Two", 1, '2'), null); error("broken list") } } catch (_: IllegalStateException) { }
        assertEquals("a.one", shelves.search("lantern", Filters(), now).single().id)
        assertEquals(now - 5000, shelves.accepted("KDE")!!.timestamp)
    }

    @Test fun aDifferenceReplacesOnlyItsApps() {
        put("KDE", "a.one", app("Lantern", 1, '1'))
        put("KDE", "a.two", app("Compass", 1, '2'), now - 4000, fresh = false)
        put("KDE", "a.one", app("Torch", 2, '3'), now - 3000, fresh = false)
        assertTrue("the old name is gone from the search", shelves.search("lantern", Filters(), now).isEmpty())
        assertEquals(2L, shelves.search("torch", Filters(), now).single().code)
        assertEquals(2, shelves.count(now))
    }

    @Test fun filtersSayWhatTheyMean() {
        put("FDroid", "a.one", app("Lantern", 1, '1', ""","antiFeatures":{"Ads":{}}""", ""","usesPermission":[{"name":"android.permission.INTERNET"}]"""))
        put("KDE", "a.two", app("Lantern two", 1, '2'))
        assertEquals(2, shelves.search("lantern", Filters(), now).size)
        assertEquals("a.two", shelves.search("lantern", Filters(noAds = true), now).single().id)
        assertEquals("a.two", shelves.search("lantern", Filters(offline = true), now).single().id)
        assertTrue("search words can't become commands", shelves.search("\" OR * NEAR -", Filters(), now).size <= 2)
        assertNull(shelves.accepted("Molly"))
    }
}
