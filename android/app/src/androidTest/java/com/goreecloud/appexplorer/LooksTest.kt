package com.goreecloud.appexplorer

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.goreecloud.appexplorer.engine.Entry
import com.goreecloud.appexplorer.engine.Listed
import com.goreecloud.appexplorer.engine.RecordReader
import com.goreecloud.appexplorer.engine.Sources
import com.goreecloud.appexplorer.engine.StrictJson
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** The screens of a tablet and the widgets, with made-up apps. Its pictures are kept, so that a person can compare them with the drawings. */
class LooksTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val screen = UiDevice.getInstance(instrumentation)
    private val sample = "com.goreecloud.appexplorer.sample"
    private val now = System.currentTimeMillis()
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }.trim()
    private fun asset(name: String) = instrumentation.context.assets.open(name).use { it.readBytes() }
    private fun keep(name: String) { Thread.sleep(1500); screen.takeScreenshot(File(context.getExternalFilesDir(null), "$name.png").also { it.parentFile?.mkdirs() }); shell("mkdir -p /sdcard/Download/looks"); shell("cp /sdcard/Android/data/${context.packageName}/files/$name.png /sdcard/Download/looks/$name.png") }

    /** These tests fill the app's own lists, so they only run on an emulator that is thrown away. */
    @Before fun begin() { assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish")) }
    @After fun end() { shell("wm size reset"); shell("wm density reset"); shell("cmd uimode night no"); shell("pm uninstall $sample") }

    private fun app(name: String, line: String, code: Long, hash: Char, signer: String, more: String = "", about: String = "", news: String = "") = StrictJson.parse("""{"metadata":{"added":${now - 1000},"lastUpdated":${now - 86_400_000},"name":{"en-US":"$name"},"summary":{"en-US":"$line"},"icon":{"en-US":{"name":"/i.png","sha256":"${"9".repeat(64)}","size":9}},
        "description":{"en-US":"$about"},"license":"GPL-3.0-only","categories":["Internet"],"sourceCode":"https://example.org/$name"},"versions":{"${hash.toString().repeat(64)}":{"added":1,"whatsNew":{"en-US":"$news"},"file":{"name":"/a.apk","sha256":"${hash.toString().repeat(64)}","size":14000000},
        "manifest":{"versionName":"$code","versionCode":$code,"signer":{"sha256":["$signer"]}$more}}}}""".toByteArray())

    private fun fill() {
        val explorer = Explorer.of(context)
        val shelves = explorer.shelves
        val first = JSONObject(asset("apps.json").decodeToString()).getJSONObject("first")
        val e = "e".repeat(64)
        fun put(source: String, vararg apps: Pair<String, com.google.gson.JsonObject>) = shelves.change(source, true, Entry(now - 5000, 0, Listed("/index-v2.json", 1, "0".repeat(64), 1), emptyMap(), "a".repeat(64))) { shelf ->
            for ((id, json) in apps) shelf.put(id, json, RecordReader(explorer.phone.languages).read(id, json))
        }
        put("FDroid", "test.lantern" to app("Lantern", "Home screen with search first", 3, '1', e, ""","usesPermission":[{"name":"android.permission.READ_CONTACTS"},{"name":"android.permission.INTERNET"}]""", "Finds apps, contacts and files from one place on your home screen.", "Starts faster."),
            "test.harbor" to app("Harbor", "Private chat without an account", 1, '2', e), "test.tune" to app("Tiny Music Player", "Small and quick", 1, '3', e), "test.vault" to app("Strongbox", "Keeps your passwords", 1, '4', e),
            sample to app("Explorer Sample", "A made-up app", 3, '5', first.getString("signer"), ""","usesPermission":[{"name":"android.permission.READ_MEDIA_AUDIO"}]""", "", "Version 3 can play songs from any folder. That is why it asks for your files."))
        put("IzzyOnDroid", "test.lantern" to app("Lantern", "Home screen with search first", 3, '6', "d".repeat(64)))
        for (one in Sources.all) { shelves.checked(one.id, now); if (one.id !in setOf("FDroid", "IzzyOnDroid")) shelves.use(one.id, false) }
        explorer.choices.run { setupDone = true; tip = 4; pictures = false; tell = false; often = Often.Never }
    }

    private fun tablet(dark: Boolean) { shell("cmd uimode night ${if (dark) "yes" else "no"}"); shell("wm size 2560x1640"); shell("wm density 320"); Thread.sleep(2500) }
    private fun tap(words: String) { val one = screen.wait(Until.findObject(By.text(words)), 15_000); assertNotNull("$words is not there", one); one.click() }

    @Test fun aTabletShowsTheListAndTheAppSideBySide() {
        fill()
        val file = File(context.getExternalFilesDir(null), "first.apk").also { it.writeBytes(asset("first.apk")) }
        shell("cp /sdcard/Android/data/${context.packageName}/files/${file.name} /data/local/tmp/first.apk")
        assertEquals("Success", shell("pm install -t /data/local/tmp/first.apk"))
        tablet(false)
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use {
            tap("Lantern")
            assertNotNull("the list stays beside the page", screen.wait(Until.findObject(By.text("Discover")), 10_000))
            assertNotNull(screen.wait(Until.findObject(By.text("Install from F-Droid")), 10_000))
            keep("tablet-light-${Build.VERSION.SDK_INT}")
            tap("Search 5 apps".takeIf { screen.hasObject(By.text(it)) } ?: "Search 4 apps")
            assertNotNull(screen.wait(Until.findObject(By.desc("Search apps")), 10_000))
            keep("tablet-search-${Build.VERSION.SDK_INT}")
        }
        tablet(true)
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use {
            tap("Updates"); tap("Explorer Sample")
            for (words in listOf("Decide first", "From version 1.0 to version 3", "Allow update", "Stay on 1.0", "Same as before", "What the makers say")) assertNotNull("$words is not there", screen.wait(Until.findObject(By.text(words)), 10_000))
            keep("tablet-dark-${Build.VERSION.SDK_INT}")
        }
    }

    @Test fun theWidgetsFitInEveryState() {
        for (dark in listOf(false, true)) {
            shell("cmd uimode night ${if (dark) "yes" else "no"}"); Thread.sleep(1500)
            ActivityScenario.launch<ComponentActivity>(Intent(context, ComponentActivity::class.java)).use { scenario ->
                scenario.onActivity { activity ->
                    val night = ContextThemeWrapper(activity, android.R.style.Theme_DeviceDefault_DayNight).apply { applyOverrideConfiguration(Configuration().apply { uiMode = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO }) }
                    val dp = activity.resources.displayMetrics.density
                    val page = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, (60 * dp).toInt(), 0, 0); setBackgroundColor(if (dark) 0xFF14323A.toInt() else 0xFF8CC9C4.toInt()) }
                    fun line(vararg parts: Triple<android.widget.RemoteViews, Int, Int>) = page.addView(LinearLayout(activity).apply {
                        for ((views, wide, high) in parts) addView(FrameLayout(activity).apply { addView(views.apply(night, this), ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) },
                            LinearLayout.LayoutParams((wide * dp).toInt(), (high * dp).toInt()).apply { setMargins((8 * dp).toInt(), (8 * dp).toInt(), 0, 0) })
                    })
                    runBlocking { line(Triple(FindWidget().draw(activity), 350, 70)) }
                    val good = Street(15, 15, "All sources fresh", "Checked at 7:10"); val quiet = Street(14, 15, "1 source hidden", "Quiet for 30 days")
                    line(Triple(UpdatesWidget().form(activity, Ready.of(2, 1, 12), true, false), 165, 176), Triple(SourcesWidget().form(activity, if (dark) quiet else good, false), 165, 176))
                    line(Triple(UpdatesWidget().form(activity, Ready.of(0, 0, 12), true, false), 165, 176), Triple(SourcesWidget().form(activity, quiet, true), 165, 110))
                    line(Triple(UpdatesWidget().form(activity, Ready.of(0, 3, 12), true, true), 165, 110), Triple(UpdatesWidget().form(activity, Ready.of(12, 0, 30), true, true), 165, 110))
                    activity.setContentView(page)
                }
                assertNotNull(screen.wait(Until.findObject(By.text("All up to date")), 10_000))
                keep("widgets-${if (dark) "dark" else "light"}-${Build.VERSION.SDK_INT}")
            }
        }
    }

    @Test fun theNewsWidgetShowsWhatIsNew() {
        fill()
        ActivityScenario.launch<ComponentActivity>(Intent(context, ComponentActivity::class.java)).use { scenario ->
            val views = runBlocking { NewWidget().draw(context) }
            scenario.onActivity { activity ->
                val dp = activity.resources.displayMetrics.density
                activity.setContentView(FrameLayout(activity).apply { setBackgroundColor(0xFF8CC9C4.toInt()); setPadding((16 * dp).toInt(), (80 * dp).toInt(), (16 * dp).toInt(), 0); addView(views.apply(activity, this), ViewGroup.LayoutParams.MATCH_PARENT, (150 * dp).toInt()) })
            }
            assertNotNull(screen.wait(Until.findObject(By.text("New this week")), 10_000))
            assertNotNull(screen.findObject(By.text("Lantern")))
            keep("widget-new-${Build.VERSION.SDK_INT}")
        }
    }

    @Test fun theWidgetsSayWhatIsTrue() {
        fun one(id: String, on: Boolean = true, days: Long = 0, problem: String? = null) = SourceState(id, on, if (days < 0) 0 else now - days * 86_400_000L, now, problem, 1)
        fun say(vararg all: SourceState) = Street.of(all.toList(), now) { "now" }.let { Triple(it.good, it.all, it.title) }
        assertEquals(Triple(2, 2, "All sources fresh"), say(one("A"), one("B"), one("C", on = false)))
        assertEquals("one that didn't answer once is still fresh", Triple(1, 1, "All sources fresh"), say(one("A", problem = "UNREACHABLE")))
        assertEquals(Triple(1, 2, "1 source hidden"), say(one("A"), one("B", days = 31)))
        assertEquals(Triple(1, 3, "1 source stopped"), say(one("A"), one("B", days = 31), one("C", problem = "CONTRADICTION")))
        assertEquals(Triple(1, 2, "1 not read yet"), say(one("A"), one("B", days = -1)))
        assertEquals("update ready", Ready.of(1, 0, 5).title)
        assertEquals("1 more needs you", Ready.of(2, 1, 5).line)
        assertEquals("Decide", Ready.of(0, 1, 5).button)
        assertEquals("1 app", Ready.of(0, 0, 1).line)
    }
}
