package com.goreecloud.appexplorer.engine

import com.google.gson.JsonObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.jar.JarEntry
import java.util.jar.JarFile

/** A file that the signed entry names, with the size and hash it must have. */
data class Listed(val name: String, val size: Long, val sha256: String, val packages: Int)

/** What a source signed: when, for how long, and which files belong to it. */
class Entry(val timestamp: Long, val maxAgeDays: Int, val full: Listed, val diffs: Map<Long, Listed>, val sha256: String)

/** What this phone accepted from a source before. */
data class Accepted(val timestamp: Long, val entrySha256: String)

/** The same checks as the reference tool `tools/trust/EntryProbe.java`, in Kotlin and for Android. */
object SignedEntry {
    private const val MAX_ARCHIVE = 8L * 1024 * 1024
    private const val MAX_ENTRY = 1024 * 1024
    private const val MAX_FILES = 32
    private const val MAX_LIST = 128L * 1024 * 1024
    private val META = Regex("META-INF/(MANIFEST\\.MF|[A-Za-z0-9_-]{1,32}\\.(SF|RSA|DSA|EC))")

    /** Returns the signed bytes of entry.json. Only the certificate with the fingerprint [pin] is accepted. */
    fun open(file: File, pin: String): ByteArray {
        require(HEX.matches(pin), Why.NOT_SIGNED_BY_THEM) { "no usable pin" }
        require(file.isFile && file.length() <= MAX_ARCHIVE) { "entry archive size" }
        try {
            JarFile(file, true).use { jar ->
                val seen = HashSet<String>()
                var payload: JarEntry? = null
                for (one in jar.entries()) {
                    require(seen.add(one.name) && seen.size <= MAX_FILES) { "double or too many files" }
                    require(one.size in 0..MAX_ENTRY) { "file without a bounded size" }
                    if (one.name == "entry.json" && !one.isDirectory) payload = one
                    else require(one.name == "META-INF/" || META.matches(one.name)) { "unexpected file" }
                }
                val wanted = payload ?: throw Rejected(Why.BROKEN, "no entry.json")
                // The signature counts only after the last byte has been read.
                val out = ByteArrayOutputStream()
                jar.getInputStream(wanted).use { from ->
                    val part = ByteArray(8192)
                    while (true) {
                        val n = from.read(part)
                        if (n < 0) break
                        require(out.size() + n <= MAX_ENTRY) { "entry too large" }
                        out.write(part, 0, n)
                    }
                }
                val bytes = out.toByteArray()
                require(bytes.isNotEmpty() && bytes.size.toLong() == wanted.size) { "entry size" }
                val signers = wanted.codeSigners
                require(signers != null && signers.size == 1, Why.NOT_SIGNED_BY_THEM) { "expected one signer" }
                val leaf = signers[0].signerCertPath.certificates.firstOrNull() as? X509Certificate
                require(leaf != null, Why.NOT_SIGNED_BY_THEM) { "no certificate" }
                val actual = hex(MessageDigest.getInstance("SHA-256").digest(leaf!!.encoded))
                require(MessageDigest.isEqual(actual.toByteArray(), pin.toByteArray()), Why.NOT_SIGNED_BY_THEM) { "another key" }
                return bytes
            }
        } catch (e: SecurityException) {
            throw Rejected(Why.NOT_SIGNED_BY_THEM, "signature refused", e)
        } catch (e: IOException) {
            throw Rejected(Why.BROKEN, "unreadable archive", e)
        }
    }

    fun read(bytes: ByteArray): Entry {
        val json = StrictJson.parse(bytes)
        val timestamp = json.whole("timestamp", 1)
        // Versions that were seen and reviewed. A new one is not waved through.
        require(json.whole("version", 1) in setOf(20002L, 30000L)) { "unknown list version" }
        val age = if (json.get("maxAge")?.isJsonNull != false) 0 else json.whole("maxAge", 0, Int.MAX_VALUE.toLong()).toInt()
        val diffs = json.get("diffs")?.takeIf { !it.isJsonNull }?.let { it as? JsonObject ?: throw Rejected(Why.BROKEN, "diffs") } ?: JsonObject()
        require(diffs.size() <= 100) { "too many diffs" }
        return Entry(
            timestamp, age, listed(json.part("index"), "/index-v2.json"),
            diffs.keySet().associate { key ->
                require(Regex("[1-9][0-9]{0,17}").matches(key) && key.toLong() < timestamp) { "diff time" }
                key.toLong() to listed(diffs.part(key), "/diff/$key.json")
            },
            sha256(bytes),
        )
    }

    private fun listed(json: JsonObject, name: String): Listed {
        require(json.text("name") == name) { "unexpected file name" }
        return Listed(name, json.whole("size", 1, MAX_LIST), json.digest("sha256"), json.whole("numPackages", 0, 1_000_000).toInt())
    }

    /** Refuses a list from the future, one that is too old, and one that is older than what was accepted before. */
    fun check(entry: Entry, before: Accepted?, now: Long, maxDays: Int = 365) {
        require(entry.timestamp <= now + 300_000, Why.OUT_OF_DATE) { "from the future" }
        val days = if (entry.maxAgeDays > 0) minOf(entry.maxAgeDays, maxDays) else maxDays
        require(now - entry.timestamp <= days * DAY, Why.OUT_OF_DATE) { "too old" }
        if (before == null) return
        require(entry.timestamp >= before.timestamp, Why.OLDER_THAN_BEFORE) { "older than before" }
        require(entry.timestamp != before.timestamp || entry.sha256 == before.entrySha256, Why.CONTRADICTION) { "same time, other entry" }
    }
}
