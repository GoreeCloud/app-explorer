package com.goreecloud.appexplorer

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** How brightly each waiting shop is lit. They take turns, and stay dark when less movement is asked for. */
@Composable
private fun lights(shops: Int): (Int) -> Float {
    if (LocalStill.current) return { 0f }
    val time = rememberInfiniteTransition(label = "street").animateFloat(0f, shops.toFloat(), infiniteRepeatable(tween(shops * 500, easing = LinearEasing)), label = "turn")
    return { i ->
        val since = (time.value - i + shops) % shops
        when { since < .15f -> since / .15f; since < .85f -> 1f; since < 1.15f -> (1.15f - since) / .3f; else -> 0f }
    }
}

/** Where an app will stand: a small shop that is still closed. */
@Composable
private fun ClosedShop(size: Dp, lit: () -> Float, wall: Color = LocalInk.current.rest) {
    val shade = LocalInk.current.shade
    Canvas(Modifier.size(size).clip(RoundedCornerShape(size * .3f))) {
        val on = lit().coerceIn(0f, 1f)
        drawRect(lerp(wall, Color(0xFFFFE9B8), on))
        scale(this.size.width / 48f, pivot = Offset.Zero) {
            drawRoundRect(lerp(shade, Color(0xFFFF9326), on), Offset(18f, 29f), Size(12f, 21f), CornerRadius(3f))
            for (i in 0..3) {
                val color = lerp(shade, if (i % 2 == 0) Color(0xFFF0433A) else Color.White, on)
                drawRect(color, Offset(i * 12f, 0f), Size(12.3f, 15f)); drawOval(color, Offset(i * 12f, 9f), Size(12f, 12f))
            }
        }
    }
}

@Composable
private fun Bar(part: Float, high: Dp, top: Dp = 0.dp, color: Color = LocalInk.current.rest) =
    Box(Modifier.padding(top = top).fillMaxWidth(part).height(high).background(color, RoundedCornerShape(8.dp)))

private fun Modifier.loading(what: String) = clearAndSetSemantics { contentDescription = what }

@Composable
private fun RowOutline(a: Float, b: Float, c: Float, lit: () -> Float) {
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 12.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
        ClosedShop(48.dp, lit)
        Column(Modifier.weight(1f)) { Bar(a, 14.dp); Bar(b, 10.dp, 8.dp); Bar(c, 10.dp, 7.dp) }
        Box(Modifier.size(62.dp, 40.dp).background(LocalInk.current.rest, CircleShape))
    }
    Line()
}

private val lengths = listOf(Triple(.46f, .78f, .38f), Triple(.64f, .52f, .34f), Triple(.40f, .70f, .42f), Triple(.52f, .84f, .30f), Triple(.58f, .62f, .40f), Triple(.44f, .74f, .36f))

/** A list of apps that is on its way. With [first], the large place at the top is there too. */
@Composable
internal fun ListOutline(first: Boolean, rows: Int = 5) {
    val ink = LocalInk.current
    val lit = lights(rows + if (first) 1 else 0)
    Column(Modifier.fillMaxWidth().loading("Loading apps"), horizontalAlignment = Alignment.CenterHorizontally) {
        if (first) Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).background(ink.rest), Alignment.Center) {
            Row(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(20.dp, 18.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                ClosedShop(66.dp, { lit(0) }, if (ink.dark) Color(0xFF1A2125) else Color(0xFFF4F7F8))
                Column(Modifier.weight(1f)) { Bar(.62f, 18.dp, color = ink.shade); Bar(.88f, 11.dp, 10.dp, ink.shade); Bar(.52f, 11.dp, 7.dp, ink.shade) }
            }
        }
        Column(Modifier.widthIn(max = PageWide).fillMaxWidth().padding(horizontal = 20.dp)) {
            for (i in 0 until rows) lengths[i % lengths.size].let { (a, b, c) -> RowOutline(a, b, c) { lit(i + if (first) 1 else 0) } }
        }
    }
}

/** An app's page that is on its way. What is known already stands there. */
@Composable
internal fun ColumnScope.PageOutline(name: String?) {
    val ink = LocalInk.current
    val lit = lights(2)
    Row(Modifier.padding(bottom = 14.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
        ClosedShop(72.dp, { lit(0) })
        Column(Modifier.weight(1f)) {
            if (name != null) Text(name, Modifier.semantics { heading() }, style = words(25.sp, 800, 1.15)) else Bar(.6f, 20.dp)
            Bar(.84f, 12.dp, 9.dp)
        }
    }
    Column(Modifier.loading("Loading")) {
        Box(Modifier.fillMaxWidth().height(54.dp).background(ink.rest, CircleShape))
        Heading("Where you can get it")
        Bar(.38f, 14.dp, 12.dp); Bar(.56f, 10.dp, 8.dp); Spacer(Modifier.height(12.dp)); Line()
        Bar(.60f, 14.dp, 12.dp); Bar(.92f, 10.dp, 8.dp); Bar(.48f, 10.dp, 7.dp); Spacer(Modifier.height(12.dp)); Line()
        Heading("What we checked")
        for (part in listOf(.88f, .70f, .78f)) Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Box(Modifier.size(22.dp).background(ink.rest, CircleShape)); Bar(part, 12.dp) }
        Heading("What it can ask for")
        Bar(.94f, 11.dp, 9.dp); Bar(.62f, 11.dp, 9.dp)
    }
}

/** True when nothing was heard for [millis] while something should come. Each new sign of life starts the clock again. */
@Composable
internal fun silent(waiting: Boolean, heard: Any?, millis: Long = 15_000): Boolean {
    var over by remember(waiting, heard) { mutableStateOf(false) }
    LaunchedEffect(waiting, heard) { if (waiting) { delay(millis); over = true } }
    return over
}

/** The internet works, but no source answers. */
@Composable
internal fun Nobody(onAgain: () -> Unit) = Center {
    SlowArt(Modifier.width(250.dp))
    Say("Nobody answers", "Your internet works, but the sources don’t reply.")
    Pill("Try again", onAgain, wide = true)
    Text("Your apps and updates still open.", style = words(14.sp), color = LocalInk.current.quiet)
}
