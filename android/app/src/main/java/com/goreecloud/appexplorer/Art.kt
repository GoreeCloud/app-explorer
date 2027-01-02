package com.goreecloud.appexplorer

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

/** The shop of the approved icon, drawn in its parts so that each part can move. Everything is on the icon's 128 by 128 field. */
private object Shop {
    val red = Color(0xFFF0433A)
    val rim = Color(0xFF1E2A5A)
    val stripes = listOf(
        "M20.68 20H34.12L29 44A8 7.2 0 0 1 13 44Z" to red, "M34.12 20H47.56L45 44A8 7.2 0 0 1 29 44Z" to Color.White, "M47.56 20H61V44A8 7.2 0 0 1 45 44Z" to red,
        "M61 20H74.44L77 44A8 7.2 0 0 1 61 44Z" to Color.White, "M74.44 20H87.88L93 44A8 7.2 0 0 1 77 44Z" to red, "M87.88 20H101.32L109 44A8 7.2 0 0 1 93 44Z" to Color.White,
    ).map { (path, color) -> pathOf(path) to color }
    val note = pathOf("M-4 6V-8L8 -10V4")
    val star = pathOf("M0 -10L2.9 -3.8L9.5 -3L4.6 1.6L5.9 8.3L0 5L-5.9 8.3L-4.6 1.6L-9.5 -3L-2.9 -3.8Z")
    val chat = pathOf("M-10 -5Q-10 -9 -6 -9H6Q10 -9 10 -5V2Q10 6 6 6H-1L-6 10V6Q-10 6 -10 2Z")
    val heart = pathOf("M0 9C-14 -1 -9 -10 -4 -9C0 -9 0 -5 0 -5C0 -5 0 -9 4 -9C9 -10 14 -1 0 9Z")
    val wave = pathOf("M4 10a12 12 0 0 1 16 0M7 13.5a7 7 0 0 1 10 0M12 18v.1")
    val slash = pathOf("M4 4l16 16")
    val tick = pathOf("M77.5 85l3.5 3.5 6-7")
    val flask = pathOf("M-7 -19H7M-5 -19V-5L-16 15Q-19 22 -11 22H11Q19 22 16 15L5 -5V-19")
    val drink = pathOf("M-10 8H10L14 17Q15 20 11 20H-11Q-15 20 -14 17Z")
}
internal enum class Ware(val color: Color) { Note(Color(0xFF7B5CF0)), Chat(Color(0xFF17B26A)), Camera(Color(0xFF0FB5C4)), Heart(Color(0xFFF0476B)), Star(Color(0xFFFF9326)), Chat2(Color(0xFF2F8BFF)) }
private val places = listOf(Offset(36f, 64f) to Ware.Note, Offset(59f, 64f) to Ware.Chat, Offset(59f, 89f) to Ware.Camera, Offset(36f, 89f) to Ware.Heart)

private fun DrawScope.tile(at: Offset, size: Float, what: Ware) = withTransform({ translate(at.x, at.y); scale(size, size, Offset.Zero) }) {
    drawRoundRect(what.color, Offset(-18f, -18f), Size(36f, 36f), CornerRadius(10.8f))
    when (what) {
        Ware.Note -> { drawPath(Shop.note, Color.White, style = Stroke(3.5f, join = StrokeJoin.Round)); drawCircle(Color.White, 4.3f, Offset(-7f, 6f)); drawCircle(Color.White, 4.3f, Offset(5f, 4f)) }
        Ware.Chat, Ware.Chat2 -> drawPath(Shop.chat, Color.White)
        Ware.Camera -> { drawRoundRect(Color.White, Offset(-10f, -6f), Size(20f, 14f), CornerRadius(4f)); drawCircle(what.color, 4f, Offset(0f, 1f)) }
        Ware.Heart -> drawPath(Shop.heart, Color.White)
        Ware.Star -> { drawPath(Shop.star, Color.White); drawPath(Shop.star, Color.White, style = Stroke(2f, join = StrokeJoin.Round)) }
    }
}

private fun DrawScope.lens(at: Offset, r: Float, rim: Color, glass: Boolean = true, long: Float = 1f, alpha: Float = 1f, inside: DrawScope.() -> Unit = {}) = translate(at.x, at.y) {
    rotate(45f, Offset.Zero) {
        drawRect(rim, Offset(r - 1, -3.5f), Size(9f, 7f), alpha)
        drawRoundRect(rim, Offset(r + 5, -6f), Size(22f * long, 12f), CornerRadius(6f), alpha = alpha)
    }
    if (glass) drawCircle(Color(0xFFEAF8FF), r, Offset.Zero, alpha)
    inside()
    drawCircle(rim, r, Offset.Zero, alpha, Stroke(7f))
}

private fun DrawScope.shelves() {
    drawRoundRect(Color(0xFFFFF7E6), Offset(20f, 40f), Size(82f, 68f), CornerRadius(7f))
    for (y in listOf(77f, 102f)) drawLine(Color(0xFFE6CF9E), Offset(27f, y), Offset(95f, y), 3f, StrokeCap.Round)
}

/** [down] goes from 0 to 6: how many stripes have rolled down. */
private fun DrawScope.awning(down: Float = 6f, empty: Color? = null) {
    for ((i, stripe) in Shop.stripes.withIndex()) {
        if (empty != null) drawPath(stripe.first, empty)
        val part = (down - i).coerceIn(0f, 1f)
        if (part > 0) scale(1f, part, Offset(0f, 20f)) { drawPath(stripe.first, stripe.second) }
    }
}

/** A picture on the icon's field. With a [backdrop], white parts stay visible on a white page. */
@Composable
internal fun Field(modifier: Modifier = Modifier, backdrop: Boolean = true, draw: DrawScope.() -> Unit) {
    val soft = LocalInk.current.soft
    Canvas(modifier.aspectRatio(158f / 128f)) {
        val k = size.width / 158f
        withTransform({ scale(k, k, Offset.Zero); translate(18f, 0f) }) {
            if (backdrop) drawOval(soft, Offset(-13f, 6f), Size(148f, 120f))
            draw()
        }
    }
}

private fun ease(x: Float) = FastOutSlowInEasing.transform(x.coerceIn(0f, 1f))

/** Counts from 0 to 1 and starts again. Stands still at [rest] when less movement is asked for. */
@Composable
private fun beat(millis: Int, rest: Float): Float {
    if (LocalStill.current) return rest
    val t by rememberInfiniteTransition(label = "shop").animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "beat")
    return t
}

/** The shop as in the icon. */
@Composable
internal fun ShopArt(modifier: Modifier = Modifier, backdrop: Boolean = false, rim: Color = LocalInk.current.rim) = Field(modifier, backdrop) {
    shelves(); places.forEach { (at, what) -> tile(at, .528f, what) }; awning()
    lens(Offset(87f, 83f), 21f, rim) { tile(Offset.Zero, .778f, Ware.Star) }
}

/** Installing: the awning rolls down stripe by stripe with the download, then the app steps out of the shop. [part] goes from 0 to 1. */
@Composable
internal fun InstallArt(part: Float, over: Boolean, modifier: Modifier = Modifier) {
    val rim = LocalInk.current.rim
    val still = LocalStill.current
    val down by animateFloatAsState(part * 6f, if (still) snap() else tween(260), label = "awning")
    val out by animateFloatAsState(if (over) 1f else 0f, if (still) snap() else spring(.62f, Spring.StiffnessLow), label = "out")
    Field(modifier) {
        shelves(); places.forEach { (at, what) -> tile(at, .528f, what) }
        awning(down, Color(0xB39CCFD2))
        val gone = (1f - out).coerceIn(0f, 1f)
        if (gone > 0f) translate(22f * (1 - gone), 18f * (1 - gone)) { lens(Offset(87f, 83f), 21f, rim, alpha = gone) }
        val at = Offset(87f - 25f * out, 83f - 8f * out)
        tile(at, .778f * (1f + .9f * out), Ware.Star)
        val tick = ((out - .7f) / .3f).coerceIn(0f, 1.1f)
        if (tick > 0f) scale(tick, tick, Offset(82f, 85f)) {
            drawCircle(Color.White, 11.5f, Offset(82f, 85f)); drawCircle(Color(0xFF17B26A), 8.5f, Offset(82f, 85f))
            drawPath(Shop.tick, Color.White, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Looking for updates: the magnifier goes from app to app, and what it looks at grows. */
@Composable
internal fun LookArt(modifier: Modifier = Modifier) {
    val rim = LocalInk.current.rim
    val t = beat(6000, .33f) * 4f
    Field(modifier) {
        shelves()
        val i = t.toInt() % 4
        val move = ease((t % 1f - .64f) / .36f)
        val from = places[i].first
        val to = places[(i + 1) % 4].first
        val at = Offset(from.x + (to.x - from.x) * move, from.y + (to.y - from.y) * move)
        drawCircle(Color(0xFFEAF8FF), 16f, at)
        places.forEachIndexed { n, (spot, what) ->
            val near = when (n) { i -> 1f - ease((t % 1f - .52f) / .28f); (i + 1) % 4 -> ease((t % 1f - .76f) / .24f); else -> 0f }
            tile(spot, .528f * (1f + .32f * near), what)
        }
        awning(); lens(at, 16f, rim, glass = false, long = .8f)
    }
}

/** No internet: the shutter comes down once and the sign turns over. */
@Composable
internal fun ClosedArt(modifier: Modifier = Modifier) {
    val still = LocalStill.current
    val down = remember { Animatable(if (still) 1f else 0f) }
    val sign = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { down.animateTo(1f, tween(1100, 250, FastOutSlowInEasing)); sign.animateTo(1f, tween(320)) }
    Field(modifier) {
        shelves(); places.forEach { (at, what) -> tile(at, .528f, what) }
        tile(Offset(84f, 64f), .528f, Ware.Star); tile(Offset(84f, 89f), .528f, Ware.Chat2)
        clipRect(23f, 40f, 99f, 105f) {
            translate(0f, -66f * (1f - down.value)) {
                drawRect(Color(0xFF86A9B0), Offset(23f, 40f), Size(76f, 65f))
                for (n in 0..8) drawRoundRect(if (n % 2 == 0) Color(0xFFBCD6DA) else Color(0xFFA9C7CC), Offset(24f, 47f + n * 6.4f), Size(74f, 5.2f), CornerRadius(1.6f))
            }
        }
        awning()
        if (sign.value > 0f) scale(sign.value, 1f, Offset(61f, 78f)) {
            drawRoundRect(Color.White, Offset(39f, 66f), Size(44f, 24f), CornerRadius(7f)); drawRoundRect(Shop.rim, Offset(39f, 66f), Size(44f, 24f), CornerRadius(7f), Stroke(3.5f))
            withTransform({ translate(52.8f, 70f); scale(.68f, .68f, Offset.Zero) }) {
                drawPath(Shop.wave, Shop.rim, style = Stroke(3f, cap = StrokeCap.Round)); drawPath(Shop.slash, Shop.red, style = Stroke(3f, cap = StrokeCap.Round))
            }
        }
    }
}

/** Nothing found: empty places on the shelves. */
@Composable
internal fun EmptyArt(modifier: Modifier = Modifier) {
    val rim = LocalInk.current.rim
    Field(modifier) {
        shelves()
        for (x in listOf(38f, 61f, 84f)) for (y in listOf(64f, 89f)) drawRoundRect(Color(0xFFD9C08A), Offset(x - 9.5f, y - 9.5f), Size(19f, 19f), CornerRadius(5.7f), Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3.5f))))
        awning()
        lens(Offset(106f, 84f), 19f, rim) {
            drawCircle(Shop.rim, 2.6f, Offset(-6f, -1f)); drawCircle(Shop.rim, 2.6f, Offset(6f, -1f))
            drawArc(Shop.rim, 200f, 140f, false, Offset(-5f, 5f), Size(10f, 7f), style = Stroke(2.6f, cap = StrokeCap.Round))
        }
    }
}

/** Nobody answers: the shelves wait, and so does the clock. */
@Composable
internal fun SlowArt(modifier: Modifier = Modifier) = Field(modifier) {
    shelves()
    for (x in listOf(41f, 61f)) for (y in listOf(67.5f, 91.5f)) drawRoundRect(Color(0xFFC9AE74), Offset(x - 8f, y - 7.5f), Size(16f, 15f), CornerRadius(4.5f), Stroke(2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))))
    awning()
    drawCircle(Color.White, 15f, Offset(88f, 88f)); drawCircle(Shop.rim, 15f, Offset(88f, 88f), style = Stroke(4.5f))
    drawPath(pathOf("M88 80v8l6 4"), Shop.rim, style = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
internal fun LabsArt(modifier: Modifier = Modifier) = Field(modifier) {
    shelves(); tile(Offset(38f, 64f), .528f, Ware.Note); tile(Offset(84f, 64f), .528f, Ware.Chat)
    translate(61f, 78f) {
        drawPath(Shop.flask, Color(0xFFEAF8FF)); drawPath(Shop.drink, Color(0xFFFF9326))
        drawPath(Shop.flask, Shop.rim, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Color.White, 2f, Offset(-2f, 13f)); drawCircle(Color.White, 1.5f, Offset(4f, 10f))
    }
    awning()
}

/** Three shops side by side, for the page about sources. */
@Composable
internal fun StreetArt(modifier: Modifier = Modifier) = Canvas(modifier.aspectRatio(250f / 128f)) {
    val k = size.width / 250f
    scale(k, k, Offset.Zero) {
        for ((x, y, s) in listOf(Triple(-8f, 26f, .72f), Triple(172f, 26f, .72f), Triple(62f, -2f, 1.02f))) withTransform({ translate(x, y); scale(s, s, Offset.Zero) }) {
            drawRoundRect(Color(0xFFFFF7E6), Offset(20f, 40f), Size(82f, 58f), CornerRadius(7f))
            val (a, b, c) = when (x) { -8f -> Triple(Ware.Note, Ware.Chat, Color(0xFFFF9326)); 172f -> Triple(Ware.Heart, Ware.Star, Color(0xFF7B5CF0)); else -> Triple(Ware.Camera, Ware.Heart, Shop.red) }
            tile(Offset(42f, 68f), .6f, a); tile(Offset(78f, 68f), .6f, b)
            for ((path, color) in Shop.stripes) drawPath(path, if (color == Shop.red) c else color)
        }
    }
}

/** The shop with a green tick, for the page about updates. */
@Composable
internal fun TickArt(modifier: Modifier = Modifier) = Field(modifier, backdrop = false) {
    shelves(); places.forEach { (at, what) -> tile(at, .528f, what) }; awning()
    drawCircle(Color.White, 27.5f, Offset(98f, 88f)); drawCircle(Color(0xFF17B26A), 22.5f, Offset(98f, 88f))
    drawPath(pathOf("M87 88l8 8 14-16"), Color.White, style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
