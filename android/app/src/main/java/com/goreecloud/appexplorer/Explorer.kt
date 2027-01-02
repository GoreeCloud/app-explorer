package com.goreecloud.appexplorer

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.LocaleList
import com.goreecloud.appexplorer.engine.AppRecord
import com.goreecloud.appexplorer.engine.Fetch
import com.goreecloud.appexplorer.engine.Languages
import com.goreecloud.appexplorer.engine.PlainWeb
import com.goreecloud.appexplorer.engine.Rejected
import com.goreecloud.appexplorer.engine.Release
import com.goreecloud.appexplorer.engine.Source
import com.goreecloud.appexplorer.engine.Sources
import com.goreecloud.appexplorer.engine.Sync
import com.goreecloud.appexplorer.engine.Why
import com.goreecloud.appexplorer.engine.Words
import com.goreecloud.appexplorer.install.AppDetails
import com.goreecloud.appexplorer.install.Installer
import com.goreecloud.appexplorer.install.asksHere
import com.goreecloud.appexplorer.install.readHere
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal fun phoneKind() = PhoneKind(Build.VERSION.SDK_INT, Build.SUPPORTED_ABIS.toList(), Languages(LocaleList.getDefault().let { all -> (0 until all.size()).map { all[it].toLanguageTag() } }))

/** The same app from one source. */
internal class Offer(val source: Source, val app: AppRecord, val release: Release)

/** An app on this phone that one of the sources knows. */
internal class Mine(
    val id: String, val name: String, val code: Long, val version: String, val touched: Long,
    /** From the source that signs with the same key, or null when none does. */
    val offer: Offer?,
    /** A source has an app of this name, but signed by other people. Another store looks after the one on the phone. */
    val elsewhere: Boolean,
    /** A newer version from the same makers. */
    val update: Release?,
    /** What the newer version can ask for and this one can't. */
    val wants: List<String>,
)

/** What happens with the lists right now. */
internal data class Look(val busy: Boolean = false, val at: String? = null, val done: Long = 0, val size: Long = 0, val offline: Boolean = false, val round: Int = 0,
    /** Changes with every sign of life from a source. */
    val heard: Long = 0)

/** Everything that outlives a screen: the lists, the phone's apps, and the way to new ones. There is one per process. */
internal class Explorer private constructor(private val context: Context) {
    val phone = phoneKind()
    val shelves = Shelves(context, phone)
    val choices = Choices(context)
    val installer = Installer.of(context)
    private val web = PlainWeb("AppExplorer")
    private val sync = Sync(shelves, Fetch(web), File(context.noBackupFilesDir, "lists"), phone.languages)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val turn = Mutex()

    private val looking = MutableStateFlow(Look())
    val look = looking.asStateFlow()
    private val myApps = MutableStateFlow<List<Mine>?>(null)
    val mine = myApps.asStateFlow()

    fun online(): Boolean = with(context.getSystemService(ConnectivityManager::class.java)) {
        getNetworkCapabilities(activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun metered() = context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

    /** Looks at every source that is on. Small ones first, so that there is something to see early. */
    fun refresh(only: String? = null) { scope.launch { refreshNow(only) } }

    /** When nobody answered: waits once more, or begins anew when the last look is over. */
    fun askAgain() { looking.update { it.copy(heard = it.heard + 1) }; if (!looking.value.busy) refresh() }

    /** When the app is opened: only if nothing was read yet, or the last look was more than half a day ago. */
    fun refreshIfOld() { scope.launch { if (!looking.value.busy && (!metered() || !choices.onlyWifi || shelves.sources().none { it.time > 0 }) && shelves.sources().filter { it.on }.any { System.currentTimeMillis() - it.checked > 43_200_000L }) refreshNow() else lookAtPhone() } }

    suspend fun refreshNow(only: String? = null) = withContext(Dispatchers.IO) {
        turn.withLock {
            if (!online()) { looking.update { it.copy(offline = true, round = it.round + 1) }; return@withLock }
            looking.update { it.copy(busy = true, offline = false) }
            try {
                val on = shelves.sources().filter { if (only != null) it.id == only else it.on }.sortedBy { if (it.apps > 0) it.apps else if (it.id == "FDroid") 9000 else if (it.id == "IzzyOnDroid") 8000 else 0 }
                for (one in on) {
                    val source = Sources.find(one.id) ?: continue
                    looking.update { it.copy(at = source.name, done = 0, size = 0) }
                    try {
                        sync.run(source, System.currentTimeMillis(), shelves.mustReadAgain(source.id) || one.problem == Why.CONTRADICTION.name) { done, size -> looking.update { it.copy(done = done, size = size, heard = it.heard + 1) } }
                    } catch (e: Rejected) {
                        shelves.problem(source.id, e.why.name)
                    } catch (_: IOException) {
                        shelves.problem(source.id, Why.UNREACHABLE.name)
                    }
                    looking.update { it.copy(round = it.round + 1) }
                }
            } finally {
                looking.update { it.copy(busy = false, at = null, round = it.round + 1) }
            }
        }
        lookAtPhone()
    }

    fun use(source: String, on: Boolean) = scope.launch {
        shelves.use(source, on)
        looking.update { it.copy(round = it.round + 1) }
        if (on && shelves.accepted(source) == null) refreshNow(source) else lookAtPhone()
    }

    fun again() { scope.launch { lookAtPhone() } }

    /** Compares the apps on this phone with the lists. Nothing about them leaves the phone. */
    fun lookAtPhone() {
        val now = System.currentTimeMillis()
        val packages = context.packageManager
        @Suppress("DEPRECATION")
        val here = if (Build.VERSION.SDK_INT >= 33) packages.getInstalledPackages(PackageManager.PackageInfoFlags.of(0)) else packages.getInstalledPackages(0)
        compare(here.map { Triple(it.packageName, it.versionName.orEmpty(), it.lastUpdateTime) }, now)
        tellWidgets()
    }

    /** Shows the newest state outside of the app too. */
    private fun tellWidgets() = Widget.update(context)

    private fun compare(here: List<Triple<String, String, Long>>, now: Long) {
        val known = shelves.known(here.map { it.first })
        myApps.value = here.filter { it.first in known && it.first != context.packageName }.mapNotNull { (id, version, touched) ->
            val phoneHas = readHere(context, id) ?: return@mapNotNull null
            val offers = offers(id, now)
            val same = offers.firstOrNull { it.release.signers.toSet() == phoneHas.signers }
            val newer = offers.filter { it.release.signers.toSet() == phoneHas.signers }.maxByOrNull { it.release.code }?.takeIf { it.release.code > phoneHas.code }
            if (same == null && newer == null && isPartOfThePhone(id)) return@mapNotNull null
            Mine(id, nameHere(id), phoneHas.code, version, touched, newer ?: same, same == null && newer == null && offers.isNotEmpty(), newer?.release,
                newer?.let { Words.added(asksHere(context, id), it.release.asks(phone.android)) }.orEmpty())
        }.sortedBy { it.name.lowercase() }
    }

    private fun isPartOfThePhone(id: String) = try {
        context.packageManager.getApplicationInfo(id, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0
    } catch (_: PackageManager.NameNotFoundException) { false }

    private fun nameHere(id: String) = try {
        context.packageManager.run { getApplicationLabel(getApplicationInfo(id, 0)).toString() }
    } catch (_: PackageManager.NameNotFoundException) { id }

    fun offers(id: String, now: Long = System.currentTimeMillis()): List<Offer> = shelves.everywhere(id, now).mapNotNull { (source, app) ->
        val release = app.best(phone.android, phone.processors) ?: return@mapNotNull null
        Offer(Sources.find(source) ?: return@mapNotNull null, app, release)
    }

    fun install(offer: Offer) {
        val one = offer.release
        // Everything the list names, also what only counts on other Android versions, because the file names it too.
        val about = AppDetails(one.code, one.size, one.sha256, one.signers.toSet(), one.permissions.map { it.name })
        installer.install(offer.app.id, about) { open(offer.source, one.path) }
    }

    /** A second address is asked only when the first one doesn't answer. */
    private fun open(source: Source, path: String): InputStream? {
        var last: IOException? = null
        for (base in source.bases) try { return web.open(base + path) } catch (e: IOException) { last = e }
        throw last ?: IOException("no address")
    }

    companion object {
        @Volatile private var one: Explorer? = null
        fun of(context: Context): Explorer = one ?: synchronized(this) { one ?: Explorer(context.applicationContext as Application).also { one = it } }
    }
}
