package com.goreecloud.appexplorer.engine

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** Opens an address. Returns null when the server says that it doesn't have the file. */
fun interface Web {
    @Throws(IOException::class)
    fun open(address: String): InputStream?
}

/** The real one: encrypted only, and it never follows a server to another address. */
class PlainWeb(private val agent: String) : Web {
    override fun open(address: String): InputStream? {
        val url = URL(address)
        if (url.protocol != "https") throw IOException("not encrypted")
        val line = url.openConnection() as HttpURLConnection
        line.instanceFollowRedirects = false
        line.connectTimeout = 15_000
        line.readTimeout = 30_000
        line.useCaches = false
        line.setRequestProperty("User-Agent", agent)
        line.setRequestProperty("Accept-Encoding", "gzip")
        try {
            val code = line.responseCode
            if (code == 404 || code == 410) { line.disconnect(); return null }
            if (code != 200) throw IOException("answer $code")
            val body = line.inputStream
            val plain = if (line.contentEncoding.equals("gzip", true)) GZIPInputStream(body, 65_536) else body
            return object : java.io.FilterInputStream(plain) {
                override fun close() { try { super.close() } finally { line.disconnect() } }
            }
        } catch (e: IOException) {
            line.disconnect()
            throw e
        }
    }
}

class Fetch(private val web: Web) {
    /** Gets a small file of unknown size, such as the signed entry. */
    fun small(bases: List<String>, name: String, to: File, most: Long) = first(bases) { base ->
        open(base + name).use { from -> to.outputStream().use { out -> copy(from, out, most) { } } }
    }

    /** Gets a file that the signed entry names. Size and hash have to be right. */
    fun listed(bases: List<String>, what: Listed, to: File, onPart: (Long) -> Unit = {}) = first(bases) { base ->
        val digest = MessageDigest.getInstance("SHA-256")
        val size = open(base + what.name).use { from ->
            to.outputStream().use { out ->
                copy(from, object : OutputStream() {
                    override fun write(b: Int) = throw UnsupportedOperationException()
                    override fun write(b: ByteArray, off: Int, len: Int) { digest.update(b, off, len); out.write(b, off, len) }
                }, what.size, onPart)
            }
        }
        // A short file looks the same as a line that broke.
        require(size == what.size, Why.UNREACHABLE) { "ended early" }
        require(hex(digest.digest()) == what.sha256, Why.CONTRADICTION) { "another file than listed" }
    }

    private fun open(address: String) = try {
        web.open(address) ?: throw Rejected(Why.UNREACHABLE, "file is not there")
    } catch (e: IOException) {
        throw Rejected(Why.UNREACHABLE, "no answer", e)
    }

    /** A second address is tried only when the first one can't be reached. A wrong file is never excused. */
    private fun <T> first(bases: List<String>, work: (String) -> T): T {
        var last: Rejected? = null
        for (base in bases) try {
            return work(base)
        } catch (e: Rejected) {
            if (e.why != Why.UNREACHABLE) throw e
            last = e
        }
        throw last ?: Rejected(Why.UNREACHABLE, "no address")
    }

    private fun copy(from: InputStream, to: OutputStream, most: Long, onPart: (Long) -> Unit): Long {
        val part = ByteArray(65_536)
        var done = 0L
        while (true) {
            val n = try { from.read(part) } catch (e: IOException) { throw Rejected(Why.UNREACHABLE, "line broke", e) }
            if (n < 0) return done
            done += n
            require(done <= most, Why.CONTRADICTION) { "larger than listed" }
            to.write(part, 0, n)
            onPart(done)
        }
    }
}

/** What the phone keeps about its sources. */
interface Store {
    fun accepted(source: String): Accepted?
    /** Runs [work] on the source's shelf. An empty shelf when [fresh]. Nothing stays when it fails. */
    fun change(source: String, fresh: Boolean, entry: Entry, work: (Shelf) -> Unit)
    fun checked(source: String, now: Long)
}

/** Brings one source up to date: signature first, then the small difference, or the whole list when there is none. */
class Sync(private val store: Store, private val fetch: Fetch, private val folder: File, languages: Languages) {
    enum class Result { SAME, DIFFERENCE, FULL }

    private val reader = CatalogReader(languages)

    fun run(source: Source, now: Long, whole: Boolean = false, onPart: (done: Long, size: Long) -> Unit = { _, _ -> }): Result {
        folder.mkdirs()
        val jar = File.createTempFile("entry", ".jar", folder)
        val list = File.createTempFile("list", ".json", folder)
        try {
            fetch.small(source.bases, "/entry.jar", jar, 8L * 1024 * 1024)
            val entry = SignedEntry.read(SignedEntry.open(jar, source.pin))
            val before = store.accepted(source.id)
            SignedEntry.check(entry, before, now)
            if (!whole && before?.timestamp == entry.timestamp) { store.checked(source.id, now); return Result.SAME }
            val small = before?.takeIf { !whole }?.let { entry.diffs[it.timestamp] }
            if (small != null) try {
                fetch.listed(source.bases, small, list) { onPart(it, small.size) }
                store.change(source.id, false, entry) { reader.difference(list, entry, it) }
                store.checked(source.id, now)
                return Result.DIFFERENCE
            } catch (e: Rejected) {
                // The whole list decides. It is checked just as strictly.
                if (e.why == Why.UNREACHABLE) throw e
            }
            fetch.listed(source.bases, entry.full, list) { onPart(it, entry.full.size) }
            store.change(source.id, true, entry) { reader.full(list, entry, it) }
            store.checked(source.id, now)
            return Result.FULL
        } finally {
            jar.delete()
            list.delete()
        }
    }
}
