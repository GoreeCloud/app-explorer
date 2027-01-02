package com.goreecloud.appexplorer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The three approved setup steps. */
@Composable
internal fun Setup(step: Int, explorer: Explorer, onStep: (Int) -> Unit, onSeeAll: () -> Unit, onFinish: () -> Unit) {
    val choices = explorer.choices
    BackHandler(step > 1) { onStep(step - 1) }
    when (step) {
        1 -> Page(1, "Start exploring", { onStep(2) }, { ShopArt(it, rim = LocalInk.current.rim) }) {
            Words("Find open apps.\nKnow where they come from.", "15 sources are ready. No account needed.")
        }
        2 -> {
            var futo by remember { mutableStateOf(explorer.shelves.sources().any { it.id == "FUTO" && it.on }) }
            Page(2, "Continue", { onStep(3) }, { StreetArt(it) }, "See all 15" to onSeeAll) {
                Words("15 sources in one place", "Each app shows who supplies it. We check that it really comes from them.")
                Spacer(Modifier.height(14.dp))
                Pick("Also show FUTO apps", "Free to use, but not fully open source", futo) { futo = it; explorer.use("FUTO", it) }
            }
        }
        else -> Page(3, "Open the shop", onFinish, { TickArt(it) }) {
            Words("How should updates work?", null)
            Spacer(Modifier.height(14.dp))
            Pick("Look for updates daily", "On Wi-Fi only", choices.often == Often.Day) { choices.often = if (it) Often.Day else Often.Never }
            Pick("Tell me when one is ready", "At most once a day", choices.tell) { choices.tell = it }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x55FFFFFF)))
            Text("When you install your first app, Android asks if App Explorer may do that. You can say no.", Modifier.padding(top = 12.dp), style = words(14.sp, 500, 1.4), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Words(title: String, line: String?) {
    Text(title, Modifier.fillMaxWidth().semantics { heading() }, style = words(31.sp, 800, 1.15), textAlign = TextAlign.Center)
    line?.let { Text(it, Modifier.fillMaxWidth().padding(top = 10.dp), style = words(17.sp, 600, 1.35), textAlign = TextAlign.Center) }
}

@Composable
private fun Pick(name: String, line: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x55FFFFFF)))
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 60.dp).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f)) { Text(name, style = words(17.sp, 700, 1.25)); Text(line, style = words(14.sp, 400, 1.35), color = Color(0xFFE3F6F7)) }
        Switch(on, Color.White, Color(0xFF04667A), Color.White)
    }
}

@Composable
private fun Page(step: Int, button: String, onNext: () -> Unit, art: @Composable (Modifier) -> Unit, other: Pair<String, () -> Unit>? = null, words: @Composable ColumnScope.() -> Unit) {
    val dark = LocalInk.current.dark
    val sky = if (dark) Brush.verticalGradient(0f to Color(0xFF0E5B60), .52f to Color(0xFF07343C), 1f to Color(0xFF052A33))
    else Brush.verticalGradient(0f to Color(0xFF27CDBF), .52f to Color(0xFF067585), 1f to Color(0xFF04667A))
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        BoxWithConstraints(Modifier.fillMaxSize().background(sky).safeDrawingPadding(), Alignment.Center) {
            val high = maxHeight
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = high).padding(horizontal = 24.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).heightIn(min = 170.dp).fillMaxWidth(), Alignment.Center) { art(Modifier.widthIn(max = 300.dp).fillMaxWidth(.86f)) }
                words()
                Row(Modifier.padding(vertical = 20.dp).clearAndSetSemantics { contentDescription = "Step $step of 3" }, Arrangement.spacedBy(7.dp)) {
                    for (i in 1..3) Box(Modifier.size(if (i == step) 26.dp else 8.dp, 8.dp).background(if (i == step) Color.White else Color(0x88FFFFFF), CircleShape))
                }
                Pill(button, onNext, wide = true, fill = if (dark) Color(0xFF6FDCE6) else Color.White, ink = if (dark) Color(0xFF00343B) else Color(0xFF14181B))
                other?.let { (label, go) -> Quiet(label, go, ink = Color.White) }
            }
        }
    }
}
