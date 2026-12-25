package com.aistra.hail.utils

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.widget.ImageView
import androidx.collection.LruCache
import com.aistra.hail.R
import com.aistra.hail.app.HailData
import kotlinx.coroutines.*
import me.zhanghai.android.appiconloader.AppIconLoader
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext

/**
 * @author Rikka
 * Source
 * https://raw.githubusercontent.com/RikkaApps/Shizuku/master/manager/src/main/java/moe/shizuku/manager/utils/AppIconCache.kt
 */
object AppIconCache : CoroutineScope {

    private data class Key(
        val packageName: String, val userId: Int, val size: Int,
        val pack: String, val synthesize: Boolean, val apkPath: String?,
    )

    private class AppIconLruCache constructor(maxSize: Int) :
        LruCache<Key, Bitmap>(maxSize) {

        override fun sizeOf(key: Key, value: Bitmap): Int {
            return (value.byteCount + 1023) / 1024
        }
    }

    override val coroutineContext: CoroutineContext get() = Dispatchers.Main.immediate

    private val lruCache: LruCache<Key, Bitmap>

    private val dispatcher: CoroutineDispatcher

    private val appIconLoaders = mutableMapOf<Pair<Int, Boolean>, AppIconLoader>()
    private val decodeStripes = Array(16) { Any() }

    private val cf by lazy { ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }

    init {
        // Initialize app icon lru cache
        val maxMemory = Runtime.getRuntime().maxMemory() / 1024
        val availableCacheSize = (maxMemory / 12).coerceIn(2048L, 24576L).toInt()
        lruCache = AppIconLruCache(availableCacheSize)

        // Initialize load icon scheduler
        val availableProcessorsCount = try {
            Runtime.getRuntime().availableProcessors()
        } catch (ignored: Exception) {
            1
        }
        val threadCount = (availableProcessorsCount / 2).coerceIn(1, 2)
        val loadIconExecutor: Executor = Executors.newFixedThreadPool(threadCount)
        dispatcher = loadIconExecutor.asCoroutineDispatcher()
    }

    fun clear() {
        IconPack.clear()
        lruCache.evictAll()
    }

    private fun getOrLoadBitmap(context: Context, info: ApplicationInfo, key: Key): Bitmap {
        lruCache[key]?.let { return it }
        // Coalesce duplicate concurrent requests for the same decoded icon, including packs.
        return synchronized(decodeStripes[(key.hashCode() and Int.MAX_VALUE) % decodeStripes.size]) {
            lruCache[key]?.let { return@synchronized it }
            android.os.Trace.beginSection("Bifrost:icon-decode")
            try {
            val bitmap = IconPack.loadIcon(key.packageName, key.size, key.pack) ?: synchronized(appIconLoaders) {
                appIconLoaders.getOrPut(key.size to key.synthesize) {
                    AppIconLoader(key.size, key.synthesize, context.applicationContext)
                }.loadIcon(info, false)
            }
            lruCache.put(key, bitmap)
            bitmap
            } finally { android.os.Trace.endSection() }
        }
    }

    fun peekBitmap(info: ApplicationInfo, userId: Int, size: Int): Bitmap? =
        lruCache[Key(info.packageName, userId, size, HailData.iconPack, HailData.synthesizeAdaptiveIcons, info.sourceDir)]

    suspend fun loadBitmap(context: Context, info: ApplicationInfo, userId: Int, size: Int): Bitmap {
        val key = Key(info.packageName, userId, size, HailData.iconPack, HailData.synthesizeAdaptiveIcons, info.sourceDir)
        return lruCache[key] ?: withContext(dispatcher) { getOrLoadBitmap(context, info, key) }
    }

    @JvmStatic
    fun loadIconBitmapAsync(
        context: Context,
        info: ApplicationInfo,
        userId: Int,
        view: ImageView,
        setColorFilter: Boolean = false
    ): Job {
        return launch {
            // An XML row can bind before its first measure. Use its declared
            // fixed icon width so cold and pooled binds hit the same bitmap key.
            val size = view.layoutParams?.width?.takeIf { it > 0 }
                ?: view.measuredWidth.takeIf { it > 0 }
                ?: context.resources.getDimensionPixelSize(R.dimen.app_icon_size)
            val key = Key(info.packageName, userId, size, HailData.iconPack, HailData.synthesizeAdaptiveIcons, info.sourceDir)
            val bitmap = try {
                lruCache[key] ?: withContext(dispatcher) {
                    getOrLoadBitmap(context, info, key)
                }
            } catch (e: CancellationException) {
                // do nothing if canceled
                return@launch
            } catch (e: Throwable) {
                null
            }

            if (key.pack != HailData.iconPack || key.synthesize != HailData.synthesizeAdaptiveIcons) return@launch
            if (bitmap != null) {
                view.setImageBitmap(bitmap)
            } else {
                view.setImageDrawable(if (HTarget.O) context.packageManager.defaultActivityIcon else null)
            }
            view.colorFilter = if (setColorFilter) cf else null
        }
    }
}