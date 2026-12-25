package dev.pranav.applock.features.lockscreen.ui

import dev.pranav.appintro.motion.SpringFilledTonalButton

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.pranav.applock.R
import dev.pranav.applock.core.utils.appLockRepository
import dev.pranav.applock.ui.icons.Fingerprint

/** Purely a presentation change. The existing opaque backdrop, session, validation
 * callbacks, credential limits, unlock policy and biometric eligibility remain unchanged. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MinimalPinPrompt(
    modifier: Modifier,
    showBiometricButton: Boolean,
    onBiometricAuth: () -> Unit,
    onPinAttempt: ((String) -> Boolean)?,
    lockedAppName: String?,
    lockedAppPackageName: String?,
    promptPinState: MutableState<String>? = null,
    managementTitle: String? = null,
    managementMessage: String? = null,
) {
    val repository = LocalContext.current.appLockRepository()
    val password = promptPinState ?: remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    // Only a length ticket, not a second stored PIN. Composed with the lock
    // screen and deliberately not saveable. No queued verification after pause.
    var pendingAutoLength by remember { mutableStateOf<Int?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val acceptInput = { pendingAutoLength == null && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) pendingAutoLength = null
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(password.value.length, pendingAutoLength) {
        if (pendingAutoLength != null && pendingAutoLength != password.value.length) pendingAutoLength = null
    }
    val finishFinalFeedback = {
        val pending = pendingAutoLength
        if (pending != null) {
            if (mayCompletePinFeedback(pending, password.value.length,
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
                    repository.shouldAutoSubmitPin(password.value.length))) {
                // Existing validation and one-shot completion are still the sole unlock gate.
                if (onPinAttempt?.invoke(password.value) != true) {
                    password.value = ""
                    failed = true
                }
            }
            pendingAutoLength = null
        }
    }
    var cooldown by remember { mutableStateOf(repository.credentialCooldownMs()) }
    LaunchedEffect(failed, cooldown > 0) {
        do {
            cooldown = repository.credentialCooldownMs()
            if (cooldown > 0) kotlinx.coroutines.delay(1000)
        } while (cooldown > 0)
    }
    val colors = MaterialTheme.colorScheme
    // Keep one expressive shape for this protected app. Nothing is shuffled when
    // a PIN digit changes, the theme changes or the prompt is measured again.
    val badgePolygon = remember(lockedAppPackageName, managementTitle != null) {
        when (lockBadgeShapeIndex(lockedAppPackageName, managementTitle != null)) {
            0 -> MaterialShapes.Circle
            1 -> MaterialShapes.Square
            2 -> MaterialShapes.Cookie4Sided
            3 -> MaterialShapes.Cookie6Sided
            4 -> MaterialShapes.Cookie7Sided
            5 -> MaterialShapes.Cookie9Sided
            6 -> MaterialShapes.Cookie12Sided
            7 -> MaterialShapes.Clover4Leaf
            8 -> MaterialShapes.Clover8Leaf
            9 -> MaterialShapes.Sunny
            10 -> MaterialShapes.Flower
            11 -> MaterialShapes.Gem
            12 -> MaterialShapes.PixelCircle
            else -> MaterialShapes.Pentagon
        }
    }
    val badgeShape = badgePolygon.toShape()
    var entered by remember { mutableStateOf(false) }
    val entrance = animateFloatAsState(if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 95, easing = FastOutSlowInEasing), label = "Lock keypad entrance")
    LaunchedEffect(Unit) { entered = true }
    fun Modifier.entranceMotion() = graphicsLayer {
        val progress = entrance.value
        alpha = .9f + .1f * progress
        translationY = 3.dp.toPx() * (1f - progress)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val fingerprintState = fingerprintPillState(managementTitle != null, showBiometricButton)
        val showFingerprint = fingerprintState != FingerprintPillState.Hidden
        val fingerprintEnabled = fingerprintState == FingerprintPillState.Enabled
        val layout = pinPromptLayout(maxWidth.value, maxHeight.value, showFingerprint)
        val horizontal = layout.horizontal
        val compact = layout.compact
        val spacing = layout.gapDp.dp
        val keyWidth = layout.keyWidthDp.dp
        val keyHeight = layout.keyHeightDp.dp
        val badgeSize = layout.badgeDp.dp
        val identityWidth = if (horizontal) maxWidth * .47f else maxWidth

        val header: @Composable () -> Unit = {
            Column(
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().entranceMotion(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 14.dp),
            ) {
                Surface(shape = badgeShape, color = colors.primary, contentColor = colors.onPrimary,
                    modifier = Modifier.size(badgeSize)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(badgeSize * .5f))
                    }
                }
                Text(
                    text = managementTitle ?: stringResource(R.string.minimal_pin_unlock_heading),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 21.sp else 24.sp,
                        lineHeight = if (compact) 27.sp else 31.sp, letterSpacing = 0.sp),
                    color = colors.onSurface, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                )
                if (managementTitle == null) {
                    ProtectedAppIdentity(lockedAppPackageName, lockedAppName, compact,
                        Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 9.dp))
                    Text(stringResource(R.string.lock_identity_protected),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.SansSerif,
                            fontSize = 14.sp, letterSpacing = 0.sp), color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                } else if (!managementMessage.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(28.dp), color = colors.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(managementMessage, Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
                            textAlign = TextAlign.Center)
                    }
                }
                MaskedPinDots(password.value.length, failed, compact,
                    finalFeedbackPending = pendingAutoLength != null,
                    onFinalFeedback = finishFinalFeedback)
                if (cooldown > 0) Text("Try again in ${(cooldown + 999) / 1000} seconds",
                    color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        val keypad: @Composable () -> Unit = {
            Column(modifier = Modifier.entranceMotion(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 18.dp)) {
                KeypadSection(
                    passwordState = password,
                    minLength = 4,
                    showBiometricButton = false,
                    fromMainActivity = false,
                    onBiometricAuth = onBiometricAuth,
                    onAuthSuccess = {},
                    onPinAttempt = onPinAttempt,
                    onPasswordChange = {
                        failed = false
                        if (repository.shouldAutoSubmitPin(password.value.length) && pendingAutoLength == null) {
                            pendingAutoLength = password.value.length
                        }
                    },
                    onPinIncorrect = { failed = true },
                    buttonSizeOverride = keyWidth,
                    buttonSpacingOverride = spacing,
                    buttonHeightOverride = keyHeight,
                    pillLayout = true,
                    canAcceptInput = acceptInput,
                )

            }
        }

        // Footer is measured outside the scroll area: on portrait it is always
        // visible below the keypad, including when the saved preference is off.
        val footer: @Composable () -> Unit = {
            if (showFingerprint) {
                SpringFilledTonalButton(
                    onClick = {
                        if (acceptInput() && fingerprintEnabled && repository.isBiometricAuthEnabled()) onBiometricAuth()
                    },
                    enabled = fingerprintEnabled,
                    modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        disabledContainerColor = colors.surfaceContainerHigh,
                        disabledContentColor = colors.onSurfaceVariant),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
                ) {
                    Icon(Fingerprint, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(if (fingerprintEnabled) R.string.lock_use_fingerprint
                        else R.string.lock_fingerprint_disabled), style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        if (horizontal) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().widthIn(max = identityWidth)) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { header() }
                }
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { keypad() }
                    }
                    footer()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = if (compact) 10.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(layout.topDp.dp))
                            header()
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
                            keypad()
                        }
                    }
                }
                footer()
            }
        }
    }
}

@Composable
private fun MaskedPinDots(length: Int, failed: Boolean, compact: Boolean,
                          finalFeedbackPending: Boolean, onFinalFeedback: () -> Unit) {
    val c = MaterialTheme.colorScheme
    // Four placeholders as in the reference, without assuming a four-digit PIN.
    // Never show digits or save them; the existing prompt session owns the input.
    val window = pinDotWindow(if (failed) 4 else length, compact)
    val size = if (compact) 18.dp else 22.dp
    val description = if (failed) stringResource(R.string.incorrect_pin_try_again)
        else stringResource(R.string.lock_pin_digits_entered, length)
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.semantics {
            contentDescription = description
            if (failed) liveRegion = LiveRegionMode.Polite
        }) {
        Surface(shape = RoundedCornerShape(50), color = c.surfaceContainerHigh) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                repeat(window.count) { slot ->
                    val index = window.start + slot
                    if (failed || index < length) {
                        // Entering a digit creates the original morphing shape with
                        // its original 600ms scale/collapse, not a static tiny dot.
                        key(if (failed) "error_$index" else "digit_$index") {
                            AnimatedPinIndicator(index, index == (if (failed) 3 else length - 1),
                                size, if (failed) c.error else c.primary,
                                onFinalFeedback = onFinalFeedback.takeIf {
                                    finalFeedbackPending && !failed && index == length - 1
                                })
                        }
                    } else {
                        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(size * .6f).background(c.onSurfaceVariant.copy(alpha = .22f), CircleShape))
                        }
                    }
                }
                if (!failed && window.start > 0) Text("+${window.start}", style = MaterialTheme.typography.labelSmall, color = c.onSurface)
            }
        }
        if (failed) Text(stringResource(R.string.incorrect_pin_try_again),
            Modifier.padding(top = 4.dp), color = c.error, style = MaterialTheme.typography.bodySmall)
    }
}
