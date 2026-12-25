package com.aistra.hail.utils
import android.os.Build
import androidx.annotation.RequiresApi

object HShell {
    private fun userArg(): String? {
        val (status, output) = execSU("am get-current-user")
        return output?.trim()?.toIntOrNull()?.takeIf { status == 0 && it >= 0 }?.let { "--user $it" }
    }
    private fun valid(pkg: String) = pkg.matches(Regex("[A-Za-z][A-Za-z0-9_.]*"))
    private inline fun forUser(pkg: String, command: (String) -> String): Boolean {
        if (!valid(pkg)) return false
        val user = userArg() ?: return false
        return execSU(command(user)).first == 0
    }

    fun execute(command: String, root: Boolean): Pair<Int, String?> = runCatching {
        val process = ProcessBuilder(if (root) "su" else "sh").redirectErrorStream(true).start()
        BoundedProcess.run(command, { process.inputStream }, null, { process.outputStream },
            process::waitFor, { process.destroyForcibly() })
    }.getOrElse { 1 to it.message }

    private fun execSU(command: String) = execute(command, true)
    val checkSU get() = execSU("whoami").first == 0
    val lockScreen get() = execSU("input keyevent KEYCODE_POWER").first == 0
    fun forceStopApp(packageName: String) = forUser(packageName) { "am force-stop $it $packageName" }
    fun setAppDisabled(packageName: String, disabled: Boolean) = forUser(packageName) {
        "pm ${if (disabled) "disable" else "enable"} $it $packageName"
    }
    fun setAppHidden(packageName: String, hidden: Boolean) = forUser(packageName) {
        "pm ${if (hidden) "hide" else "unhide"} $it $packageName"
    }
    fun setAppSuspended(packageName: String, suspended: Boolean) = forUser(packageName) {
        "pm ${if (suspended) "suspend" else "unsuspend"} $it $packageName"
    }
    fun uninstallApp(packageName: String) = forUser(packageName) {
        "pm ${if (HPackages.canUninstallNormally(packageName)) "uninstall" else "uninstall $it"} $packageName"
    }
    fun reinstallApp(packageName: String) = forUser(packageName) { "pm install-existing $it $packageName" }
    @RequiresApi(Build.VERSION_CODES.P)
    fun setAppRestricted(packageName: String, restricted: Boolean) = forUser(packageName) {
        "appops set $it $packageName RUN_ANY_IN_BACKGROUND ${if (restricted) "ignore" else "allow"}"
    }
}
