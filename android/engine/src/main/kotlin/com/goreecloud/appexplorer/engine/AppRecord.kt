package com.goreecloud.appexplorer.engine

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

/** A picture that the signed list names. It is shown only when its hash is right. */
data class Picture(val path: String, val sha256: String, val size: Long) {
    /** The path as a web address. Some makers use spaces or letters that an address can't carry as they are. */
    val address: String get() = java.net.URI(null, null, path, null).toASCIIString()
}

data class Permission(val name: String, val lastAndroid: Int?)

/** One version of an app, as its source lists it. */
class Release(
    val code: Long, val version: String, val size: Long, val sha256: String, val path: String, val signers: List<String>,
    val oldestAndroid: Int, val newestAndroid: Int?, val processors: List<String>, val permissions: List<Permission>,
    val added: Long, val test: Boolean, val notes: String?, val warnings: List<String>,
) {
    fun fits(android: Int, phone: List<String>) = android >= oldestAndroid && (newestAndroid == null || android <= newestAndroid) &&
        (processors.isEmpty() || processors.any { it in phone })

    /** The permissions that count on this Android version. */
    fun asks(android: Int): List<String> = permissions.filter { it.lastAndroid == null || android <= it.lastAndroid }.map { it.name }.distinct()
}

/** One app in one source's list. */
class AppRecord(
    val id: String, val name: String, val line: String, val about: String, val icon: Picture?, val pictures: List<Picture>, val groups: List<String>,
    val added: Long, val updated: Long, val license: String?, val code: String?, val site: String?, val problems: String?, val maker: String?,
    val releases: List<Release>,
) {
    /** The newest finished version that this phone can run. */
    fun best(android: Int, phone: List<String>): Release? = releases.filter { !it.test && it.fits(android, phone) }.maxByOrNull { it.code }
}

/** Which languages a phone wants, best first. English is always the last resort. */
class Languages(tags: List<String>) {
    private val wanted = (tags + "en-US" + "en").distinct()
    val key = wanted.joinToString(",")

    fun keeps(tag: String) = wanted.any { same(it, tag) }
    private fun same(a: String, b: String) = a.substringBefore('-') == b.substringBefore('-')

    fun pick(tags: Set<String>): String? = wanted.firstNotNullOfOrNull { want -> tags.firstOrNull { it == want } ?: tags.sorted().firstOrNull { same(want, it) } }
        ?: tags.minOrNull()
}

/** Reads one app. What decides about safety must be there and right. Names and words are only for showing, so they may be missing. */
class RecordReader(private val languages: Languages) {
    private val picturePath = Regex("/[^/\\\\\\p{Cntrl}][^\\\\\\p{Cntrl}]{0,498}")
    private val screens = listOf("phone", "sevenInch", "tenInch")

    /** Null for a plain file that isn't an app. F-Droid lists those under their hash. */
    fun read(id: String, json: JsonObject): AppRecord? {
        val versions = json.part("versions")
        val meta = json.part("metadata")
        require(versions.size() > 0) { "app without a version" }
        if (HEX.matches(id)) {
            require(versions.size() == 1 && versions.has(id)) { "unknown kind of file" }
            val file = versions.part(id).part("file")
            require(file.digest("sha256") == id && !file.text("name").endsWith(".apk", true)) { "unknown kind of file" }
            return null
        }
        require(id.length <= 255 && PACKAGE.matches(id)) { "app name" }
        val releases = versions.keySet().map { release(it, versions.part(it)) }
        return AppRecord(
            id, words(meta, "name", 120) ?: id, words(meta, "summary", 200).orEmpty(), plain(words(meta, "description", 20_000).orEmpty()),
            local(meta.partOrNull("icon"))?.let { picture(it as? JsonObject) },
            (local(meta.partOrNull("screenshots")?.let { all -> screens.firstNotNullOfOrNull(all::partOrNull) }) as? JsonArray).orEmpty().take(8).mapNotNull { picture(it as? JsonObject) },
            strings(meta.get("categories")), time(meta, "added"), time(meta, "lastUpdated"), meta.textOrNull("license")?.take(80),
            link(meta, "sourceCode"), link(meta, "webSite"), link(meta, "issueTracker"), meta.textOrNull("authorName")?.take(120), releases,
        )
    }

    private fun release(key: String, json: JsonObject): Release {
        val file = json.part("file")
        val manifest = json.part("manifest")
        val hash = file.digest("sha256")
        require(hash == key.lowercase()) { "version under another hash" }
        val path = file.text("name")
        require(path.length <= 512 && APK_PATH.matches(path)) { "file path" }
        val signers = strings(manifest.partOrNull("signer")?.get("sha256")).map { it.lowercase() }
        require(signers.size in 1..16 && signers.all { HEX.matches(it) } && signers.toSet().size == signers.size) { "signers" }
        val sdk = manifest.partOrNull("usesSdk")
        return Release(
            manifest.whole("versionCode", 0), manifest.textOrNull("versionName")?.take(80) ?: manifest.whole("versionCode", 0).toString(),
            file.whole("size", 1), hash, path, signers,
            sdk?.takeIf { it.has("minSdkVersion") }?.whole("minSdkVersion", 0, 10_000)?.toInt() ?: 1,
            manifest.takeIf { it.has("maxSdkVersion") }?.whole("maxSdkVersion", 0, 10_000)?.toInt(),
            strings(manifest.get("nativecode")), permissions(manifest, "usesPermission") + permissions(manifest, "usesPermissionSdk23"),
            time(json, "added"), strings(json.get("releaseChannels")).isNotEmpty(), words(json, "whatsNew", 4000)?.let(::plain),
            json.partOrNull("antiFeatures")?.keySet()?.toList().orEmpty(),
        )
    }

    private fun permissions(manifest: JsonObject, name: String) = (manifest.get(name) as? JsonArray).orEmpty().map {
        val one = it as? JsonObject ?: throw Rejected(Why.BROKEN, "permission")
        Permission(one.text("name"), one.takeIf { it.has("maxSdkVersion") }?.whole("maxSdkVersion", 0, 10_000)?.toInt())
    }

    private fun local(json: JsonObject?) = json?.let { languages.pick(it.keySet())?.let(it::get) }
    private fun words(json: JsonObject, name: String, most: Int): String? =
        (local(json.partOrNull(name)) as? JsonPrimitive)?.takeIf { it.isString }?.asString?.trim()?.take(most)?.takeIf { it.isNotEmpty() }
    private fun strings(json: com.google.gson.JsonElement?) = (json as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { it.isString }?.asString }
    private fun time(json: JsonObject, name: String) = if (json.has(name)) json.whole(name, 0) else 0L
    private fun link(json: JsonObject, name: String) = json.textOrNull(name)?.takeIf { it.length <= 500 && it.startsWith("https://") }
    private fun picture(json: JsonObject?): Picture? {
        val path = json?.textOrNull("name") ?: return null
        val hash = json.textOrNull("sha256")?.lowercase()?.takeIf { HEX.matches(it) } ?: return null
        val size = (json.get("size") as? JsonPrimitive)?.asString?.toLongOrNull() ?: return null
        return Picture(path, hash, size).takeIf { picturePath.matches(path) && ".." !in path && size in 1..12_000_000 }
    }

    /** Keeps only the languages of this phone. Everything that decides about safety stays as it is. */
    fun trim(json: JsonObject): JsonObject {
        val meta = json.partOrNull("metadata") ?: return json
        for (name in listOf("name", "summary", "description", "icon", "featureGraphic", "promoGraphic", "tvBanner", "video")) meta.partOrNull(name)?.let(::trimLocal)
        meta.partOrNull("screenshots")?.let { all -> val keep = screens.firstOrNull(all::has); all.keySet().toList().forEach { if (it == keep) all.partOrNull(it)?.let(::trimLocal) else all.remove(it) } }
        json.partOrNull("versions")?.entrySet()?.forEach { (_, one) -> (one as? JsonObject)?.partOrNull("whatsNew")?.let(::trimLocal) }
        return json
    }

    private fun trimLocal(json: JsonObject) {
        val keep = json.keySet().filter(languages::keeps).ifEmpty { json.keySet().sorted().take(1) }.toSet()
        json.keySet().filter { it !in keep }.forEach(json::remove)
    }
}

private fun JsonArray?.orEmpty(): Iterable<com.google.gson.JsonElement> = this ?: emptyList()

private val BREAKS = Regex("(?i)<(br|/p|/li|/h[1-6]|/ul|/ol)[^>]*>")
private val ITEMS = Regex("(?i)<li[^>]*>")
private val TAGS = Regex("<[^>]{0,400}>")
private val GAPS = Regex("\\n{3,}")

/** Descriptions may carry simple web markup. The app shows plain words and runs nothing. */
fun plain(text: String): String = text.replace(ITEMS, "• ").replace(BREAKS, "\n").replace(TAGS, "")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ").replace("&amp;", "&")
    .lines().joinToString("\n") { it.trim() }.replace(GAPS, "\n\n").trim()
