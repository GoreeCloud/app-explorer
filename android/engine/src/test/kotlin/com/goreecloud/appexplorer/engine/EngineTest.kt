package com.goreecloud.appexplorer.engine

import com.google.gson.JsonObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val NOW = 1_800_000_000_000L
private fun hash(c: Char) = c.toString().repeat(64)
private fun version(h: String, code: Long, more: String = "", manifest: String = "") =
    """"$h":{"added":5,"file":{"name":"/a_$code.apk","sha256":"$h","size":10},"manifest":{"versionName":"v$code","versionCode":$code,"signer":{"sha256":["${hash('e')}"]}$manifest}$more}"""
private fun app(name: String, vararg versions: String) =
    """{"metadata":{"added":1,"lastUpdated":2,"name":{"en-US":"$name","de":"${name}DE","fr":"F"}},"versions":{${versions.joinToString(",")}}}"""
private fun list(time: Long, vararg apps: Pair<String, String>) =
    """{"repo":{"timestamp":$time},"packages":{${apps.joinToString(",") { "\"${it.first}\":${it.second}" }}}}"""

private class Memory : Store {
    val shelves = HashMap<String, MutableMap<String, JsonObject>>()
    val accepted = HashMap<String, Accepted>()
    var checks = 0
    override fun accepted(source: String) = accepted[source]
    override fun checked(source: String, now: Long) { checks++ }
    override fun change(source: String, fresh: Boolean, entry: Entry, work: (Shelf) -> Unit) {
        val copy = if (fresh) HashMap() else HashMap(shelves[source].orEmpty())
        work(object : Shelf {
            override fun old(id: String) = copy[id]
            override fun put(id: String, json: JsonObject, app: AppRecord?) { copy[id] = json }
            override fun remove(id: String) { copy.remove(id) }
            override fun count() = copy.size
        })
        shelves[source] = copy
        accepted[source] = Accepted(entry.timestamp, entry.sha256)
    }
}

class EngineTest {
    @get:Rule val temp = TemporaryFolder()

    companion object {
        private lateinit var keys: File
        private val pins = HashMap<String, String>()
        private val bin = System.getProperty("java.home") + "/bin/"

        private fun run(vararg words: String): ByteArray {
            val p = ProcessBuilder(*words).redirectErrorStream(true).start()
            val out = p.inputStream.readBytes()
            check(p.waitFor() == 0) { out.decodeToString() }
            return out
        }

        /** New keys every time, never saved. */
        @BeforeClass @JvmStatic fun makeKeys() {
            keys = File.createTempFile("keys", ".p12").apply { delete(); deleteOnExit() }
            for (who in listOf("them", "other")) {
                run(bin + "keytool", "-genkeypair", "-alias", who, "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=$who", "-validity", "2",
                    "-keystore", keys.path, "-storetype", "PKCS12", "-storepass", "for-tests-only")
                pins[who] = sha256(run(bin + "keytool", "-exportcert", "-alias", who, "-keystore", keys.path, "-storepass", "for-tests-only"))
            }
        }
    }

    private fun signed(entry: String, who: String? = "them", extra: String? = null): ByteArray {
        val dir = temp.newFolder()
        File(dir, "entry.json").writeText(entry)
        extra?.let { File(dir, it).writeText("x") }
        val jar = File(dir, "entry.jar")
        run(*listOfNotNull(bin + "jar", "--create", "--file", jar.path, "-C", dir.path, "entry.json", *(extra?.let { arrayOf("-C", dir.path, it) } ?: emptyArray())).toTypedArray())
        if (who != null) run(bin + "jarsigner", "-keystore", keys.path, "-storepass", "for-tests-only", jar.path, who)
        return jar.readBytes()
    }

    private fun entry(time: Long, full: String, count: Int, diffs: Map<Long, Pair<String, Int>> = emptyMap(), age: String = "14") =
        """{"timestamp":$time,"version":30000,"maxAge":$age,"index":${part("/index-v2.json", full, count)},"diffs":{${diffs.entries.joinToString(",") { "\"${it.key}\":${part("/diff/${it.key}.json", it.value.first, it.value.second)}" }}}}"""
    private fun part(name: String, text: String, count: Int) = """{"name":"$name","sha256":"${sha256(text.toByteArray())}","size":${text.toByteArray().size},"numPackages":$count}"""

    private val source get() = Source("T", "T", "", "", pins.getValue("them"), listOf("https://a.test/repo", "https://b.test/repo"))
    private fun web(files: Map<String, ByteArray>, down: Set<String> = emptySet(), asked: MutableList<String> = mutableListOf()) = Web { address ->
        asked += address
        if (down.any(address::startsWith)) throw IOException("down")
        files[address.substringAfter("/repo")]?.let(::ByteArrayInputStream)
    }
    private fun sync(store: Store, web: Web, now: Long = NOW) = Sync(store, Fetch(web), temp.newFolder(), Languages(listOf("de-DE"))).run(source, now)
    private fun refused(why: Why, work: () -> Unit) = try { work(); fail("accepted, expected $why") } catch (e: Rejected) { assertEquals(why, e.why) }

    private val one = list(NOW - 9000, "a.one" to app("One", version(hash('1'), 1)), "a.two" to app("Two", version(hash('2'), 1)))
    private fun first() = mapOf("/entry.jar" to signed(entry(NOW - 9000, one, 2)), "/index-v2.json" to one.toByteArray())

    @Test fun acceptsAListThatIsSignedByThem() {
        val store = Memory()
        assertEquals(Sync.Result.FULL, sync(store, web(first())))
        assertEquals(setOf("a.one", "a.two"), store.shelves["T"]!!.keys)
        assertEquals("only the languages of the phone stay", setOf("en-US", "de"), store.shelves["T"]!!["a.one"]!!.part("metadata").part("name").keySet())
        assertEquals(Sync.Result.SAME, sync(store, web(first())))
    }

    @Test fun refusesAnotherKeyNoKeyAndAddedFiles() {
        val text = entry(NOW - 9000, one, 2)
        for ((jar, why) in listOf(signed(text, "other") to Why.NOT_SIGNED_BY_THEM, signed(text, null) to Why.NOT_SIGNED_BY_THEM, signed(text, "them", "extra.txt") to Why.BROKEN)) {
            val store = Memory()
            refused(why) { sync(store, web(mapOf("/entry.jar" to jar, "/index-v2.json" to one.toByteArray()))) }
            assertTrue(store.shelves.isEmpty())
        }
    }

    @Test fun refusesAChangedEntry() {
        val jar = signed(entry(NOW - 9000, one, 2))
        val dir = temp.newFolder()
        val from = File(dir, "a.jar").apply { writeBytes(jar) }
        val to = File(dir, "b.jar")
        java.util.zip.ZipFile(from).use { zip ->
            java.util.zip.ZipOutputStream(to.outputStream()).use { out ->
                for (e in zip.entries()) {
                    out.putNextEntry(java.util.zip.ZipEntry(e.name))
                    val bytes = zip.getInputStream(e).readBytes()
                    out.write(if (e.name == "entry.json") bytes.decodeToString().replace("30000", "20002").toByteArray() else bytes)
                    out.closeEntry()
                }
            }
        }
        refused(Why.NOT_SIGNED_BY_THEM) { SignedEntry.open(to, pins.getValue("them")) }
    }

    @Test fun refusesAChangedList() {
        val changed = one.replace("One", "Onf").toByteArray()
        refused(Why.CONTRADICTION) { sync(Memory(), web(first() + ("/index-v2.json" to changed))) }
        refused(Why.UNREACHABLE) { sync(Memory(), web(first() + ("/index-v2.json" to changed.copyOf(50)))) }
        refused(Why.CONTRADICTION) { sync(Memory(), web(first() + ("/index-v2.json" to changed + 32))) }
    }

    @Test fun refusesOldListsAndListsFromTheFuture() {
        refused(Why.OUT_OF_DATE) { sync(Memory(), web(first()), NOW + 15 * 86_400_000L) }
        refused(Why.OUT_OF_DATE) { sync(Memory(), web(first()), NOW - 10_000_000) }
        val store = Memory().apply { accepted["T"] = Accepted(NOW - 8000, hash('0')) }
        refused(Why.OLDER_THAN_BEFORE) { sync(store, web(first())) }
        store.accepted["T"] = Accepted(NOW - 9000, hash('0'))
        refused(Why.CONTRADICTION) { sync(store, web(first())) }
    }

    @Test fun appliesADifference() {
        val store = Memory()
        sync(store, web(first()))
        val diff = """{"repo":{"timestamp":${NOW - 5000}},"packages":{"a.two":null,"a.three":${app("Three", version(hash('3'), 1))},"a.one":{"metadata":{"name":{"de":"Neu","fr":null}},"versions":{"${hash('1')}":null,${version(hash('4'), 2)}}}}}"""
        val asked = mutableListOf<String>()
        val files = mapOf("/entry.jar" to signed(entry(NOW - 5000, "never asked", 2, mapOf(NOW - 9000 to (diff to 3)))), "/diff/${NOW - 9000}.json" to diff.toByteArray())
        assertEquals(Sync.Result.DIFFERENCE, sync(store, web(files, asked = asked)))
        assertFalse(asked.any { it.endsWith("index-v2.json") })
        val shelf = store.shelves["T"]!!
        assertEquals(setOf("a.one", "a.three"), shelf.keys)
        val app = RecordReader(Languages(listOf("de-DE"))).read("a.one", shelf["a.one"]!!)!!
        assertEquals("Neu", app.name)
        assertEquals(listOf(2L), app.releases.map { it.code })
        assertEquals(NOW - 5000, store.accepted["T"]!!.timestamp)
    }

    @Test fun takesTheWholeListWhenADifferenceDoesNotFit() {
        val store = Memory()
        sync(store, web(first()))
        val diff = """{"repo":{"timestamp":${NOW - 5000}},"packages":{"a.two":null}}"""
        val two = list(NOW - 5000, "a.one" to app("One", version(hash('1'), 1)), "a.two" to app("Two", version(hash('2'), 1)), "a.x" to app("X", version(hash('5'), 1)))
        val files = mapOf("/entry.jar" to signed(entry(NOW - 5000, two, 3, mapOf(NOW - 9000 to (diff to 1)))), "/diff/${NOW - 9000}.json" to diff.toByteArray(), "/index-v2.json" to two.toByteArray())
        assertEquals(Sync.Result.FULL, sync(store, web(files)))
        assertEquals(3, store.shelves["T"]!!.size)
    }

    @Test fun keepsWhatItHadWhenSomethingFails() {
        val store = Memory()
        sync(store, web(first()))
        val bad = list(NOW - 5000, "a.one" to app("One", version(hash('1'), 1)))
        refused(Why.CONTRADICTION) { sync(store, web(mapOf("/entry.jar" to signed(entry(NOW - 5000, bad, 2)), "/index-v2.json" to bad.toByteArray()))) }
        assertEquals(2, store.shelves["T"]!!.size)
        assertEquals(NOW - 9000, store.accepted["T"]!!.timestamp)
    }

    @Test fun usesTheSecondAddressOnlyWhenTheFirstIsDown() {
        val asked = mutableListOf<String>()
        assertEquals(Sync.Result.FULL, sync(Memory(), web(first(), setOf("https://a.test"), asked)))
        assertTrue(asked.any { it.startsWith("https://b.test") })
        asked.clear()
        refused(Why.CONTRADICTION) { sync(Memory(), web(first() + ("/index-v2.json" to one.replace("One", "Onf").toByteArray()), asked = asked)) }
        assertFalse("a wrong file is not excused", asked.any { it.startsWith("https://b.test") })
    }

    @Test fun refusesBrokenRecords() {
        val good = version(hash('1'), 1)
        val bad = listOf(
            good.replace("/a_1.apk", "/../a.apk"), good.replace("/a_1.apk", "https://else.test/a.apk"), good.replace("\"sha256\":\"${hash('1')}\"", "\"sha256\":\"${hash('2')}\""),
            good.replace("\"signer\":{\"sha256\":[\"${hash('e')}\"]}", "\"signer\":{\"sha256\":[]}"), good.replace("\"versionCode\":1", "\"versionCode\":-1"), good.replace("\"size\":10", "\"size\":0"),
        )
        for (one in bad) {
            val text = list(NOW - 9000, "a.one" to app("One", one))
            refused(Why.BROKEN) { sync(Memory(), web(mapOf("/entry.jar" to signed(entry(NOW - 9000, text, 1)), "/index-v2.json" to text.toByteArray()))) }
        }
        for (text in listOf("""{"repo":{"timestamp":5},"repo":{"timestamp":5}}""", """{"a":1,"a":2}""", "[".repeat(200), "{}x", "{'a':1}", """{"a":NaN}"""))
            refused(Why.BROKEN) { StrictJson.parse(text.toByteArray()).also { it.part("nothing") } }
    }

    @Test fun picksTheVersionForThisPhone() {
        val json = StrictJson.parse(app("One",
            version(hash('1'), 10, manifest = ""","nativecode":["x86_64"]"""), version(hash('2'), 9, manifest = ""","nativecode":["arm64-v8a"],"usesSdk":{"minSdkVersion":31}"""),
            version(hash('3'), 8, manifest = ""","usesSdk":{"minSdkVersion":21}"""), version(hash('4'), 20, ""","releaseChannels":["Beta"]""")).toByteArray())
        val app = RecordReader(Languages(emptyList())).read("a.one", json)!!
        assertEquals(9L, app.best(36, listOf("arm64-v8a", "armeabi-v7a"))!!.code)
        assertEquals(8L, app.best(30, listOf("arm64-v8a"))!!.code)
        assertNull(app.best(20, listOf("arm64-v8a")))
    }

    @Test fun saysWhatIsNew() {
        val p = "android.permission."
        assertEquals(listOf("Your files"), Words.added(listOf(p + "INTERNET"), listOf(p + "INTERNET", p + "READ_EXTERNAL_STORAGE", p + "WAKE_LOCK")))
        assertEquals(listOf("Your contacts, in more ways"), Words.added(listOf(p + "READ_CONTACTS"), listOf(p + "READ_CONTACTS", p + "WRITE_CONTACTS")))
        assertEquals(listOf("1 more permission"), Words.added(emptyList(), listOf(p + "SOMETHING_NEW")))
    }

    @Test fun findsTheScreenshots() {
        fun read(shots: String): List<Picture> {
            val reader = RecordReader(Languages(listOf("de-DE")))
            val json = StrictJson.parse("""{"metadata":{"added":1,"lastUpdated":2,"screenshots":{$shots}},"versions":{${version(hash('1'), 1)}}}""".toByteArray())
            val before = reader.read("a.one", json)!!.pictures
            assertEquals("the same after the other languages are gone", before, reader.read("a.one", reader.trim(json))!!.pictures)
            return before
        }
        fun one(name: String, c: Char, size: Long = 9) = """{"name":"$name","sha256":"${hash(c)}","size":$size}"""
        assertEquals("the phone's language first", listOf("/de/1.png"), read(""""phone":{"en-US":[${one("/en/1.png", '1')}],"de-DE":[${one("/de/1.png", '2')}]}""").map { it.path })
        assertEquals("another language is better than none", 2, read(""""phone":{"fr":[${one("/fr/1.png", '1')},${one("/fr/2.png", '2')}]}""").size)
        assertEquals("a tablet's when there are none for phones", listOf("/t/1.png"), read(""""wear":{"en-US":[${one("/w/1.png", '1')}]},"tenInch":{"en-US":[${one("/t/1.png", '2')}]}""").map { it.path })
        assertEquals("only what can be shown and checked", listOf("/ok 1.png"), read(""""phone":{"en-US":[${one("/../x.png", '1')},${one("x.png", '2')},${one("//x.test/a.png", '3')},${one("/big.png", '4', 99_000_000)},${one("/ok 1.png", '5')}]}""").map { it.path })
        assertEquals("/a%20(1)/%C3%BC%23%3F%25.png", Picture("/a (1)/\u00fc#?%.png", hash('1'), 1).address)
        assertEquals("/a.one/en-US/phoneScreenshots/1_x=.png", Picture("/a.one/en-US/phoneScreenshots/1_x=.png", hash('1'), 1).address)
    }

    @Test fun showsPlainWords() = assertEquals("Hello\n• one\n• two & more", plain("<b>Hello</b><br><ul><li>one</li><li>two &amp; more</li></ul><script src='x'></script>"))

    @Test fun everySourceIsFixedAndEncrypted() {
        assertEquals(15, Sources.all.count { !it.extra })
        assertTrue(Sources.all.all { s -> HEX.matches(s.pin) && s.bases.isNotEmpty() && s.bases.all { it.startsWith("https://") && !it.endsWith("/") } })
        assertEquals(Sources.all.size, Sources.all.map { it.pin }.toSet().size)
        try { PlainWeb("t").open("http://a.test/x"); fail("opened without encryption") } catch (_: IOException) { }
    }
}
