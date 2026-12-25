package com.aistra.hail.ui.settings

import dev.pranav.appintro.motion.SpringIconButton
import dev.pranav.appintro.motion.SpringOutlinedButton
import dev.pranav.appintro.motion.SpringSwitch
import dev.pranav.appintro.motion.SpringTextButton
import dev.pranav.appintro.motion.springToggleable

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import dev.pranav.applock.ui.theme.BifrostGlass
import dev.pranav.applock.ui.theme.BifrostPalette
import com.aistra.hail.ui.theme.LocalFrostGlass
import com.aistra.hail.ui.theme.frostGlassPanel

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.aistra.hail.firewall.FirewallPrefs
import com.aistra.hail.firewall.label
import dev.pranav.applock.MainActivity as AppLockActivity
import dev.pranav.applock.ui.components.AppLockCredentialDialog
import com.aistra.hail.backup.BackupSchema
import com.aistra.hail.backup.SettingsBackup
import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.lazy.rememberLazyListState
import com.aistra.hail.ui.main.frostTopScrollFade
import com.aistra.hail.ui.main.frostFadeDistance
import com.aistra.hail.ui.main.frostBottomContentSpace
import android.content.Intent
import android.net.VpnService
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.automirrored.outlined.Shortcut
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailApi
import com.aistra.hail.app.HailData
import com.aistra.hail.databinding.DialogInputBinding
import com.aistra.hail.ui.main.MainActivity
import com.aistra.hail.ui.main.MainFragment
import com.aistra.hail.ui.main.frostComposeSwipe
import com.aistra.hail.ui.main.FrostCollapsingColumn
import com.aistra.hail.ui.theme.AppTheme
import com.aistra.hail.utils.*
import com.aistra.hail.ui.motion.SpringDialogBuilder
import com.google.android.material.textview.MaterialTextView
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.dhizuku.api.DhizukuRequestPermissionListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.compose.preference.*
import rikka.shizuku.Shizuku

/** Shared with AppTheme/MainActivity; static Frost Blue is the default. */

class SettingsFragment : MainFragment() {
    // Presentation cache survives a recreated tab view; no package IPC while a group enters the viewport.
    private var iconPackLabels by mutableStateOf<Map<String, String>>(emptyMap())
    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private var backupBusy by mutableStateOf(false)
    private var exportAuth by mutableStateOf(false)
    private var restoreAuth by mutableStateOf(false)
    private var pendingBackup by mutableStateOf<BackupSchema.Snapshot?>(null)

    private val exportSettings = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null || backupBusy) return@registerForActivityResult
        val context = context ?: return@registerForActivityResult
        val snapshot = runCatching { SettingsBackup.snapshot(context) }.getOrElse {
            HUI.showToast(R.string.backup_failed); return@registerForActivityResult
        }
        backupBusy = true
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = SettingsBackup.encode(snapshot)
                    requireNotNull(context.contentResolver.openOutputStream(uri, "w")).use {
                        it.write(bytes); it.flush()
                    }
                }
            }
            backupBusy = false
            HUI.showToast(if (result.isSuccess) R.string.backup_saved else R.string.backup_failed)
        }
    }

    private val importSettings = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || backupBusy) return@registerForActivityResult
        val context = context ?: return@registerForActivityResult
        backupBusy = true
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    requireNotNull(context.contentResolver.openInputStream(uri)).use(SettingsBackup::decode)
                }
            }
            backupBusy = false
            result.onSuccess { pendingBackup = it }.onFailure { HUI.showToast(R.string.restore_invalid) }
        }
    }

    private fun openBackupLocation() {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", java.util.Locale.ROOT).format(java.util.Date())
        exportSettings.launch("Byfrost-$stamp.byfrostbackup")
    }

    private fun applyBackup(snapshot: BackupSchema.Snapshot, verified: Boolean) {
        if (!isResumed || backupBusy) return
        val context = context ?: return
        pendingBackup = null
        restoreAuth = false
        backupBusy = true
        // All document parsing was done on IO; write the validated snapshot on
        // main to synchronize with the existing in-memory list and UI lifecycle.
        val result = runCatching { SettingsBackup.restore(context, snapshot, verified) }
        backupBusy = false
        result.onSuccess { restored ->
            HUI.showToast(getString(R.string.restore_saved, restored.skipped) +
                if (restored.serviceWarnings) " " + getString(R.string.restore_permissions) else "", true)
            runCatching { app.setAppTheme(HailData.appTheme) }
            activity.recreate()
        }.onFailure { HUI.showToast(R.string.restore_failed, true) }
    }

    @Composable
    private fun BackupPrompts() {
        val snapshot = pendingBackup
        if (exportAuth) {
            AppLockCredentialDialog(
                repository = app.appLockRepository,
                title = stringResource(R.string.backup_export),
                message = stringResource(R.string.backup_verify),
                onDismiss = { exportAuth = false },
                onVerified = { exportAuth = false; openBackupLocation() }
            )
        } else if (snapshot != null) {
            if (restoreAuth) {
                AppLockCredentialDialog(
                    repository = app.appLockRepository,
                    title = stringResource(R.string.backup_restore),
                    message = stringResource(R.string.backup_verify),
                    onDismiss = { restoreAuth = false; pendingBackup = null },
                    onVerified = { applyBackup(snapshot, true) }
                )
            } else {
                val needSetup = BackupSchema.requiresSetup(snapshot, SettingsBackup.configured())
                AlertDialog(
                    onDismissRequest = { pendingBackup = null },
                    title = { Text(stringResource(R.string.backup_restore)) },
                    text = {
                        Text(stringResource(R.string.restore_preview, snapshot.apps.size,
                            snapshot.rules.size, snapshot.locked.size) + "\n\n" +
                            stringResource(if (needSetup) R.string.restore_setup_first else R.string.restore_confirm))
                    },
                    confirmButton = {
                        SpringTextButton(onClick = {
                            when {
                                needSetup -> {
                                    pendingBackup = null
                                    startActivity(AppLockActivity.setupIntent(requireContext()))
                                }
                                SettingsBackup.configured() -> restoreAuth = true
                                else -> applyBackup(snapshot, false)
                            }
                        }) { Text(stringResource(if (needSetup) R.string.restore_setup_button else R.string.backup_restore)) }
                    },
                    dismissButton = {
                        SpringTextButton(onClick = { pendingBackup = null }) { Text(stringResource(android.R.string.cancel)) }
                    }
                )
            }
        }
    }


    private val firewallVpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val context = context ?: return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK && FirewallPrefs.policy(context).enabled)
            FirewallPrefs.request(context)
    }

    private fun authorizeFirewallVpn() {
        val context = context ?: return
        val intent = VpnService.prepare(context)
        if (intent == null) FirewallPrefs.request(context) else firewallVpnConsent.launch(intent)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return ComposeView(requireContext()).apply {
            id = R.id.frost_settings_compose
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppTheme {
                    ProvidePreferenceLocals {
                        SettingsScreen(Modifier.frostComposeSwipe(activity, R.id.nav_settings))
                        BackupPrompts()
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingsScreen(modifier: Modifier = Modifier) {
        val autoFreezeAfterLock = rememberPreferenceState(HailData.AUTO_FREEZE_AFTER_LOCK, false)
        val scroll = rememberLazyListState()
        val isGlass = LocalFrostGlass.current
        val catalog by InstalledAppsRepository.snapshots.collectAsStateWithLifecycle()
        val selectedPack = rememberPreferenceState(HailData.ICON_PACK, HailData.ACTION_NONE).value
        val noneLabel = stringResource(R.string.action_none)
        // The previous LazyColumn composed the entire Appearance group on demand,
        // synchronously scanning installed icon packs and reading package labels.
        LaunchedEffect(catalog, selectedPack, noneLabel) {
            val labels = withContext(Dispatchers.IO) {
                runCatching {
                    val packs = listOf(HailData.ACTION_NONE) + IconPack.installedPacks() +
                        listOfNotNull(selectedPack.takeUnless { it == HailData.ACTION_NONE })
                    packs.distinct().associateWith { pack ->
                        if (pack == HailData.ACTION_NONE) noneLabel else
                            catalog?.byPackage?.get(pack)?.name ?: runCatching {
                                HPackages.getApplicationInfoOrNull(pack)?.loadLabel(app.packageManager)?.toString()
                            }.getOrNull() ?: pack
                    }
                }.getOrNull()
            } ?: return@LaunchedEffect
            if (iconPackLabels != labels) iconPackLabels = labels
        }
        val packs = remember(iconPackLabels, selectedPack) {
            iconPackLabels.keys.toList().ifEmpty { listOf(HailData.ACTION_NONE, selectedPack).distinct() }
        }
        // One Compose nested-scroll chain owns drag and native fling velocity.
        // A View AppBarLayout must not participate in Settings' fling at all.
        FrostCollapsingColumn(modifier.fillMaxSize(), header = { SettingsHeading() }) {
            LazyColumn(
                state = scroll,
                modifier = Modifier.weight(1f).fillMaxWidth().frostTopScrollFade { scroll.frostFadeDistance() },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + frostBottomContentSpace()),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "settings_intro") {
                    Text(
                        text = stringResource(R.string.suite_settings_intro),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = 740.dp).fillMaxWidth().padding(top = 8.dp),
                    )
                }
                item(key = "working_mode_group") {
                    SettingsGroup(R.string.suite_freeze, Icons.Outlined.Adb) {
                        listPreference(
                            key = HailData.WORKING_MODE,
                            defaultValue = HailData.MODE_DEFAULT,
                            onValueChange = ::onWorkingModeChange,
                            values = HailData.WORKING_MODE_VALUES,
                            entriesId = R.array.working_mode_entries,
                            titleId = R.string.working_mode,
                            icon = Icons.Outlined.Adb,
                            type = ListPreferenceType.ALERT_DIALOG
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.BIOMETRIC_LOGIN,
                            defaultValue = false,
                            onValueChange = { _, value ->
                                if (value) resetDynamicShortcuts()
                                true
                            },
                            titleId = R.string.action_biometric,
                            icon = Icons.Outlined.Fingerprint
                        )
                    }
                }
                item(key = "automation_group") {
                    SettingsGroup(R.string.frost_settings_automation, Icons.Outlined.LockClock) {
                        switchPreference(
                            rememberState = { autoFreezeAfterLock },
                            onValueChange = { _, value ->
                                app.setAutoFreezeService(value)
                                true
                            },
                            titleId = R.string.auto_freeze_after_lock,
                            icon = Icons.Outlined.ScreenLockPortrait
                        )
                        SettingsDivider()
                        sliderPreference(
                            key = HailData.AUTO_FREEZE_DELAY,
                            defaultValue = 0f,
                            titleId = R.string.auto_freeze_delay,
                            valueRange = 0f..30f,
                            valueSteps = 29,
                            enabled = autoFreezeAfterLock.value,
                            icon = Icons.Outlined.LockClock,
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.SKIP_WHILE_CHARGING,
                            defaultValue = false,
                            titleId = R.string.skip_while_charging,
                            enabled = autoFreezeAfterLock.value,
                            icon = Icons.Outlined.BatteryChargingFull
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.SKIP_FOREGROUND_APP,
                            defaultValue = false,
                            onValueChange = { _, value ->
                                if (value && !HSystem.checkOpUsageStats(requireContext())) {
                                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    false
                                } else true
                            },
                            titleId = R.string.skip_foreground_app,
                            enabled = autoFreezeAfterLock.value,
                            icon = Icons.Outlined.Android
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.SKIP_NOTIFYING_APP,
                            defaultValue = false,
                            onValueChange = { _, value ->
                                val isGranted = NotificationManagerCompat.getEnabledListenerPackages(requireContext())
                                    .contains(requireContext().packageName)
                                if (value && !isGranted) {
                                    app.setAutoFreezeServiceEnabled(true)
                                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    false
                                } else true
                            },
                            titleId = R.string.skip_notifying_app,
                            enabled = autoFreezeAfterLock.value,
                            icon = Icons.Outlined.NotificationsActive
                        )
                        SettingsDivider()
                        SpringPreference(
                            title = { Text(stringResource(R.string.frost_settings_excluded_apps)) },
                            summary = { Text(stringResource(R.string.frost_settings_excluded_summary)) },
                            icon = { SettingsIcon(Icons.Outlined.Apps) },
                            onClick = ::showExcludedApps,
                        )
                    }
                }
                item(key = "firewall_group") { FirewallSettings() }
                item(key = "app_lock_group") {
                    SettingsGroup(R.string.frost_app_lock, Icons.Outlined.Lock) {
                        SpringPreference(
                            title = { Text(stringResource(R.string.suite_lock_settings)) },
                            summary = { Text(stringResource(R.string.suite_lock_settings_summary)) },
                            icon = { SettingsIcon(Icons.Outlined.Lock) },
                            onClick = {
                                val context = requireContext()
                                val lock = app.appLockRepository
                                startActivity(if (lock.getPassword() != null || lock.getPattern() != null)
                                    AppLockActivity.settingsIntent(context) else AppLockActivity.setupIntent(context))
                            }
                        )
                    }
                }
                item(key = "appearance_group") {
                    SettingsGroup(R.string.frost_settings_appearance, Icons.Outlined.Palette) {
                        listPreference(
                            key = BifrostGlass.KEY,
                            defaultValue = BifrostGlass.MATERIAL,
                            values = listOf(BifrostGlass.MATERIAL, BifrostGlass.GLASS),
                            entriesId = R.array.bifrost_style_entries,
                            titleId = R.string.bifrost_style_title,
                            icon = Icons.Outlined.Palette,
                        )
                        SettingsDivider()
                        listPreference(
                            key = HailData.APP_THEME,
                            defaultValue = HailData.FOLLOW_SYSTEM,
                            onValueChange = { _, value ->
                                app.setAppTheme(value)
                                true
                            },
                            values = HailData.APP_THEME_VALUES,
                            entriesId = R.array.app_theme_entries,
                            titleId = R.string.app_theme,
                            icon = Icons.Outlined.DarkMode
                        )
                        if (HTarget.S) {
                            SettingsDivider()
                            switchPreference(
                                key = BifrostPalette.KEY,
                                defaultValue = BifrostPalette.DEFAULT,
                                titleId = R.string.frost_settings_dynamic_color,
                                summaryId = if (isGlass) R.string.bifrost_glass_wallpaper_summary
                                    else R.string.frost_settings_dynamic_color_summary,
                                icon = Icons.Outlined.Palette,
                            )
                        }
                        SettingsDivider()
                        listPreference(
                            key = HailData.ICON_PACK,
                            defaultValue = HailData.ACTION_NONE,
                            onValueChange = { _, _ ->
                                AppIconCache.clear()
                                true
                            },
                            values = packs,
                            titleId = R.string.icon_pack,
                            icon = Icons.Outlined.Palette,
                            summary = { iconPackLabels[it] ?: if (it == HailData.ACTION_NONE) noneLabel else it },
                            valueToText = { iconPackLabels[it] ?: if (it == HailData.ACTION_NONE) noneLabel else it }
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.GRAYSCALE_ICON,
                            defaultValue = true,
                            titleId = R.string.grayscale_icon,
                            icon = Icons.Outlined.FilterBAndW
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.COMPACT_ICON,
                            defaultValue = false,
                            titleId = R.string.compact_icon,
                            icon = Icons.Outlined.Apps
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.SYNTHESIZE_ADAPTIVE_ICONS,
                            defaultValue = false,
                            titleId = R.string.synthesize_adaptive_icons,
                            icon = Icons.Outlined.Layers
                        )
                        SettingsDivider()
                        sliderPreference(
                            key = HailData.HOME_FONT_SIZE,
                            defaultValue = 14f,
                            titleId = R.string.home_font_size,
                            valueRange = 11f..16f,
                            valueSteps = 4,
                            icon = Icons.Outlined.TextFields,
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.FUZZY_SEARCH,
                            defaultValue = false,
                            titleId = R.string.fuzzy_search,
                            icon = Icons.AutoMirrored.Outlined.ManageSearch
                        )
                        SettingsDivider()
                        switchPreference(
                            key = HailData.NINE_KEY_SEARCH,
                            defaultValue = false,
                            titleId = R.string.nine_key,
                            icon = Icons.Outlined.Dialpad
                        )
                        SettingsDivider()
                        listPreference(
                            key = HailData.TILE_ACTION,
                            defaultValue = HailData.tileAction,
                            values = HailData.TILE_ACTION_VALUES,
                            entriesId = R.array.tile_action_entries,
                            titleId = R.string.tile_action,
                            icon = Icons.Outlined.DashboardCustomize
                        )
                    }
                }
                item(key = "shortcuts_group") {
                    SettingsGroup(R.string.title_shortcuts, Icons.AutoMirrored.Outlined.Shortcut) {
                        SpringPreference(
                            title = { Text(text = stringResource(R.string.action_add_pin_shortcut)) },
                            icon = { SettingsIcon(Icons.AutoMirrored.Outlined.Shortcut) },
                            onClick = ::addPinShortcut
                        )
                        SettingsDivider()
                        listPreference(
                            key = HailData.DYNAMIC_SHORTCUT_ACTION,
                            defaultValue = HailData.ACTION_NONE,
                            onValueChange = { _, action ->
                                HShortcuts.removeAllDynamicShortcuts()
                                HShortcuts.addDynamicShortcutAction(action)
                                true
                            },
                            values = HailData.DYNAMIC_SHORTCUT_ACTIONS,
                            entriesId = R.array.dynamic_shortcut_entries,
                            titleId = R.string.dynamic_shortcut_action,
                            icon = Icons.Outlined.AppShortcut
                        )
                        SettingsDivider()
                        SpringPreference(
                            title = { Text(text = stringResource(R.string.action_clear_dynamic_shortcuts)) },
                            icon = { SettingsIcon(Icons.Outlined.CleaningServices) },
                            onClick = ::resetDynamicShortcuts
                        )
                    }
                }
                item(key = "backup_group") {
                    SettingsGroup(R.string.backup_title, Icons.Outlined.Save) {
                        SpringPreference(
                            title = { Text(stringResource(R.string.backup_export)) },
                            summary = { Text(stringResource(R.string.backup_export_summary)) },
                            icon = { SettingsIcon(Icons.Outlined.Save) },
                            onClick = {
                                if (!backupBusy) {
                                    if (SettingsBackup.configured()) exportAuth = true else openBackupLocation()
                                }
                            }
                        )
                        SettingsDivider()
                        SpringPreference(
                            title = { Text(stringResource(R.string.backup_restore)) },
                            summary = { Text(stringResource(R.string.backup_restore_summary)) },
                            icon = { SettingsIcon(Icons.Outlined.Restore) },
                            onClick = { if (!backupBusy) importSettings.launch(arrayOf("*/*")) }
                        )
                    }
                }
                item(key = "about_suite") {
                    SpringOutlinedButton(onClick = activity::openSuiteAbout,
                        modifier = Modifier.widthIn(max = 740.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.suite_about))
                    }
                }
            }
        }
    }

    /** Same masthead visual and menu actions, inside the single scroll hierarchy. */
    @Composable
    private fun SettingsHeading() {
        val mode = rememberPreferenceState(HailData.WORKING_MODE, HailData.MODE_DEFAULT).value
        val terminal = mode.startsWith(HailData.SU) || mode.startsWith(HailData.SHIZUKU)
        var owner by remember { mutableStateOf(false) }
        LaunchedEffect(mode) {
            owner = !terminal && withContext(Dispatchers.IO) { runCatching { HPolicy.isDeviceOwnerActive }.getOrDefault(false) }
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.title_settings), Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 32.sp,
                    fontWeight = FontWeight.Black, fontFamily = FontFamily.SansSerif),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (terminal) SpringIconButton(onClick = ::showTerminalDialog, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_baseline_terminal), stringResource(R.string.action_terminal))
            } else if (owner) SpringIconButton(onClick = {
                if (HPolicy.isDeviceOwnerActive) activity.ownerRemoveDialog()
            }, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_outline_remove_owner), stringResource(R.string.title_remove_owner))
            }
            SpringIconButton(onClick = { HUI.openLink(HailData.URL_README) }, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_outline_help), stringResource(R.string.action_help))
            }
        }
    }

    @Composable
    private fun FirewallSettings() {
        val context = LocalContext.current
        var config by remember { mutableStateOf(FirewallPrefs.policy(context)) }
        var failed by remember { mutableStateOf(false) }
        val revision by FirewallPrefs.policyChanges.collectAsStateWithLifecycle()
        val mode by FirewallPrefs.mode.collectAsStateWithLifecycle()
        LaunchedEffect(revision) { config = FirewallPrefs.policy(context) }

        fun write(enabled: Boolean? = null, fallback: Boolean? = null) {
            failed = !FirewallPrefs.setPreferences(context, enabled, fallback)
            config = FirewallPrefs.policy(context)
        }

        SettingsGroup(R.string.hail_fw_title, Icons.Outlined.Shield) {
            FirewallSwitch(stringResource(R.string.suite_power_firewall), config.enabled) { write(enabled = it) }
            Text(stringResource(if (failed) R.string.hail_fw_write_error else mode.label),
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            SettingsDivider()
            FirewallSwitch(stringResource(R.string.hail_fw_fallback), config.fallback) { write(fallback = it) }
            if (config.fallback) {
                SpringTextButton(onClick = ::authorizeFirewallVpn,
                    modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.hail_fw_vpn_permission))
                }
            }
            Text(stringResource(R.string.hail_fw_scope), Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.hail_fw_reboot), Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    @Composable
    private fun FirewallSwitch(label: String, checked: Boolean, change: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .springToggleable(checked, role = Role.Switch, onValueChange = change).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            SpringSwitch(checked, onCheckedChange = null)
        }
    }

    @Composable
    private fun SettingsGroup(@StringRes title: Int, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
        Column(modifier = Modifier.widthIn(max = 740.dp).fillMaxWidth()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp).semantics { heading() },
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (LocalFrostGlass.current) androidx.compose.ui.graphics.Color.Transparent
                    else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().frostGlassPanel(),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp), content = content)
            }
        }
    }

    @Composable
    private fun SettingsIcon(icon: ImageVector) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    @Composable
    private fun SettingsDivider() {
        HorizontalDivider(
            modifier = Modifier.padding(start = 56.dp, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
    }

    @Composable
    private fun switchPreference(
        rememberState: @Composable () -> MutableState<Boolean>,
        onValueChange: (MutableState<Boolean>, Boolean) -> Boolean = { _, _ -> true },
        @StringRes titleId: Int,
        @StringRes summaryId: Int? = null,
        enabled: Boolean = true,
        icon: ImageVector,
    ) {
        val state = rememberState()
        val summary: (@Composable () -> Unit)? = summaryId?.let { id ->
            { Text(text = stringResource(id)) }
        }
        SpringSwitchPreference(
            value = state.value,
            onValueChange = { if (onValueChange(state, it)) state.value = it },
            title = { Text(text = stringResource(titleId)) },
            summary = summary,
            enabled = enabled,
            icon = { SettingsIcon(icon) },
        )
    }

    @Composable
    private fun switchPreference(
        key: String,
        defaultValue: Boolean,
        onValueChange: (MutableState<Boolean>, Boolean) -> Boolean = { _, _ -> true },
        @StringRes titleId: Int,
        @StringRes summaryId: Int? = null,
        enabled: Boolean = true,
        icon: ImageVector,
    ) = switchPreference(
        rememberState = { rememberPreferenceState(key, defaultValue) },
        onValueChange = onValueChange,
        titleId = titleId,
        summaryId = summaryId,
        enabled = enabled,
        icon = icon,
    )

    @Composable
    private fun sliderPreference(
        key: String,
        defaultValue: Float,
        @StringRes titleId: Int,
        valueRange: ClosedFloatingPointRange<Float>,
        valueSteps: Int,
        enabled: Boolean = true,
        icon: ImageVector,
    ) {
        val preference = rememberPreferenceState(key, defaultValue)
        val title = stringResource(titleId)
        var draft by remember(preference.value) { mutableFloatStateOf(preference.value.coerceIn(valueRange)) }
        Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SettingsIcon(icon)
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.55f),
                )
                Text("%.0f".format(draft), style = MaterialTheme.typography.labelLarge)
            }
            Slider(
                value = draft,
                onValueChange = { draft = it },
                onValueChangeFinished = { if (enabled && preference.value != draft) preference.value = draft },
                valueRange = valueRange,
                steps = valueSteps,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().padding(start = 40.dp)
                    .semantics { contentDescription = title },
            )
        }
    }

    @Composable
    private fun listPreference(
        key: String,
        defaultValue: String,
        onValueChange: (MutableState<String>, String) -> Boolean = { _, _ -> true },
        values: List<String>,
        @StringRes titleId: Int,
        icon: ImageVector,
        summary: @Composable (String) -> String,
        type: ListPreferenceType = ListPreferenceType.DROPDOWN_MENU,
        valueToText: (String) -> String,
    ) {
        val state = rememberPreferenceState(key, defaultValue)
        SpringListPreference(
            value = state.value,
            onValueChange = { if (onValueChange(state, it)) state.value = it },
            values = values,
            title = { Text(text = stringResource(titleId)) },
            icon = { SettingsIcon(icon) },
            summary = { Text(text = summary(state.value)) },
            type = type,
            valueToText = { AnnotatedString(valueToText(it)) },
        )
    }

    @Composable
    private fun listPreference(
        key: String,
        defaultValue: String,
        onValueChange: (MutableState<String>, String) -> Boolean = { _, _ -> true },
        values: List<String>,
        @ArrayRes entriesId: Int,
        @StringRes titleId: Int,
        icon: ImageVector,
        type: ListPreferenceType = ListPreferenceType.DROPDOWN_MENU,
    ) = listPreference(
        key = key,
        defaultValue = defaultValue,
        onValueChange = onValueChange,
        values = values,
        titleId = titleId,
        icon = icon,
        summary = { it.toEntry(values, entriesId) },
        type = type,
        valueToText = { it.toEntry(values, entriesId) },
    )

    private fun String.toEntry(values: List<String>, @ArrayRes entriesId: Int): String =
        resources.getStringArray(entriesId).getOrNull(values.indexOf(this)) ?: this

    private fun showExcludedApps() {
        val entries = HailData.checkedList.filter { it.whitelisted }.map {
            it.name.toString() to it.packageName
        }.sortedBy { it.first }
        SpringDialogBuilder(requireActivity())
            .setTitle(R.string.frost_settings_excluded_apps)
            .setNegativeButton(android.R.string.cancel, null)
            .apply {
                if (entries.isEmpty()) {
                    setMessage(R.string.frost_settings_excluded_empty)
                } else {
                    setItems(entries.map { it.first }.toTypedArray()) { _, index ->
                        findNavController().navigate(
                            R.id.nav_app_details,
                            bundleOf("packageName" to entries[index].second),
                        )
                    }
                }
            }
            .show()
    }

    private fun resetDynamicShortcuts() {
        HShortcuts.removeAllDynamicShortcuts()
        HShortcuts.addDynamicShortcutAction(HailData.dynamicShortcutAction)
    }

    private fun addPinShortcut() {
        SpringDialogBuilder(requireActivity()).setTitle(R.string.action_add_pin_shortcut)
            .setItems(R.array.pin_shortcut_entries) { _, which ->
                when (which) {
                    0 -> SpringDialogBuilder(requireActivity()).setTitle(R.string.action_freeze_tag)
                        .setItems(HailData.tags.map { it.first }.toTypedArray()) { _, index ->
                            val tag = HailData.tags[index].first
                            HShortcuts.addPinShortcut(
                                AppCompatResources.getDrawable(
                                    requireContext(), R.drawable.ic_round_frozen_shortcut
                                )!!,
                                HailApi.ACTION_FREEZE_TAG + tag,
                                tag,
                                HailApi.getIntentForTag(HailApi.ACTION_FREEZE_TAG, tag)
                            )
                        }.setNegativeButton(android.R.string.cancel, null).show()

                    1 -> SpringDialogBuilder(requireActivity()).setTitle(R.string.action_unfreeze_tag)
                        .setItems(HailData.tags.map { it.first }.toTypedArray()) { _, index ->
                            val tag = HailData.tags[index].first
                            HShortcuts.addPinShortcut(
                                AppCompatResources.getDrawable(
                                    requireContext(), R.drawable.ic_round_unfrozen_shortcut
                                )!!,
                                HailApi.ACTION_UNFREEZE_TAG + tag,
                                tag,
                                HailApi.getIntentForTag(HailApi.ACTION_UNFREEZE_TAG, tag)
                            )
                        }.setNegativeButton(android.R.string.cancel, null).show()

                    2 -> HShortcuts.addPinShortcut(
                        AppCompatResources.getDrawable(
                            requireContext(), R.drawable.ic_round_frozen_shortcut
                        )!!,
                        HailApi.ACTION_FREEZE_ALL,
                        getString(R.string.action_freeze_all),
                        Intent(HailApi.ACTION_FREEZE_ALL)
                    )

                    3 -> HShortcuts.addPinShortcut(
                        AppCompatResources.getDrawable(
                            requireContext(), R.drawable.ic_round_unfrozen_shortcut
                        )!!,
                        HailApi.ACTION_UNFREEZE_ALL,
                        getString(R.string.action_unfreeze_all),
                        Intent(HailApi.ACTION_UNFREEZE_ALL)
                    )

                    4 -> HShortcuts.addPinShortcut(
                        AppCompatResources.getDrawable(
                            requireContext(), R.drawable.ic_round_frozen_shortcut
                        )!!,
                        HailApi.ACTION_FREEZE_NON_WHITELISTED,
                        getString(R.string.action_freeze_non_whitelisted),
                        Intent(HailApi.ACTION_FREEZE_NON_WHITELISTED)
                    )

                    5 -> HShortcuts.addPinShortcut(
                        AppCompatResources.getDrawable(
                            requireContext(), R.drawable.ic_outline_lock_shortcut
                        )!!, HailApi.ACTION_LOCK, getString(R.string.action_lock), Intent(HailApi.ACTION_LOCK)
                    )

                    6 -> HShortcuts.addPinShortcut(
                        AppCompatResources.getDrawable(
                            requireContext(), R.drawable.ic_outline_lock_shortcut
                        )!!,
                        HailApi.ACTION_LOCK_FREEZE,
                        getString(R.string.action_lock_freeze),
                        Intent(HailApi.ACTION_LOCK_FREEZE)
                    )
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    fun onWorkingModeChange(rememberState: MutableState<String>, mode: String): Boolean {
        // Show/hide terminal menu.
        activity.invalidateOptionsMenu()
        when {
            mode.startsWith(HailData.OWNER) -> if (!HPolicy.isDeviceOwnerActive) {
                SpringDialogBuilder(requireActivity()).setTitle(R.string.title_set_owner)
                    .setMessage(getString(R.string.msg_set_owner, HPolicy.ADB_COMMAND))
                    .setPositiveButton(android.R.string.ok, null)
                    .setNeutralButton(android.R.string.copy) { _, _ -> HUI.copyText(HPolicy.ADB_COMMAND) }.show()
                    .findViewById<MaterialTextView>(android.R.id.message)?.setTextIsSelectable(true)
                return false
            }

            mode.startsWith(HailData.DHIZUKU) -> return runCatching {
                Dhizuku.init(app)
                when {
                    Dhizuku.isPermissionGranted() -> true
                    else -> {
                        lifecycleScope.launch {
                            val result = callbackFlow {
                                Dhizuku.requestPermission(object : DhizukuRequestPermissionListener() {
                                    override fun onRequestPermission(grantResult: Int) {
                                        trySendBlocking(grantResult == PackageManager.PERMISSION_GRANTED)
                                    }
                                })
                                awaitClose()
                            }.first()
                            if (result) {
                                rememberState.value = mode
                                if (HTarget.O) HDhizuku.setDelegatedScopes()
                            }
                        }
                        false
                    }
                }
            }.getOrElse {
                HLog.e(it)
                HUI.showToast(R.string.permission_denied)
                false
            }

            mode.startsWith(HailData.SU) -> if (!HShell.checkSU) {
                HUI.showToast(R.string.permission_denied)
                return false
            }

            mode.startsWith(HailData.SHIZUKU) -> return runCatching {
                when {
                    Shizuku.isPreV11() -> throw IllegalStateException("unsupported shizuku version")
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> true
                    Shizuku.shouldShowRequestPermissionRationale() -> {
                        HUI.showToast(R.string.permission_denied)
                        false
                    }

                    else -> {
                        lifecycleScope.launch {
                            val result = callbackFlow {
                                val shizukuRequestCode = 0
                                val listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
                                    if (requestCode != shizukuRequestCode) return@OnRequestPermissionResultListener
                                    trySendBlocking(grantResult == PackageManager.PERMISSION_GRANTED)
                                }
                                Shizuku.addRequestPermissionResultListener(listener)
                                Shizuku.requestPermission(shizukuRequestCode)
                                awaitClose {
                                    Shizuku.removeRequestPermissionResultListener(listener)
                                }
                            }.first()
                            if (result) rememberState.value = mode
                        }
                        false
                    }
                }
            }.getOrElse {
                HLog.e(it)
                HUI.showToast(R.string.shizuku_missing)
                false
            }

            mode.startsWith(HailData.ISLAND) -> return runCatching {
                when {
                    mode == HailData.MODE_ISLAND_HIDE && HIsland.freezePermissionGranted() -> true
                    mode == HailData.MODE_ISLAND_SUSPEND && HIsland.suspendPermissionGranted() -> true
                    else -> {
                        lifecycleScope.launch {
                            requestPermissionLauncher.launch(
                                if (mode == HailData.MODE_ISLAND_HIDE) HIsland.PERMISSION_FREEZE_PACKAGE
                                else HIsland.PERMISSION_SUSPEND_PACKAGE
                            )
                        }
                        false
                    }
                }
            }.getOrElse {
                HLog.e(it)
                HUI.showToast(R.string.permission_denied)
                false
            }.also {
                if (it) {
                    HIsland.checkOwnerApp()
                }
            }

            mode.startsWith(HailData.PRIVAPP) -> if (!HPackages.isPrivilegedApp(app.packageName)) {
                HUI.showToast(R.string.permission_denied)
                return false
            }
        }

        return true
    }

    private suspend fun onTerminalResult(exitValue: Int, msg: String?) = withContext(Dispatchers.Main) {
        if (exitValue == 0 && msg.isNullOrBlank()) return@withContext
        SpringDialogBuilder(requireActivity()).apply {
            if (!msg.isNullOrBlank()) {
                if (exitValue != 0) {
                    setTitle(getString(R.string.operation_failed, exitValue.toString()))
                }
                setMessage(msg)
                setNeutralButton(android.R.string.copy) { _, _ -> HUI.copyText(msg) }
            } else if (exitValue != 0) {
                setMessage(getString(R.string.operation_failed, exitValue.toString()))
            }
        }.setPositiveButton(android.R.string.ok, null).show().findViewById<MaterialTextView>(android.R.id.message)
            ?.setTextIsSelectable(true)
    }

    private fun showTerminalDialog() {
        val binding = DialogInputBinding.inflate(layoutInflater)
        binding.inputLayout.setHint(R.string.command)
        binding.editText.run {
            setSingleLine()
            filters = arrayOf()
        }
        SpringDialogBuilder(requireActivity()).setTitle(R.string.action_terminal).setView(binding.root)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                lifecycleScope.launch {
                    val result = AppManager.execute(binding.editText.text.toString())
                    onTerminalResult(result.first, result.second)
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }
}