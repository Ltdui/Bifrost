package com.aistra.hail.backup

import java.io.ByteArrayInputStream

fun main() {
    val h = BackupSchema.hail.mapValues { it.value.default }.toMutableMap().apply {
        put("working_mode", "shizuku_disable")
        put("app_theme", "theme_dark")
        put("home_font_size_f", "15.0")
        put("auto_freeze_after_lock", "true")
    }
    val l = BackupSchema.lock.mapValues { it.value.default }.toMutableMap().apply {
        put("unlock_time_duration", "15")
        put("backend_implementation", "AUTO")
    }
    val s = BackupSchema.Snapshot(h, l,
        listOf(BackupSchema.Managed("com.example.app", true, true, listOf(0, -2147483647))),
        listOf("Default" to 0, "বাংলা" to -2147483647), mapOf("com.example.app" to 3), true, true,
        setOf("com.example.app"), setOf("com.example.excluded"), setOf("com.example.anti"), true)
    val fields = BackupSchema.toFields(s)
    val bytes = BackupFormat.encode(fields)
    fun decode(data: ByteArray) = BackupSchema.fromFields(BackupFormat.decode(ByteArrayInputStream(data)))
    check(decode(bytes) == s)
    fun rejects(data: ByteArray) { check(runCatching { decode(data) }.isFailure) }
    rejects(bytes.copyOf(bytes.size - 1))
    rejects(bytes + byteArrayOf(0))
    rejects(bytes.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() })
    rejects(bytes.copyOf().also { it[7] = 2 })
    rejects(bytes.copyOf().also { it[8] = 0x7f })
    fun invalid(key: String, value: String) = rejects(BackupFormat.encode(fields + (key to value)))
    invalid("lock.password", "1234")
    invalid("lock.pattern", "123")
    invalid("lock.lock_type", "pattern")
    invalid("lock.password_verified", "true")
    invalid("hail.auto_freeze_after_lock", "yes")
    invalid("hail.home_font_size_f", "NaN")
    invalid("lock.unlock_time_duration", "-1")
    invalid("rules.0.mask", "9")
    invalid("apps.0.pkg", "../../etc")
    invalid("apps.0.tags", "99")
    invalid("tags.1.id", "0")
    invalid("apps.count", "99999")
    rejects(BackupFormat.encode(fields - "firewall.enabled"))
    check(fields.keys.none { it.contains("password") || it.contains("pattern") || it.contains("verified") })
    check(!BackupSchema.mayRestore(s, configured = true, verified = false))
    check(BackupSchema.mayRestore(s, configured = true, verified = true))
    check(!BackupSchema.mayRestore(s, configured = false, verified = false))
    val fresh = s.copy(lockConfigured = false, locked = emptySet(), triggerExcluded = emptySet(), antiUninstall = emptySet())
    check(BackupSchema.mayRestore(fresh, configured = false, verified = false))
    check(!BackupSchema.mayRestore(fresh, configured = true, verified = false))
    println("Byfrost backup: 25 round-trip, corruption, schema and credential gate checks passed")
}
