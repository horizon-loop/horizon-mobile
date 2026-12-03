package com.horizonloop.a2ui.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.URLDecoder
import java.util.Base64

/**
 * Image loading for `Image` and media posters: http(s), `file:` and `data:` URLs, fetched and decoded by Skia off the
 * main thread, kept in a small LRU memory cache keyed by URL.
 */
internal object DesktopImages {
    private const val CAPACITY = 64
    private const val TIMEOUT_MS = 15_000

    private val cache = object : LinkedHashMap<String, ImageBitmap>(CAPACITY, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean = size > CAPACITY
    }

    /** The URLs the renderer loads: http(s), `file:` and inline `data:image/` (anything else draws nothing). */
    fun isLoadable(url: String): Boolean {
        val u = url.trim().lowercase()
        return u.startsWith("http://") || u.startsWith("https://") || u.startsWith("file:") || u.startsWith("data:image/")
    }

    fun cached(url: String): ImageBitmap? = synchronized(cache) { cache[url] }

    suspend fun load(url: String): ImageBitmap? {
        cached(url)?.let { return it }
        if (!isLoadable(url)) return null
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = bytes(url.trim()) ?: return@runCatching null
                org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()
        } ?: return null
        synchronized(cache) { cache[url] = bitmap }
        return bitmap
    }

    private fun bytes(url: String): ByteArray? {
        if (url.startsWith("data:", ignoreCase = true)) {
            val comma = url.indexOf(',')
            if (comma < 0) return null
            val meta = url.substring(5, comma)
            val payload = url.substring(comma + 1)
            return if (meta.endsWith(";base64", ignoreCase = true)) Base64.getMimeDecoder().decode(payload)
            else URLDecoder.decode(payload, Charsets.UTF_8).toByteArray(Charsets.ISO_8859_1)
        }
        val connection = URI(url).toURL().openConnection().apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        return connection.getInputStream().use { it.readBytes() }
    }
}

/** [url]'s image once loaded (null while loading, and for a URL that fails or is not loadable). */
@Composable
internal fun rememberA2uiImage(url: String?): State<ImageBitmap?> =
    produceState(url?.let(DesktopImages::cached), url) {
        if (url != null && value == null) value = DesktopImages.load(url)
    }
