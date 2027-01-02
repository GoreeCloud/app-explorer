package com.goreecloud.appexplorer.install

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val key = "a".repeat(64)
    private val stranger = "b".repeat(64)
    private val bytes = ByteArray(200_000) { (it % 251).toByte() }
    private val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val about = AppDetails(2, bytes.size.toLong(), hash, setOf(key), listOf("android.permission.VIBRATE"))
    private val file = FileFacts("app", 2, setOf(key), setOf("android.permission.VIBRATE"), 31, 36)

    @Test fun beginsOnlyWithANewerVersionFromTheSameMaker() {
        assertNull(reasonNotToBegin(about, null))
        assertNull(reasonNotToBegin(about, Here(1, setOf(key))))
        assertEquals(Stop.SAME_HERE, reasonNotToBegin(about, Here(2, setOf(key))))
        assertEquals(Stop.NEWER_HERE, reasonNotToBegin(about, Here(3, setOf(key))))
        assertEquals(Stop.OTHER_KEY_HERE, reasonNotToBegin(about, Here(1, setOf(stranger))))
        assertEquals("one right key among two is not enough", Stop.OTHER_KEY_HERE, reasonNotToBegin(about, Here(1, setOf(key, stranger))))
        assertEquals("no key at all is not a match", Stop.OTHER_KEY_HERE, reasonNotToBegin(about, Here(1, emptySet())))
    }

    @Test fun refusesAFileThatIsNotWhatTheListSays() {
        fun judge(facts: FileFacts, listed: AppDetails = about) = reasonToRefuse("app", listed, facts, 31)
        assertNull(judge(file))
        assertNull("asking for less is fine", judge(file.copy(permissions = emptySet())))
        for (other in listOf(file.copy(id = "app.other"), file.copy(code = 1), file.copy(code = 3), file.copy(signers = setOf(stranger)),
            file.copy(signers = setOf(key, stranger)), file.copy(signers = emptySet()))) assertEquals("$other", Stop.NOT_AS_LISTED, judge(other))
        val more = file.copy(permissions = file.permissions + "android.permission.CAMERA")
        assertEquals(Stop.MORE_PERMISSIONS, judge(more))
        val some = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
        val photos = about.copy(permissions = listOf("android.permission.READ_MEDIA_IMAGES"))
        assertNull("Android adds this one", judge(file.copy(permissions = setOf("android.permission.READ_MEDIA_IMAGES", some)), photos))
        assertEquals("but only to an app for photos", Stop.MORE_PERMISSIONS, judge(file.copy(permissions = file.permissions + some)))
        assertEquals(Stop.NEEDS_NEWER_ANDROID, judge(file.copy(oldestAndroid = 32)))
        val files = about.copy(permissions = listOf("android.permission.READ_EXTERNAL_STORAGE"))
        val old = file.copy(permissions = setOf("android.permission.READ_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_IMAGES"))
        assertNull("Android adds this to an older app", judge(old.copy(madeFor = 30), files))
        assertEquals("a newer app has to name it", Stop.MORE_PERMISSIONS, judge(old, files))
    }

    private fun copy(from: InputStream, to: ByteArrayOutputStream = ByteArrayOutputStream()) = copyListed(from, to, about.size, hash).let { to }
    private fun why(from: InputStream) = assertThrows(Stopped::class.java) { copy(from) }.why

    @Test fun acceptsOnlyTheListedBytes() {
        val seen = mutableListOf<Long>()
        val out = ByteArrayOutputStream()
        copyListed(bytes.inputStream(), out, about.size, hash) { seen += it }
        assertArrayEquals(bytes, out.toByteArray())
        assertEquals(about.size, seen.last())
        assertEquals(seen.sorted(), seen)
        assertEquals(Stop.CHANGED, why(bytes.clone().also { it[150_000] = (it[150_000] + 1).toByte() }.inputStream()))
        assertEquals(Stop.CHANGED, why((bytes + 0).inputStream()))
        assertEquals("cut off", Stop.UNREACHABLE, why(bytes.copyOf(bytes.size - 1).inputStream()))
        assertEquals("nothing came", Stop.UNREACHABLE, why(ByteArray(0).inputStream()))
    }

    @Test fun neverReadsAnEndlessFile() {
        var given = 0L
        val endless = object : InputStream() {
            override fun read() = 0.also { given++ }
            override fun read(b: ByteArray, off: Int, len: Int) = len.also { given += len }
        }
        val out = ByteArrayOutputStream()
        assertEquals(Stop.CHANGED, assertThrows(Stopped::class.java) { copy(endless, out) }.why)
        assertEquals(about.size + 1, given)
        assertTrue(out.size() <= about.size)
    }

    @Test fun aBrokenConnectionIsNotABrokenPhone() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("gone")
        }
        assertEquals(Stop.UNREACHABLE, why(broken))
    }

    @Test fun translatesAndroidsReasons() {
        assertEquals(Refused.OTHER_KEY, whyAndroidRefused(5, "INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package signatures do not match"))
        assertEquals(Refused.NEWER_HERE, whyAndroidRefused(1, "INSTALL_FAILED_VERSION_DOWNGRADE: Downgrade detected"))
        assertEquals(Refused.DAMAGED, whyAndroidRefused(4, "INSTALL_PARSE_FAILED_NO_CERTIFICATES"))
        assertEquals(Refused.BLOCKED, whyAndroidRefused(2, null))
        assertEquals(Refused.NO_ROOM, whyAndroidRefused(6, "no space"))
        assertEquals(Refused.TOO_SLOW, whyAndroidRefused(8, null))
        assertEquals(Refused.UNKNOWN, whyAndroidRefused(1, "something new"))
        assertEquals("INSTALL_FAILED_VERSION_DOWNGRADE", androidReason("x INSTALL_FAILED_VERSION_DOWNGRADE: /data/app/private"))
        assertNull(androidReason("free text with a name in it"))
    }
}
