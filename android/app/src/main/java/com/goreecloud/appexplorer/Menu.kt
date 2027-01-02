package com.goreecloud.appexplorer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuItem
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One line of a menu. */
internal class Act(val glyph: G, val label: String, val line: String? = null, val run: () -> Unit)

private val red = Color(0xFFF0433A)

/** App Explorer's own menu, with the edge of the awning. [near] is what it belongs to, seen from the place where the menu is called. */
@Composable
internal fun ShopMenu(acts: List<Act>, near: Rect?, onClose: () -> Unit, holdsFocus: Boolean) {
    val ink = LocalInk.current
    val density = LocalDensity.current
    BackHandler(onBack = onClose)
    val place = remember(near, density) { Beside(near, with(density) { 10.dp.roundToPx() }, with(density) { (if (near == null) 4.dp else 30.dp).roundToPx() }) }
    Popup(place, onClose, PopupProperties(focusable = holdsFocus)) {
        Surface(Modifier.padding(6.dp).semantics { paneTitle = "Menu" }, RoundedCornerShape(22.dp), if (ink.dark) Color(0xFF232C31) else Color.White, ink.ink, shadowElevation = 12.dp) {
            Box(Modifier.width(IntrinsicSize.Max).widthIn(min = 226.dp, max = 300.dp)) {
                Canvas(Modifier.matchParentSize()) {
                    val many = (size.width / 23.dp.toPx()).roundToInt().coerceAtLeast(2)
                    val wide = size.width / many
                    for (i in 0 until many) {
                        // A thin shade keeps the white parts visible on a white menu.
                        drawOval(Color(0x33000000), Offset(i * wide, -2.dp.toPx()), Size(wide, 14.dp.toPx()))
                        drawOval(if (i % 2 == 0) red else Color.White, Offset(i * wide, -3.dp.toPx()), Size(wide, 14.dp.toPx()))
                        drawRect(if (i % 2 == 0) red else Color.White, Offset(i * wide, 0f), Size(wide + 1f, 4.dp.toPx()))
                    }
                }
                Column(Modifier.padding(top = 18.dp, bottom = 8.dp).verticalScroll(rememberScrollState())) {
                    acts.forEach { one ->
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = one.run).heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 9.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
                            Glyph(one.glyph, 22.dp, ink.main)
                            Column { Text(one.label, style = words(16.sp, 600, 1.3)); one.line?.let { Text(it, style = RowLine, color = ink.quiet) } }
                        }
                    }
                }
            }
        }
    }
}

/** Below what it belongs to, or above when there is no room. Always inside the window. */
private class Beside(private val near: Rect?, private val edge: Int, private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val top = anchorBounds.top + (near?.top?.toInt() ?: 0)
        val bottom = if (near == null) anchorBounds.bottom else anchorBounds.top + near.bottom.toInt()
        val middle = if (near == null) anchorBounds.center.x else anchorBounds.left + near.center.x.toInt()
        val below = bottom + gap
        val y = if (below + popupContentSize.height <= windowSize.height - edge) below else top - gap / 3 - popupContentSize.height
        return IntOffset(
            (middle - popupContentSize.width / 2).coerceIn(edge, maxOf(edge, windowSize.width - popupContentSize.width - edge)),
            y.coerceIn(edge, maxOf(edge, windowSize.height - popupContentSize.height - edge)),
        )
    }
}

/** Shows one menu at a time, as long as the text wants it. */
private class TextMenu : TextContextMenuProvider {
    class Shown(val from: TextContextMenuDataProvider, val session: TextContextMenuSession)
    var shown by mutableStateOf<Shown?>(null)
    private val turn = MutatorMutex()

    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) = turn.mutate {
        val end = CompletableDeferred<Unit>()
        val one = Shown(dataProvider, object : TextContextMenuSession { override fun close() { end.complete(Unit) } })
        try { shown = one; end.await() } finally { if (shown === one) shown = null }
    }
}

/** Lets a menu use the chosen words without touching the phone's clipboard. Only for words that are shown: a field needs Android's own one. */
private class Borrowed(private val real: Clipboard) : Clipboard by real {
    var next: ((String) -> Unit)? = null
    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val use = next
        next = null
        if (use == null) return real.setClipEntry(clipEntry)
        clipEntry?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()?.takeIf(String::isNotEmpty)?.let(use)
    }
}

/**
 * Words that can be chosen and copied with App Explorer's own menu. The keys of a keyboard work as always.
 * [onFind] offers to look for apps with the chosen words. [onPasted] is for a field where the words are looked for.
 */
@Composable
internal fun OwnMenu(modifier: Modifier = Modifier, onFind: ((String) -> Unit)? = null, onPasted: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val real = LocalClipboard.current
    val clipboard = remember(real) { Borrowed(real) }
    val menu = remember { TextMenu() }
    var here by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(modifier.onGloballyPositioned { here = it }) {
        CompositionLocalProvider(LocalTextContextMenuToolbarProvider provides menu, LocalTextContextMenuDropdownProvider provides menu, LocalClipboard provides (if (onPasted == null) clipboard else real), content = content)
        val one = menu.shown
        val at = here
        if (one != null && at != null && at.isAttached) {
            var others by remember(one) { mutableStateOf(false) }
            val all = one.from.data().components.filterIsInstance<TextContextMenuItem>()
            fun find(key: Any) = all.firstOrNull { it.key == key }
            fun run(item: TextContextMenuItem) { with(item) { one.session.onClick() } }
            val known = listOf(TextContextMenuKeys.CutKey, TextContextMenuKeys.CopyKey, TextContextMenuKeys.PasteKey, TextContextMenuKeys.SelectAllKey)
            val rest = all.filter { it.key !in known }
            val copy = find(TextContextMenuKeys.CopyKey)
            val paste = find(TextContextMenuKeys.PasteKey)
            val acts = if (others) rest.map { Act(G.Go, it.label) { run(it) } } else buildList {
                find(TextContextMenuKeys.CutKey)?.let { add(Act(G.Cut, "Cut") { run(it) }) }
                copy?.let { add(Act(G.Copy, "Copy") { run(it); copied(context) }) }
                paste?.let { add(Act(G.Paste, "Paste") { run(it) }) }
                if (paste != null && onPasted != null) add(Act(G.Find, "Paste and search") { run(paste); onPasted() })
                find(TextContextMenuKeys.SelectAllKey)?.let { add(Act(G.All, "Select all") { run(it) }) }
                if (copy != null && onFind != null) add(Act(G.Find, "Find apps with these words") { clipboard.next = onFind; run(copy) })
                if (copy != null && onPasted == null) add(Act(G.Share, "Share") { clipboard.next = { share(context, it) }; run(copy) })
                // What other apps on the phone offer, such as a translation.
                if (rest.isNotEmpty()) add(Act(G.Go, "More") { others = true })
            }
            if (acts.isNotEmpty()) ShopMenu(acts, one.from.contentBounds(at), { one.session.close() }, holdsFocus = false)
        }
    }
}

/** Newer Android versions say it themselves. */
private fun copied(context: Context) { if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show() }

private fun copy(context: Context, what: String, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(what, text))
    copied(context)
}

private fun share(context: Context, text: String) =
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

/** Where people can read about an app, and what that place is. */
internal fun linkOf(id: String, offers: List<Offer>): Pair<String, String>? =
    offers.firstNotNullOfOrNull { one -> one.source.page?.let { it + id to "To its page at ${one.source.name}" } }
        ?: offers.firstNotNullOfOrNull { it.app.site }?.let { it to "To its website" }
        ?: offers.firstNotNullOfOrNull { it.app.code }?.let { it to "To its source code" }

/** The menu of an app in a list. */
@Composable
internal fun AppMenu(id: String, name: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val link by produceState<Pair<String, String>?>(null, id) { value = withContext(Dispatchers.IO) { linkOf(id, Explorer.of(context).offers(id)) } }
    ShopMenu(buildList {
        link?.let { (address, what) -> add(Act(G.Link, "Copy link", what) { copy(context, "Link", address); onClose() }) }
        add(Act(G.Name, "Copy name") { copy(context, "Name", name); onClose() })
        add(Act(G.Share, "Share") { share(context, listOfNotNull(name, link?.first).joinToString("\n")); onClose() })
    }, null, onClose, holdsFocus = true)
}
