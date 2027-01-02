package com.goreecloud.appexplorer.engine

import java.security.MessageDigest

/** Why a source's list, or a file from it, was not accepted. */
enum class Why {
    /** The server didn't answer, or stopped in the middle. Nothing is known to be wrong. */
    UNREACHABLE,
    /** The signature is missing, damaged, or made with another key than the one we know. */
    NOT_SIGNED_BY_THEM,
    /** The list is older than the one this phone accepted before. */
    OLDER_THAN_BEFORE,
    /** The list is past the age that its publisher or this app allows. */
    OUT_OF_DATE,
    /** What arrived isn't what the signed entry names, or it says two different things. */
    CONTRADICTION,
    /** The list breaks a rule of its own format. */
    BROKEN,
}

class Rejected(val why: Why, detail: String, cause: Throwable? = null) : Exception(detail, cause)

internal fun require(ok: Boolean, why: Why = Why.BROKEN, detail: () -> String) { if (!ok) throw Rejected(why, detail()) }

internal val HEX = Regex("[0-9a-f]{64}")
internal val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
internal val APK_PATH = Regex("/[A-Za-z0-9_.+~-]+\\.apk")
internal const val DAY = 86_400_000L
/** My rule: a source that its publisher has not updated in this many days is not shown. */
const val SHOW_DAYS = 30

fun hex(bytes: ByteArray): String = buildString(bytes.size * 2) {
    for (b in bytes) { append("0123456789abcdef"[b.toInt() shr 4 and 15]); append("0123456789abcdef"[b.toInt() and 15]) }
}
fun sha256(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))

/** One place that apps come from. [pin] is the SHA-256 of the certificate that signs its list. */
class Source(val id: String, val name: String, val line: String, val site: String, val pin: String, val bases: List<String>, val extra: Boolean = false,
    /** Where this source has a page for each app. The name of the app follows. */
    val page: String? = null)

/**
 * The reviewed sources. Addresses and keys are fixed here. They never come from a list that was downloaded.
 * The order is the order in which one app's sources are offered.
 */
object Sources {
    val all = listOf(
        Source("FDroid", "F-Droid", "Built by F-Droid from the open source", "f-droid.org", "43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab", listOf("https://f-droid.org/repo"), page = "https://f-droid.org/packages/"),
        Source("Bitwarden", "Bitwarden", "From the makers of Bitwarden", "bitwarden.com", "bc54ea6fd1cd5175bcccc47c561c5726e1c3ed7e686b6db4b18bac843a3efe6c", listOf("https://mobileapp.bitwarden.com/fdroid/repo")),
        Source("cgeo", "c:geo", "From the makers of c:geo", "www.cgeo.org", "370bb4d550c391d5dccb6c81fd82fda4892964764e085a09b7e075e9bad5ed98", listOf("https://fdroid.cgeo.org/fdroid/repo")),
        Source("Cryptomator", "Cryptomator", "From the makers of Cryptomator", "cryptomator.org", "f7c3ec3b0d588d3cb52983e9eb1a7421c93d4339a286398e71d7b651e8d8ecdd", listOf("https://static.cryptomator.org/android/fdroid/repo")),
        Source("Fedilab", "Fedilab", "From the makers of Fedilab", "fedilab.app", "11f0a69910a4280e2cd3ccc3146337d006be539b18e1a9feace15ff757a94feb", listOf("https://fdroid.fedilab.app/repo")),
        Source("Guardian", "Guardian Project", "Tor, Orbot and other apps for private use", "guardianproject.info", "b7c2eefd8dac7806af67dfcd92eb18126bc08312a7f2d6f3862e46013c7a6135", listOf("https://guardianproject.github.io/fdroid-repo/fdroid/repo", "https://guardianproject.info/fdroid/repo")),
        Source("IronFox", "IronFox", "From the makers of IronFox", "ironfoxoss.org", "c5e291b5a571f9c8cd9a9799c2c94e02ec9703948893f2ca756d67b94204f904", listOf("https://fdroid.ironfoxoss.org/fdroid/repo")),
        Source("KDE", "KDE", "From the makers of KDE", "kde.org", "13784ba6c80ff4e2181e55c56f961eed5844cea16870d3b38d58780b85e1158f", listOf("https://cdn.kde.org/android/stable-releases/fdroid/repo")),
        Source("microG", "microG", "Open parts that stand in for Google's", "microg.org", "9bd06727e62796c0130eb6dab39b73157451582cbd138e86c468acc395d14165", listOf("https://microg.org/fdroid/repo")),
        Source("MM20", "MM20", "From the maker of Kvaesitso", "kvaesitso.mm20.de", "156fbab952f6996415f198f3f29628d24b30e725b0f07a2b49c3a9b5161eee1a", listOf("https://fdroid.mm20.de/repo")),
        Source("Molly", "Molly", "From the makers of Molly", "molly.im", "3b7e93b1fe32c6e35a93d6ddfc5afbeb1239a7c6ea6af20ff33ed53cdc38b04a", listOf("https://molly.im/fdroid/repo")),
        Source("Session", "Session", "From the makers of Session", "getsession.org", "db0e5297eb65cc22d6bd93c869943bdcfcb6a07dc69a48a0dd8c7ba698ec04e6", listOf("https://fdroid.getsession.org/fdroid/repo")),
        Source("SimpleX", "SimpleX", "From the makers of SimpleX", "simplex.chat", "9f358ff284d1f71656a2bfaf0e005deae6aa14143720e089f11ff2ddcfeb01ba", listOf("https://app.simplex.chat/fdroid/repo")),
        Source("SpiritCroc", "SpiritCroc", "From the maker of SchildiChat", "spiritcroc.de", "6612ade7e93174a589cf5ba26ed3ab28231a789640546c8f30375ef045bc9242", listOf("https://s2.spiritcroc.de/fdroid/repo")),
        Source("IzzyOnDroid", "IzzyOnDroid", "Apps as their developers built them", "apt.izzysoft.de", "3bf0d6abfeae2f401707b6d966be743bf0eee49c2561b9ba39073711f628937a", listOf("https://apt.izzysoft.de/fdroid/repo"), page = "https://apt.izzysoft.de/fdroid/index/apk/"),
        Source("FUTO", "FUTO", "Free to use, but not fully open source", "futo.org", "39d47869d29cbfce4691d9f7e6946a7b6d7e6ff4883497e6e675744ecdfa6d6d", listOf("https://app.futo.org/fdroid/repo"), extra = true),
    )
    private val byId = all.associateBy { it.id }
    fun find(id: String): Source? = byId[id]
    fun rank(id: String): Int = all.indexOfFirst { it.id == id }.let { if (it < 0) all.size else it }
}
