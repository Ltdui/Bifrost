package dev.pranav.applock.features.lockscreen.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dev.pranav.applock.R

/** Home-screen entry point that authenticates before launching the protected package. */
class SecureLaunchActivity : PasswordOverlayActivity() {
    override val authenticateBeforeLaunch = true

    companion object {
        fun intent(context: Context, packageName: String): Intent =
            Intent(context, SecureLaunchActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra("locked_package", packageName)

        internal fun pin(context: Context, packageName: String, label: String): Boolean {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
            val shortcut = ShortcutInfoCompat.Builder(context, "protected-launch:$packageName")
                .setShortLabel(context.getString(R.string.secure_launch_shortcut_label, label))
                .setIcon(IconCompat.createWithResource(context, R.drawable.baseline_shield_24))
                .setIntent(intent(context, packageName))
                .build()
            return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        }
    }
}
