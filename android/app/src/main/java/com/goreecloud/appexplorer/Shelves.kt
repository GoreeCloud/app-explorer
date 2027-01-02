package com.goreecloud.appexplorer

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.goreecloud.appexplorer.engine.Accepted
import com.goreecloud.appexplorer.engine.AppRecord
import com.goreecloud.appexplorer.engine.Entry
import com.goreecloud.appexplorer.engine.Languages
import com.goreecloud.appexplorer.engine.Picture
import com.goreecloud.appexplorer.engine.RecordReader
import com.goreecloud.appexplorer.engine.SHOW_DAYS
import com.goreecloud.appexplorer.engine.Shelf
import com.goreecloud.appexplorer.engine.Sources
import com.goreecloud.appexplorer.engine.Store
import com.goreecloud.appexplorer.engine.StrictJson
import com.google.gson.JsonObject
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/** One line in a list: one app, from the source that is offered first. */
internal data class Card(
    val source: String, val id: String, val name: String, val line: String, val icon: Picture?, val size: Long, val code: Long, val version: String,
    val updated: Long, val warnings: List<String>, val others: Int,
)

/** How a source is doing. */
internal data class SourceState(val id: String, val on: Boolean, val time: Long, val checked: Long, val problem: String?, val apps: Int) {
    fun quiet(now: Long) = time > 0 && now - time > SHOW_DAYS * 86_400_000L
}

internal data class Filters(val noAds: Boolean = false, val offline: Boolean = false, val small: Boolean = false, val fresh: Boolean = false)

/** Lists of all sources, in one private database. What decides about safety comes only from [RecordReader]. */
internal class Shelves(context: Context, private val phone: PhoneKind) : SQLiteOpenHelper(context, "lists.db", null, 2), Store {
    private val records = RecordReader(phone.languages)

    init { setWriteAheadLoggingEnabled(true) }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE source (id TEXT PRIMARY KEY, used INTEGER NOT NULL, time INTEGER NOT NULL DEFAULT 0, entry TEXT, checked INTEGER NOT NULL DEFAULT 0, problem TEXT, apps INTEGER NOT NULL DEFAULT 0, kind TEXT)")
        db.execSQL(
            "CREATE TABLE app (row INTEGER PRIMARY KEY, source TEXT NOT NULL, id TEXT NOT NULL, rank INTEGER NOT NULL, name TEXT, line TEXT, icon TEXT, groups TEXT, added INTEGER, updated INTEGER," +
                " code INTEGER, version TEXT, size INTEGER, online INTEGER, ads INTEGER, warnings TEXT, UNIQUE(source, id))",
        )
        // The full records are large. Apart from the rest, no list has to read past them.
        db.execSQL("CREATE TABLE record (row INTEGER PRIMARY KEY, json BLOB NOT NULL)")
        db.execSQL("CREATE INDEX by_id ON app(id, rank)")
        db.execSQL("CREATE VIRTUAL TABLE words USING fts4(name, line, id, tokenize=unicode61)")
        for (one in Sources.all) db.insertOrThrow("source", null, ContentValues().apply { put("id", one.id); put("used", if (one.extra) 0 else 1) })
    }

    /** The lists can always be read again. Only what the person chose is kept. */
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        val off = db.rawQuery("SELECT id, used FROM source", null).use { it.list { getString(0) to getInt(1) } }
        for (table in listOf("source", "app", "words", "record")) db.execSQL("DROP TABLE IF EXISTS $table")
        onCreate(db)
        for ((id, used) in off) db.execSQL("UPDATE source SET used=? WHERE id=?", arrayOf<Any>(used, id))
    }

    /** A list that was sorted for another phone or language has to be read again as a whole. */
    fun mustReadAgain(source: String) = readableDatabase.rawQuery("SELECT kind FROM source WHERE id=? AND time>0", arrayOf(source)).use { it.moveToFirst() && it.getString(0) != phone.key }

    override fun accepted(source: String): Accepted? = readableDatabase.rawQuery("SELECT time, entry FROM source WHERE id=? AND entry IS NOT NULL", arrayOf(source)).use {
        if (it.moveToFirst()) Accepted(it.getLong(0), it.getString(1)) else null
    }

    override fun checked(source: String, now: Long) { writableDatabase.update("source", ContentValues().apply { put("checked", now); putNull("problem") }, "id=?", arrayOf(source)) }
    fun problem(source: String, why: String) { writableDatabase.update("source", ContentValues().apply { put("problem", why) }, "id=?", arrayOf(source)) }
    fun use(source: String, on: Boolean) { writableDatabase.update("source", ContentValues().apply { put("used", if (on) 1 else 0) }, "id=?", arrayOf(source)) }

    override fun change(source: String, fresh: Boolean, entry: Entry, work: (Shelf) -> Unit) {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            if (fresh) {
                db.execSQL("DELETE FROM words WHERE docid IN (SELECT row FROM app WHERE source=?)", arrayOf(source))
                db.execSQL("DELETE FROM record WHERE row IN (SELECT row FROM app WHERE source=?)", arrayOf(source))
                db.execSQL("DELETE FROM app WHERE source=?", arrayOf(source))
            }
            val rank = Sources.rank(source)
            val shelf = object : Shelf {
                override fun old(id: String): JsonObject? = json(db, source, id)
                override fun remove(id: String) {
                    db.execSQL("DELETE FROM words WHERE docid IN (SELECT row FROM app WHERE source=? AND id=?)", arrayOf(source, id))
                    db.execSQL("DELETE FROM record WHERE row IN (SELECT row FROM app WHERE source=? AND id=?)", arrayOf(source, id))
                    db.execSQL("DELETE FROM app WHERE source=? AND id=?", arrayOf(source, id))
                }
                override fun put(id: String, json: JsonObject, app: AppRecord?) {
                    if (!fresh) remove(id)
                    val row = db.insertOrThrow("app", null, values(source, rank, id, app))
                    db.insertOrThrow("record", null, ContentValues().apply { put("row", row); put("json", pack(json)) })
                    if (app != null) db.execSQL("INSERT INTO words(docid, name, line, id) VALUES (?,?,?,?)", arrayOf<Any>(row, app.name, app.line, id))
                }
                override fun count() = db.rawQuery("SELECT count(*) FROM app WHERE source=?", arrayOf(source)).use { it.moveToFirst(); it.getInt(0) }
            }
            work(shelf)
            val apps = db.rawQuery("SELECT count(*) FROM app WHERE source=? AND name IS NOT NULL", arrayOf(source)).use { it.moveToFirst(); it.getInt(0) }
            db.update("source", ContentValues().apply { put("time", entry.timestamp); put("entry", entry.sha256); put("apps", apps); put("kind", phone.key) }, "id=?", arrayOf(source))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun values(source: String, rank: Int, id: String, app: AppRecord?) = ContentValues().apply {
        put("source", source); put("id", id); put("rank", rank)
        if (app == null) return@apply
        put("name", app.name); put("line", app.line); put("added", app.added); put("updated", app.updated)
        put("icon", app.icon?.let { "${it.sha256} ${it.size} ${it.path}" })
        put("groups", app.groups.joinToString("|", "|", "|"))
        val best = app.best(phone.android, phone.processors) ?: return@apply
        put("code", best.code); put("version", best.version); put("size", best.size); put("warnings", best.warnings.joinToString(" "))
        put("online", if ("android.permission.INTERNET" in best.asks(phone.android)) 1 else 0)
        put("ads", if ("Ads" in best.warnings) 1 else 0)
    }

    private fun json(db: SQLiteDatabase, source: String, id: String): JsonObject? = db.rawQuery("SELECT r.json FROM app a JOIN record r ON r.row=a.row WHERE a.source=? AND a.id=?", arrayOf(source, id)).use {
        if (it.moveToFirst()) StrictJson.parse(InflaterInputStream(it.getBlob(0).inputStream()).readBytes()) else null
    }

    private fun pack(json: JsonObject): ByteArray = ByteArrayOutputStream().also { to -> DeflaterOutputStream(to, Deflater(6)).use { it.write(json.toString().toByteArray()) } }.toByteArray()

    fun sources(): List<SourceState> = readableDatabase.rawQuery("SELECT id, used, time, checked, problem, apps FROM source", null).use {
        it.list { SourceState(getString(0), getInt(1) == 1, getLong(2), getLong(3), getString(4), getInt(5)) }
    }.sortedBy { Sources.rank(it.id) }

    /** Only sources that are on, fresh, and without a contradiction. */
    private fun shown(now: Long) = "a.source IN (SELECT id FROM source WHERE used=1 AND time>${now - SHOW_DAYS * 86_400_000L} AND (problem IS NULL OR problem<>'CONTRADICTION')) AND a.code IS NOT NULL"
    private val columns = "a.source, a.id, a.name, a.line, a.icon, a.size, a.code, a.version, a.updated, a.warnings, count(*) - 1, min(a.rank)"

    /** What is known about an app before its page is read. */
    private val names = android.util.LruCache<String, String>(2000)
    fun nameOf(id: String): String? = names[id]

    private fun Cursor.card() = Card(
        getString(0), getString(1), getString(2), getString(3).orEmpty(), getString(4)?.split(' ', limit = 3)?.let { Picture(it[2], it[0], it[1].toLong()) },
        getLong(5), getLong(6), getString(7), getLong(8), getString(9).orEmpty().split(' ').filter(String::isNotEmpty), getInt(10),
    ).also { names.put(it.id, it.name) }

    fun count(now: Long): Int = readableDatabase.rawQuery("SELECT count(DISTINCT a.id) FROM app a WHERE ${shown(now)}", null).use { it.moveToFirst(); it.getInt(0) }

    fun newest(now: Long, most: Int = 200, since: Long = 0): List<Card> = readableDatabase.rawQuery("SELECT $columns, max(a.added) AS day FROM app a WHERE ${shown(now)} AND a.added>$since GROUP BY a.id ORDER BY day DESC LIMIT $most", null).use { it.list { card() } }

    fun group(names: List<String>, now: Long, most: Int = 400): List<Card> = readableDatabase.rawQuery(
        "SELECT $columns FROM app a WHERE ${shown(now)} AND (${names.joinToString(" OR ") { "a.groups LIKE ?" }}) GROUP BY a.id ORDER BY a.updated DESC LIMIT $most",
        names.map { if (it.startsWith("*")) "%${it.drop(1)}|%" else "%|$it|%" }.toTypedArray(),
    ).use { it.list { card() } }

    /** Apps that are cared for, in an order that is the same for the whole day and different tomorrow. */
    fun today(now: Long, most: Int = 40): List<Card> {
        val day = now / 86_400_000L
        val ids = readableDatabase.rawQuery(
            "SELECT DISTINCT a.id FROM app a WHERE ${shown(now)} AND a.icon IS NOT NULL AND a.line<>'' AND a.warnings='' AND a.updated>${now - 120 * 86_400_000L}", null,
        ).use { it.list { getString(0) } }
        return ids.sortedBy { ("$day$it".hashCode() * -1640531535) }.take(most).let { some(it, now) }
    }

    fun some(ids: List<String>, now: Long): List<Card> = ids.chunked(400).flatMap { part ->
        readableDatabase.rawQuery("SELECT $columns FROM app a WHERE ${shown(now)} AND a.id IN (${part.joinToString(",") { "?" }}) GROUP BY a.id", part.toTypedArray()).use { it.list { card() } }
    }.associateBy { it.id }.let { found -> ids.mapNotNull(found::get) }

    fun search(words: String, filters: Filters, now: Long, most: Int = 300): List<Card> {
        val parts = words.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter(String::isNotEmpty).take(8)
        if (parts.isEmpty()) return emptyList()
        val also = buildString {
            if (filters.noAds) append(" AND a.ads=0")
            if (filters.offline) append(" AND a.online=0")
            if (filters.small) append(" AND a.size<=10000000")
            if (filters.fresh) append(" AND a.added>${now - 90 * 86_400_000L}")
        }
        val first = parts.first()
        return readableDatabase.rawQuery(
            "SELECT $columns FROM words JOIN app a ON a.row=words.docid WHERE words MATCH ? AND ${shown(now)}$also GROUP BY a.id" +
                " ORDER BY CASE WHEN lower(a.name)=? THEN 0 WHEN lower(a.name) LIKE ? THEN 1 WHEN lower(a.name) LIKE ? THEN 2 ELSE 3 END, a.updated DESC LIMIT $most",
            arrayOf(parts.joinToString(" ") { "$it*" }, words.trim().lowercase(), "$first%", "%$first%"),
        ).use { it.list { card() } }
    }

    /** The same app in every source that is shown, best source first. */
    fun everywhere(id: String, now: Long): List<Pair<String, AppRecord>> = readableDatabase.rawQuery("SELECT a.source FROM app a WHERE a.id=? AND ${shown(now)} ORDER BY a.rank", arrayOf(id)).use { it.list { getString(0) } }
        .mapNotNull { source -> json(readableDatabase, source, id)?.let { records.read(id, it) }?.let { source to it } }

    /** Which of these apps any source knows, also a source that is off or quiet now. */
    fun known(ids: List<String>): Set<String> = ids.chunked(400).flatMap { part ->
        readableDatabase.rawQuery("SELECT DISTINCT id FROM app WHERE name IS NOT NULL AND id IN (${part.joinToString(",") { "?" }})", part.toTypedArray()).use { it.list { getString(0) } }
    }.toSet()
}

/** What decides which version fits. */
internal class PhoneKind(val android: Int, val processors: List<String>, val languages: Languages) {
    val key = "$android ${processors.joinToString(",")} ${languages.key}"
}

private fun <T> Cursor.list(one: Cursor.() -> T): List<T> = buildList(count) { while (moveToNext()) add(one()) }
