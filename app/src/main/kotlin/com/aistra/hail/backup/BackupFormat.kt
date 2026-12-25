package com.aistra.hail.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Properties

/** Deliberately portable settings only: no credentials, grants, sessions or audit data. */
internal object BackupFormat {
    const val LIMIT = 2 * 1024 * 1024
    private const val MAGIC = 0x42594642 // BYFB
    private const val VERSION = 1
    private const val MAX_ENTRIES = 100_000

    fun encode(fields: Map<String, String>): ByteArray {
        require(fields.size <= MAX_ENTRIES)
        val p = Properties()
        fields.forEach { (k, v) -> p.setProperty(k, v) }
        val body = ByteArrayOutputStream().also { p.store(it, null) }.toByteArray()
        require(body.size <= LIMIT - 44)
        return ByteArrayOutputStream().also { buffer ->
            DataOutputStream(buffer).use {
                it.writeInt(MAGIC)
                it.writeInt(VERSION)
                it.writeInt(body.size)
                it.write(MessageDigest.getInstance("SHA-256").digest(body))
                it.write(body)
            }
        }.toByteArray()
    }

    fun decode(input: InputStream): Map<String, String> {
        val reader = DataInputStream(input)
        require(reader.readInt() == MAGIC) { "Not a Byfrost backup" }
        require(reader.readInt() == VERSION) { "Unsupported backup version" }
        val length = reader.readInt()
        require(length in 1..LIMIT - 44)
        val digest = ByteArray(32).also(reader::readFully)
        val body = ByteArray(length).also(reader::readFully)
        require(reader.read() == -1) { "Trailing data" }
        require(MessageDigest.isEqual(digest, MessageDigest.getInstance("SHA-256").digest(body))) { "Damaged backup" }
        val props = object : Properties() {
            override fun put(key: Any, value: Any): Any? {
                require(!containsKey(key)) { "Duplicate entry" }
                require(size < MAX_ENTRIES)
                return super.put(key, value)
            }
        }
        props.load(ByteArrayInputStream(body))
        return props.stringPropertyNames().associateWith { props.getProperty(it) }
    }
}

/** A strict, typed schema. Never copy arbitrary preference keys from a file. */
internal object BackupSchema {
    private val pkg = Regex("[A-Za-z][A-Za-z0-9_]*(?:[.][A-Za-z][A-Za-z0-9_]*)*")
    fun packageName(value: String): Boolean = value.length <= 255 && pkg.matches(value)
    private fun bool(value: String) = value == "true" || value == "false"
    private fun oneOf(vararg items: String): (String) -> Boolean = { it in items }
    private fun decimal(min: Float, max: Float): (String) -> Boolean = {
        it.toFloatOrNull()?.let { n -> n.isFinite() && n in min..max } == true
    }
    private fun flag(default: Boolean) = Spec(default.toString(), ::bool)
    internal data class Spec(val default: String, val valid: (String) -> Boolean)

    private val actions = arrayOf("none", "freeze_all", "unfreeze_all", "freeze_non_whitelisted", "lock", "lock_freeze")
    private val modes = listOf("default", "shizuku_stop", "shizuku_disable", "shizuku_hide", "shizuku_suspend",
        "su_stop", "su_disable", "su_hide", "su_suspend", "dhizuku_hide", "dhizuku_suspend",
        "owner_hide", "owner_suspend", "island_hide", "island_suspend", "privapp_stop", "privapp_disable")
    val hail = linkedMapOf(
        "sort_by" to Spec("name", oneOf("name", "install", "update")),
        "filter_user_apps" to flag(true), "filter_system_apps" to flag(false),
        "filter_frozen_apps" to flag(true), "filter_unfrozen_apps" to flag(true),
        "working_mode" to Spec("default") { it in modes },
        "biometric_login" to flag(false), "app_theme" to Spec("follow_system", oneOf("follow_system", "theme_light", "theme_dark")),
        "icon_pack" to Spec("none") { it == "none" || packageName(it) },
        "grayscale_icon" to flag(true), "compact_icon" to flag(false), "synthesize_adaptive_icons" to flag(false),
        "home_font_size_f" to Spec("14.0", decimal(11f, 16f)),
        "fuzzy_search" to flag(false), "nine_key" to flag(false),
        "tile_action" to Spec("auto_freeze_after_lock", oneOf("auto_freeze_after_lock", *actions)),
        "auto_freeze_after_lock" to flag(false), "auto_freeze_delay_f" to Spec("0.0", decimal(0f, 30f)),
        "skip_while_charging" to flag(false), "skip_foreground_app" to flag(false), "skip_notifying_app" to flag(false),
        "dynamic_shortcut_action" to Spec("none", oneOf(*actions)),
        "frost_dynamic_color" to flag(true), "bifrost_surface_style" to Spec("material", oneOf("material", "glass"))
    )
    val lock = linkedMapOf(
        "use_biometric_auth" to flag(false), "disable_haptics" to flag(false),
        "use_max_brightness" to flag(false), "unlock_time_duration" to Spec("0") {
            it.toIntOrNull() in listOf(0, 1, 5, 15, 30, 60, Int.MAX_VALUE)
        },
        "backend_implementation" to Spec("ACCESSIBILITY", oneOf("ACCESSIBILITY", "USAGE_STATS", "SHIZUKU", "AUTO")),
        "community_link_shown" to flag(false), "show_donate_link" to flag(false), "logging_enabled" to flag(false),
        "applock_enabled" to flag(true), "auto_unlock" to flag(false), "show_system_apps" to flag(false)
    )

    data class Managed(val pkg: String, val pinned: Boolean, val whitelisted: Boolean, val tags: List<Int>)
    data class Snapshot(val hail: Map<String, String>, val lock: Map<String, String>,
        val apps: List<Managed>, val tags: List<Pair<String, Int>>, val rules: Map<String, Int>,
        val firewallEnabled: Boolean, val firewallFallback: Boolean, val locked: Set<String>,
        val triggerExcluded: Set<String>, val antiUninstall: Set<String>, val lockConfigured: Boolean)

    fun requiresSetup(s: Snapshot, configured: Boolean) = !configured &&
        (s.lockConfigured || s.locked.isNotEmpty() || s.triggerExcluded.isNotEmpty() || s.antiUninstall.isNotEmpty())

    fun mayRestore(s: Snapshot, configured: Boolean, verified: Boolean) =
        !requiresSetup(s, configured) && (!configured || verified)

    fun toFields(s: Snapshot): Map<String, String> = buildMap {
        s.hail.forEach { (key, v) -> put("hail.$key", v) }
        s.lock.forEach { (key, v) -> put("lock.$key", v) }
        put("configured", s.lockConfigured.toString())
        put("firewall.enabled", s.firewallEnabled.toString()); put("firewall.fallback", s.firewallFallback.toString())
        put("apps.count", s.apps.size.toString())
        s.apps.forEachIndexed { i, app ->
            put("apps.$i.pkg", app.pkg); put("apps.$i.pin", app.pinned.toString())
            put("apps.$i.white", app.whitelisted.toString()); put("apps.$i.tags", app.tags.joinToString(","))
        }
        put("tags.count", s.tags.size.toString())
        s.tags.forEachIndexed { i, (name, id) -> put("tags.$i.name", name); put("tags.$i.id", id.toString()) }
        put("rules.count", s.rules.size.toString())
        s.rules.toSortedMap().entries.forEachIndexed { i, e -> put("rules.$i.pkg", e.key); put("rules.$i.mask", e.value.toString()) }
        fun packages(prefix: String, values: Set<String>) {
            put("$prefix.count", values.size.toString())
            values.sorted().forEachIndexed { i, v -> put("$prefix.$i", v) }
        }
        packages("locked", s.locked); packages("excluded", s.triggerExcluded); packages("anti", s.antiUninstall)
    }

    fun fromFields(source: Map<String, String>): Snapshot {
        val f = source.toMutableMap()
        fun take(key: String): String = requireNotNull(f.remove(key)) { "Missing field" }
        fun flag(key: String): Boolean = take(key).let { require(bool(it)); it == "true" }
        fun pack(key: String): String = take(key).also { require(packageName(it)) }
        fun count(prefix: String, max: Int = 10000): Int = take("$prefix.count").toInt().also { require(it in 0..max) }
        fun specs(prefix: String, definitions: Map<String, Spec>) = definitions.mapValues { (key, spec) ->
            take("$prefix.$key").also { require(spec.valid(it)) { "Invalid setting" } }
        }
        val h = specs("hail", hail)
        val l = specs("lock", lock)
        val configured = flag("configured")
        val enabled = flag("firewall.enabled")
        val fallback = flag("firewall.fallback")
        val tags = List(count("tags", 1000)) { i ->
            val name = take("tags.$i.name").also { require(it.length in 1..200 && it.isNotBlank()) }
            val id = take("tags.$i.id").toInt()
            name to id
        }
        val ids = tags.map { it.second }.toSet()
        require(ids.size == tags.size && 0 in ids)
        val apps = List(count("apps")) { i ->
            val name = pack("apps.$i.pkg")
            val pinned = flag("apps.$i.pin")
            val whitelisted = flag("apps.$i.white")
            val raw = take("apps.$i.tags")
            val appTags = if (raw.isEmpty()) emptyList() else raw.split(',').map { it.toInt() }
            require(appTags.size <= 1000 && appTags.all { it in ids } && appTags.distinct().size == appTags.size)
            Managed(name, pinned, whitelisted, appTags)
        }
        require(apps.map { it.pkg }.distinct().size == apps.size)
        val entries = List(count("rules")) { i ->
            pack("rules.$i.pkg").also { require('.' in it) } to take("rules.$i.mask").toInt().also { require(it in 1..3) }
        }
        require(entries.map { it.first }.distinct().size == entries.size)
        fun packages(prefix: String): Set<String> {
            val list = List(count(prefix)) { i -> pack("$prefix.$i") }
            return list.toSet().also { require(it.size == list.size) }
        }
        val locked = packages("locked")
        val excluded = packages("excluded")
        val anti = packages("anti")
        require(f.isEmpty()) { "Unknown fields" }
        return Snapshot(h, l, apps, tags, entries.toMap(), enabled, fallback, locked, excluded, anti, configured)
    }
}
