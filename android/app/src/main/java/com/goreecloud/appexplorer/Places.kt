package com.goreecloud.appexplorer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goreecloud.appexplorer.engine.Sources
import com.goreecloud.appexplorer.engine.Why
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the lists can ask for. */
internal interface Asks {
    fun app(id: String)
    fun open(id: String)
    fun install(offer: Offer)
    fun find()
    fun settings()
    fun source(id: String)
    fun refresh()
    fun discover()
}

/** The groups of Discover, and the groups of the sources that belong to each. */
private val tabs: List<Pair<String, List<String>>> = listOf(
    "For you" to emptyList(), "New" to emptyList(), "Internet" to listOf("Internet", "Browser", "Email", "News", "Download", "Cloud Storage & File Sync"),
    "Messages" to listOf("Messaging", "Social Network", "Phone & SMS", "Voice & Video Chat", "Forum"), "Music and video" to listOf("Multimedia", "Local Media Player", "Online Media Player", "Podcast", "Radio", "Lyrics"),
    "Photos" to listOf("Gallery", "Camera", "Graphics", "Draw", "Wallpaper"), "Reading" to listOf("Reading", "Ebook Reader", "Audiobook"), "Games" to listOf("Games", "* Game"),
    "Notes and time" to listOf("Note", "Task", "Calendar & Agenda", "Writing", "Text Editor", "Time", "Clock", "Alarm Clock"), "Safety" to listOf("Security", "Password & 2FA", "VPN & Proxy", "Firewall", "File Encryption & Vault"),
    "On the way" to listOf("Navigation", "Public Transport", "Weather", "Location Tracker & Sharer"), "Money" to listOf("Money", "Finance Manager", "Wallet", "Market & Price"),
    "Learning" to listOf("Science & Education", "Translation & Dictionary", "Educational Game"), "Body" to listOf("Sports & Health", "Health Manager", "Workout", "Diet", "Medication"),
    "Phone" to listOf("System", "Theming", "Launcher", "Keyboard & IME", "App Manager", "File Manager", "Connectivity", "Battery"), "For builders" to listOf("Development", "Code & Forge", "Network Analyzer"),
)

/** Where the real things are that a tip points at. */
internal class Targets {
    val found = mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>()
    /** The source that the first tip shows in large letters. */
    var words by mutableStateOf("F-Droid")
}

@Composable
internal fun Discover(explorer: Explorer, asks: Asks, pad: PaddingValues, targets: Targets) {
    val ink = LocalInk.current
    val look by explorer.look.collectAsState()
    val mine by explorer.mine.collectAsState()
    val here = remember(mine) { mine.orEmpty().map { it.id }.toSet() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val cards by produceState<List<Card>?>(null, tab, look.round) {
        value = withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            when (tab) { 0 -> explorer.shelves.today(now); 1 -> explorer.shelves.newest(now); else -> explorer.shelves.group(tabs[tab].second, now) }
        }
    }
    val shelf by produceState<Shelf?>(null, look.round) {
        value = withContext(Dispatchers.IO) {
            val on = explorer.shelves.sources().filter { it.on }
            Shelf(explorer.shelves.count(System.currentTimeMillis()), on.isNotEmpty() && on.all { it.checked == 0L && it.problem == null }, on.isNotEmpty() && on.all { it.problem == Why.UNREACHABLE.name })
        }
    }
    val count = shelf?.apps ?: 0
    val silent = silent(shelf?.apps == 0 && look.busy, look.heard)
    val nobody = shelf?.apps == 0 && !look.offline && (silent || (!look.busy && shelf?.unanswered == true))
    val list = rememberLazyListState()
    LaunchedEffect(tab) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), list, pad, horizontalAlignment = Alignment.CenterHorizontally) {
        item(key = "top") {
            Row(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Discover", Modifier.weight(1f).semantics { heading() }, style = Title)
                RoundGlyph(G.Gear, "Settings", asks::settings)
            }
        }
        item(key = "find") {
            Surface(asks::find, Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 8.dp, 20.dp, 12.dp).semantics { role = Role.Button }, shape = CircleShape, color = ink.soft, contentColor = ink.onSoft) {
                Row(Modifier.heightIn(min = 50.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Glyph(G.Find, 20.dp, width = 2.2f)
                    Text(if (count > 0) "Search ${many(count, "app")}" else "Search apps", style = words(15.sp, 500))
                }
            }
        }
        if (look.busy && !nobody) item(key = "busy") { Busy(look) }
        if (shelf == null || count > 0) item(key = "tabs") { Tabs(tabs.map { it.first }, tab, Modifier.widthIn(max = PageWide)) { tab = it } }
        val now = cards
        when {
            shelf == null -> item(key = "wait") { ListOutline(tab == 0) }
            count == 0 && look.offline -> item(key = "offline") { Offline(asks, false) }
            nobody -> item(key = "nobody") { Nobody(explorer::askAgain) }
            count == 0 && (look.busy || shelf?.untouched == true) -> {
                item(key = "first") { Text("The first time takes a minute or two. After that, only changes are loaded.", Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 0.dp, 20.dp, 12.dp), style = words(15.sp), color = ink.quiet) }
                item(key = "wait") { ListOutline(true) }
            }
            count == 0 -> item(key = "none") { Center { EmptyArt(Modifier.width(240.dp)); Say("The shelves are empty", "No source could be read."); Pill("Try again", asks::refresh) } }
            now == null -> item(key = "wait") { ListOutline(tab == 0) }
            now.isEmpty() -> item(key = "nothing") { Center { EmptyArt(Modifier.width(240.dp)); Say("Nothing here yet", "The sources that are on have no apps in this group.") } }
            else -> {
                if (look.offline) item(key = "old") { Text("You are offline. This list is from ${ago(explorerTime(explorer))}.", Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 12.dp), style = words(15.sp), color = ink.quiet) }
                val first = now.first().takeIf { tab == 0 }
                if (first != null) item(key = "day") { Feature(first, asks) }
                targets.words = (if (first != null) now.drop(1) else now).firstOrNull()?.let { Sources.find(it.source)?.name } ?: "F-Droid"
                itemsIndexed(if (first != null) now.drop(1) else now, key = { _, it -> it.id }) { i, it ->
                    Listed(it, it.id in here, asks, if (i == 0) Modifier.target(targets, "from") else Modifier)
                }
            }
        }
    }
}

/** How full the shelves are: how many [apps], whether no source was asked yet, and whether none answered. */
private class Shelf(val apps: Int, val untouched: Boolean, val unanswered: Boolean)

private fun explorerTime(explorer: Explorer) = explorer.shelves.sources().maxOf { it.checked }

internal fun Modifier.target(targets: Targets, name: String) = composedTarget(targets, name)

@Composable
internal fun Listed(card: Card, here: Boolean, asks: Asks, mark: Modifier = Modifier) = Box(Modifier.widthIn(max = PageWide).padding(horizontal = 20.dp)) {
    val ink = LocalInk.current
    val source = Sources.find(card.source)?.name ?: card.source
    AppRow(card.source, card.icon, card.name, card.line, "From $source" + if (card.others > 0) " and ${card.others} more" else "", { asks.app(card.id) }, mark, id = card.id) {
        if (LocalOpened.current == card.id) Glyph(G.Go, 20.dp, ink.onSoft) else if (here) Pill("Open", { asks.open(card.id) }, soft = true, says = "Open ${card.name}") else Pill("Get", { asks.app(card.id) }, soft = true, says = "Get ${card.name}")
    }
}

/** One app gets more room each day. Nobody can pay for it. */
@Composable
private fun Feature(card: Card, asks: Asks) {
    var held by remember { mutableStateOf(false) }
    CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) { Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).combinedClickable(onLongClickLabel = "Copy or share", onLongClick = { held = true }) { asks.app(card.id) }.background(Brush.linearGradient(listOf(Color(0xFF04566A), Color(0xFF087F8C)))), Alignment.Center) {
        Row(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppIcon(card.source, card.icon, card.name, 66.dp)
            Column { Text("Today’s find", style = words(13.sp, 700)); Text(card.name, style = words(20.sp, 800, 1.2)); Text(card.line, style = words(14.sp, 600), maxLines = 3) }
        }
        if (held) AppMenu(card.id, card.name) { held = false }
    } }
}

@Composable
private fun Tabs(names: List<String>, now: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    val ink = LocalInk.current
    val scroll: ScrollState = rememberScrollState()
    Row(modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 12.dp).semantics { selectableGroup() }) {
        names.forEachIndexed { i, name ->
            Box(Modifier.selectable(i == now, role = Role.Tab) { onPick(i) }.heightIn(min = 48.dp).padding(horizontal = 9.dp).drawBehind { if (i == now) drawRect(ink.main, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx())) }, Alignment.Center) {
                Text(name, style = words(15.sp, 700), color = if (i == now) ink.main else ink.quiet)
            }
        }
    }
}

@Composable
internal fun Busy(look: Look) = Column(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 2.dp, 20.dp, 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
    val ink = LocalInk.current
    val part = if (look.size > 0) (look.done.toFloat() / look.size).coerceIn(0f, 1f) else 0f
    Text(if (look.at == null) "Checking" else if (look.size > 3_000_000 && part < 1f) "Reading ${look.at}, ${size(look.done)} of ${size(look.size)}" else if (part >= 1f && look.size > 3_000_000) "Sorting ${look.at}" else "Checking ${look.at}", style = RowLine, color = ink.quiet)
    Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).background(ink.line, CircleShape)) { Box(Modifier.fillMaxWidth(maxOf(.03f, part)).height(5.dp).background(ink.main, CircleShape)) }
}

@Composable
internal fun Center(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(24.dp, 34.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), content = content)

@Composable
internal fun Say(title: String, text: String) {
    Text(title, Modifier.semantics { heading() }, style = words(24.sp, 800, 1.2), textAlign = TextAlign.Center)
    Text(text, style = Plain, color = LocalInk.current.quiet, textAlign = TextAlign.Center)
}

@Composable
internal fun Offline(asks: Asks, list: Boolean) = Center {
    ClosedArt(Modifier.width(250.dp))
    Say("You are offline", if (list) "Installing waits for the internet. You can still look through the list." else "The first lists have to be loaded once. After that, you can look around without the internet too.")
    Pill("Try again", asks::refresh)
}

@Composable
internal fun Search(explorer: Explorer, asks: Asks, pad: PaddingValues, wanted: MutableState<String?>, onBack: () -> Unit) {
    val ink = LocalInk.current
    val look by explorer.look.collectAsState()
    val mine by explorer.mine.collectAsState()
    val here = remember(mine) { mine.orEmpty().map { it.id }.toSet() }
    var text by rememberSaveable { mutableStateOf("") }
    var on by rememberSaveable { mutableStateOf(listOf<Int>()) }
    val filters = Filters(0 in on, 1 in on, 2 in on, 3 in on)
    val found by produceState<Pair<List<Card>, Int>?>(null, text, filters, look.round) {
        if (text.isBlank()) { value = null; return@produceState }
        delay(180)
        value = withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val cards = explorer.shelves.search(text, filters, now)
            cards to if (cards.isEmpty() && on.isNotEmpty()) explorer.shelves.search(text, Filters(), now).size else 0
        }
    }
    val focus = remember { FocusRequester() }
    val keys = LocalSoftwareKeyboardController.current
    // Words that were chosen somewhere else in the app.
    LaunchedEffect(wanted.value) { wanted.value?.let { text = clean(it); wanted.value = null } }
    LaunchedEffect(Unit) { if (text.isEmpty() && wanted.value == null) focus.requestFocus() }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = pad, horizontalAlignment = Alignment.CenterHorizontally) {
        item(key = "field") {
            Row(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 12.dp, 20.dp, 10.dp).background(ink.soft, CircleShape).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides ink.onSoft) {
                    RoundGlyph(G.Back, "Back", onBack)
                    Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                        if (text.isEmpty()) Text("Name or what it does", Modifier.clearAndSetSemantics { }, style = words(16.sp, 500), color = ink.onSoft)
                        OwnMenu(Modifier.fillMaxWidth(), onPasted = { keys?.hide() }) { BasicTextField(text, { text = clean(it) }, Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Search apps" }, singleLine = true, textStyle = words(16.sp, 500).copy(color = ink.ink),
                            cursorBrush = SolidColor(ink.main), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { keys?.hide() }) }
                    }
                    if (text.isNotEmpty()) RoundGlyph(G.Close, "Clear", { text = ""; focus.requestFocus() }) else Spacer(Modifier.width(48.dp))
                }
            }
        }
        item(key = "chips") {
            FlowRow(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) {
                listOf("No ads", "Works offline", "Small", "New").forEachIndexed { i, name -> Chip(name, i in on) { on = if (it) on + i else on - i } }
            }
        }
        val now = found
        if (now == null && text.isNotBlank()) item(key = "wait") { Column { Spacer(Modifier.height(30.dp)); ListOutline(false) } }
        if (now != null) {
            if (now.first.isEmpty()) item(key = "none") {
                Center {
                    EmptyArt(Modifier.width(250.dp))
                    Say("Nothing on these shelves", if (now.second > 0) "Without the ${if (on.size == 1) "filter" else "filters"} there ${if (now.second == 1) "is" else "are"} ${many(now.second, "app")}." else "Try another word.")
                    if (now.second > 0) Pill("Show ${if (now.second == 1) "it" else "those ${now.second}"}", { on = emptyList() })
                }
            } else {
                item(key = "count") { Text(if (now.first.size >= 300) "The first 300 apps" else many(now.first.size, "app"), Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 12.dp, 20.dp, 2.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = words(15.sp, 600), color = ink.quiet) }
                items(now.first, key = { it.id }) { Listed(it, it.id in here, asks) }
            }
        }
    }
}

/** Only words: no line breaks or hidden signs, also when they are pasted. */
internal fun clean(text: String) = text.map { if (it.isISOControl() || it.isWhitespace()) ' ' else it }.joinToString("").trimStart().take(80)

@Composable
private fun Chip(name: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val ink = LocalInk.current
    Box(Modifier.heightIn(min = 48.dp).toggleable(on, role = Role.Checkbox, onValueChange = onChange), Alignment.Center) {
        Row(Modifier.then(if (on) Modifier.background(ink.soft, CircleShape) else Modifier.border(1.5.dp, ink.line, CircleShape)).padding(horizontal = 13.dp, vertical = 8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (on) Glyph(G.Ok, 17.dp, ink.onSoft, width = 2.2f)
            Text(name, style = words(14.sp, 600, 1.2), color = if (on) ink.onSoft else ink.ink)
        }
    }
}

@Composable
internal fun LibraryPlace(explorer: Explorer, asks: Asks, pad: PaddingValues) {
    val ink = LocalInk.current
    val all by explorer.mine.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val apps = all.orEmpty()
    val shown = when (tab) { 1 -> apps.filter { it.offer == null && !it.elsewhere }; 2 -> apps.sortedByDescending { it.touched }; else -> apps }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, horizontalAlignment = Alignment.CenterHorizontally) {
        item { PlaceTop("Library", if (all == null) "Looking at your phone" else "${many(apps.size, "app")} that your sources know", asks) }
        if (apps.isNotEmpty()) item { Tabs(listOf("All", "Needs a look", "Newest"), tab, Modifier.widthIn(max = PageWide)) { tab = it } }
        if (all != null && shown.isEmpty()) item {
            Center {
                EmptyArt(Modifier.width(240.dp))
                if (tab == 1) Say("Nothing needs a look", "Your sources still supply every one of these apps.") else { Say("No open apps yet", "Apps that you install from your sources show up here."); Pill("Discover apps", asks::discover) }
            }
        }
        if (all == null) item { ListOutline(false) }
        items(shown, key = { it.id }) { one ->
            Box(Modifier.widthIn(max = PageWide).padding(horizontal = 20.dp)) {
                val line = when { one.elsewhere -> "From another place. Your sources can’t update it"; one.offer == null -> "No source supplies it now. It still works"; one.update != null -> "Update ready"; else -> "Updated ${ago(one.touched)}" }
                PhoneRow(one, line, { asks.app(one.id) }) { if (one.offer == null && !one.elsewhere) Tag("Look", true) else if (one.update != null) Pill("Update", { asks.app(one.id) }, says = "Update ${one.name}") else Glyph(G.Go, 20.dp, ink.quiet) }
            }
        }
    }
}

@Composable
private fun PlaceTop(title: String, line: String, asks: Asks) = Column(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(title, Modifier.weight(1f).semantics { heading() }, style = Title); RoundGlyph(G.Gear, "Settings", asks::settings) }
    Text(line, Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = words(15.sp), color = LocalInk.current.quiet)
}

/** An app that is on this phone, with the icon that Android shows for it. */
@Composable
internal fun PhoneRow(one: Mine, line: String, onOpen: () -> Unit, action: @Composable RowScope.() -> Unit) {
    AppRow(PHONE, null, one.name, line, null, onOpen, action = action, here = one.id)
}

@Composable
internal fun UpdatesPlace(explorer: Explorer, asks: Asks, pad: PaddingValues, targets: Targets) {
    val look by explorer.look.collectAsState()
    val all by explorer.mine.collectAsState()
    val steps by explorer.installer.steps.collectAsState()
    val skipped = explorer.choices.skipped
    val fresh = all.orEmpty().filter { it.update != null && "${it.id} ${it.update.code}" !in skipped }
    val decide = fresh.filter { it.wants.isNotEmpty() }
    val ready = fresh - decide.toSet()
    val waiting = ready.filter { steps[it.id]?.isOver != false }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            PlaceTop("Updates", when {
                all == null -> "Looking at your phone"
                fresh.isEmpty() -> "Everything is up to date."
                else -> listOfNotNull(ready.size.takeIf { it > 0 }?.let { "$it ${if (it == 1) "is" else "are"} ready." }, decide.size.takeIf { it > 0 }?.let { "$it ${if (it == 1) "needs" else "need"} your decision." }).joinToString(" ")
            }, asks)
        }
        if (look.busy) item { Busy(look) }
        if (waiting.size > 1 || (waiting.size == 1 && ready.size == 1)) item {
            Box(Modifier.widthIn(max = PageWide).padding(20.dp, 6.dp)) { Pill(if (waiting.size == 1) "Update 1 app" else "Update ${waiting.size} apps", { waiting.forEach { one -> one.offer?.let(asks::install) } }, wide = true) }
        }
        if (decide.isNotEmpty()) item { Box(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(horizontal = 20.dp)) { Heading("Decide first") } }
        items(decide, key = { "d" + it.id }) { one ->
            Column(Modifier.widthIn(max = PageWide).padding(horizontal = 20.dp)) {
                PhoneRow(one, "Version ${one.update?.version} wants ${many(one.wants.size, "new thing")}", { asks.app(one.id) }) { Tag("${one.wants.size} new", true, if (one == decide.first()) Modifier.target(targets, "new") else Modifier) }
                Fact(false, "It now asks for: ${one.wants.joinToString(", ").replaceFirstChar(Char::lowercase)}. Version ${one.version} did not.")
                Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(10.dp)) {
                    Pill("Allow update", { one.offer?.let(asks::install) }, says = "Allow the update of ${one.name}")
                    Pill("Stay on ${one.version.take(12)}", { explorer.choices.skipped = skipped + "${one.id} ${one.update?.code}" }, soft = true, says = "Keep ${one.name} ${one.version}")
                }
            }
        }
        if (ready.isNotEmpty()) item { Box(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(horizontal = 20.dp)) { Heading("Ready") } }
        items(ready, key = { "r" + it.id }) { one ->
            Box(Modifier.widthIn(max = PageWide).padding(horizontal = 20.dp)) {
                PhoneRow(one, "${one.update?.version}, ${size(one.update?.size ?: 0)}. Same signer, nothing new asked", { asks.app(one.id) }) {
                    val step = steps[one.id]
                    if (step != null && !step.isOver) Tag(shortStep(step)) else Pill("Update", { one.offer?.let(asks::install) }, soft = true, says = "Update ${one.name}")
                }
            }
        }
        if (all == null) item { ListOutline(false) }
        if (all != null && fresh.isEmpty()) item { Center { if (look.busy) LookArt(Modifier.width(250.dp)) else ShopArt(Modifier.width(250.dp), backdrop = true); Say(if (look.busy) "Looking around" else "All up to date", if (look.busy) "Each source is checked in turn." else "Checked ${ago(explorerTime(explorer))}."); if (!look.busy) Pill("Check now", asks::refresh, soft = true) } }
        else if (!look.busy) item { Quiet("Check again", asks::refresh, Modifier.padding(top = 8.dp)) }
    }
}

@Composable
internal fun SourcesPlace(explorer: Explorer, asks: Asks, pad: PaddingValues, targets: Targets) {
    val look by explorer.look.collectAsState()
    val all by produceState<List<SourceState>>(emptyList(), look.round) { value = withContext(Dispatchers.IO) { explorer.shelves.sources() } }
    val now = System.currentTimeMillis()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, horizontalAlignment = Alignment.CenterHorizontally) {
        item { PlaceTop("Sources", "${all.count { it.on }} on" + (all.filter { it.checked > 0 }.minOfOrNull { it.checked }?.let { ", checked ${ago(it)}" } ?: ""), asks) }
        if (look.busy) item { Busy(look) }
        itemsIndexed(all, key = { _, it -> it.id }) { i, one ->
            Row(Modifier.widthIn(max = PageWide).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) { SourceRow(one, now, asks, { explorer.use(one.id, it) }, if (i == 0) Modifier.target(targets, "switch") else Modifier) }
        }
        item { Text("A source that has not been updated for 30 days is hidden. It comes back by itself.", Modifier.widthIn(max = PageWide).padding(20.dp, 14.dp), style = words(14.sp), color = LocalInk.current.quiet) }
    }
}

@Composable
private fun RowScope.SourceRow(one: SourceState, now: Long, asks: Asks, onUse: (Boolean) -> Unit, mark: Modifier) = Column(Modifier.weight(1f)) {
    val ink = LocalInk.current
    val source = Sources.find(one.id) ?: return@Column
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface({ asks.source(one.id) }, Modifier.weight(1f).semantics { role = Role.Button }, color = Color.Transparent, contentColor = ink.ink) {
            Column(Modifier.heightIn(min = 62.dp).padding(vertical = 11.dp), Arrangement.Center) { Text(source.name, style = RowName); Text(state(one, now), style = RowLine, color = ink.quiet) }
        }
        if (one.on && one.quiet(now)) Tag("Hidden", true) else if (one.on && one.problem == Why.CONTRADICTION.name) Tag("Stopped", true)
        Box(mark.toggleable(one.on, role = Role.Switch, onValueChange = onUse).semantics { contentDescription = "Show apps from ${source.name}" }.padding(vertical = 10.dp)) { Switch(one.on) }
    }
    Line()
}

internal fun state(one: SourceState, now: Long): String = when {
    !one.on -> if (Sources.find(one.id)?.extra == true) "Extra source. Turn it on if you want it" else "Off"
    one.time == 0L && one.problem == null -> "Not read yet"
    one.time == 0L -> problem(one.problem)
    one.quiet(now) -> "No update for 30 days. Comes back by itself"
    one.problem != null && one.problem != Why.UNREACHABLE.name -> problem(one.problem)
    else -> "${many(one.apps, "app")}, updated ${ago(one.time, now)}" + if (one.problem != null) ". No answer just now" else ""
}

internal fun problem(why: String?): String = when (why) {
    Why.UNREACHABLE.name -> "It doesn’t answer"
    Why.NOT_SIGNED_BY_THEM.name -> "Its list isn’t signed with the key we know, so nothing was taken over"
    Why.OLDER_THAN_BEFORE.name -> "It sent an older list than before, so nothing was taken over"
    Why.OUT_OF_DATE.name -> "Its list is too old"
    Why.CONTRADICTION.name -> "Something in its list doesn’t match. Its apps are hidden until that is solved"
    else -> "Its list can’t be read"
}
