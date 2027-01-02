package com.goreecloud.appexplorer.engine

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonPrimitive
import com.google.gson.Strictness
import com.google.gson.internal.LazilyParsedNumber
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.IOException
import java.io.InputStream

/** Reads JSON strictly: no name twice in one object, no endless nesting, nothing after the end. */
object StrictJson {
    private const val DEEPEST = 64

    fun parse(bytes: ByteArray): JsonObject = guarded {
        reader(bytes.inputStream()).use { json -> (read(json) as? JsonObject ?: throw Rejected(Why.BROKEN, "not an object")).also { end(json) } }
    }

    fun reader(from: InputStream) = JsonReader(java.io.InputStreamReader(from, Charsets.UTF_8.newDecoder())).apply { strictness = Strictness.STRICT }

    fun end(json: JsonReader) = require(json.peek() == JsonToken.END_DOCUMENT) { "text after the end" }

    /** Turns every way in which a parser can fail into one refusal. */
    inline fun <T> guarded(work: () -> T): T = try {
        work()
    } catch (e: IOException) {
        throw Rejected(Why.BROKEN, "broken JSON", e)
    } catch (e: JsonParseException) {
        throw Rejected(Why.BROKEN, "broken JSON", e)
    } catch (e: IllegalStateException) {
        throw Rejected(Why.BROKEN, "unexpected JSON", e)
    } catch (e: NumberFormatException) {
        throw Rejected(Why.BROKEN, "unexpected number", e)
    }

    fun read(json: JsonReader, depth: Int = 0): JsonElement {
        require(depth <= DEEPEST) { "nested too deep" }
        return when (json.peek()) {
            JsonToken.BEGIN_OBJECT -> JsonObject().also { to ->
                json.beginObject()
                while (json.hasNext()) {
                    val name = json.nextName()
                    require(!to.has(name)) { "a name twice" }
                    to.add(name, read(json, depth + 1))
                }
                json.endObject()
            }
            JsonToken.BEGIN_ARRAY -> JsonArray().also { to ->
                json.beginArray()
                while (json.hasNext()) to.add(read(json, depth + 1))
                json.endArray()
            }
            JsonToken.STRING -> JsonPrimitive(json.nextString())
            JsonToken.NUMBER -> JsonPrimitive(LazilyParsedNumber(json.nextString()))
            JsonToken.BOOLEAN -> JsonPrimitive(json.nextBoolean())
            JsonToken.NULL -> JsonNull.INSTANCE.also { json.nextNull() }
            else -> throw Rejected(Why.BROKEN, "unexpected JSON")
        }
    }

    /** RFC 7396: null removes, objects are merged, everything else replaces. */
    fun merge(base: JsonElement?, patch: JsonElement): JsonElement {
        if (patch !is JsonObject) return patch
        val to = JsonObject()
        (base as? JsonObject)?.entrySet()?.forEach { (name, value) -> if (!patch.has(name)) to.add(name, value) }
        for ((name, value) in patch.entrySet()) if (!value.isJsonNull) to.add(name, merge((base as? JsonObject)?.get(name), value))
        return to
    }
}

internal fun JsonObject.part(name: String): JsonObject = get(name) as? JsonObject ?: throw Rejected(Why.BROKEN, "no $name")
internal fun JsonObject.partOrNull(name: String): JsonObject? = get(name) as? JsonObject
internal fun JsonObject.textOrNull(name: String): String? = (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.asString
internal fun JsonObject.text(name: String): String = textOrNull(name) ?: throw Rejected(Why.BROKEN, "no $name")
internal fun JsonObject.digest(name: String): String = text(name).lowercase().also { require(HEX.matches(it)) { "no hash in $name" } }
internal fun JsonObject.whole(name: String, least: Long, most: Long = Long.MAX_VALUE): Long {
    val value = (get(name) as? JsonPrimitive)?.takeIf { it.isNumber }?.asString?.toLongOrNull()
    require(value != null && value in least..most) { "number $name" }
    return value!!
}
