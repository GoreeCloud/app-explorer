package com.goreecloud.appexplorer

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

internal enum class Often { Day, Week, Never }
internal enum class Theme { Phone, Light, Dark }
internal enum class Shots { Block, Once, Always }

/** What the person chose. It stays on this phone. */
internal class Choices(context: Context) {
    private val kept = context.getSharedPreferences("choices", Context.MODE_PRIVATE)

    var setupDone by kept("setup", false)
    var often by kept("often", Often.Day)
    var onlyWifi by kept("wifi", true)
    var tell by kept("tell", true)
    var theme by kept("theme", Theme.Phone)
    var still by kept("still", false)
    /** "Once" is never remembered, as it ends when the app is left. */
    var shots by kept("shots", Shots.Always)
    var pictures by kept("pictures", true)
    var recents by kept("recents", true)
    /** The next tip, from 1 to 3. 4 means that all were seen. */
    var tip by kept("tip", 1)
    /** Updates that the person decided against, as "app version". */
    var skipped by Kept(emptySet<String>(), { getStringSet("skipped", null)?.toSet().orEmpty() }) { putStringSet("skipped", it) }

    init { if (shots == Shots.Once) shots = Shots.Block }

    private fun kept(name: String, first: Boolean) = Kept(first, { getBoolean(name, first) }) { putBoolean(name, it) }
    private fun kept(name: String, first: Int) = Kept(first, { getInt(name, first) }) { putInt(name, it) }
    private inline fun <reified T : Enum<T>> kept(name: String, first: T) = Kept(first, { enumValues<T>().firstOrNull { it.name == getString(name, null) } ?: first }) { putString(name, it.name) }

    private inner class Kept<T>(first: T, read: SharedPreferences.() -> T, private val write: SharedPreferences.Editor.(T) -> Unit) : ReadWriteProperty<Any?, T> {
        private var now by mutableStateOf(runCatching { kept.read() }.getOrDefault(first))
        override fun getValue(thisRef: Any?, property: KProperty<*>) = now
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            now = value
            kept.edit().apply { write(value) }.apply()
        }
    }
}
