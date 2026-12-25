package dev.pranav.applock

import dev.pranav.appintro.motion.SpringFilledTonalButton
import dev.pranav.appintro.motion.SpringSwitch
import dev.pranav.appintro.motion.springToggleable

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import dev.pranav.applock.ui.components.AppLockCredentialDialog
import dev.pranav.applock.core.utils.appLockRepository
import dev.pranav.applock.services.AppLockConstants
import dev.pranav.applock.services.AppLockManager
import dev.pranav.applock.ui.theme.AppLockTheme

/** Private package-scoped settings entry. Authorization is never saved to instance state. */
class SingleAppLockActivity : FragmentActivity() {
    private var pendingRule by mutableStateOf<Boolean?>(null)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val target = intent.getStringExtra(EXTRA_PACKAGE) ?: return finish()
        if (!isEligible(this, target)) return finish()
        val repo = appLockRepository()
        if (repo.getPassword() == null && repo.getPattern() == null) return finish()

        @Suppress("DEPRECATION")
        val info = runCatching { packageManager.getApplicationInfo(target, 0) }.getOrNull() ?: return finish()
        val label = info.loadLabel(packageManager).toString()
        setContent {
            AppLockTheme {
                var selected by remember(target) { mutableStateOf(repo.isAppLocked(target)) }
                val change: (Boolean) -> Unit = { next ->
                    if (next != selected && isEligible(this, target)) pendingRule = next
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(label, style = MaterialTheme.typography.headlineMedium)
                        Text(target, style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .springToggleable(selected, role = Role.Switch, onValueChange = change),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.single_app_lock_toggle), Modifier.weight(1f))
                            SpringSwitch(selected, onCheckedChange = null)
                        }
                        if (selected && !repo.isProtectEnabled()) Text(stringResource(R.string.single_app_lock_paused))
                        SpringFilledTonalButton(onClick = ::finish) { Text(stringResource(android.R.string.ok)) }
                    }
                }
                pendingRule?.let { requested ->
                    AppLockCredentialDialog(
                        repository = repo,
                        title = stringResource(if (requested) R.string.suite_confirm_rule_enable else R.string.suite_confirm_rule_disable),
                        message = stringResource(R.string.suite_confirm_single_message, label),
                        onDismiss = { pendingRule = null },
                        onVerified = {
                            val apply = pendingRule == requested && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                            pendingRule = null
                            if (apply && isEligible(this, target)) {
                                if (requested) repo.addLockedApp(target) else repo.removeLockedApp(target)
                                AppLockManager.clearAppUnlockState(target)
                                selected = repo.isAppLocked(target)
                                repo.autoBackend.reconcile(foregroundRetry = true)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onPause() {
        pendingRule = null
        super.onPause()
    }

    companion object {
        const val EXTRA_PACKAGE = "dev.pranav.applock.EXTRA_RULE_PACKAGE"

        fun isEligible(context: Context, pkg: String): Boolean = runCatching {
            if (pkg == context.packageName || pkg in AppLockConstants.EXCLUDED_APPS) return false
            @Suppress("DEPRECATION")
            val record = context.packageManager.getApplicationInfo(pkg, 0)
            record.flags and ApplicationInfo.FLAG_INSTALLED != 0
        }.getOrDefault(false)
    }
}
