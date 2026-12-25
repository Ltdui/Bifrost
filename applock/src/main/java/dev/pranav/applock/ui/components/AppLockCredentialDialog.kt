package dev.pranav.applock.ui.components

import dev.pranav.appintro.motion.SpringIconButton
import dev.pranav.appintro.motion.SpringTextButton

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import dev.pranav.applock.features.lockscreen.ui.lockPromptWindowColor

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mrhwsn.composelock.Dot
import com.mrhwsn.composelock.LockCallback
import com.mrhwsn.composelock.PatternLock
import dev.pranav.applock.R
import dev.pranav.applock.data.repository.AppLockRepository
import dev.pranav.applock.data.repository.PreferencesRepository
import dev.pranav.applock.features.lockscreen.ui.LockPromptBackdrop
import dev.pranav.applock.features.lockscreen.ui.MinimalPinPrompt
import dev.pranav.applock.ui.theme.AppLockTheme

/**
 * One-shot verification for one pending management action. Does not unlock any app,
 * grant an authenticated session or save the input. No biometric fallback here.
 */
@Composable
fun AppLockCredentialDialog(
    repository: AppLockRepository,
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onVerified: () -> Unit,
) {
    val owner = LocalLifecycleOwner.current
    val latestDismiss by rememberUpdatedState(onDismiss)
    val latestVerified by rememberUpdatedState(onVerified)
    val keyboard = LocalSoftwareKeyboardController.current
    val lockType = remember(repository) { repository.getLockType() }
    val patternMode = lockType == PreferencesRepository.LOCK_TYPE_PATTERN
    val passwordMode = lockType == PreferencesRepository.LOCK_TYPE_PASSWORD
    val enteredState = remember { mutableStateOf("") }
    var entered by enteredState
    var consumed by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun dismiss() {
        if (consumed) return
        consumed = true
        entered = ""
        latestDismiss()
    }

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) dismiss()
        }
        owner.lifecycle.addObserver(observer)
        if (!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) dismiss()
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    fun verify(value: String, clearOnFailure: Boolean = true): Boolean {
        if (value.isEmpty() || consumed || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return false
        if (repository.getLockType() != lockType) {
            dismiss()
            return false
        }
        val valid = if (patternMode) repository.validatePattern(value) else repository.validatePassword(value)
        if (valid || clearOnFailure) entered = ""
        failed = !valid
        if (valid) {
            consumed = true
            keyboard?.hide()
            latestVerified()
        }
        return valid
    }

    if (!patternMode && !passwordMode) {
        FullScreenManagementPin(
            title = title,
            message = message,
            digits = enteredState,
            onDismiss = ::dismiss,
            // Auto-unlock can probe a partially entered longer PIN; don't erase it on a failed probe.
            onAttempt = { verify(it, clearOnFailure = false) },
        )
        return
    }

    AlertDialog(
        onDismissRequest = ::dismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(message)
                if (patternMode) {
                    Text(stringResource(R.string.app_lock_confirm_pattern), style = MaterialTheme.typography.bodyMedium)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PatternLock(
                            modifier = Modifier.widthIn(max = 208.dp).fillMaxWidth().aspectRatio(1f),
                            dimension = 3,
                            sensitivity = 50f,
                            dotsColor = MaterialTheme.colorScheme.primary,
                            dotsSize = 16f,
                            linesColor = MaterialTheme.colorScheme.primary,
                            linesStroke = 7f,
                            animationDuration = 120,
                            callback = object : LockCallback {
                                override fun onStart(dot: Dot) { failed = false }
                                override fun onDotConnected(dot: Dot) = Unit
                                override fun onResult(result: List<Dot>) {
                                    verify(result.joinToString("") { it.id.toString() })
                                }
                            }
                        )
                    }
                    if (failed) Text(stringResource(R.string.app_lock_confirm_incorrect),
                        color = MaterialTheme.colorScheme.error)
                } else {
                    OutlinedTextField(
                        value = entered,
                        onValueChange = { raw ->
                            entered = (if (passwordMode) raw else raw.filter { it in '0'..'9' }).take(256)
                            failed = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(stringResource(if (passwordMode) R.string.app_lock_confirm_password else R.string.app_lock_confirm_pin))
                        },
                        singleLine = true,
                        isError = failed,
                        supportingText = if (failed) ({
                            Text(stringResource(R.string.app_lock_confirm_incorrect))
                        }) else null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (passwordMode) KeyboardType.Password else KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { verify(entered) }),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            }
        },
        confirmButton = {
            if (!patternMode) {
                SpringTextButton(onClick = { verify(entered) }, enabled = entered.isNotEmpty() && !consumed) {
                    Text(stringResource(R.string.app_lock_confirm_apply))
                }
            }
        },
        dismissButton = { SpringTextButton(onClick = ::dismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** Same opaque canvas, serif heading, indicators and round keypad as a protected-app PIN,
 * with one operation's confirmation copy and no fingerprint affordance. */
@Composable
private fun FullScreenManagementPin(
    title: String,
    message: String,
    digits: MutableState<String>,
    onDismiss: () -> Unit,
    onAttempt: (String) -> Boolean,
) {
    val dark = isSystemInDarkTheme()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            securePolicy = SecureFlagPolicy.SecureOn,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val host = LocalContext.current
        val windowFill = remember(host, LocalConfiguration.current) { lockPromptWindowColor(host) }
        SideEffect {
            if (window != null) {
                window.setBackgroundDrawable(ColorDrawable(windowFill))
                window.statusBarColor = Color.TRANSPARENT
                window.navigationBarColor = Color.TRANSPARENT
                window.setDimAmount(0f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                    window.isStatusBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        AppLockTheme(darkTheme = dark) {
            LockPromptBackdrop {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Box(Modifier.fillMaxWidth().height(48.dp)) {
                        SpringIconButton(
                            onClick = onDismiss,
                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(android.R.string.cancel),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    MinimalPinPrompt(
                        modifier = Modifier.weight(1f),
                        showBiometricButton = false,
                        onBiometricAuth = {},
                        onPinAttempt = onAttempt,
                        lockedAppName = null,
                        lockedAppPackageName = null,
                        promptPinState = digits,
                        managementTitle = title,
                        managementMessage = message,
                    )
                }
            }
        }
    }
}
