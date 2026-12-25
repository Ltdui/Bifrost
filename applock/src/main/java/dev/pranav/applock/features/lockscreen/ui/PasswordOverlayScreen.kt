package dev.pranav.applock.features.lockscreen.ui

import dev.pranav.appintro.motion.SpringFilledTonalButton
import dev.pranav.appintro.motion.SpringFilledTonalIconButton
import dev.pranav.appintro.motion.SpringIconButton

import dev.pranav.applock.ui.theme.LocalBifrostWallpaperColors
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import android.graphics.drawable.ColorDrawable

import dev.pranav.applock.features.lockscreen.ui.AlphanumericPasswordOverlayScreen
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import dev.pranav.appintro.motion.SpringPressTokens
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import dev.pranav.applock.R
import dev.pranav.applock.core.ui.shapes
import dev.pranav.applock.core.utils.appLockRepository
import dev.pranav.applock.core.utils.vibrate
import dev.pranav.applock.data.repository.AppLockRepository
import dev.pranav.applock.data.repository.PreferencesRepository
import dev.pranav.applock.services.AppLockManager
import dev.pranav.applock.services.FullscreenLockRequest
import dev.pranav.applock.ui.icons.Backspace
import dev.pranav.applock.ui.icons.Fingerprint
import dev.pranav.applock.ui.theme.AppLockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executor

open class PasswordOverlayActivity: FragmentActivity() {
    protected open val authenticateBeforeLaunch = false

    private lateinit var executor: Executor
    private lateinit var biometricPrompt: BiometricPrompt
    private lateinit var promptInfo: BiometricPrompt.PromptInfo
    private lateinit var appLockRepository: AppLockRepository
    internal var lockedPackageNameFromIntent: String? = null
    internal var triggeringPackageNameFromIntent: String? = null

    private val pinPromptSession by lazy { ViewModelProvider(this)[PinPromptSession::class.java] }
    private var screenOffReceiverRegistered = false
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) pinPromptSession.clear()
        }
    }
    private var ownsLockScreenState = false
    private val authCompleted = java.util.concurrent.atomic.AtomicBoolean(false)
    private var isBiometricPromptShowingLocal = false
    private var appName by mutableStateOf("")

    private val TAG = "PasswordOverlayActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val requestId = if (authenticateBeforeLaunch) null
            else intent.getStringExtra(FullscreenLockRequest.EXTRA_REQUEST_ID)
        val targetPackage = intent.getStringExtra("locked_package")
        if (requestId != null && (targetPackage == null ||
                !pinPromptSession.requestClaim.claim(requestId, targetPackage, FullscreenLockRequest::consume))
        ) {
            // Android delivered this intent after the service cancelled it or showed its fallback.
            finish()
            return
        }

        lockedPackageNameFromIntent = targetPackage
        triggeringPackageNameFromIntent = if (authenticateBeforeLaunch) null
            else intent.getStringExtra("triggering_package")
        appLockRepository = runCatching { applicationContext.appLockRepository() }.getOrElse {
            if (authenticateBeforeLaunch) finish() else leaveLockedApp()
            return
        }
        if (authenticateBeforeLaunch) {
            val pkg = lockedPackageNameFromIntent
            if (pkg == null || pkg == packageName ||
                !appLockRepository.isProtectEnabled() ||
                pkg !in appLockRepository.getLockedApps() ||
                packageManager.getLaunchIntentForPackage(pkg) == null
            ) {
                Toast.makeText(this, R.string.secure_launch_unavailable, Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        }
        if (lockedPackageNameFromIntent == null) {
            Log.e(TAG, "No locked_package name provided in intent. Finishing.")
            finishAffinity()
            return
        }

        ownsLockScreenState = true
        ContextCompat.registerReceiver(
            this, screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        screenOffReceiverRegistered = true
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(transparent, transparent))

        onBackPressedDispatcher.addCallback(
            this,
            object: androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Only the pre-launch gate can safely go Back: it hasn't opened the app.
                    if (authenticateBeforeLaunch) finish()
                    else Log.d(TAG, "Back pressed ignored on AppLock overlay")
                }
            })

        setupWindow()
        WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.statusBars())
        loadAppNameAndSetupUI()
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (!isFinishing) setupBiometricPromptInternal()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Log.d(TAG, "Configuration changed - orientation: ${newConfig.orientation}")
    }

    private fun setupWindow() {
        window.setBackgroundDrawable(ColorDrawable(lockPromptWindowColor(this)))
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SECURE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            //setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setHideOverlayWindows(true)
        }


        val layoutParams = window.attributes
        if (appLockRepository.shouldUseMaxBrightness()) {
            layoutParams.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        window.attributes = layoutParams
    }

    private fun leaveLockedApp() {
        // Closing the prompt is not authentication. Go Home instead of revealing the app.
        if (authenticateBeforeLaunch) {
            finish()
            return
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(homeIntent)
            finish()
        } catch (e: android.content.ActivityNotFoundException) {
            Log.w(TAG, "Could not go Home; keeping the lock screen visible", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not go Home; keeping the lock screen visible", e)
        }
    }

    private fun loadAppNameAndSetupUI() {
        val packageName = lockedPackageNameFromIntent ?: return
        lifecycleScope.launch {
            appName = withContext(Dispatchers.IO) {
                try {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
                } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                    getString(R.string.default_app_name)
                }
            }
        }
        setupUI()
    }

    private fun setupUI() {
        val onPinAttemptCallback = { pin: String ->
            appLockRepository.validatePassword(pin) && completeAuthentication()
        }

        val onPatternAttemptCallback = { pattern: String ->
            appLockRepository.validatePattern(pattern) && completeAuthentication()
        }

        setContent {
            val darkTheme = isSystemInDarkTheme()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars = !darkTheme
            }
            AppLockTheme(darkTheme = darkTheme) {
                LockPromptBackdrop {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.primaryContainer
                    ) { innerPadding ->
                        val lockType = appLockRepository.getLockType()
                        when (lockType) {
                            PreferencesRepository.LOCK_TYPE_PATTERN -> {
                                PatternLockScreen(
                                    modifier = Modifier.padding(innerPadding),
                                    fromMainActivity = false,
                                    lockedAppName = appName,
                                    triggeringPackageName = triggeringPackageNameFromIntent,
                                    onPatternAttempt = onPatternAttemptCallback,
                                    showCloseButton = true,
                                    onClose = ::leaveLockedApp
                                )
                            }

                            PreferencesRepository.LOCK_TYPE_PASSWORD -> {
                                AlphanumericPasswordOverlayScreen(
                                    modifier = Modifier.padding(innerPadding),
                                    showBiometricButton = appLockRepository.isBiometricAuthEnabled(),
                                    fromMainActivity = false,
                                    onBiometricAuth = { triggerBiometricPrompt() },
                                    onAuthSuccess = {},
                                    lockedAppName = appName,
                                    triggeringPackageName = triggeringPackageNameFromIntent,
                                    onPasswordAttempt = onPinAttemptCallback,
                                    showCloseButton = true,
                                    onClose = ::leaveLockedApp
                                )
                            }

                            else -> {
                                PinPasswordOverlayScreen(
                                    modifier = Modifier.padding(innerPadding),
                                    showBiometricButton = appLockRepository.isBiometricAuthEnabled(),
                                    fromMainActivity = false,
                                    onBiometricAuth = { triggerBiometricPrompt() },
                                    onAuthSuccess = {},
                                    lockedAppName = appName,
                                    lockedAppPackageName = lockedPackageNameFromIntent,
                                    promptPinState = pinPromptSession.digits,
                                    triggeringPackageName = triggeringPackageNameFromIntent,
                                    onPinAttempt = onPinAttemptCallback,
                                    showCloseButton = true,
                                    onClose = ::leaveLockedApp
                                )

                                BackHandler(enabled = !authenticateBeforeLaunch) { }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun completeAuthentication(): Boolean {
        val pkg = lockedPackageNameFromIntent ?: return false
        if (!authCompleted.compareAndSet(false, true)) return false
        pinPromptSession.clear()
        if (!authenticateBeforeLaunch) {
            AppLockManager.unlockApp(pkg)
            finishAfterTransition()
            return true
        }
        if (!appLockRepository.isProtectEnabled() || pkg !in appLockRepository.getLockedApps()) {
            Toast.makeText(this, R.string.secure_launch_unavailable, Toast.LENGTH_SHORT).show()
            finish()
            return false
        }
        AppLockManager.unlockApp(pkg)
        return openAuthenticatedPackage(pkg).also { if (!it) authCompleted.set(false) }
    }

    private fun openAuthenticatedPackage(pkg: String): Boolean {
        // Resolve our own launcher intent. Never forward a caller-supplied Intent or URI.
        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent == null) {
            AppLockManager.clearAppUnlockState(pkg)
            Toast.makeText(this, R.string.secure_launch_unavailable, Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            startActivity(launchIntent)
            finish()
            true
        } catch (e: RuntimeException) {
            AppLockManager.clearAppUnlockState(pkg)
            Log.w(TAG, "Authenticated app could not be opened", e)
            Toast.makeText(this, R.string.secure_launch_unavailable, Toast.LENGTH_SHORT).show()
            false
        }
    }

    private fun setupBiometricPromptInternal() {
        executor = ContextCompat.getMainExecutor(this)
        biometricPrompt =
            BiometricPrompt(this@PasswordOverlayActivity, executor, authenticationCallbackInternal)

        val appNameForPrompt = appName.ifEmpty { getString(R.string.this_app) }
        promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.unlock_app_title, appNameForPrompt))
            .setSubtitle(getString(R.string.confirm_biometric_subtitle))
            .setNegativeButtonText(getString(R.string.use_pin_button))
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.BIOMETRIC_STRONG
            )
            .setConfirmationRequired(false)
            .build()
    }

    private val authenticationCallbackInternal =
        object: BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                isBiometricPromptShowingLocal = false
                AppLockManager.reportBiometricAuthFinished()
                Log.w(TAG, "Authentication error: $errString ($errorCode)")
            }

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                isBiometricPromptShowingLocal = false
                AppLockManager.reportBiometricAuthFinished()
                completeAuthentication()
            }
        }

    override fun onResume() {
        super.onResume()
        if (isFinishing || !::appLockRepository.isInitialized) return
        AppLockManager.isLockScreenShown.set(true) // Set to true when activity is visible
        lifecycleScope.launch {
            applyUserPreferences()
        }
    }

    private fun applyUserPreferences() {
        if (appLockRepository.shouldUseMaxBrightness()) {
            window.attributes = window.attributes.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            }
            if (window.decorView.isAttachedToWindow) {
                windowManager.updateViewLayout(window.decorView, window.attributes)
            }
        }
    }

    // Keep PIN as the default. Only the fingerprint button calls this method.
    private fun triggerBiometricPrompt() {
        if (!::biometricPrompt.isInitialized || isFinishing || isBiometricPromptShowingLocal) return
        if (appLockRepository.isBiometricAuthEnabled()) {
            AppLockManager.reportBiometricAuthStarted()
            isBiometricPromptShowingLocal = true
            try {
                biometricPrompt.authenticate(promptInfo)
            } catch (e: Exception) {
                Log.e(TAG, "Error calling biometricPrompt.authenticate: ${e.message}", e)
                isBiometricPromptShowingLocal = false
                AppLockManager.reportBiometricAuthFinished()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (ownsLockScreenState && !isChangingConfigurations && !isBiometricPromptShowingLocal) {
            Log.d(TAG, "Overlay paused; lock screen hidden but app remains locked")
            AppLockManager.isLockScreenShown.set(false)
        }
    }

    override fun onResumeFragments() {
        super.onResumeFragments()
        if (isFinishing || !ownsLockScreenState) return
        AppLockManager.isLockScreenShown.set(true)
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations || !ownsLockScreenState) {
            return
        }
        pinPromptSession.clear()
        Log.d(TAG, "Overlay stopped; finishing lock overlay")
        AppLockManager.isLockScreenShown.set(false)
        if (!isFinishing && !isDestroyed) {
            finish()
        }
    }

    override fun onDestroy() {
        if (screenOffReceiverRegistered) unregisterReceiver(screenOffReceiver)
        super.onDestroy()
        if (ownsLockScreenState && !isChangingConfigurations) {
            AppLockManager.isLockScreenShown.set(false)
            AppLockManager.reportBiometricAuthFinished()
        }
        Log.d(TAG, "PasswordOverlayActivity onDestroy for $lockedPackageNameFromIntent")
    }
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalAnimationApi::class)
@Composable
fun PinPasswordOverlayScreen(
    modifier: Modifier = Modifier,
    showBiometricButton: Boolean = false,
    fromMainActivity: Boolean = false,
    showCloseButton: Boolean = false,
    onClose: () -> Unit = {},
    onBiometricAuth: () -> Unit = {},
    onAuthSuccess: () -> Unit,
    lockedAppName: String? = null,
    triggeringPackageName: String? = null,
    onPinAttempt: ((pin: String) -> Boolean)? = null,
    lockedAppPackageName: String? = null,
    promptPinState: MutableState<String>? = null,
) {
    if (LocalLockPromptBackdrop.current && !fromMainActivity) {
        MinimalPinPrompt(
            modifier = modifier,
            showBiometricButton = showBiometricButton,
            onBiometricAuth = onBiometricAuth,
            onPinAttempt = onPinAttempt,
            lockedAppName = lockedAppName,
            lockedAppPackageName = lockedAppPackageName,
            promptPinState = promptPinState,
        )
        return
    }

    val appLockRepository = LocalContext.current.appLockRepository()
    val windowInfo = LocalWindowInfo.current

    val screenWidth = windowInfo.containerSize.width
    val screenHeight = windowInfo.containerSize.height
    val isLandscape = screenWidth > screenHeight

    val configuration = LocalConfiguration.current
    val screenHeightDp = configuration.screenHeightDp.dp

    Surface(
        modifier = modifier.fillMaxSize(),
        color = if (LocalLockPromptBackdrop.current) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (showCloseButton) {
                SpringIconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(start = 8.dp, top = 8.dp)
                        .align(Alignment.TopStart)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            val passwordState = remember { mutableStateOf("") }
            var showError by remember { mutableStateOf(false) }
            val minLength = 4

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (!fromMainActivity && !lockedAppName.isNullOrEmpty())
                                "Continue to $lockedAppName"
                            else
                                stringResource(R.string.enter_password_to_continue),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )

//                        if (!fromMainActivity && !triggeringPackageName.isNullOrEmpty()) {
//                            Spacer(modifier = Modifier.height(8.dp))
//                            Text(
//                                text = triggeringPackageName,
//                                style = MaterialTheme.typography.labelSmall,
//                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
//                                textAlign = TextAlign.Center
//                            )
//                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        PasswordIndicators(
                            passwordLength = passwordState.value.length,
                        )

                        if (showError) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.incorrect_pin_try_again),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        KeypadSection(
                            passwordState = passwordState,
                            minLength = minLength,
                            showBiometricButton = showBiometricButton,
                            fromMainActivity = fromMainActivity,
                            onBiometricAuth = onBiometricAuth,
                            onAuthSuccess = onAuthSuccess,
                            onPinAttempt = onPinAttempt,
                            onPasswordChange = {
                                showError = false

                                if (appLockRepository.shouldAutoSubmitPin(passwordState.value.length)) {
                                    if (fromMainActivity) {
                                        if (appLockRepository.validatePassword(passwordState.value)) onAuthSuccess()
                                        else { passwordState.value = ""; showError = true }
                                    } else if (onPinAttempt?.invoke(passwordState.value) != true) { passwordState.value = ""; showError = true }
                                }
                            },
                            onPinIncorrect = { showError = true }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = if (fromMainActivity) 24.dp else 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Dynamic spacer for small screens
                    val topSpacerHeight = if (screenHeightDp < 600.dp) 12.dp else 48.dp
                    Spacer(modifier = Modifier.height(topSpacerHeight))

                    if (LocalLockPromptBackdrop.current) {
                        Text(
                            text = if (lockedAppName.isNullOrBlank()) "AppLock" else "AppLock · $lockedAppName",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = if (LocalLockPromptBackdrop.current) stringResource(R.string.enter_password_to_continue)
                        else if (!fromMainActivity && !lockedAppName.isNullOrEmpty())
                            "Continue to $lockedAppName"
                        else
                            stringResource(R.string.enter_password_to_continue),
                        style = if (!fromMainActivity && !lockedAppName.isNullOrEmpty())
                            MaterialTheme.typography.titleLargeEmphasized
                        else
                            MaterialTheme.typography.headlineMediumEmphasized,
                        textAlign = TextAlign.Center
                    )

//                    if (!fromMainActivity && !triggeringPackageName.isNullOrEmpty()) {
//                        Text(
//                            text = triggeringPackageName,
//                            style = MaterialTheme.typography.labelSmall,
//                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
//                            textAlign = TextAlign.Center
//                        )
//                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    PasswordIndicators(
                        passwordLength = passwordState.value.length,
                    )

                    if (showError) {
                        Text(
                            text = stringResource(R.string.incorrect_pin_try_again),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    KeypadSection(
                        passwordState = passwordState,
                        minLength = minLength,
                        showBiometricButton = showBiometricButton,
                        fromMainActivity = fromMainActivity,
                        onBiometricAuth = onBiometricAuth,
                        onAuthSuccess = onAuthSuccess,
                        onPinAttempt = onPinAttempt,
                        onPasswordChange = {
                            showError = false

                            if (appLockRepository.isAutoUnlockEnabled()) {
                                onPinAttempt?.invoke(passwordState.value)
                            }
                        },
                        onPinIncorrect = { showError = true }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalAnimationApi::class)
@Composable
fun PasswordIndicators(
    passwordLength: Int,
    sizeOverride: Dp? = null,
    rowHeightOverride: Dp? = null,
    colorOverride: Color? = null,
) {
    val windowInfo = LocalWindowInfo.current
    val configuration = LocalConfiguration.current

    val screenWidth = windowInfo.containerSize.width
    val screenHeight = windowInfo.containerSize.height
    val screenWidthDp = configuration.screenWidthDp.dp
    val screenHeightDp = configuration.screenHeightDp.dp

    val isLandscape = screenWidth > screenHeight

    val indicatorSize = sizeOverride ?: remember(screenWidthDp, isLandscape) {
        when {
            screenWidthDp >= 900.dp -> 32.dp
            screenWidthDp >= 600.dp -> 28.dp
            isLandscape -> 26.dp
            else -> 22.dp
        }
    }

    val indicatorSpacing = remember(screenWidthDp) {
        when {
            screenWidthDp >= 900.dp -> 16.dp
            screenWidthDp >= 600.dp -> 14.dp
            isLandscape -> 12.dp
            else -> 8.dp
        }
    }

    val maxWidth = if (isLandscape) {
        minOf(screenWidthDp * 0.5f, 500.dp)
    } else {
        screenWidthDp * 0.85f
    }

    val lazyListState = rememberLazyListState()

    LaunchedEffect(passwordLength) {
        if (passwordLength > 0) {
            lazyListState.animateScrollToItem(
                index = passwordLength - 1,
                scrollOffset = 0
            )
        }
    }

    Box(
        modifier = Modifier
            .width(maxWidth)
            .height(rowHeightOverride ?: (indicatorSize + 32.dp)),
        contentAlignment = Alignment.Center
    ) {
        LazyRow(
            state = lazyListState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(
                indicatorSpacing,
                Alignment.CenterHorizontally
            ),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(passwordLength) { index ->
                key("digit_$index") {
                    val isNewest = index == passwordLength - 1
                    AnimatedPinIndicator(index, isNewest, indicatorSize,
                        colorOverride ?: MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}


/** Original PIN indicator motion, shared by the classic and reference-styled prompt.
 * The input is only an index, not the PIN digit. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedPinIndicator(index: Int, isNewest: Boolean, indicatorSize: Dp, color: Color,
                                  onFinalFeedback: (() -> Unit)? = null) {
    var animationTarget by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        animationTarget = 1f
    }

    val animationProgress by animateFloatAsState(
        targetValue = animationTarget,
        animationSpec = tween(
            durationMillis = pinIndicatorDuration(onFinalFeedback != null),
            easing = FastOutSlowInEasing
        ),
        label = "indicatorProgress"
    )

    // The last auto-submit digit gets a short real shape animation, not an
    // arbitrary timer. Await the next display frame after it finishes, then
    // run the original validation callback. Compose cancels this on disposal.
    val latestFeedback by rememberUpdatedState(onFinalFeedback)
    LaunchedEffect(onFinalFeedback != null, isNewest, animationProgress >= 1f) {
        if (onFinalFeedback != null && isNewest && animationProgress >= 1f) {
            withFrameNanos { }
            latestFeedback?.invoke()
        }
    }

    val scale = if (isNewest && animationProgress < 1f) {
        when {
            animationProgress < 0.6f -> 1.1f + (1f - animationProgress) * 0.4f
            animationProgress < 0.9f -> 1.1f + (1f - animationProgress) * 0.2f
            else -> 1f
        }
    } else {
        1f
    }

    val shape = when {
        isNewest && animationProgress < 1f -> shapes[index % shapes.size].toShape()
        else -> CircleShape
    }

    val collapseProgress = if (isNewest && animationProgress > 0.6f) {
        ((animationProgress - 0.6f) / 0.4f).coerceIn(0f, 1f)
    } else {
        0f
    }

    val originalShapeScale = 1f - collapseProgress

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(indicatorSize)
    ) {
        if (collapseProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color = color, shape = CircleShape)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = originalShapeScale
                    scaleY = originalShapeScale
                }
                .background(color = color, shape = shape)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalAnimationApi::class)
@Composable
fun KeypadSection(
    passwordState: MutableState<String>,
    minLength: Int,
    showBiometricButton: Boolean,
    fromMainActivity: Boolean = false,
    onBiometricAuth: () -> Unit,
    onAuthSuccess: () -> Unit,
    onPinAttempt: ((pin: String) -> Boolean)? = null,
    onPasswordChange: () -> Unit,
    onPinIncorrect: () -> Unit,
    buttonSizeOverride: Dp? = null,
    buttonSpacingOverride: Dp? = null,
    buttonHeightOverride: Dp? = null,
    pillLayout: Boolean = false,
    canAcceptInput: () -> Boolean = { true },
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val windowInfo = LocalWindowInfo.current

    val screenWidth = windowInfo.containerSize.width
    val screenHeight = windowInfo.containerSize.height
    val screenWidthDp = configuration.screenWidthDp.dp
    val screenHeightDp = configuration.screenHeightDp.dp

    val isLandscape = screenWidth > screenHeight

    val horizontalPadding = remember(screenWidthDp, isLandscape) {
        if (isLandscape) {
            0.dp
        } else {
            screenWidthDp * 0.12f
        }
    }

    val buttonSpacing = buttonSpacingOverride ?: remember(screenWidthDp, screenHeightDp, isLandscape) {
        if (isLandscape) {
            screenHeightDp * 0.015f
        } else {
            screenWidthDp * 0.02f
        }
    }

    // Calculate available height for keypad (heuristic)
    // 4 rows of buttons + 3 spacings + biometric button (optional)
    // Estimate top content takes ~200dp
    val estimatedTopContentHeight = 220.dp
    val availableHeight = screenHeightDp - estimatedTopContentHeight

    val buttonSize = buttonSizeOverride ?:
        remember(
            screenWidthDp,
            screenHeightDp,
            isLandscape,
            buttonSpacing,
            horizontalPadding,
            showBiometricButton
        ) {
            if (isLandscape) {
                val availableLandscapeHeight = screenHeightDp * 0.8f
                val totalVerticalSpacing = buttonSpacing * 3
                val heightBasedSize = (availableLandscapeHeight - totalVerticalSpacing) / 4f

                val availableWidth = (screenWidthDp * 0.45f)
                val totalHorizontalSpacing = buttonSpacing * 2
                val widthBasedSize = (availableWidth - totalHorizontalSpacing) / 3f

                minOf(heightBasedSize, widthBasedSize)
            } else {
                val availableWidth = screenWidthDp - (horizontalPadding * 2)
                val totalHorizontalSpacing = buttonSpacing * 2
                val widthBasedSize = (availableWidth - totalHorizontalSpacing) / 3.5f

                // Height constraint for portrait
                val totalVerticalSpacing = buttonSpacing * 3
                // If biometric button is shown, it takes extra space, but it's floating or above?
                // In the current layout, it's inside the column at the top.
                val biometricAllowance = if (showBiometricButton) 60.dp else 0.dp
                val heightBasedSize =
                    (availableHeight - totalVerticalSpacing - biometricAllowance) / 4f

                minOf(widthBasedSize, heightBasedSize)
            }
        }

    val onDigitKeyClick = remember(passwordState, minLength, onPasswordChange) {
        { key: String ->
            addDigitToPassword(
                passwordState,
                key,
                onPasswordChange
            )
        }
    }

    val disableHaptics = context.appLockRepository().shouldDisableHaptics()

    val onSpecialKeyClick = remember(
        passwordState,
        minLength,
        fromMainActivity,
        onAuthSuccess,
        onPinAttempt,
        context,
        onPasswordChange,
        onPinIncorrect
    ) {
        { key: String ->
            handleKeypadSpecialButtonLogic(
                key = key,
                passwordState = passwordState,
                minLength = minLength,
                fromMainActivity = fromMainActivity,
                onAuthSuccess = onAuthSuccess,
                onPinAttempt = onPinAttempt,
                context = context,
                onPasswordChange = onPasswordChange,
                onPinIncorrect = onPinIncorrect
            )
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(buttonSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = if (buttonSizeOverride != null) {
            Modifier
        } else if (isLandscape) {
            Modifier
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        } else {
            Modifier
                .padding(horizontal = horizontalPadding)
                .navigationBarsPadding()
                // Add a small bottom padding to ensure it doesn't touch the edge
                .padding(bottom = 8.dp)
        }
    ) {
        if (showBiometricButton) {
            SpringFilledTonalIconButton(
                onClick = onBiometricAuth,
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(40),
            ) {
                Icon(
                    imageVector = Fingerprint,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    contentDescription = stringResource(R.string.biometric_authentication_cd),
                    tint = MaterialTheme.colorScheme.surfaceTint
                )
            }
        }
        KeypadRow(
            disableHaptics = disableHaptics,
            keys = listOf("1", "2", "3"),
            onKeyClick = onDigitKeyClick,
            buttonSize = buttonSize,
            buttonSpacing = buttonSpacing,
            buttonHeight = buttonHeightOverride ?: buttonSize,
            pillLayout = pillLayout,
            canAcceptInput = canAcceptInput
        )
        KeypadRow(
            disableHaptics = disableHaptics,
            keys = listOf("4", "5", "6"),
            onKeyClick = onDigitKeyClick,
            buttonSize = buttonSize,
            buttonSpacing = buttonSpacing,
            buttonHeight = buttonHeightOverride ?: buttonSize,
            pillLayout = pillLayout,
            canAcceptInput = canAcceptInput
        )
        KeypadRow(
            disableHaptics = disableHaptics,
            keys = listOf("7", "8", "9"),
            onKeyClick = onDigitKeyClick,
            buttonSize = buttonSize,
            buttonSpacing = buttonSpacing,
            buttonHeight = buttonHeightOverride ?: buttonSize,
            pillLayout = pillLayout,
            canAcceptInput = canAcceptInput
        )
        KeypadRow(
            disableHaptics = disableHaptics,
            keys = listOf("backspace", "0", "proceed"),
            icons = listOf(Backspace, null, Icons.AutoMirrored.Rounded.KeyboardArrowRight),
            onKeyClick = onSpecialKeyClick,
            buttonSize = buttonSize,
            buttonSpacing = buttonSpacing,
            buttonHeight = buttonHeightOverride ?: buttonSize,
            pillLayout = pillLayout,
            canAcceptInput = canAcceptInput
        )
    }
}

private fun addDigitToPassword(
    passwordState: MutableState<String>,
    digit: String,
    onPasswordChange: () -> Unit
) {
    passwordState.value += digit
    onPasswordChange()
}

private fun handleKeypadSpecialButtonLogic(
    key: String,
    passwordState: MutableState<String>,
    minLength: Int,
    fromMainActivity: Boolean,
    onAuthSuccess: () -> Unit,
    onPinAttempt: ((pin: String) -> Boolean)?,
    context: Context,
    onPasswordChange: () -> Unit,
    onPinIncorrect: () -> Unit
) {
    val appLockRepository = context.appLockRepository()

    when (key) {
        "0" -> addDigitToPassword(passwordState, key, onPasswordChange)
        "backspace" -> {
            if (passwordState.value.isNotEmpty()) {
                passwordState.value = passwordState.value.dropLast(1)
                onPasswordChange()
            }
        }

        "proceed" -> {
            val result = submitPin(passwordState.value, minLength) { pin ->
                if (fromMainActivity) appLockRepository.validatePassword(pin)
                else onPinAttempt?.invoke(pin) ?: false
            }
            when (result) {
                PinAttemptResult.INCOMPLETE -> Unit
                PinAttemptResult.ACCEPTED -> if (fromMainActivity) onAuthSuccess() else Unit
                PinAttemptResult.REJECTED -> {
                    passwordState.value = ""
                    if (!appLockRepository.shouldDisableHaptics()) vibrate(context, 100)
                    onPinIncorrect()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KeypadRow(
    disableHaptics: Boolean = false,
    keys: List<String>,
    icons: List<ImageVector?> = emptyList(),
    onKeyClick: (String) -> Unit,
    buttonSize: Dp,
    buttonSpacing: Dp,
    buttonHeight: Dp = buttonSize,
    pillLayout: Boolean = false,
    canAcceptInput: () -> Boolean = { true },
) {
    val context = LocalContext.current
    val palette = MaterialTheme.colorScheme
    val wallpaper = LocalBifrostWallpaperColors.current
    val digitFill = remember(palette, wallpaper) {
        val base = palette.surfaceBright
        if (!wallpaper) base else {
            val tinted = lerp(base, palette.primaryContainer, 0.45f)
            if (ColorUtils.calculateContrast(palette.onSurface.toArgb(), tinted.toArgb()) >= 4.5)
                tinted else base
        }
    }

    Row(
        modifier = Modifier,
        horizontalArrangement = Arrangement.spacedBy(buttonSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        keys.forEachIndexed { index, key ->
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val icon = icons.getOrNull(index)

            val targetColor = when {
                isPressed -> palette.primaryContainer
                icon != null -> palette.secondaryContainer
                else -> digitFill
            }
            val contentColor = when {
                isPressed -> palette.onPrimaryContainer
                icon != null -> palette.onSecondaryContainer
                else -> palette.onSurface
            }

            val animatedContainerColor by animateColorAsState(
                targetValue = targetColor,
                animationSpec = tween(durationMillis = 150),
                label = "ButtonContainerColorAnimation"
            )

            // Retain the original 20% press enlargement without relaying out text per frame.
            val digitScale = animateFloatAsState(
                targetValue = if (isPressed) 1.2f else 1f,
                animationSpec = spring(dampingRatio = SpringPressTokens.Damping, stiffness = SpringPressTokens.Stiffness),
                label = "PIN digit press scale",
            )

            val pinFont = if (pillLayout) {
                val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                minOf(if (buttonHeight < 60.dp) 26f else 32f, buttonHeight.value * .66f / scale).sp
            } else 32.sp

            SpringFilledTonalButton(
                onClick = {
                    if (canAcceptInput()) {
                        if (!disableHaptics) vibrate(context, 100)
                        onKeyClick(key)
                    }
                },
                modifier = Modifier.size(buttonSize, buttonHeight),
                interactionSource = interactionSource,
                shapes = ButtonShapes(
                    shape = if (pillLayout) RoundedCornerShape(50) else CircleShape,
                    pressedShape = RoundedCornerShape(25),
                ),
                contentPadding = if (pillLayout) PaddingValues(0.dp) else ButtonDefaults.ContentPadding,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = animatedContainerColor,
                    contentColor = contentColor,
                ),
                elevation = ButtonDefaults.filledTonalButtonElevation()
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = key,
                        modifier = Modifier.size(minOf(buttonSize, buttonHeight) * 0.45f),
                        tint = contentColor
                    )
                } else {
                    Text(
                        text = key,
                        style = if (pillLayout) MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            fontSize = pinFont, lineHeight = pinFont * 1.1f,
                            letterSpacing = 0.sp) else MaterialTheme.typography.headlineLargeEmphasized,
                        modifier = Modifier.graphicsLayer {
                            scaleX = digitScale.value
                            scaleY = digitScale.value
                        },
                    )
                }
            }
        }
    }
}
