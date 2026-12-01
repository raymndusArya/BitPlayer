package com.example.myapplication.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memuat cover dari file audio itu sendiri.
 *
 * `Song.albumArtUri` tidak bisa dipakai di Android 10+ (scoped storage),
 * jadi cover diambil dari embedded picture, lalu fallback ke thumbnail
 * dari ContentResolver.
 */
object CoverLoader {
    private const val DEFAULT_SIZE = 512
    private const val CACHE_BYTES = 24 * 1024 * 1024

    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val failed = HashSet<String>()
    private val lock = Any()

    suspend fun load(context: Context, contentUri: Uri, size: Int = DEFAULT_SIZE): Bitmap? {
        val key = "$contentUri@$size"
        synchronized(lock) {
            cache.get(key)?.let { return it }
            if (key in failed) return null
        }

        val bitmap = withContext(Dispatchers.IO) {
            decodeEmbedded(context, contentUri, size)
                ?: loadThumbnail(context, contentUri, size)
        }

        synchronized(lock) {
            if (bitmap != null) cache.put(key, bitmap) else failed.add(key)
        }
        return bitmap
    }

    private fun decodeEmbedded(context: Context, uri: Uri, size: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture ?: return null
            decodeScaled(bytes, size)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun loadThumbnail(context: Context, uri: Uri, size: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            context.contentResolver.loadThumbnail(uri, Size(size, size), null)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeScaled(bytes: ByteArray, size: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= size || bounds.outHeight / (sample * 2) >= size) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}
