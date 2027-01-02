package com.goreecloud.appexplorer

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goreecloud.appexplorer.engine.Words
import com.goreecloud.appexplorer.install.Refused
import com.goreecloud.appexplorer.install.Step
import com.goreecloud.appexplorer.install.Stop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal interface PageAsks {
    fun back()
    fun open(id: String)
    fun install(offer: Offer)
    fun cancel(id: String)
    fun ask(step: Step.AndroidAsks)
    fun seen(id: String)
    fun link(address: String)
    fun allow()
    fun space()
    fun info(id: String)
    fun find(words: String)
}

@Composable
internal fun AppPage(explorer: Explorer, id: String, asks: PageAsks, pad: PaddingValues, alone: Boolean) {
    val ink = LocalInk.current
    val look by explorer.look.collectAsState()
    val all by explorer.mine.collectAsState()
    val steps by explorer.installer.steps.collectAsState()
    val mine = all?.firstOrNull { it.id == id }
    val offers by produceState<List<Offer>?>(null, id, look.round) { value = withContext(Dispatchers.IO) { explorer.offers(id) } }
    var picked by rememberSaveable(id) { mutableStateOf<String?>(null) }
    val list = offers ?: return Column(Modifier.fillMaxSize().padding(pad), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(horizontal = 20.dp)) {
            if (alone) RoundGlyph(G.Back, "Back", asks::back, Modifier.padding(top = 8.dp).offset(x = (-12).dp)) else Spacer(Modifier.height(20.dp))
            PageOutline(explorer.shelves.nameOf(id) ?: mine?.name)
        }
    }
    val offer = list.firstOrNull { it.source.id == picked } ?: list.firstOrNull { it.source.id == mine?.offer?.source?.id } ?: list.firstOrNull()
    val step = steps[id]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(horizontal = 20.dp)) {
            if (alone) RoundGlyph(G.Back, "Back", asks::back, Modifier.padding(top = 8.dp).offset(x = (-12).dp)) else Spacer(Modifier.height(20.dp))
            if (offer == null) {
                Center {
                    EmptyArt(Modifier.width(240.dp))
                    Say(mine?.name ?: "Not here now", if (mine != null) "No source that is on supplies this app now. The one on your phone still works." else "No source that is on supplies this app for your phone.")
                    if (mine != null) Pill("Open", { asks.open(id) })
                }
                return@Column
            }
            val app = offer.app
            // Beside a list, there is room for two columns.
            val two = !alone
            val decide = two && step == null && mine?.update != null && mine.wants.isNotEmpty() && offer.release === mine.update
            Row(Modifier.padding(top = if (two) 14.dp else 0.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                AppIcon(offer.source.id, app.icon, app.name, if (two) 84.dp else 72.dp)
                Column(Modifier.weight(1f)) {
                    Text(app.name, Modifier.semantics { heading() }, style = words(if (two) 27.sp else 25.sp, 800, 1.15))
                    Text(if (decide) "From version ${mine?.version} to version ${offer.release.version}" else app.line.ifEmpty { app.maker.orEmpty() }, style = words(if (two) 16.sp else 14.sp), color = ink.quiet)
                }
                if (two && step == null && mine == null) Pill("Install from ${offer.source.name}", { asks.install(offer) })
            }
            if (step != null) Way(app.name, offer, step, mine, explorer, asks)
            else if (decide && mine != null) {
                Fact(false, "It now asks for: ${mine.wants.joinToString(", ").replaceFirstChar(Char::lowercase)}. Version ${mine.version} did not.")
                Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
                    Pill("Allow update", { asks.install(offer) })
                    Pill("Stay on ${mine.version.take(12)}", { explorer.choices.skipped += "$id ${offer.release.code}" }, soft = true)
                }
            }
            else if (!(two && mine == null)) Buttons(offer, mine, list, asks)
            Screenshots(offer, list)
            val where: Block = {
                Heading("Where you can get it")
                list.forEach { one ->
                    val key = mine?.let { m -> list.firstOrNull { it.source.id == m.offer?.source?.id }?.release?.signers }
                    Row(Modifier.fillMaxWidth().selectable(one === offer, role = Role.RadioButton, enabled = step == null) { picked = one.source.id }.heightIn(min = 60.dp).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(one.source.name, style = RowName)
                            Text("Version ${one.release.version}, ${size(one.release.size)}. ${one.source.line}", style = RowLine, color = ink.quiet)
                            if (key != null && one.release.signers.toSet() != key.toSet()) Text("Signed differently from the one on your phone, so you can’t switch without starting over", style = RowLine, color = ink.care)
                        }
                        if (one === offer) Tag("Chosen")
                    }
                    Line()
                }
                if (list.size > 1 && mine == null) {
                    val different = list.map { it.release.signers.toSet() }.toSet().size > 1
                    if (different) Text("These are signed by different people. You can’t switch later without starting over.", Modifier.padding(top = 8.dp), style = words(14.sp), color = ink.quiet)
                }
            }
            val checked: Block = {
                Heading("What we checked")
                Fact(true, "${offer.source.name}’s list is signed with the key we know")
                Fact(true, "The file must match that list exactly, or it is not installed")
                app.license?.let { if (it.equals("Unknown", true) || it.equals("Proprietary", true)) Fact(false, "No open license") else Fact(true, "License: ${it.replace("-only", "").replace("-or-later", " or later")}") } ?: Fact(false, "No license declared")
                offer.release.warnings.forEach { Fact(false, Words.warning(it)) }
                if ("KnownVuln" !in offer.release.warnings) Fact(false, "Not checked: known security holes")
            }
            val asked: Block = {
                val asksFor = Words.of(offer.release.asks(Build.VERSION.SDK_INT))
                Heading("What it can ask for")
                Text(
                    if (asksFor.isEmpty()) "Nothing that reaches your things or the internet." else (if ("The internet" in asksFor) "" else "It can’t use the internet. ") + asksFor.mapIndexed { i, it -> if (i == 0) it else it.replaceFirstChar(Char::lowercase) }.joinToString(", ") + ". Android asks you first for most of these.",
                    style = words(15.sp, 400, 1.45), color = ink.quiet,
                )
            }
            val fresh: Block? = offer.release.notes?.let { notes -> { Heading(if (decide) "What the makers say" else "What is new"); More(notes, asks::find) } }
            val about: Block? = app.about.takeIf { it.isNotEmpty() }?.let { text -> { Heading("About this app"); More(text, asks::find) } }
            val good: Block = {
                Heading("Good to know")
                app.maker?.let { Text("Made by $it", Modifier.padding(bottom = 6.dp), style = words(15.sp)) }
                if (shotsOf(offer, list) == null) Text("Its sources have no screenshots of it.", Modifier.padding(bottom = 6.dp), style = words(15.sp), color = ink.quiet)
                Text("Last update ${ago(app.updated)}", Modifier.padding(bottom = 6.dp), style = words(15.sp), color = ink.quiet)
                app.code?.let { one -> Lead("Source code", host(one), { asks.link(one) }, G.Code) }
                app.site?.let { one -> Lead("Website", host(one), { asks.link(one) }, G.Info) }
                app.problems?.let { one -> Lead("Report a problem to its makers", host(one), { asks.link(one) }, G.Help) }
                if (mine != null) Lead("Settings in Android", "Permissions, storage and removing the app", { asks.info(id) }, G.Gear)
            }
            val same: Block? = if (decide && mine != null) ({
                Heading("Same as before")
                Fact(true, "Signed by the same people")
                Fact(true, "From ${offer.source.name}")
                app.releases.firstOrNull { it.code == mine.code }?.let { old -> if (offer.release.warnings.all { it in old.warnings }) Fact(true, "No new ads or trackers known") }
            }) else null
            if (two) listOfNotNull(same, fresh.takeIf { decide }, where, checked, asked, about, fresh.takeIf { !decide }, good).chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(32.dp)) { for (i in 0..1) Column(Modifier.weight(1f)) { pair.getOrNull(i)?.invoke(this) } }
            } else for (one in listOfNotNull(where, checked, asked, fresh, about, good)) one()
        }
    }
}

private typealias Block = @Composable ColumnScope.() -> Unit

private fun host(address: String) = address.removePrefix("https://").substringBefore('/').removePrefix("www.")

@Composable
private fun More(text: String, onFind: (String) -> Unit) {
    var all by rememberSaveable(text) { mutableStateOf(false) }
    val long = text.length > 420 || text.count { it == '\n' } > 7
    OwnMenu(onFind = onFind) { SelectionContainer { Text(text, style = words(15.sp, 400, 1.45), color = LocalInk.current.quiet, maxLines = if (all || !long) Int.MAX_VALUE else 7, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } }
    if (long) Quiet(if (all) "Show less" else "Show all", { all = !all }, Modifier.offset(x = (-12).dp))
}

@Composable
private fun Buttons(offer: Offer, mine: Mine?, all: List<Offer>, asks: PageAsks) {
    val ink = LocalInk.current
    val same = mine?.offer != null && offer.release.signers.toSet() == all.firstOrNull { it.source.id == mine.offer.source.id }?.release?.signers?.toSet()
    when {
        mine == null -> Pill("Install from ${offer.source.name}", { asks.install(offer) }, wide = true)
        mine.offer == null || !same -> {
            Pill("Open", { asks.open(mine.id) }, wide = true)
            Text("The one on your phone is signed by other people than this one. App Explorer can’t replace it, and never removes an app by itself.", Modifier.padding(top = 10.dp), style = words(14.sp), color = ink.care)
        }
        offer.release.code > mine.code -> {
            if (mine.wants.isNotEmpty()) Fact(false, "The update also asks for: ${mine.wants.joinToString(", ").replaceFirstChar(Char::lowercase)}")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Pill("Update to ${offer.release.version.take(14)}", { asks.install(offer) }, Modifier.weight(1f)); Pill("Open", { asks.open(mine.id) }, soft = true) }
        }
        else -> { Pill("Open", { asks.open(mine.id) }, wide = true); Text("Version ${mine.version} is on your phone", Modifier.padding(top = 8.dp), style = words(14.sp), color = ink.quiet) }
    }
}

internal fun shortStep(step: Step): String = when (step) {
    Step.InLine -> "Waiting"
    is Step.Getting -> if (step.size > 0) "${(step.done * 100 / step.size)}%" else "Loading"
    Step.Checking -> "Checking"
    is Step.AndroidAsks -> "Android asks"
    Step.Installing -> "Installing"
    else -> "Done"
}

/** An app's way to the phone, with every check on the way. */
@Composable
private fun Way(name: String, offer: Offer, step: Step, mine: Mine?, explorer: Explorer, asks: PageAsks) {
    val ink = LocalInk.current
    val id = offer.app.id
    val good = step is Step.Installed || step is Step.InstalledUnseen
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val trouble = step is Step.StoreStopped || step is Step.AndroidRefused
        if (!trouble) InstallArt(when (step) { Step.InLine -> 0f; is Step.Getting -> if (step.size > 0) step.done.toFloat() / step.size else 0f; else -> 1f }, good, Modifier.width(240.dp))
        val (title, text) = told(name, step, offer, explorer)
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) { Say(title, text) }
        when {
            good -> { Pill("Open", { asks.seen(id); asks.open(id) }, wide = true); Quiet("Done", { asks.seen(id) }) }
            step is Step.AndroidAsks -> { Pill("Show Android’s question", { asks.ask(step) }); Quiet("Stop", { asks.cancel(id) }) }
            step is Step.StoreStopped && step.why == Stop.NOT_ALLOWED -> { Pill("Open Android’s switch", asks::allow); Pill("Try again", { asks.seen(id); asks.install(offer) }, soft = true); Quiet("Not now", { asks.seen(id) }) }
            step is Step.StoreStopped && step.why == Stop.NO_ROOM || step is Step.AndroidRefused && step.why == Refused.NO_ROOM -> { Pill("Make room", asks::space); Quiet("Close", { asks.seen(id) }) }
            step is Step.StoreStopped && step.why in setOf(Stop.UNREACHABLE, Stop.MISSING, Stop.PHONE_ERROR) -> { Pill("Try again", { asks.seen(id); asks.install(offer) }); Quiet("Close", { asks.seen(id) }) }
            trouble -> Pill("Close", { asks.seen(id) }, soft = true)
            step !is Step.Installing -> Pill("Stop", { asks.cancel(id) }, soft = true)
        }
        if (!trouble && !good) {
            val now = when (step) { Step.InLine, is Step.Getting -> 1; Step.Checking -> 2; else -> 3 }
            Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                listOf("Source checked", "Downloading", "Check the file", "Android asks you").forEachIndexed { i, words ->
                    Row(Modifier.semantics(true) { stateDescription = if (i < now) "done" else if (i == now) "now" else "later" }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        if (i < now) Glyph(G.Ok, 22.dp, ink.good, width = 2.2f) else Box(Modifier.size(22.dp).border(if (i == now) 6.dp else 2.dp, if (i == now) ink.main else ink.line, CircleShape))
                        Text(words, style = words(16.sp), color = if (i <= now) ink.ink else ink.quiet)
                    }
                }
            }
        }
    }
}

private fun told(name: String, step: Step, offer: Offer, explorer: Explorer): Pair<String, String> = when (step) {
    Step.InLine -> "Next in line" to "Another app goes first."
    is Step.Getting -> "${size(step.done)} of ${size(step.size)}" to "You can leave this page. It goes on."
    Step.Checking -> "Checking the file" to "Is it exactly what ${offer.source.name} listed?"
    is Step.AndroidAsks -> "Android asks you now" to "The file is right. Android wants to know if you agree."
    Step.Installing -> "Installing" to "Android is putting it on your phone."
    Step.Installed -> "$name is ready" to "Version ${offer.release.version}, signed by the right people."
    Step.InstalledUnseen -> "$name is installed" to "Android says so. It hides apps without an icon, so we couldn’t look ourselves."
    Step.Canceled -> "Stopped" to "Nothing was changed."
    is Step.StoreStopped -> when (step.why) {
        Stop.NOT_ALLOWED -> "Android needs your yes" to "Turn on “Allow from this source” for App Explorer. You can turn it off again at any time."
        Stop.OTHER_KEY_HERE -> "Signed by other people" to "The one on your phone has another signer. Nothing was changed."
        Stop.NEWER_HERE -> "Yours is newer" to "Your phone has a newer version. Nothing was changed."
        Stop.SAME_HERE -> "Already here" to "This version is on your phone."
        Stop.NEEDS_NEWER_ANDROID -> "Your Android is too old for it" to "Nothing was changed."
        Stop.NO_ROOM -> "Not enough room" to explorer.installer.room(com.goreecloud.appexplorer.install.AppDetails(0, offer.release.size, "", emptySet(), emptyList())).let { "It needs ${size(it.needed)} while it installs, and ${size(it.free)} are free." }
        Stop.UNREACHABLE -> "The line broke" to "${offer.source.name} didn’t answer, or stopped in the middle."
        Stop.MISSING -> "The file is not there" to "${offer.source.name} lists it but doesn’t have it right now."
        Stop.CHANGED -> "Stopped for your safety" to "The file is not the one that ${offer.source.name} signed for. It was deleted. Nothing was installed."
        Stop.NOT_AS_LISTED -> "Stopped for your safety" to "What is inside the file doesn’t match what ${offer.source.name} says about it. Nothing was installed."
        Stop.MORE_PERMISSIONS -> "Stopped for your safety" to "The file asks for more than ${offer.source.name} says. Nothing was installed."
        Stop.PHONE_ERROR -> "That didn’t work" to "Your phone couldn’t store or read the file. Nothing was changed."
    }
    is Step.AndroidRefused -> when (step.why) {
        Refused.OTHER_KEY -> "Signed by other people"
        Refused.NEWER_HERE -> "Yours is newer"
        Refused.NO_ROOM -> "Not enough room"
        Refused.BLOCKED -> "Your phone said no"
        Refused.CLASH -> "It clashes with another app"
        Refused.WRONG_PHONE -> "Not made for this phone"
        Refused.DAMAGED -> "Android can’t read the file"
        Refused.TOO_SLOW -> "It took too long"
        Refused.NOT_CONFIRMED -> "We couldn’t confirm it"
        Refused.UNKNOWN -> "Android didn’t install it"
    } to "Nothing was changed. Android’s reason: ${step.code}"
}
