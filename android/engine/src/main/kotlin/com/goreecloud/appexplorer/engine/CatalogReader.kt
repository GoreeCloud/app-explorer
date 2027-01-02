package com.goreecloud.appexplorer.engine

import com.google.gson.JsonObject
import com.google.gson.stream.JsonToken
import java.io.File

/** Where the apps of one source are kept. Everything happens inside one change that is kept or dropped as a whole. */
interface Shelf {
    fun old(id: String): JsonObject?
    fun put(id: String, json: JsonObject, app: AppRecord?)
    fun remove(id: String)
    fun count(): Int
}

/** Reads a list app by app, so that not even the largest one has to fit into memory. */
class CatalogReader(languages: Languages) {
    private val records = RecordReader(languages)

    fun full(file: File, entry: Entry, shelf: Shelf) {
        val seen = HashSet<String>()
        read(file, entry.timestamp) { id, json ->
            require(seen.add(id)) { "an app twice" }
            put(shelf, id, json as? JsonObject ?: throw Rejected(Why.BROKEN, "app record"))
        }
        require(seen.size == entry.full.packages && shelf.count() == seen.size, Why.CONTRADICTION) { "another number of apps" }
    }

    /** Applies what changed since the list that this phone has. */
    fun difference(file: File, entry: Entry, shelf: Shelf) {
        val seen = HashSet<String>()
        read(file, entry.timestamp) { id, json ->
            require(seen.add(id)) { "an app twice" }
            if (json == null) shelf.remove(id) else put(shelf, id, StrictJson.merge(shelf.old(id), json) as? JsonObject ?: throw Rejected(Why.BROKEN, "app record"))
        }
        require(shelf.count() == entry.full.packages, Why.CONTRADICTION) { "another number of apps" }
    }

    private fun put(shelf: Shelf, id: String, json: JsonObject) {
        val app = records.read(id, json)
        shelf.put(id, records.trim(json), app)
    }

    private fun read(file: File, timestamp: Long, one: (String, com.google.gson.JsonElement?) -> Unit) = StrictJson.guarded {
        StrictJson.reader(file.inputStream().buffered(65_536)).use { json ->
            var repo = false
            var packages = false
            json.beginObject()
            while (json.hasNext()) when (json.nextName()) {
                "repo" -> {
                    require(!repo) { "repo twice" }
                    repo = true
                    val about = StrictJson.read(json) as? JsonObject ?: throw Rejected(Why.BROKEN, "repo")
                    require(about.whole("timestamp", 1) == timestamp, Why.CONTRADICTION) { "another time inside" }
                }
                "packages" -> {
                    require(!packages) { "packages twice" }
                    packages = true
                    json.beginObject()
                    while (json.hasNext()) {
                        val id = json.nextName()
                        if (json.peek() == JsonToken.NULL) { json.nextNull(); one(id, null) } else one(id, StrictJson.read(json, 2))
                    }
                    json.endObject()
                }
                else -> StrictJson.read(json, 1)
            }
            json.endObject()
            StrictJson.end(json)
            // A difference without any changed app has no "packages".
            require(repo) { "no repo" }
        }
    }
}
