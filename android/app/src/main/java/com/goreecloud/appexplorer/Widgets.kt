package com.goreecloud.appexplorer

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.format.DateFormat
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The four approved widgets. They only show what App Explorer already knows, and every tap opens the app. */
internal sealed class Widget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val end = goAsync()
        scope.launch {
            try {
                withTimeoutOrNull(9_000) {
                    val explorer = Explorer.of(context)
                    if (explorer.mine.value == null && explorer.choices.setupDone) explorer.lookAtPhone() else show(context, this@Widget, manager, ids)
                }
            } finally { end.finish() }
        }
    }

    internal abstract suspend fun draw(context: Context): RemoteViews

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val all = listOf(FindWidget(), UpdatesWidget(), SourcesWidget(), NewWidget())

        /** After every look at the sources or at the phone. Costs nothing when no widget is in use. */
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            for (one in all) {
                val ids = manager.getAppWidgetIds(ComponentName(context, one.javaClass))
                if (ids.isNotEmpty()) scope.launch { show(context, one, manager, ids) }
            }
        }

        private suspend fun show(context: Context, one: Widget, manager: AppWidgetManager, ids: IntArray) = manager.updateAppWidget(ids, one.draw(context))
    }
}

/** Opens App Explorer at [where]. */
internal fun opens(context: Context, where: String?): PendingIntent = PendingIntent.getActivity(
    context, 0, Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.fromParts("explorer", where.orEmpty(), null)).putExtra(MainActivity.OPEN, where)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

private fun RemoteViews.text(id: Int, words: String?) { setViewVisibility(id, if (words == null) View.GONE else View.VISIBLE); setTextViewText(id, words.orEmpty()) }

/** The low form leaves out the small line, so that nothing is cut off. */
private inline fun both(low: RemoteViews, high: RemoteViews) = RemoteViews(mapOf(SizeF(100f, 80f) to low, SizeF(100f, 158f) to high))

internal class FindWidget : Widget() {
    override suspend fun draw(context: Context) = RemoteViews(context.packageName, R.layout.widget_find).apply { setOnClickPendingIntent(android.R.id.background, opens(context, MainActivity.FIND)) }
}

/** What the updates widget says: a number or a tick, a title, a small line and a button. */
internal class Ready(val number: Int?, val title: String, val line: String?, val button: String?) {
    companion object {
        fun of(ready: Int, decide: Int, apps: Int) = when {
            ready > 0 -> Ready(ready, if (ready == 1) "update ready" else "updates ready", when (decide) { 0 -> null; 1 -> "1 more needs you"; else -> "$decide more need you" }, "Update $ready")
            decide > 0 -> Ready(decide, if (decide == 1) "update needs you" else "updates need you", "It wants something new".takeIf { decide == 1 } ?: "They want something new", "Decide")
            else -> Ready(null, "All up to date", many(apps, "app"), null)
        }
    }
}

internal class UpdatesWidget : Widget() {
    override suspend fun draw(context: Context): RemoteViews {
        val explorer = Explorer.of(context)
        val mine = explorer.mine.value
        val fresh = mine.orEmpty().filter { it.update != null && "${it.id} ${it.update.code}" !in explorer.choices.skipped }
        val decide = fresh.count { it.wants.isNotEmpty() }
        val what = if (!explorer.choices.setupDone || mine == null) Ready(null, "Not ready yet", "Open App Explorer", null) else Ready.of(fresh.size - decide, decide, mine.size)
        return both(form(context, what, mine != null, true), form(context, what, mine != null, false))
    }

    internal fun form(context: Context, what: Ready, known: Boolean, low: Boolean): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_updates).apply {
            text(R.id.number, what.number?.toString())
            setViewVisibility(R.id.tick, if (what.number == null && known) View.VISIBLE else View.GONE)
            text(R.id.title, what.title); text(R.id.line, what.line.takeIf { !low || what.button == null }); text(R.id.button, what.button)
            setOnClickPendingIntent(android.R.id.background, opens(context, Place.Updates.name))
        }
    }
}

/** How the sources are doing, for the ring. */
internal class Street(val good: Int, val all: Int, val title: String, val line: String) {
    companion object {
        fun of(sources: List<SourceState>, now: Long, clock: (Long) -> String): Street {
            val on = sources.filter { it.on }
            val stopped = on.count { it.time > 0 && it.problem != null && it.problem != "UNREACHABLE" }
            val quiet = on.count { it.quiet(now) && (it.problem == null || it.problem == "UNREACHABLE") }
            val unread = on.count { it.time == 0L }
            val good = on.size - stopped - quiet - unread
            return when {
                on.isEmpty() -> Street(0, 1, "No source is on", "Tap to choose")
                unread == on.size -> Street(0, on.size, "Not read yet", "Open App Explorer")
                stopped > 0 -> Street(good, on.size, "${many(stopped, "source")} stopped", "Something doesn’t match")
                quiet > 0 -> Street(good, on.size, "${many(quiet, "source")} hidden", "Quiet for 30 days")
                unread > 0 -> Street(good, on.size, "$unread not read yet", "Tap to see why")
                else -> Street(good, on.size, "All sources fresh", "Checked " + clock(on.minOf { it.checked }))
            }
        }
    }
}

internal class SourcesWidget : Widget() {
    override suspend fun draw(context: Context): RemoteViews {
        val now = System.currentTimeMillis()
        val what = Street.of(Explorer.of(context).shelves.sources(), now) { if (now - it < 86_400_000L && ago(it, now) == "today") "at " + DateFormat.getTimeFormat(context).format(Date(it)) else ago(it, now) }
        return both(form(context, what, true), form(context, what, false))
    }

    internal fun form(context: Context, what: Street, low: Boolean): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_sources).apply {
            setImageViewBitmap(R.id.ring, ring(what.all, 0 until what.good)); setImageViewBitmap(R.id.care, ring(what.all, what.good until what.all))
            text(R.id.number, what.good.toString()); text(R.id.title, what.title); text(R.id.line, what.line.takeIf { !low })
            setOnClickPendingIntent(android.R.id.background, opens(context, Place.Sources.name))
        }
    }

    /** One part for each source. The widget's own colors are put on it, so that it fits light and dark. */
    private fun ring(all: Int, parts: IntRange): Bitmap = Bitmap.createBitmap(252, 252, Bitmap.Config.ALPHA_8).also { to ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 27f; color = Color.BLACK }
        val each = 360f / all
        val gap = if (all == 1) 0f else 5f
        for (i in parts) Canvas(to).drawArc(RectF(18f, 18f, 234f, 234f), -90f + i * each + gap / 2, each - gap, false, paint)
    }
}

internal class NewWidget : Widget() {
    override suspend fun draw(context: Context): RemoteViews {
        val explorer = Explorer.of(context)
        val now = System.currentTimeMillis()
        val fresh = explorer.shelves.newest(now, 60, now - 7 * 86_400_000L)
        val checked = explorer.shelves.sources().filter { it.on }.maxOfOrNull { it.checked } ?: 0
        val old = checked > 0 && now - checked > 86_400_000L
        val away = old && !explorer.online()
        return RemoteViews(context.packageName, R.layout.widget_new).apply {
            text(R.id.line, when { checked == 0L -> null; old -> "List from ${ago(checked, now)}"; fresh.isEmpty() -> null; else -> "From ${many(fresh.map { it.source }.distinct().size, "source")}" })
            removeAllViews(R.id.apps)
            val say = when { checked == 0L -> "Open App Explorer to fill the shelves."; away -> "You are offline. New apps show up when you are back."; fresh.isEmpty() -> "Nothing new this week."; else -> null }
            setViewVisibility(R.id.apps, if (say == null) View.VISIBLE else View.GONE); setViewVisibility(R.id.say, if (say == null) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.off, if (away) View.VISIBLE else View.GONE); text(R.id.why, say)
            if (say == null) for (card in fresh.take(4)) addView(R.id.apps, RemoteViews(context.packageName, R.layout.widget_new_one).apply {
                setImageViewBitmap(R.id.icon, icon(context, card, explorer.choices.pictures)); setTextViewText(R.id.name, card.name)
                setOnClickPendingIntent(R.id.one, opens(context, MainActivity.APP + card.id))
            })
            setOnClickPendingIntent(android.R.id.background, opens(context, null))
        }
    }

    private suspend fun icon(context: Context, card: Card, may: Boolean): Bitmap {
        val side = 150
        val own = card.icon?.let { withTimeoutOrNull(5_000) { Pictures.of(context).get(card.source, it, 192, may) } }?.asAndroidBitmap()
        return Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also { to ->
            Canvas(to).run {
                clipPath(Path().apply { addRoundRect(RectF(0f, 0f, side.toFloat(), side.toFloat()), side * .28f, side * .28f, Path.Direction.CW) })
                if (own != null) drawBitmap(own, null, RectF(0f, 0f, side.toFloat(), side.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                else {
                    drawColor(plate(card.name).toArgb())
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = side * .44f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
                    drawText(firstLetter(card.name), side / 2f, side / 2f - (paint.ascent() + paint.descent()) / 2, paint)
                }
            }
        }
    }
}
