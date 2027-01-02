package com.goreecloud.appexplorer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun Modifier.composedTarget(targets: Targets, name: String) = onGloballyPositioned { targets.found[name] = it.boundsInRoot() }

internal enum class Tip(val target: String, val place: Place, val title: String, val text: String) {
    From("from", Place.Discover, "Look here first", "This line says who supplies the app. Tap it to see why we trust them."),
    New("new", Place.Updates, "It wants something new", "This update asks for more than before. It never installs by itself. You decide."),
    Switch("switch", Place.Sources, "You choose the sources", "Turn one off and its apps disappear from your lists. Apps you already have stay."),
}

/** The magnifier of the icon, over the real thing that the tip is about. */
@Composable
internal fun TipOver(tip: Tip, at: Rect, number: Int, from: String, onSkip: () -> Unit, onNext: () -> Unit) {
    val ink = LocalInk.current
    BoxWithConstraints(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = null) { }.semantics { paneTitle = "Tip $number of 3" }) {
        val wide = constraints.maxWidth.toFloat()
        val high = constraints.maxHeight.toFloat()
        val dp = LocalDensity.current.density
        val r = 54f * dp
        // For a whole line of a list, the words about the source stand low and to the left.
        val x = (if (tip == Tip.From) at.left + 130f * dp else at.center.x).coerceIn(r + 8 * dp, wide - r - 8 * dp)
        val y = (if (tip == Tip.From) at.bottom - 22f * dp else at.center.y).coerceIn(r + 30 * dp, high - r - 30 * dp)
        val below = y + r + 250 * dp < high
        val left = x < wide * .6f
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0xA80A171B))
            rotate(if (left == below) 38f else if (below) 142f else if (left) -38f else 218f, Offset(x, y)) {
                drawRect(ink.rim, Offset(x + r - 4 * dp, y - 7 * dp), Size(16 * dp, 14 * dp))
                drawRoundRect(ink.rim, Offset(x + r + 6 * dp, y - 12 * dp), Size(44 * dp, 24 * dp), CornerRadius(12 * dp))
            }
            drawCircle(Color.White, r, Offset(x, y)); drawCircle(ink.rim, r, Offset(x, y), style = Stroke(11 * dp))
        }
        Box(Modifier.offset { IntOffset((x - r).toInt(), (y - r).toInt()) }.size(108.dp).clearAndSetSemantics { }, Alignment.Center) {
            when (tip) {
                Tip.From -> Text("From\n$from", Modifier.padding(horizontal = 12.dp), maxLines = 3, style = words(18.sp, 700, 1.15), color = Color(0xFF14181B), textAlign = TextAlign.Center)
                Tip.New -> Text("1 new", Modifier.background(Color(0xFFFFE3B3), RoundedCornerShape(50)).padding(12.dp, 6.dp), style = words(18.sp, 700, 1.1), color = Color(0xFF5B3500))
                Tip.Switch -> Switch(true, Color(0xFF00707F), Color.White)
            }
        }
        Column(
            Modifier.align(if (below) Alignment.TopCenter else Alignment.BottomCenter)
                .then(if (below) Modifier.offset { IntOffset(0, (y + r + 22 * dp).toInt()) } else Modifier.offset { IntOffset(0, (y - r - 22 * dp - high).toInt()) })
                .padding(horizontal = 14.dp).widthIn(max = 440.dp).fillMaxWidth().background(if (ink.dark) Color(0xFF0B4550) else Color(0xFF04667A), RoundedCornerShape(30.dp)).padding(20.dp, 18.dp, 16.dp, 12.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                Text(tip.title, Modifier.semantics { heading() }, style = words(21.sp, 800, 1.2))
                Text(tip.text, Modifier.padding(top = 6.dp), style = Plain)
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$number of 3", Modifier.weight(1f), style = words(14.sp))
                    if (tip != Tip.Switch) Quiet("Skip", onSkip, ink = Color.White)
                    Pill(if (tip == Tip.Switch) "Done" else "Next", onNext, fill = Color.White, ink = Color(0xFF14181B))
                }
            }
        }
    }
}
