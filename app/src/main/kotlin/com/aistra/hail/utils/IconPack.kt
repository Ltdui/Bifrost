package com.aistra.hail.utils

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.HailData
import org.xmlpull.v1.XmlPullParser

object IconPack {
    private data class Pack(val name: String, val resources: Resources, val index: IconPackIndex)
    @Volatile private var activePack: Pack? = null

    @SuppressLint("DiscouragedApi")
    fun loadIcon(
        packageName: String,
        size: Int = app.resources.getDimensionPixelSize(R.dimen.app_icon_size),
        packName: String = HailData.iconPack,
    ): Bitmap? {
        if (packName == HailData.ACTION_NONE) return null
        val pack = getPack(packName) ?: return null
        val activity = app.packageManager.getLaunchIntentForPackage(packageName)?.component?.className
        val edge = size.coerceIn(1, 512)
        for (name in pack.index.candidates(packageName, activity)) {
            for (type in arrayOf("drawable", "mipmap")) {
                val id = pack.resources.getIdentifier(name, type, pack.name)
                if (id == 0) continue
                runCatching {
                    ResourcesCompat.getDrawable(pack.resources, id, null)?.toBitmap(edge, edge)
                }.getOrNull()?.let { return it }
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    fun installedPacks(): List<String> {
        val pm = app.packageManager
        return sequenceOf(
            Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME"),
            Intent(Intent.ACTION_MAIN).addCategory("com.novalauncher.THEME"),
            Intent("org.adw.launcher.THEMES"),
        ).flatMap { pm.queryIntentActivities(it, 0).asSequence() }
            .map { it.activityInfo.packageName }.distinct().toList()
    }

    @Synchronized
    private fun getPack(name: String): Pack? {
        activePack?.takeIf { it.name == name }?.let { return it }
        return readPack(name)?.also { activePack = it }
    }

    @Synchronized
    fun clear() {
        activePack = null
    }

    @SuppressLint("DiscouragedApi")
    private fun readPack(name: String): Pack? = runCatching {
        val resources = app.packageManager.getResourcesForApplication(name)
        val id = resources.getIdentifier("appfilter", "xml", name)
        val xmlIndex = if (id != 0) runCatching {
            resources.getXml(id).use(::parse)
        }.getOrNull() else null
        val index = xmlIndex ?: resources.assets.open("appfilter.xml").use { stream ->
            parse(Xml.newPullParser().apply { setInput(stream, null) })
        }
        Pack(name, resources, index)
    }.getOrNull()

    internal fun parse(parser: XmlPullParser): IconPackIndex = IconPackIndex().apply {
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (component != null && drawable != null) add(component, drawable)
            }
            parser.next()
        }
    }
}
