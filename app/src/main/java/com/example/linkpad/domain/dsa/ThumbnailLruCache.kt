package com.example.linkpad.domain.dsa

import android.graphics.Bitmap
import android.util.LruCache

class ThumbnailLruCache(
    maxSizeBytes: Int = defaultCacheBytes()
) {

    private val cache = object : LruCache<String, Bitmap>(maxSizeBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? {
        val bmp = cache.get(key)
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun put(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put(key, bitmap)
        }
    }

    fun remove(key: String) {
        cache.remove(key)
    }

    fun clear() {
        cache.evictAll()
    }

    companion object {
        private const val MAX_CAP_BYTES = 12 * 1024 * 1024 // 12 MB cap

        private fun defaultCacheBytes(): Int {
            val runtimeMax = Runtime.getRuntime().maxMemory().toInt()
            return (runtimeMax / 16).coerceIn(1 * 1024 * 1024, MAX_CAP_BYTES)
        }
    }
}
