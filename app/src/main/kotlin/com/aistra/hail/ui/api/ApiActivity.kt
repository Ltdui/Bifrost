package com.aistra.hail.ui.api

import dev.pranav.appintro.motion.SpringTextButton
import dev.pranav.appintro.motion.springClickable

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager.NameNotFoundException
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.withResumed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.pranav.applock.ui.components.AppLockCredentialDialog
import dev.pranav.applock.features.lockscreen.ui.SecureLaunchActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.AppInfo
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailApi
import com.aistra.hail.app.HailData
import com.aistra.hail.ui.theme.AppTheme
import com.aistra.hail.utils.*
import com.aistra.hail.work.HWork.setAutoFreeze

open class ApiActivity : ComponentActivity() {
    protected open val trustedInternal = false
    private var executed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        if (android.os.Build.VERSION.SDK_INT >= 31) window.setHideOverlayWindows(true)
        // Recreated public requests must get a fresh decision. Internal PendingIntents
        // and launcher shortcuts address a separate non-exported component.
        if (savedInstanceState != null && savedInstanceState.getBoolean("executed")) { finish(); return }
        if (trustedInternal) executeOnce()
        else showExternalConfirmation()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("executed", executed)
        super.onSaveInstanceState(outState)
    }

    private fun showExternalConfirmation() {
        val action = intent.action.orEmpty()
        val uri = intent.data.takeIf { action == Intent.ACTION_VIEW && it?.scheme == "hail" }
        val requestedAction = uri?.host ?: action.substringAfterLast('.')
        val pkg = if (uri != null) uri.getQueryParameter(HailData.KEY_PACKAGE)
            else intent.getStringExtra(if (action == Intent.ACTION_SHOW_APP_INFO) Intent.EXTRA_PACKAGE_NAME else HailData.KEY_PACKAGE)
        val tag = if (uri != null) uri.getQueryParameter(HailData.KEY_TAG) else intent.getStringExtra(HailData.KEY_TAG)
        fun clean(value: String) = value.filter { it.code >= 32 && it.code != 127 }.take(256)
        val message = buildString {
            append("An external app requested: "); append(clean(requestedAction))
            pkg?.let { append("\nApplication: "); append(clean(it)) }
            tag?.let { append("\nTag: "); append(clean(it)) }
        }
        val repository = runCatching { app.appLockRepository }.getOrNull() ?: run { finish(); return }
        setContent { AppTheme {
            if (repository.getPassword() != null || repository.getPattern() != null) {
                // Scope authentication to this activity/request; never accept an extra,
                // caller-provided token, or an unrelated timed-unlock grant.
                val state by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow
                    .collectAsState()
                if (state.isAtLeast(Lifecycle.State.RESUMED)) AppLockCredentialDialog(
                    repository = repository, title = "Confirm external request", message = message,
                    onDismiss = ::finish, onVerified = ::executeOnce)
            } else AlertDialog(onDismissRequest = ::finish, title = { Text("Confirm external request") },
                text = { Text(message) },
                confirmButton = { SpringTextButton(onClick = ::executeOnce) { Text("Continue") } },
                dismissButton = { SpringTextButton(onClick = ::finish) { Text(stringResource(android.R.string.cancel)) } })
        } }
    }

    private fun executeOnce() {
        if (executed || isFinishing) return
        executed = true
        lifecycleScope.launch {
            try { lifecycle.withResumed { }; if (handleAction(intent.action)) finish() }
            catch (c: kotlinx.coroutines.CancellationException) { throw c }
            catch (t: Throwable) { if (!isFinishing) setErrorDialog(t) }
        }
    }

    private suspend fun handleAction(action: String?): Boolean {
        when (action) {
            Intent.ACTION_SHOW_APP_INFO -> {
                setContent { AppTheme { RedirectBottomSheet(requirePackage) } }
                return false
            }

            Intent.ACTION_VIEW -> return handleSchema(intent.data)

            HailApi.ACTION_LAUNCH -> { launchApp(requirePackage, runCatching { requireTagId }.getOrNull()); return false }
            HailApi.ACTION_FREEZE -> setAppFrozen(requirePackage, true)
            HailApi.ACTION_UNFREEZE -> setAppFrozen(requirePackage, false)
            HailApi.ACTION_FREEZE_TAG -> setListFrozen(
                true, HailData.checkedList.filter { requireTagId in it.tagIdList }, true
            )

            HailApi.ACTION_UNFREEZE_TAG -> setListFrozen(
                false, HailData.checkedList.filter { requireTagId in it.tagIdList })

            HailApi.ACTION_FREEZE_ALL -> setListFrozen(true)
            HailApi.ACTION_UNFREEZE_ALL -> setListFrozen(false)
            HailApi.ACTION_FREEZE_NON_WHITELISTED -> setListFrozen(true, skipWhitelisted = true)
            HailApi.ACTION_FREEZE_AUTO -> setAutoFreeze(false)
            HailApi.ACTION_LOCK -> lockScreen(false)
            HailApi.ACTION_LOCK_FREEZE -> lockScreen(true)
            else -> throw IllegalArgumentException("Unknown action:\n$action")
        }
        return true
    }

    /**
     * Handle schema actions
     *
     * hail://launch?package=xxx
     * hail://freeze?package=xxx
     * hail://unfreeze?package=xxx
     * hail://freeze_tag?tag=xxx
     * hail://unfreeze_tag?tag=xxx
     * hail://freeze_all
     * hail://unfreeze_all
     * hail://freeze_non_whitelisted
     * hail://freeze_auto
     * hail://lock
     * hail://lock_freeze
     */
    private suspend fun handleSchema(uri: Uri?): Boolean {
        if (uri?.scheme != "hail") throw IllegalArgumentException("Unknown scheme:\n${uri?.scheme}")
        return handleAction(
            when (uri.host) {
                "launch" -> HailApi.ACTION_LAUNCH
                "freeze" -> HailApi.ACTION_FREEZE
                "unfreeze" -> HailApi.ACTION_UNFREEZE
                "freeze_tag" -> HailApi.ACTION_FREEZE_TAG
                "unfreeze_tag" -> HailApi.ACTION_UNFREEZE_TAG
                "freeze_all" -> HailApi.ACTION_FREEZE_ALL
                "unfreeze_all" -> HailApi.ACTION_UNFREEZE_ALL
                "freeze_non_whitelisted" -> HailApi.ACTION_FREEZE_NON_WHITELISTED
                "freeze_auto" -> HailApi.ACTION_FREEZE_AUTO
                "lock" -> HailApi.ACTION_LOCK
                "lock_freeze" -> HailApi.ACTION_LOCK_FREEZE
                else -> throw IllegalArgumentException("Unknown host:\n${uri.host}")
            }
        )
    }

    private fun setErrorDialog(t: Throwable) = setContent { AppTheme { ErrorDialog(t) } }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun RedirectBottomSheet(pkg: String) = ModalBottomSheet(
        onDismissRequest = ::finish, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column {
            Text(
                text = HPackages.getApplicationInfoOrNull(pkg)?.loadLabel(packageManager)?.toString() ?: pkg,
                modifier = Modifier.padding(
                    horizontal = dimensionResource(R.dimen.padding_medium),
                    vertical = dimensionResource(R.dimen.padding_small)
                ),
                style = MaterialTheme.typography.headlineSmall
            )
            ClickableItem(
                icon = Icons.AutoMirrored.Outlined.Launch, title = R.string.action_launch
            ) { launchApp(pkg) }
            ClickableItem(
                icon = Icons.Rounded.AcUnit, title = R.string.action_freeze
            ) {
                lifecycleScope.launch {
                    try {
                        if (!HailData.isChecked(pkg)) HailData.addCheckedApp(pkg)
                        setAppFrozen(pkg, true); finish()
                    } catch (c: kotlinx.coroutines.CancellationException) { throw c }
                    catch (t: Throwable) { setErrorDialog(t) }
                }
            }
            ClickableItem(
                icon = Icons.Rounded.BrightnessLow, title = R.string.action_unfreeze
            ) { lifecycleScope.launch {
                try { setAppFrozen(pkg, false); finish() }
                catch (c: kotlinx.coroutines.CancellationException) { throw c }
                catch (t: Throwable) { setErrorDialog(t) }
            } }
        }
    }

    @Composable
    private fun ClickableItem(icon: ImageVector, @StringRes title: Int, onClick: () -> Unit) = Row(
        modifier = Modifier.fillMaxWidth().springClickable(onClick = {
            runCatching {
                onClick()
                // The launch action owns asynchronous completion; other actions close
                // their panel after a user-selected operation.
            }.onFailure(::setErrorDialog)
        }), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(dimensionResource(R.dimen.padding_medium))
        )
        Text(text = stringResource(title), style = MaterialTheme.typography.bodyLarge)
    }

    @Composable
    private fun ErrorDialog(t: Throwable) = AlertDialog(
        text = { Text(text = t.message ?: t.stackTraceToString()) },
        onDismissRequest = ::finish,
        confirmButton = {
            SpringTextButton(onClick = ::finish) {
                Text(text = stringResource(android.R.string.ok))
            }
        })

    private val requirePackage: String
        get() = intent.run {
            if (action == Intent.ACTION_VIEW) data?.getQueryParameter(HailData.KEY_PACKAGE)
            else getStringExtra(
                if (action != Intent.ACTION_SHOW_APP_INFO) HailData.KEY_PACKAGE
                else if (HTarget.N) Intent.EXTRA_PACKAGE_NAME
                else "android.intent.extra.PACKAGE_NAME"
            )
        }?.also {
            HPackages.getApplicationInfoOrNull(it) ?: throw NameNotFoundException(getString(R.string.app_not_installed))
        } ?: throw IllegalArgumentException("Package must not be null")

    private val requireTagId: Int
        get() = intent.run {
            if (action == Intent.ACTION_VIEW) data?.getQueryParameter(HailData.KEY_TAG)
            else getStringExtra(HailData.KEY_TAG)
        }?.let {
            HailData.tags.find { tag -> tag.first == it }?.second
                ?: throw IllegalStateException("Tag unavailable:\n$it")
        } ?: throw IllegalArgumentException("Tag must not be null")

    private fun launchApp(pkg: String, tagId: Int? = null) {
        lifecycleScope.launch {
            try {
                // Fail closed: repository initialization and authoritative lock state
                // must be available at the moment the destination is authorized.
                val lock = app.appLockRepository
                if (pkg == packageName) { finish(); return@launch }
                val launcher = withContext(Dispatchers.IO) {
                    if (tagId != null) AppManager.setListFrozen(false,
                        *HailData.checkedList.filter { tagId in it.tagIdList }.toTypedArray())
                    if (AppManager.isAppFrozen(pkg)) {
                        check(AppManager.setAppFrozen(pkg, false)) { getString(R.string.permission_denied) }
                    }
                    if (HailData.workingMode == HailData.MODE_ISLAND_HIDE) HIsland.ensureLaunchIntentExists(pkg)
                    packageManager.getLaunchIntentForPackage(pkg)
                } ?: throw ActivityNotFoundException(getString(R.string.activity_not_found))
                if (isFinishing || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { finish(); return@launch }
                app.reconcileAutoFreezeFromHome()
                if (isFinishing || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { finish(); return@launch }
                val protected = lock.isProtectEnabled() && lock.isAppLocked(pkg)
                if (protected && lock.getPassword() == null && lock.getPattern() == null) {
                    throw SecurityException(getString(R.string.permission_denied))
                }
                // Do not publish a shortcut or launch target before the secure path is chosen.
                startActivity(if (protected) SecureLaunchActivity.intent(this@ApiActivity, pkg) else launcher)
                if (!protected) HShortcuts.addDynamicShortcut(pkg)
                finish()
            } catch (c: kotlinx.coroutines.CancellationException) { throw c }
            catch (t: Throwable) { if (!isFinishing) setErrorDialog(t) }
        }
    }

    private suspend fun setAppFrozen(pkg: String, frozen: Boolean) {
        if (frozen && !HailData.isChecked(pkg)) throw SecurityException("Package not checked")
        val name = withContext(Dispatchers.IO) {
            check(AppManager.isAppFrozen(pkg) == frozen ||
                (AppManager.setAppFrozen(pkg, frozen) && AppManager.isAppFrozen(pkg) == frozen)) {
                getString(R.string.permission_denied)
            }
            HPackages.getApplicationInfoOrNull(pkg)?.loadLabel(packageManager) ?: pkg
        }
        HUI.showToast(if (frozen) R.string.msg_freeze else R.string.msg_unfreeze, name)
        app.reconcileAutoFreezeFromHome()
    }

    private suspend fun setListFrozen(
        frozen: Boolean, list: List<AppInfo> = HailData.checkedList, skipWhitelisted: Boolean = false
    ) {
        val snapshot = list.map { it.packageName to it.whitelisted }
        val result = withContext(Dispatchers.IO) {
            var succeeded = 0
            var failed = 0
            snapshot.forEach { (pkg, whitelist) ->
                if (pkg != packageName && !(skipWhitelisted && whitelist) && AppManager.isAppFrozen(pkg) != frozen) {
                    if (AppManager.setAppFrozen(pkg, frozen) && AppManager.isAppFrozen(pkg) == frozen) succeeded++ else failed++
                }
            }
            succeeded to failed
        }
        if (result.second > 0) HUI.showToast("${result.first} completed, ${result.second} failed", true)
        else HUI.showToast(if (frozen) R.string.msg_freeze else R.string.msg_unfreeze, result.first.toString())
        app.reconcileAutoFreezeFromHome()
    }

    private suspend fun lockScreen(freezeAll: Boolean) {
        if (freezeAll) setListFrozen(true)
        if (!withContext(Dispatchers.IO) { AppManager.lockScreen }) throw IllegalStateException(getString(R.string.permission_denied))
    }

}
/** This component is reachable only by our app and publisher-owned shortcuts. */
class TrustedApiActivity : ApiActivity() { override val trustedInternal = true }
