package dev.pranav.applock

import dev.pranav.appintro.motion.SpringTextButton

import android.os.Bundle
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pranav.applock.data.repository.PreferencesRepository
import dev.pranav.applock.features.lockscreen.ui.AlphanumericPasswordOverlayScreen
import dev.pranav.applock.features.lockscreen.ui.PatternLockScreen
import dev.pranav.applock.features.lockscreen.ui.PinPasswordOverlayScreen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.compose.rememberNavController
import dev.pranav.applock.core.navigation.AppNavHost
import dev.pranav.applock.core.utils.appLockRepository
import dev.pranav.applock.core.navigation.NavigationManager
import dev.pranav.applock.core.navigation.Screen
import dev.pranav.applock.ui.theme.AppLockTheme

class MainActivity : FragmentActivity() {

    private lateinit var navigationManager: NavigationManager
    private var settingsAuthorized by mutableStateOf(false)
    private val settingsOnly get() = intent.getBooleanExtra(EXTRA_SETTINGS, false)
    private val setupOnly get() = intent.getBooleanExtra(EXTRA_SETUP, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if ((application as? AppLockApplication)?.repositoryReady != true) {
            android.widget.Toast.makeText(this, "App Lock could not initialize", android.widget.Toast.LENGTH_LONG).show()
            finish(); return
        }
        enableEdgeToEdge()

        navigationManager = NavigationManager(this)
        if (settingsOnly) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        setContent {
            AppLockTheme {
                if (settingsOnly) {
                    AppLockSettingsEntry()
                    return@AppLockTheme
                }
                val navController = rememberNavController()
                val startDestination = navigationManager.determineStartDestination()

                AppNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    onSetupFinished = if (setupOnly) ({ finish() }) else null
                )

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    appLockRepository().autoBackend.reconcile(foregroundRetry = true)
                    handleOnResume(navController)
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun AppLockSettingsEntry() {
        val repo = appLockRepository()
        if (repo.getPattern() == null && repo.getPassword() == null) {
            androidx.compose.runtime.LaunchedEffect(Unit) { finish() }
            return
        }
        if (settingsAuthorized) {
            val navController = rememberNavController()
            AppNavHost(navController, Screen.Main.route, settingsOnly = true, closeSettings = ::finish)
        } else {
            Box(Modifier.fillMaxSize()) {
                val allow = { settingsAuthorized = true }
                when (repo.getLockType()) {
                    PreferencesRepository.LOCK_TYPE_PATTERN -> PatternLockScreen(fromMainActivity = true,
                        onPatternAttempt = { pattern -> repo.validatePattern(pattern).also { if (it) allow() } })
                    PreferencesRepository.LOCK_TYPE_PASSWORD -> AlphanumericPasswordOverlayScreen(fromMainActivity = true,
                        showBiometricButton = false, onAuthSuccess = allow)
                    else -> PinPasswordOverlayScreen(fromMainActivity = true,
                        showBiometricButton = false, onAuthSuccess = allow)
                }
                SpringTextButton(onClick = ::finish, modifier = Modifier.align(Alignment.TopStart)
                    .statusBarsPadding().padding(8.dp)) { Text(stringResource(android.R.string.cancel)) }
            }
        }
    }

    override fun onStop() {
        if (settingsOnly) settingsAuthorized = false
        super.onStop()
    }

    companion object {
        private const val EXTRA_SETTINGS = "dev.pranav.applock.OPEN_SETTINGS"
        private const val EXTRA_SETUP = "dev.pranav.applock.ONBOARD_ONLY"
        fun settingsIntent(context: Context) =
            Intent(context, MainActivity::class.java).putExtra(EXTRA_SETTINGS, true)
        fun setupIntent(context: Context) =
            Intent(context, MainActivity::class.java).putExtra(EXTRA_SETUP, true)
    }

    private fun handleOnResume(navController: androidx.navigation.NavHostController) {
        val currentRoute = navController.currentDestination?.route

        if (navigationManager.shouldSkipPasswordCheck(currentRoute)) {
            return
        }

        if (currentRoute != Screen.PasswordOverlay.route && currentRoute != Screen.SetPassword.route && currentRoute != Screen.SetPasswordPattern.route && currentRoute != Screen.SetPasswordAlphanumeric.route) {
            navController.navigate(Screen.PasswordOverlay.route)
        }
    }
}


