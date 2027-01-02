package com.goreecloud.appexplorer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.goreecloud.appexplorer.engine.Picture

private val Tall = 280.dp
private const val SMALL = 800
private const val LARGE = 2400

/** Where the screenshots of an app come from: the chosen source, or the first other one that has some. */
internal fun shotsOf(offer: Offer, all: List<Offer>): Offer? = (listOf(offer) + all).firstOrNull { it.app.pictures.isNotEmpty() }

private sealed interface Shot {
    data object Coming : Shot
    data object Failed : Shot
    class Here(val image: ImageBitmap) : Shot
}

@Composable
private fun shot(source: String, picture: Picture, side: Int, round: Int): Shot {
    val context = LocalContext.current
    val one by produceState<Shot>(Pictures.of(context).kept(picture, side)?.let(Shot::Here) ?: Shot.Coming, picture, side, round) {
        if (value !is Shot.Here) {
            value = Shot.Coming
            value = Pictures.of(context).get(source, picture, side, true)?.let(Shot::Here) ?: Shot.Failed
        }
    }
    return one
}

/** The screenshots that the makers gave to the source. Each is loaded only when it comes into view, and only from that source. */
@Composable
internal fun Screenshots(offer: Offer, all: List<Offer>) {
    val ink = LocalInk.current
    val from = shotsOf(offer, all) ?: return
    val pictures = from.app.pictures
    val name = offer.app.name
    Heading("Screenshots")
    if (!Explorer.of(LocalContext.current).choices.pictures) {
        Text("Pictures are turned off in your settings.", style = words(15.sp), color = ink.quiet)
        return
    }
    if (from !== offer) Text("From ${from.source.name}, because ${offer.source.name} has none.", Modifier.padding(bottom = 4.dp), style = words(14.sp), color = ink.quiet)
    var large by rememberSaveable(offer.app.id) { mutableStateOf<Int?>(null) }
    LazyRow(Modifier.fillMaxWidth().edgeToEdge(20.dp).padding(top = 6.dp), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(pictures, key = { i, it -> "$i ${it.sha256}" }) { i, picture ->
            var round by remember { mutableIntStateOf(0) }
            val now = shot(from.source.id, picture, SMALL, round)
            val says = "Screenshot ${i + 1} of ${pictures.size} of $name"
            Surface(
                { if (now == Shot.Failed) round++ else large = i },
                Modifier.height(Tall).semantics { role = Role.Button; contentDescription = if (now == Shot.Failed) "$says. Not loaded. Try again" else says },
                shape = RoundedCornerShape(18.dp), color = ink.line, contentColor = ink.ink,
            ) {
                // A very wide one fills its place here. The large view shows all of it.
                when (now) {
                    is Shot.Here -> Image(now.image, null, Modifier.fillMaxHeight().width((Tall * now.image.width.toFloat() / now.image.height).coerceIn(90.dp, 320.dp)), contentScale = ContentScale.Crop)
                    Shot.Coming -> Box(Modifier.width(Tall * 9f / 19.5f).fillMaxHeight())
                    Shot.Failed -> Column(Modifier.width(Tall * 9f / 19.5f).fillMaxHeight().padding(10.dp).clearAndSetSemantics { }, Arrangement.Center, Alignment.CenterHorizontally) {
                        Text("Not loaded", style = words(14.sp, 700), textAlign = TextAlign.Center)
                        Text("Tap to try again", style = words(13.sp), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
    large?.let { start -> Large(name, from.source.id, pictures, start.coerceIn(pictures.indices)) { large = null } }
}

/** One screenshot over the whole screen. Swiping shows the next one. */
@Composable
private fun Large(name: String, source: String, pictures: List<Picture>, start: Int, onClose: () -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    val pages = rememberPagerState(start) { pictures.size }
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0E10)).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${pages.currentPage + 1} of ${pictures.size}", Modifier.weight(1f), style = words(16.sp, 700), color = Color.White)
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) { RoundGlyph(G.Close, "Close", onClose) }
        }
        HorizontalPager(pages, Modifier.weight(1f).fillMaxWidth(), pageSpacing = 16.dp) { i ->
            var round by remember { mutableIntStateOf(0) }
            val picture = pictures[i]
            // The small one stands in until the sharp one is here.
            val small = Pictures.of(LocalContext.current).kept(picture, SMALL)
            val now = shot(source, picture, LARGE, round)
            val image = (now as? Shot.Here)?.image ?: small
            Box(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(bottom = 12.dp), Alignment.Center) {
                if (image != null) Image(image, "Screenshot ${i + 1} of ${pictures.size} of $name", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else if (now == Shot.Failed) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Not loaded", style = words(18.sp, 700), color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Pill("Try again", { round++ })
                }
            }
        }
    }
}

/** Lets a row reach both edges of the screen although the page around it has a margin. */
private fun Modifier.edgeToEdge(margin: Dp) = layout { what, room ->
    val side = margin.roundToPx()
    val wide = room.maxWidth + 2 * side
    val placed = what.measure(room.copy(minWidth = wide, maxWidth = wide))
    layout(room.maxWidth, placed.height) { placed.place(-side, 0) }
}
