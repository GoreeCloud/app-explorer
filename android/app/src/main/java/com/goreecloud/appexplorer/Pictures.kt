package com.goreecloud.appexplorer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.goreecloud.appexplorer.engine.Fetch
import com.goreecloud.appexplorer.engine.Listed
import com.goreecloud.appexplorer.engine.Picture
import com.goreecloud.appexplorer.engine.PlainWeb
import com.goreecloud.appexplorer.engine.Rejected
import com.goreecloud.appexplorer.engine.Sources
import com.goreecloud.appexplorer.engine.Why
import com.goreecloud.appexplorer.engine.hex
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Pictures from the sources. Each one must have the hash that the signed list names, also when it comes from this phone. */
internal class Pictures private constructor(context: Context) {
    private val folder = File(context.cacheDir, "pictures").apply { mkdirs() }
    private val fetch = Fetch(PlainWeb("AppExplorer"))
    private val lines = Semaphore(4)
    private val ready = object : LruCache<String, ImageBitmap>(36 * 1024 * 1024) { override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 }
    private val missing = HashSet<String>()

    fun kept(picture: Picture, side: Int): ImageBitmap? = ready["${picture.sha256} $side"]

    suspend fun get(source: String, picture: Picture, side: Int, mayLoad: Boolean): ImageBitmap? = withContext(Dispatchers.IO) {
        kept(picture, side)?.let { return@withContext it }
        if (synchronized(missing) { picture.sha256 in missing }) return@withContext null
        val file = File(folder, picture.sha256)
        try {
            if (!file.isFile) {
                if (!mayLoad) return@withContext null
                val from = Sources.find(source) ?: return@withContext null
                lines.withPermit {
                    val part = File.createTempFile("part", null, folder)
                    try {
                        fetch.listed(from.bases, Listed(picture.address, picture.size, picture.sha256, 0), part)
                        part.renameTo(file)
                    } finally { part.delete() }
                }
                tidy()
            } else if (hex(MessageDigest.getInstance("SHA-256").digest(file.readBytes())) != picture.sha256) {
                file.delete()
                return@withContext null
            }
            read(file, side)?.asImageBitmap()?.also { ready.put("${picture.sha256} $side", it) }
        } catch (e: Rejected) {
            // A wrong file is not asked for again. A line that broke is.
            if (e.why != Why.UNREACHABLE) synchronized(missing) { missing += picture.sha256 }
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun read(file: File, side: Int): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, size)
        if (size.outWidth !in 1..8192 || size.outHeight !in 1..8192) return null
        var step = 1
        while (maxOf(size.outWidth, size.outHeight) / (step * 2) >= side) step *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = step })
    }

    /** Keeps about 120 MB. What was not used for the longest time goes first. */
    private fun tidy() {
        val all = folder.listFiles().orEmpty()
        var size = all.sumOf { it.length() }
        if (size > 120_000_000) for (one in all.sortedBy { it.lastModified() }) { size -= one.length(); one.delete(); if (size < 90_000_000) return }
    }

    fun clear() { folder.listFiles()?.forEach { it.delete() }; ready.evictAll(); synchronized(missing) { missing.clear() } }

    companion object {
        @Volatile private var one: Pictures? = null
        fun of(context: Context): Pictures = one ?: synchronized(this) { one ?: Pictures(context.applicationContext).also { one = it } }
    }
}

internal const val PHONE = "phone"

private val plates = listOf(0xFF5A4FCF, 0xFF0E7C86, 0xFFB8357F, 0xFF2E6BD6, 0xFF2F7F3E, 0xFF9A5B00, 0xFF7A4BC2, 0xFFB3402A).map(::Color)

internal fun plate(name: String) = plates[(name.hashCode() and 0x7fffffff) % plates.size]
internal fun firstLetter(name: String) = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"

/** An app's own icon. Until it is here, or when there is none, its first letter stands in. */
@Composable
internal fun AppIcon(source: String, icon: Picture?, name: String, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val may = Explorer.of(context).choices.pictures
    val image by produceState(icon?.let { Pictures.of(context).kept(it, 192) }, icon, may) { if (icon != null && value == null) value = Pictures.of(context).get(source, icon, 192, may) }
    val shape = RoundedCornerShape(size * 0.28f)
    val now = image
    if (now != null) Image(now, null, modifier.size(size).clip(shape), contentScale = ContentScale.Crop)
    else Box(modifier.size(size).background(plate(name), shape).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Text(firstLetter(name), color = Color.White, style = words((size.value * 0.42f).sp, 700, 1.0))
    }
}

/** The icon that Android shows for an app on this phone. */
@Composable
internal fun PhoneIcon(id: String, name: String, size: Dp) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, id) {
        value = withContext(Dispatchers.IO) { try { context.packageManager.getApplicationIcon(id).toBitmap(192, 192).asImageBitmap() } catch (_: android.content.pm.PackageManager.NameNotFoundException) { null } }
    }
    val now = image
    if (now != null) Image(now, null, Modifier.size(size)) else AppIcon(PHONE, null, name, size)
}
