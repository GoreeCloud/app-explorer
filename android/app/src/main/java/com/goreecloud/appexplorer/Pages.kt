package com.goreecloud.appexplorer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goreecloud.appexplorer.engine.Sources
import com.goreecloud.appexplorer.engine.Why
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The pages of the settings that exist today. More are added when what they control exists. */
internal enum class Setting(val title: String, val glyph: G, val line: (Choices) -> String) {
    Updates("Updates", G.Get, { when (it.often) { Often.Day -> "Every day"; Often.Week -> "Every week"; Often.Never -> "Only when you ask" } + if (it.often != Often.Never && it.onlyWifi) ", on Wi-Fi" else "" }),
    Notifications("Notifications", G.Bell, { if (it.tell) "When an update is ready" else "Off" }),
    Look("Look", G.Sun, { when (it.theme) { Theme.Phone -> "Same as your phone"; Theme.Light -> "Light"; Theme.Dark -> "Dark" } }),
    Screenshots("Screenshots", G.Shot, { when (it.shots) { Shots.Block -> "Blocked"; Shots.Once -> "Allowed until you leave"; Shots.Always -> "Always allowed" } }),
    Privacy("Privacy and network", G.Lock, { "No account, no tracking" }),
    Ai("AI", G.Spark, { "No AI in this app yet" }),
    Labs("GoreeCloud Labs", G.Flask, { "Nothing to try right now" }),
    Help("Help and support", G.Help, { "Tips and security problems" }),
    About("About", G.Info, { "Version and licenses" }),
}

internal interface SettingAsks {
    fun back()
    fun page(one: Setting)
    fun tell(on: Boolean)
    fun schedule()
    fun clear()
    fun tips()
    fun report()
    fun link(address: String)
}

@Composable
internal fun SettingsPage(choices: Choices, asks: SettingAsks, pad: PaddingValues) = Sheet("Settings", asks::back, pad) {
    Setting.entries.forEach { one -> Lead(one.title, one.line(choices), { asks.page(one) }, one.glyph) }
}

@Composable
internal fun SettingPage(one: Setting, choices: Choices, asks: SettingAsks, pad: PaddingValues, version: String, build: Long) = Sheet(one.title, asks::back, pad) {
    val ink = LocalInk.current
    @Composable fun note(text: String) = Text(text, Modifier.padding(top = 4.dp, bottom = 8.dp), style = words(15.sp, 400, 1.45), color = ink.quiet)
    when (one) {
        Setting.Updates -> {
            Heading("Look for updates")
            Choice("Every day", null, choices.often == Often.Day) { choices.often = Often.Day; asks.schedule() }
            Choice("Every week", null, choices.often == Often.Week) { choices.often = Often.Week; asks.schedule() }
            Choice("Only when I ask", null, choices.often == Often.Never) { choices.often = Often.Never; asks.schedule() }
            Heading("How")
            Toggle("Only on Wi-Fi", "Mobile data is never used for this", choices.onlyWifi, { choices.onlyWifi = it; asks.schedule() })
            note("Installing always waits for you. Android asks for each app.")
        }
        Setting.Notifications -> { note("At most one message a day."); Toggle("Updates are ready", "One message for all apps", choices.tell, asks::tell) }
        Setting.Look -> {
            Choice("Same as your phone", null, choices.theme == Theme.Phone) { choices.theme = Theme.Phone }
            Choice("Light", null, choices.theme == Theme.Light) { choices.theme = Theme.Light }
            Choice("Dark", null, choices.theme == Theme.Dark) { choices.theme = Theme.Dark }
            Heading("Movement")
            Toggle("Less movement", "Animations stand still. If your phone asks for it, they always do", choices.still, { choices.still = it })
        }
        Setting.Screenshots -> {
            note("This also covers screen recording and sharing.")
            Choice("Block", null, choices.shots == Shots.Block) { choices.shots = Shots.Block }
            Choice("Allow until I leave the app", null, choices.shots == Shots.Once) { choices.shots = Shots.Once }
            Choice("Always allow", null, choices.shots == Shots.Always) { choices.shots = Shots.Always }
            if (android.os.Build.VERSION.SDK_INT >= 33) { Heading("More"); Toggle("Show in recent apps", "The small picture when you switch apps", choices.recents, { choices.recents = it }) }
        }
        Setting.Privacy -> {
            Fact(true, "No account, no ads, no tracking")
            Fact(true, "Searches and the list of your apps stay on this phone")
            Fact(false, "A source can see your internet address and which files you load from it")
            Heading("Choose")
            Toggle("Load pictures", "Off means that sources see less. Icons become letters", choices.pictures, { choices.pictures = it })
            Spacer(Modifier.height(18.dp))
            Pill("Clear pictures", asks::clear, soft = true, wide = true)
        }
        Setting.Ai -> note("App Explorer has no AI feature yet, so there is nothing to connect. Everything works without it.")
        Setting.Labs -> Center { LabsArt(Modifier.width(250.dp)); Say("Nothing to try right now", "New ideas show up here first. Each one stays off until you turn it on, and you can turn all of them off at once.") }
        Setting.Help -> {
            Lead("Show the tips again", "Three short tips", asks::tips, G.Bulb)
            Heading("Tell us")
            Lead("Report a security problem", "Private. It opens GoreeCloud Support’s form and needs a GitHub account", asks::report, G.Shield)
            note("Other reports aren’t possible yet, because GoreeCloud Support isn’t open. Questions about one app go to the people who make it. Its page has the link.")
        }
        Setting.About -> {
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ShopArt(Modifier.width(190.dp), backdrop = true)
                Text("App Explorer", Modifier.padding(top = 10.dp).semantics { heading() }, style = words(27.sp, 800, 1.2))
                Text("Find open apps.\nKnow where they come from.", Modifier.padding(top = 6.dp, bottom = 14.dp), style = words(15.sp, 600), textAlign = TextAlign.Center)
            }
            Line()
            for ((name, value) in listOf("Version" to version, "Channel" to "Development", "Build" to build.toString())) Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Text(name, Modifier.weight(1f), style = words(15.sp), color = ink.quiet); Text(value, style = words(15.sp, 700))
            }
            Line()
            Lead("Source code and license", "Apache 2.0, on GitHub", { asks.link("https://github.com/GoreeCloud/app-explorer") }, G.Code)
            note("The lists, names, icons and descriptions of apps belong to their sources and makers. F-Droid is a trademark of its owners. App Explorer is not made by F-Droid.")
        }
    }
}

@Composable
internal fun SourcePage(explorer: Explorer, id: String, back: () -> Unit, link: (String) -> Unit, pad: PaddingValues) {
    val look by explorer.look.collectAsState()
    val mine by explorer.mine.collectAsState()
    val source = Sources.find(id) ?: return
    val state by produceState<SourceState?>(null, look.round) { value = withContext(Dispatchers.IO) { explorer.shelves.sources().first { it.id == id } } }
    val now = System.currentTimeMillis()
    Sheet(source.name, back, pad) {
        val one = state ?: return@Sheet
        Text("${source.line}.", Modifier.padding(bottom = 8.dp), style = words(15.sp), color = LocalInk.current.quiet)
        Toggle("Show its apps", state(one, now), one.on, { explorer.use(id, it) })
        Heading("How we know it is them")
        if (one.time > 0) {
            Fact(one.problem != Why.NOT_SIGNED_BY_THEM.name, if (one.problem == Why.NOT_SIGNED_BY_THEM.name) "The newest list was not signed with the key we know. We kept the one before" else "Its list is signed with the key we know")
            Fact(one.problem != Why.CONTRADICTION.name, if (one.problem == Why.CONTRADICTION.name) "Something in its list doesn’t match" else "Every file has to match that list")
            Fact(one.problem != Why.OLDER_THAN_BEFORE.name, if (one.problem == Why.OLDER_THAN_BEFORE.name) "It sent an older list than before. We kept the newer one" else "The list is not older than the last one")
        } else Fact(false, if (one.problem != null) problem(one.problem) else "Its list was not read yet")
        Heading("Good to know")
        val count = mine.orEmpty().count { it.offer?.source?.id == id }
        Text("${many(count, "app")} on your phone ${if (count == 1) "comes" else "come"} from here or ${if (count == 1) "matches" else "match"} it.", Modifier.padding(vertical = 8.dp), style = words(15.sp))
        Lead("Its website", source.site, { link("https://${source.site}") }, G.Info)
        Heading("Key, for experts")
        OwnMenu { androidx.compose.foundation.text.selection.SelectionContainer { Text(source.pin.chunked(4).joinToString(" "), style = words(14.sp).copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace), color = LocalInk.current.quiet) } }
    }
}

@Composable
internal fun Sheet(title: String, back: () -> Unit, pad: PaddingValues, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().background(LocalInk.current.page).verticalScroll(rememberScrollState()).padding(pad), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(Modifier.padding(top = 8.dp, bottom = 8.dp).offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
                RoundGlyph(G.Back, "Back", back)
                Text(title, Modifier.semantics { heading() }, style = words(26.sp, 800, 1.15))
            }
            content()
        }
    }
