package com.goreecloud.appexplorer

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import com.goreecloud.appexplorer.install.Step

internal enum class Place(val glyph: G) { Discover(G.Discover), Library(G.Library), Updates(G.Get), Sources(G.Sources) }

internal class MainActivity : ComponentActivity() {
    private val explorer by lazy { Explorer.of(this) }
    private val mayTell = registerForActivityResult(ActivityResultContracts.RequestPermission()) { explorer.choices.tell = it }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        // App Explorer's own menu for words needs the newer way of Compose.
        ComposeFoundationFlags.isNewContextMenuEnabled = true
        super.onCreate(savedInstanceState)
        // Nothing is loaded before the person has gone through the setup.
        if (savedInstanceState == null && explorer.choices.setupDone) explorer.refreshIfOld()
        setContent {
            val choices = explorer.choices
            val dark = when (choices.theme) { Theme.Phone -> isSystemInDarkTheme(); Theme.Light -> false; Theme.Dark -> true }
            LaunchedEffect(dark, choices.setupDone) {
                WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = choices.setupDone && !dark; isAppearanceLightNavigationBars = choices.setupDone && !dark }
            }
            LaunchedEffect(choices.shots, choices.recents) {
                if (choices.shots == Shots.Block) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(choices.recents)
            }
            ExplorerTheme(dark, choices.still) { Main(intent?.getStringExtra(OPEN)) }
        }
    }

    override fun onResume() { super.onResume(); explorer.again() }
    override fun onStop() { super.onStop(); if (explorer.choices.shots == Shots.Once && !isChangingConfigurations) explorer.choices.shots = Shots.Block }

    @Composable
    private fun Main(from: String?) {
        val choices = explorer.choices
        val ink = LocalInk.current
        var step by rememberSaveable { mutableIntStateOf(1) }
        var place by rememberSaveable { mutableStateOf(Place.entries.firstOrNull { it.name == from } ?: Place.Discover) }
        // What is on top of the places. The last one is on screen.
        var above by rememberSaveable { mutableStateOf(listOfNotNull(from?.takeIf { it == FIND || (it.startsWith(APP) && PACKAGE_NAME.matches(it.removePrefix(APP))) })) }
        val targets = remember { Targets() }
        val wanted = remember { mutableStateOf<String?>(null) }
        // Keeps what was typed and how far a list was scrolled, also while another page is on top.
        val kept = rememberSaveableStateHolder()
        val steps by explorer.installer.steps.collectAsState()
        for ((id, one) in steps) key(id) {
            if (one is Step.AndroidAsks && !one.shown) LaunchedEffect(one.question) { explorer.installer.asked(id); ask(one) }
            if (one == Step.Canceled) LaunchedEffect(Unit) { explorer.installer.seen(id); say("Stopped. Nothing was changed.") }
            if (one.isOver) LaunchedEffect(one) { explorer.again() }
        }
        if (!choices.setupDone) return Setup(step, explorer, { step = it }, {
            choices.setupDone = true; place = Place.Sources; finishSetup()
        }) { choices.setupDone = true; finishSetup() }

        val go = { to: String -> above = above - to + to }
        val back = {
            above.lastOrNull()?.let(kept::removeState)
            above.lastOrNull()?.takeIf { it.startsWith(APP) }?.removePrefix(APP)?.let { id -> if (steps[id]?.isOver == true) explorer.installer.seen(id) }
            above = above.dropLast(1)
        }
        val asks = remember {
            object : Asks {
                override fun app(id: String) = go(APP + id)
                override fun open(id: String) = openApp(id)
                override fun install(offer: Offer) = explorer.install(offer)
                override fun find() = go(FIND)
                override fun settings() = go(SETTINGS)
                override fun source(id: String) = go(SOURCE + id)
                override fun refresh() = explorer.refresh()
                override fun discover() { place = Place.Discover }
            }
        }
        val page = remember {
            object : PageAsks {
                override fun back() = back()
                override fun open(id: String) = openApp(id)
                override fun install(offer: Offer) = explorer.install(offer)
                override fun cancel(id: String) = explorer.installer.cancel(id)
                override fun ask(step: Step.AndroidAsks) = this@MainActivity.ask(step)
                override fun seen(id: String) = explorer.installer.seen(id)
                override fun link(address: String) = openLink(address)
                override fun allow() { start(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, address(packageName))) }
                override fun space() { start(Intent(StorageManager.ACTION_MANAGE_STORAGE)) }
                override fun find(words: String) { wanted.value = words; go(FIND) }
                override fun info(id: String) { start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, address(id))) }
            }
        }
        val settings = remember {
            object : SettingAsks {
                override fun back() = back()
                override fun page(one: Setting) = go(SETTINGS + one.name)
                override fun tell(on: Boolean) = this@MainActivity.tell(on)
                override fun schedule() = UpdateWorker.schedule(this@MainActivity)
                override fun clear() { Pictures.of(this@MainActivity).clear(); say("Pictures cleared.") }
                override fun tips() { choices.tip = 1; above = emptyList(); place = Place.Discover }
                override fun report() { say("It needs a GitHub account."); openLink("https://github.com/GoreeCloud/support/security/advisories/new") }
                override fun link(address: String) = openLink(address)
            }
        }
        BackHandler(above.isNotEmpty() || place != Place.Discover) { if (above.isNotEmpty()) back() else place = Place.Discover }
        BoxWithConstraints(Modifier.fillMaxSize().background(ink.page)) {
            val wide = maxWidth >= 840.dp
            val bars = WindowInsets.safeDrawing.asPaddingValues()
            val pad = PaddingValues(top = bars.calculateTopPadding(), bottom = bars.calculateBottomPadding() + if (wide) 24.dp else 104.dp)
            val sheet = PaddingValues(top = bars.calculateTopPadding(), bottom = bars.calculateBottomPadding() + 24.dp)
            val places: @Composable () -> Unit = {
                kept.SaveableStateProvider(place.name) { when (place) {
                    Place.Discover -> Discover(explorer, asks, pad, targets)
                    Place.Library -> LibraryPlace(explorer, asks, pad)
                    Place.Updates -> UpdatesPlace(explorer, asks, pad, targets)
                    Place.Sources -> SourcesPlace(explorer, asks, pad, targets)
                } }
            }
            val top: @Composable (String, Boolean) -> Unit = { what, alone ->
                kept.SaveableStateProvider(what) { when {
                    what == FIND -> Search(explorer, asks, sheet, wanted, back)
                    what.startsWith(APP) -> AppPage(explorer, what.removePrefix(APP), page, sheet, alone)
                    what.startsWith(SOURCE) -> SourcePage(explorer, what.removePrefix(SOURCE), back, ::openLink, sheet)
                    what == SETTINGS -> SettingsPage(choices, settings, sheet)
                    else -> Setting.entries.firstOrNull { SETTINGS + it.name == what }?.let { SettingPage(it, choices, settings, sheet, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong()) }
                } }
            }
            if (wide) Row(Modifier.fillMaxSize().padding(start = bars.calculateStartPadding(androidx.compose.ui.unit.LayoutDirection.Ltr))) {
                Box(Modifier.width(108.dp).fillMaxHeight().padding(top = bars.calculateTopPadding()), Alignment.Center) { Image(remember { requireNotNull(getDrawable(R.mipmap.ic_launcher)).toBitmap(216, 216).asImageBitmap() }, null, Modifier.align(Alignment.TopCenter).padding(top = 26.dp).size(54.dp)); Bar(place, true) { place = it; above = emptyList() } }
                CompositionLocalProvider(LocalOpened provides above.lastOrNull { it.startsWith(APP) }?.removePrefix(APP)) { Box(Modifier.width(400.dp).fillMaxHeight()) { if (FIND in above) kept.SaveableStateProvider(FIND) { Search(explorer, asks, pad, wanted) { kept.removeState(FIND); above = above - FIND } } else places() } }
                Box(Modifier.width(1.dp).fillMaxHeight().background(ink.line))
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val last = above.lastOrNull { it != FIND }
                    if (last != null) Crossfade(last, label = "page") { top(it, !it.startsWith(APP)) } else Center { Spacer(Modifier.height(120.dp)); ShopArt(Modifier.width(280.dp), backdrop = true); Say("Look around", "Choose an app to see where it comes from.") }
                }
            } else {
                Crossfade(above.lastOrNull(), label = "page") { if (it == null) places() else Box(Modifier.fillMaxSize().background(ink.page)) { top(it, true) } }
                if (above.isEmpty()) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = bars.calculateBottomPadding() + 12.dp).padding(horizontal = 14.dp)) { Bar(place, false) { place = it } }
            }
            // What scrolls never runs through the clock.
            Box(Modifier.fillMaxWidth().height(bars.calculateTopPadding()).background(ink.page.copy(alpha = .96f)))
            val tip = Tip.entries.getOrNull(choices.tip - 1)
            val at = tip?.let { targets.found[it.target] }
            if (tip != null && at != null && above.isEmpty() && tip.place == place && at.height > 0) TipOver(tip, at, tip.ordinal + 1, targets.words, { choices.tip = 4 }) {
                // Without an update that wants more, there is nothing real to show for the second tip.
                val next = Tip.entries.drop(tip.ordinal + 1).firstOrNull { it != Tip.New || explorer.mine.value.orEmpty().any { one -> one.wants.isNotEmpty() } }
                choices.tip = next?.let { it.ordinal + 1 } ?: 4
                next?.let { place = it.place }
            }
        }
    }

    /** The approved bar: at the bottom of a phone, on the left of a tablet. */
    @Composable
    private fun Bar(now: Place, tall: Boolean, go: (Place) -> Unit) {
        val ink = LocalInk.current
        val mine by explorer.mine.collectAsState()
        val updates = mine.orEmpty().count { it.update != null && "${it.id} ${it.update.code}" !in explorer.choices.skipped }
        val one: @Composable (Place, Modifier) -> Unit = { it, modifier ->
            val on = it == now
            Column(
                modifier.clip(RoundedCornerShape(26.dp)).selectable(on, role = Role.Tab) { go(it) }.semantics { contentDescription = it.name + if (it == Place.Updates && updates > 0) ", ${many(updates, "update")}" else "" }.heightIn(min = 56.dp).padding(vertical = 5.dp),
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Box(Modifier.background(if (on) ink.soft else Color.Transparent, RoundedCornerShape(14.dp)).padding(horizontal = 11.dp, vertical = 3.dp)) { Glyph(it.glyph, 22.dp, if (on) ink.onSoft else ink.quiet) }
                Text(it.name + if (it == Place.Updates && updates > 0) " $updates" else "", Modifier.clearAndSetSemantics { }, style = words(12.sp, if (on) 800 else 600, 1.3), color = if (on) ink.ink else ink.quiet, maxLines = 1)
            }
        }
        Surface(shape = RoundedCornerShape(if (tall) 42.dp else 34.dp), color = ink.bar, contentColor = ink.ink, shadowElevation = 10.dp) {
            if (tall) Column(Modifier.width(84.dp).selectableGroup().padding(vertical = 14.dp), Arrangement.spacedBy(8.dp)) { Place.entries.forEach { one(it, Modifier.fillMaxWidth()) } }
            else Row(Modifier.widthIn(max = 480.dp).fillMaxWidth().selectableGroup().padding(6.dp)) { Place.entries.forEach { one(it, Modifier.weight(1f)) } }
        }
    }

    private fun finishSetup() { if (explorer.choices.tell) tell(true); UpdateWorker.schedule(this); explorer.refreshIfOld() }

    private fun tell(on: Boolean) {
        explorer.choices.tell = on
        if (on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) mayTell.launch(Manifest.permission.POST_NOTIFICATIONS)
        UpdateWorker.schedule(this)
    }

    private fun say(words: String) = Toast.makeText(this, words, Toast.LENGTH_LONG).show()
    private fun ask(step: Step.AndroidAsks) { if (!start(step.question)) say("Android’s question can’t be shown right now.") }
    private fun openApp(id: String) { if (packageManager.getLaunchIntentForPackage(id)?.let(::start) != true) say("This app has nothing to open.") }
    private fun openLink(address: String) { if (!start(Intent(Intent.ACTION_VIEW, address.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))) say("No app on this phone can open that link.") }
    private fun address(id: String): Uri = Uri.fromParts("package", id, null)
    private fun start(intent: Intent): Boolean = try { startActivity(intent); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

    companion object {
        const val OPEN = "open"
        const val APP = "app "
        private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_.]{2,254}")
        private const val SOURCE = "source "
        private const val SETTINGS = "settings "
        const val FIND = "find"
    }
}
