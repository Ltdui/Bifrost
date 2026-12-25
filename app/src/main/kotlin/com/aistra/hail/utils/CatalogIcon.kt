package com.aistra.hail.utils

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

/** Read-only UI identity. The private ApplicationInfo copy is used solely for decoding.
 * Equality reflects icon resource identity, not PackageManager DTO object identity. */
@Immutable
internal class CatalogIcon(info: ApplicationInfo) {
    private val source = ApplicationInfo(info)
    val packageName: String = info.packageName
    val sourceDir: String? = info.sourceDir
    private val resource: Int = info.icon
    private val uid: Int = info.uid
    fun peek(size: Int): Bitmap? = AppIconCache.peekBitmap(source, HPackages.myUserId, size)
    suspend fun load(context: Context, size: Int): Bitmap =
        AppIconCache.loadBitmap(context, source, HPackages.myUserId, size)

    override fun equals(other: Any?) = other is CatalogIcon && packageName == other.packageName &&
        sourceDir == other.sourceDir && resource == other.resource && uid == other.uid
    override fun hashCode(): Int {
        var value = packageName.hashCode()
        value = 31 * value + (sourceDir?.hashCode() ?: 0)
        value = 31 * value + resource
        return 31 * value + uid
    }
}
