package com.goreecloud.appexplorer

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.goreecloud.ui.material3.GoreeCloudExpressiveTheme

/** The colors of the approved drawings. */
internal class Ink(
    val page: Color, val ink: Color, val quiet: Color, val line: Color, val main: Color, val onMain: Color, val soft: Color, val onSoft: Color, val bar: Color,
    val good: Color, val care: Color, val warn: Color, val onWarn: Color, val rim: Color, val dark: Boolean,
    /** What stands in for something that is still on its way. */
    val rest: Color, val shade: Color,
)
private val Light = Ink(Color(0xFFFBFCFC), Color(0xFF14181B), Color(0xFF56626A), Color(0xFFE3E8EA), Color(0xFF00707F), Color.White, Color(0xFFD3F2F4), Color(0xFF00444E), Color(0xFAFFFFFF),
    Color(0xFF14803C), Color(0xFF9A5B00), Color(0xFFFFE3B3), Color(0xFF5B3500), Color(0xFF1E2A5A), false, Color(0xFFE4EAEC), Color(0xFFCFD8DB))
private val Dark = Ink(Color(0xFF0F1315), Color(0xFFEEF2F3), Color(0xFFA5B1B7), Color(0xFF262D31), Color(0xFF6FDCE6), Color(0xFF00343B), Color(0xFF0B4550), Color(0xFFEAFCFF), Color(0xFA1B2226),
    Color(0xFF6FDC8C), Color(0xFFFFC766), Color(0xFF5A3B00), Color(0xFFFFE0A8), Color(0xFF3ED2C4), true, Color(0xFF232B30), Color(0xFF36424A))
internal val LocalInk = staticCompositionLocalOf { Light }
/** True inside a line of a list that stands out. Soft buttons would vanish there. */
internal val LocalMarked = staticCompositionLocalOf { false }
/** On a tablet: the app whose page stands beside the list. */
internal val LocalOpened = staticCompositionLocalOf<String?> { null }
/** True when the person or the phone asks for less movement. */
internal val LocalStill = staticCompositionLocalOf { false }

@Composable
internal fun ExplorerTheme(dark: Boolean, still: Boolean, content: @Composable () -> Unit) {
    val quiet = still || remember { !ValueAnimator.areAnimatorsEnabled() }
    val ink = if (dark) Dark else Light
    GoreeCloudExpressiveTheme(customAccent = Light.main, darkTheme = dark, reduceMotion = quiet) {
        MaterialTheme(MaterialTheme.colorScheme.copy(primary = ink.main, onPrimary = ink.onMain, primaryContainer = ink.soft, onPrimaryContainer = ink.onSoft, surfaceTint = ink.main)) {
            CompositionLocalProvider(LocalInk provides ink, LocalStill provides quiet, LocalContentColor provides ink.ink, content = content)
        }
    }
}

internal fun words(size: TextUnit, weight: Int = 400, line: Double = 1.35) = TextStyle(fontSize = size, fontWeight = FontWeight(weight), lineHeight = size * line, lineBreak = if (weight >= 800) LineBreak.Heading else LineBreak.Paragraph)
internal val Title = words(28.sp, 800, 1.15)
internal val Part = words(18.sp, 800, 1.25)
internal val RowName = words(16.sp, 700, 1.25)
internal val RowLine = words(13.sp, 400, 1.35)
internal val Plain = words(16.sp, 400, 1.45)
internal val OnButton = words(15.sp, 700, 1.2)
internal val PageWide = 640.dp

private fun ring(x: Double, y: Double, r: Double) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0Z"
private fun box(x: Double, y: Double, w: Double, h: Double, r: Double) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}Z"

/** Line pictures on a 24 by 24 field, from the approved drawings. */
internal enum class G(val path: String) {
    Back("M19 12H5M12 5l-7 7 7 7"), Find(ring(11.0, 11.0, 7.0) + "M20 20l-4-4"), Ok(ring(12.0, 12.0, 9.0) + "M8 12l3 3 5-6"), Care(ring(12.0, 12.0, 9.0) + "M12 7v6M12 16.5v.1"),
    Close("M6 6l12 12M18 6L6 18"), Go("M9 5l7 7-7 7"), Get("M12 4v11M7 11l5 5 5-5M5 20h14"), Bell("M6 17V11a6 6 0 0 1 12 0v6l2 2H4ZM10 21h4"),
    Shot(box(6.0, 3.0, 12.0, 18.0, 3.0) + "M10 18h4"), Sun(ring(12.0, 12.0, 4.0) + "M12 3v1M12 20v1M3 12h1M20 12h1M6 6l.5.5M17.5 17.5l.5.5M18 6l-.5.5M6.5 17.5L6 18"),
    Flask("M10 3v6L5 18a2 2 0 0 0 2 3h10a2 2 0 0 0 2-3L14 9V3M8 3h8M7.5 15h9"), Spark("M12 4l2 6 6 2-6 2-2 6-2-6-6-2 6-2Z"),
    Help(ring(12.0, 12.0, 9.0) + "M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.3-1 .8-1 1.7M12 17v.1"), Info(ring(12.0, 12.0, 9.0) + "M12 11v5M12 8v.1"),
    Lock(box(5.0, 11.0, 14.0, 9.0, 3.0) + "M8 11V8a4 4 0 0 1 8 0v3"), Wave("M4 10a12 12 0 0 1 16 0M7 13.5a7 7 0 0 1 10 0M12 18v.1"),
    Discover(ring(12.0, 12.0, 9.0) + "M15.5 8.5l-2 5-5 2 2-5Z"), Library(box(4.0, 4.0, 7.0, 7.0, 2.0) + box(13.0, 4.0, 7.0, 7.0, 2.0) + box(4.0, 13.0, 7.0, 7.0, 2.0) + box(13.0, 13.0, 7.0, 7.0, 2.0)),
    Sources(ring(12.0, 5.0, 2.5) + ring(5.0, 18.0, 2.5) + ring(19.0, 18.0, 2.5) + "M12 8v4M12 12l-5 4M12 12l5 4"), Gear("M4 7h9M17 7h3M4 17h3M11 17h9" + ring(15.0, 7.0, 2.0) + ring(9.0, 17.0, 2.0)),
    Bulb("M9 17h6M10 20h4M8 14a6 6 0 1 1 8 0c-.7.7-1 1.5-1 3H9c0-1.5-.3-2.3-1-3Z"), Shield("M12 3L5 6v5c0 5 3 8 7 10 4-2 7-5 7-10V6Z"), Code("M8 7l-5 5 5 5M16 7l5 5-5 5"), Doc("M7 3h7l4 4v14H7ZM10 12h5M10 16h5"),
    Copy(box(8.0, 8.0, 12.0, 12.0, 3.0) + "M16 8V6a2 2 0 0 0 -2 -2H6a2 2 0 0 0 -2 2v8a2 2 0 0 0 2 2h2"), Paste(box(6.0, 5.0, 12.0, 16.0, 3.0) + "M9 5a3 2 0 0 1 6 0v2H9ZM9.5 12h5M9.5 16h5"),
    Cut(ring(7.0, 18.0, 2.5) + ring(17.0, 18.0, 2.5) + "M8.4 16L16 4M15.6 16L8 4"), All("M4 7V5a1 1 0 0 1 1 -1h2M17 4h2a1 1 0 0 1 1 1v2M20 17v2a1 1 0 0 1 -1 1h-2M7 20H5a1 1 0 0 1 -1 -1v-2M8 9h8M8 12h8M8 15h5"),
    Share(ring(6.0, 12.0, 2.5) + ring(17.0, 6.0, 2.5) + ring(17.0, 18.0, 2.5) + "M8.3 10.8l6.4 -3.5M8.3 13.2l6.4 3.5"), Link("M10 14a4 4 0 0 0 6 0l3 -3a4 4 0 0 0 -6 -6l-1 1M14 10a4 4 0 0 0 -6 0l-3 3a4 4 0 0 0 6 6l1 -1"),
    Name("M5 7V5h14v2M12 5v14M9 19h6"),
}

internal fun pathOf(data: String): Path = PathParser().parsePathString(data).toPath()
private val drawn = HashMap<G, Path>()

@Composable
internal fun Glyph(which: G, size: Dp = 24.dp, tint: Color = LocalContentColor.current, modifier: Modifier = Modifier, width: Float = 2f) {
    val path = remember(which) { drawn.getOrPut(which) { pathOf(which.path) } }
    Canvas(modifier.size(size)) { scale(this.size.width / 24f, pivot = Offset.Zero) { drawPath(path, tint, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
}

@Composable
internal fun Pill(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, soft: Boolean = false, wide: Boolean = false, says: String = label,
    fill: Color = if (soft && !LocalMarked.current) LocalInk.current.soft else LocalInk.current.main, ink: Color = if (soft && !LocalMarked.current) LocalInk.current.onSoft else LocalInk.current.onMain,
) = Surface(
    onClick, modifier.then(if (wide) Modifier.fillMaxWidth() else Modifier).sizeIn(minWidth = 64.dp, minHeight = if (wide) 54.dp else 48.dp)
        .semantics { role = Role.Button; if (says != label) contentDescription = says },
    shape = CircleShape, color = fill, contentColor = ink,
) { Box(Modifier.padding(horizontal = 18.dp, vertical = 8.dp), Alignment.Center) { Text(label, style = if (wide) words(17.sp, 700, 1.2) else OnButton, textAlign = TextAlign.Center) } }

/** Words that act like a button, for the quieter choice. */
@Composable
internal fun Quiet(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, ink: Color = LocalInk.current.main) =
    Surface(onClick, modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { role = Role.Button }, shape = CircleShape, color = Color.Transparent, contentColor = ink) {
        Box(Modifier.padding(horizontal = 12.dp), Alignment.Center) { Text(label, style = OnButton) }
    }

@Composable
internal fun RoundGlyph(which: G, says: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Surface(onClick, modifier.size(48.dp).semantics { role = Role.Button; contentDescription = says }, shape = CircleShape, color = Color.Transparent, contentColor = LocalContentColor.current) { Box(contentAlignment = Alignment.Center) { Glyph(which, 26.dp) } }

@Composable
internal fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalInk.current.line))

@Composable
internal fun Switch(on: Boolean, fill: Color = LocalInk.current.main, knob: Color = LocalInk.current.onMain, off: Color = LocalInk.current.quiet) =
    Box(Modifier.size(46.dp, 28.dp).then(if (on) Modifier.background(fill, CircleShape) else Modifier.border(2.dp, off, CircleShape)), if (on) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.padding(horizontal = if (on) 3.dp else 6.dp).size(if (on) 22.dp else 16.dp).background(if (on) knob else off, CircleShape))
    }

/** A whole line that turns something on or off. */
@Composable
internal fun Toggle(name: String, line: String?, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, tag: String? = null) {
    Row(modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 60.dp).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Column(Modifier.weight(1f)) { Text(name, style = RowName); line?.let { Text(it, style = RowLine, color = LocalInk.current.quiet) } }
        tag?.let { Tag(it, true) }
        Switch(on)
    }
    Line()
}

@Composable
internal fun Choice(name: String, line: String?, on: Boolean, onPick: () -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().selectable(on, role = Role.RadioButton, onClick = onPick).heightIn(min = 52.dp).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Box(Modifier.size(24.dp).border(if (on) 7.5.dp else 2.5.dp, if (on) ink.main else ink.quiet, CircleShape))
        Column(Modifier.weight(1f)) { Text(name, style = RowName); line?.let { Text(it, style = RowLine, color = ink.quiet) } }
    }
    Line()
}

/** A line that leads to another page. */
@Composable
internal fun Lead(name: String, line: String?, onGo: () -> Unit, glyph: G? = null, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    Surface(onGo, modifier.fillMaxWidth().semantics { role = Role.Button }, color = Color.Transparent, contentColor = ink.ink) {
        Row(Modifier.heightIn(min = 58.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            glyph?.let { Glyph(it, 26.dp, ink.main) }
            Column(Modifier.weight(1f)) { Text(name, style = RowName); line?.let { Text(it, style = RowLine, color = ink.quiet) } }
            Glyph(G.Go, 20.dp, ink.quiet)
        }
    }
    Line()
}

@Composable
internal fun Tag(text: String, warn: Boolean = false, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    Text(text, modifier.background(if (warn) ink.warn else ink.soft, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), style = words(13.sp, 700, 1.2), color = if (warn) ink.onWarn else ink.onSoft)
}

@Composable
internal fun Fact(good: Boolean, text: String) = Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val ink = LocalInk.current
    Glyph(if (good) G.Ok else G.Care, 22.dp, if (good) ink.good else ink.care, width = 2.2f)
    Text(text, style = words(15.sp, 400, 1.4))
}

@Composable
internal fun Heading(text: String) = Text(text, Modifier.padding(top = 18.dp, bottom = 4.dp).semantics { heading() }, style = Part)

/** One app in a list. The words open its page, holding them offers to copy or share, and [action] is what can be done right here. */
@Composable
internal fun AppRow(source: String, icon: com.goreecloud.appexplorer.engine.Picture?, name: String, line: String, from: String?, onOpen: () -> Unit, modifier: Modifier = Modifier, here: String? = null, id: String? = here, action: @Composable RowScope.() -> Unit) {
    val ink = LocalInk.current
    var held by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().then(if (held || (id != null && id == LocalOpened.current)) Modifier.drawBehind { val side = 10.dp.toPx(); drawRoundRect(ink.soft, Offset(-side, 0f), Size(size.width + 2 * side, size.height), CornerRadius(22.dp.toPx())) } else Modifier), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).combinedClickable(onLongClickLabel = if (id != null) "Copy or share" else null, onLongClick = if (id != null) ({ held = true }) else null, onClick = onOpen)) {
            Row(Modifier.heightIn(min = 72.dp).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                if (here != null) PhoneIcon(here, name, 48.dp) else AppIcon(source, icon, name, 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(name, style = RowName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (line.isNotEmpty()) Text(line, style = RowLine, color = ink.quiet, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    from?.let { Text(it, style = RowLine, color = ink.quiet, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        CompositionLocalProvider(LocalMarked provides (held || (id != null && id == LocalOpened.current))) { action() }
        if (held && id != null) AppMenu(id, name) { held = false }
    }
    Line()
}

internal fun size(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1e9)
    bytes >= 10_000_000 -> "${Math.round(bytes / 1e6)} MB"
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1e6)
    else -> "${maxOf(1, bytes / 1000)} KB"
}

internal fun ago(time: Long, now: Long = System.currentTimeMillis()): String = when (val days = java.time.temporal.ChronoUnit.DAYS.between(day(time), day(now))) {
    in Long.MIN_VALUE..0 -> "today"
    1L -> "yesterday"
    in 2..60 -> "$days days ago"
    in 61..729 -> "${days / 30} months ago"
    else -> "${days / 365} years ago"
}
private fun day(time: Long) = java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
internal fun many(n: Int, one: String, more: String = one + "s") = "%,d %s".format(n, if (n == 1) one else more)
