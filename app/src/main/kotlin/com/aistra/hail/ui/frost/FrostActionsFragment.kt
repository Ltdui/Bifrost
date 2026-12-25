package com.aistra.hail.ui.frost

import dev.pranav.appintro.motion.springClickable

import android.content.pm.ApplicationInfo
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.aistra.hail.BuildConfig
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.AppInfo
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailApi
import com.aistra.hail.app.HailApi.addTag
import com.aistra.hail.app.HailData
import com.aistra.hail.databinding.DialogInputBinding
import com.aistra.hail.extensions.exportFileName
import com.aistra.hail.ui.theme.AppTheme
import com.aistra.hail.utils.AppIconCache
import com.aistra.hail.utils.HFiles
import com.aistra.hail.utils.HIsland
import com.aistra.hail.utils.HPackages
import com.aistra.hail.utils.HShortcuts
import com.aistra.hail.utils.HShizuku
import com.aistra.hail.utils.HUI
import com.aistra.hail.work.HWork
import com.aistra.hail.ui.motion.SpringDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.FileInputStream
import java.text.DateFormat
import java.util.Date

class FrostActionsFragment : com.aistra.hail.ui.main.FrostMotionFragment() {
    private val selected = mutableStateListOf<String>()
    private val generation = mutableIntStateOf(0)
    private var exportPackage: String? = null

    private val exportApk =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
            val pkg = exportPackage
            exportPackage = null
            if (pkg == null || uri == null) return@registerForActivityResult
            val resolver = requireContext().contentResolver
            lifecycleScope.launch {
                val info = HPackages.getApplicationInfoOrNull(pkg) ?: return@launch
                try {
                    withContext(Dispatchers.IO) {
                        FileInputStream(info.sourceDir).use { source ->
                            checkNotNull(resolver.openOutputStream(uri, "rwt")).use { target ->
                                HFiles.copy(source, target)
                            }
                        }
                    }
                    HUI.showToast(R.string.msg_extract_apk, uri.toString())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    HUI.showToast(R.string.operation_failed, e.localizedMessage ?: pkg)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selected.addAll(
            (savedInstanceState?.getStringArrayList("selection")
                ?: arguments?.getStringArrayList("packages")).orEmpty().distinct()
        )
        exportPackage = savedInstanceState?.getString("exportPackage")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("selection", ArrayList(selected))
        outState.putString("exportPackage", exportPackage)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        invalidateScreen()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppTheme {
                    val revision = generation.intValue
                    val pkg = arguments?.getString("packageName")
                    if (pkg != null) Details(pkg, revision) else Batch(revision)
                }
            }
        }

    @androidx.compose.runtime.Composable
    private fun Details(pkg: String, revision: Int) {
        val item = androidx.compose.runtime.remember(pkg, revision) { item(pkg) }
        val info = item.applicationInfo
        val facts = androidx.compose.runtime.remember(pkg, revision) { HPackages.getUnhiddenPackageInfoOrNull(pkg) }
        val checked = HailData.isChecked(pkg)
        val installed = info?.let { it.flags and ApplicationInfo.FLAG_INSTALLED != 0 } == true
        val frozen = installed && AppManager.isAppFrozen(pkg)
        val metadata = buildList {
            facts?.versionName?.let { add(FrostDetailMetadata(getString(R.string.label_version), it)) }
            facts?.firstInstallTime?.takeIf { it > 0 }?.let {
                add(FrostDetailMetadata(getString(R.string.label_time), DateFormat.getDateInstance().format(Date(it))))
            }
        }
        val actions = buildList {
            if (installed) {
                add(action(R.string.action_launch, FrostDetailActionKind.Launch) { launchApp(pkg) })
                add(action(if (frozen) R.string.action_unfreeze else R.string.action_freeze,
                    if (frozen) FrostDetailActionKind.Unfreeze else FrostDetailActionKind.Freeze,
                    pkg != BuildConfig.APPLICATION_ID) {
                    viewLifecycleOwner.lifecycleScope.launch { setFrozen(!frozen, listOf(item)) }
                })
                add(action(R.string.action_deferred_task, enabled = pkg != BuildConfig.APPLICATION_ID) {
                    defer(item, !frozen)
                })
            }
            if (checked) {
                add(action(if (item.pinned) R.string.action_unpin else R.string.action_pin) {
                    item.pinned = !item.pinned; saveApps()
                })
                add(action(if (item.whitelisted) R.string.action_remove_whitelist else R.string.action_whitelist) {
                    item.whitelisted = !item.whitelisted; saveApps()
                })
                add(action(R.string.action_tag_set, FrostDetailActionKind.AddTags) {
                    editTags(listOf(pkg), TagEdit.Set)
                })
            } else if (installed) {
                add(action(R.string.frost_apps_manage_home, FrostDetailActionKind.AddTags) {
                    HailData.addCheckedApp(pkg); invalidateScreen()
                })
            }
            if (installed) {
                add(action(R.string.action_add_pin_shortcut) { addShortcut(item) })
                add(action(R.string.action_details, FrostDetailActionKind.More) {
                    HUI.startActivity(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, HPackages.packageUri(pkg))
                })
                add(action(R.string.action_extract_apk) {
                    exportPackage = pkg
                    exportApk.launch(facts?.exportFileName ?: "$pkg.apk")
                })
                if (pkg != BuildConfig.APPLICATION_ID) add(action(R.string.action_uninstall, FrostDetailActionKind.Remove) {
                    confirm(R.string.action_uninstall, getString(R.string.msg_uninstall)) {
                        viewLifecycleOwner.lifecycleScope.launch { if (AppManager.uninstallApp(pkg)) invalidateScreen() }
                    }
                })
            } else if (info != null && pkg != BuildConfig.APPLICATION_ID) {
                add(action(R.string.action_reinstall) {
                    if (AppManager.reinstallApp(pkg)) invalidateScreen()
                    else HUI.showToast(R.string.operation_failed, item.name)
                })
            }
            add(action(R.string.action_export_clipboard) { export(listOf(item)) })
            if (checked && frozen) add(action(R.string.action_unfreeze_remove_home, FrostDetailActionKind.Remove) {
                removeHome(listOf(pkg), true, false)
            })
            if (checked) add(action(R.string.action_remove_home, FrostDetailActionKind.Remove) {
                removeHome(listOf(pkg), false, false)
            })
        }
        FrostDetails(
            appName = item.name.toString(),
            packageName = pkg,
            icon = packIcon(info, 80),
            status = getString(when {
                !installed -> R.string.app_not_installed
                frozen -> R.string.filter_frozen_apps
                else -> R.string.filter_unfrozen_apps
            }),
            onBack = { findNavController().navigateUp() },
            actions = actions,
            modifier = Modifier.fillMaxSize(),
            metadata = metadata,
            tags = HailData.tags.filter { checked && it.second in item.tagIdList }.map { tag ->
                FrostDetailTag(tag.first, onRemove = {
                    confirm(R.string.action_tag_remove, tag.first) {
                        item.tagIdList.remove(tag.second)
                        if (item.tagIdList.isEmpty()) HailData.removeCheckedApp(pkg, false)
                        saveApps()
                    }
                })
            },
            onAddTag = if (checked) ({ editTags(listOf(pkg), TagEdit.Add) }) else null,
        ) {
            // A Freeze row opens Freeze-specific details. Home's general app details
            // still expose the existing advanced suite controls.
            if (installed && pkg != BuildConfig.APPLICATION_ID &&
                arguments?.getInt("suiteOrigin", R.id.nav_home) != R.id.nav_apps) {
                SuiteAppControls(pkg, revision,
                    onFirewall = { (requireActivity() as com.aistra.hail.ui.main.MainActivity).openFirewallTab() },
                    onLock = {
                        val context = requireContext()
                        val locker = if (app.appLockRepository.getPassword() == null && app.appLockRepository.getPattern() == null)
                            dev.pranav.applock.MainActivity::class.java else dev.pranav.applock.SingleAppLockActivity::class.java
                        startActivity(android.content.Intent(context, locker).putExtra(dev.pranav.applock.SingleAppLockActivity.EXTRA_PACKAGE, pkg))
                    })
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Batch(revision: Int) {
        val packages = selected.toList()
        val entries = androidx.compose.runtime.remember(packages, revision) { packages.map(::item) }
        val enabled = entries.isNotEmpty()
        val actions = listOf(
            action(R.string.action_freeze, FrostDetailActionKind.Freeze, enabled) {
                viewLifecycleOwner.lifecycleScope.launch { if (setFrozen(true, entries)) finishBatch() }
            },
            action(R.string.action_unfreeze, FrostDetailActionKind.Unfreeze, enabled) {
                viewLifecycleOwner.lifecycleScope.launch { if (setFrozen(false, entries)) finishBatch() }
            },
            action(R.string.action_tag_set, FrostDetailActionKind.AddTags, enabled) {
                setBatchTags(packages)
            },
            action(R.string.action_tag_add, FrostDetailActionKind.AddTags, enabled) {
                editTags(packages, TagEdit.Add, finish = true)
            },
            action(R.string.action_tag_remove, FrostDetailActionKind.RemoveTags, enabled) {
                editTags(packages, TagEdit.Remove, finish = true)
            },
            action(R.string.action_export_clipboard, enabled = enabled) {
                export(entries); finishBatch()
            },
            action(R.string.action_unfreeze_remove_home, FrostDetailActionKind.Remove, enabled) {
                removeHome(packages, true, true)
            },
            action(R.string.action_remove_home, FrostDetailActionKind.Remove, enabled) {
                removeHome(packages, false, true)
            },
        )
        FrostBatch(
            count = entries.size,
            onBack = { findNavController().navigateUp() },
            actions = actions,
            modifier = Modifier.fillMaxSize(),
            selected = entries.map {
                FrostBatchApp(it.name.toString(), it.packageName, packIcon(it.applicationInfo, 48)) {
                    selected.remove(it.packageName); publishSelection()
                }
            },
            onClear = if (enabled) ({ selected.clear(); publishSelection() }) else null,
        )
    }

    @androidx.compose.runtime.Composable
    private fun packIcon(info: ApplicationInfo?, dp: Int): Drawable? {
        if (info == null) return null
        val context = LocalContext.current
        val size = with(LocalDensity.current) { dp.dp.roundToPx() }
        return produceState<Drawable?>(null, info.packageName, size, HailData.iconPack) {
            val icon = AppIconCache.loadBitmap(context, info, 0, size)
            value = BitmapDrawable(context.resources, icon)
        }.value
    }

    private fun item(pkg: String): AppInfo = HailData.checkedList.firstOrNull { it.packageName == pkg } ?: AppInfo(pkg)

    private fun action(
        title: Int,
        kind: FrostDetailActionKind = FrostDetailActionKind.Neutral,
        enabled: Boolean = true,
        run: () -> Unit,
    ) = FrostDetailAction(getString(title), enabled = enabled, kind = kind, onClick = run)

    private fun invalidateScreen() {
        generation.intValue += 1
        viewLifecycleOwner.lifecycleScope.launch { app.reconcileAutoFreezeFromHome() }
    }

    private fun saveApps() {
        HailData.saveApps()
        invalidateScreen()
    }

    private fun launchApp(pkg: String) {
        startActivity(HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH, pkg))
    }

    private suspend fun setFrozen(frozen: Boolean, entries: List<AppInfo>): Boolean {
        val message = when {
            HailData.workingMode == HailData.MODE_DEFAULT -> R.string.msg_guide
            HailData.workingMode == HailData.MODE_SHIZUKU_HIDE &&
                runCatching { !HShizuku.isRoot }.getOrDefault(false) -> R.string.shizuku_hide_adb
            else -> null
        }
        if (message != null) {
            dialog().setMessage(message).setPositiveButton(android.R.string.ok, null).show()
            return false
        }
        val mode = HailData.workingMode
        val snapshot = entries.toList()
        val result = withContext(Dispatchers.IO) {
            if (HailData.workingMode != mode) return@withContext null
            val eligible = snapshot.distinctBy { it.packageName }.filter {
                it.packageName != BuildConfig.APPLICATION_ID && !HPackages.isAppUninstalled(it.packageName) &&
                    AppManager.isAppFrozen(it.packageName) != frozen
            }
            AppManager.setListFrozen(frozen, *eligible.toTypedArray())
        }
        if (result == null) {
            HUI.showToast(R.string.permission_denied)
            return false
        }
        HUI.showToast(if (frozen) R.string.msg_freeze else R.string.msg_unfreeze, result)
        invalidateScreen()
        return true
    }

    private fun removeHome(packages: List<String>, unfreeze: Boolean, batch: Boolean) {
        val title = if (unfreeze) R.string.action_unfreeze_remove_home else R.string.action_remove_home
        confirm(title, getString(R.string.msg_selected, packages.size.toString())) {
            viewLifecycleOwner.lifecycleScope.launch {
            if (!unfreeze || setFrozen(false, packages.map(::item))) {
                val removed = if (!unfreeze) packages else withContext(Dispatchers.IO) {
                    packages.filter { !AppManager.isAppFrozen(it) }
                }
                removed.forEach { HailData.removeCheckedApp(it, false) }
                saveApps()
                if (batch) {
                    selected.removeAll(removed.toSet())
                    publishSelection()
                    if (selected.isEmpty()) findNavController().navigateUp()
                }
            }
            }
        }
    }

    private fun defer(item: AppInfo, freeze: Boolean) {
        val values = resources.getIntArray(R.array.deferred_task_values)
        val names = values.map { resources.getQuantityString(R.plurals.deferred_task_entry, it, it) }.toTypedArray()
        dialog().setTitle(R.string.action_deferred_task).setItems(names) { _, index ->
            HWork.setDeferredFrozen(item.packageName, freeze, values[index].toLong())
            view?.let {
                val action = getString(if (freeze) R.string.action_freeze else R.string.action_unfreeze)
                Snackbar.make(it, resources.getQuantityString(
                    R.plurals.msg_deferred_task, values[index], values[index], action, item.name
                ), Snackbar.LENGTH_INDEFINITE).setAnchorView(requireActivity().findViewById<android.view.View>(R.id.bottom_nav))
                    .setAction(R.string.action_undo) { HWork.cancelWork(item.packageName) }.show()
            }
        }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun addShortcut(item: AppInfo) {
        fun pin(tag: String? = null) {
            val shortcut = HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH, item.packageName)
            HShortcuts.addPinShortcut(item, item.packageName, item.name, if (tag == null) shortcut else shortcut.addTag(tag))
        }
        val names = HailData.tags.map { it.first }.toTypedArray()
        if (names.size < 2) pin()
        else dialog().setTitle(R.string.action_unfreeze_tag).setItems(names) { _, index -> pin(names[index]) }
            .setPositiveButton(R.string.action_skip) { _, _ -> pin() }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun setBatchTags(packages: List<String>) {
        if (packages.isEmpty()) return
        val tags = HailData.tags.toList()
        val initial = tags.map { (_, id) ->
            when (packages.count { HailData.isChecked(it) && id in item(it).tagIdList }) {
                packages.size -> ToggleableState.On
                0 -> ToggleableState.Off
                else -> ToggleableState.Indeterminate
            }
        }
        val states = mutableStateListOf(*initial.toTypedArray())
        val content = ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppTheme {
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        tags.forEachIndexed { index, (name, _) ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).springClickable {
                                    states[index] = when (states[index]) {
                                        ToggleableState.Indeterminate -> ToggleableState.On
                                        ToggleableState.On -> ToggleableState.Off
                                        ToggleableState.Off -> if (initial[index] == ToggleableState.Indeterminate)
                                            ToggleableState.Indeterminate else ToggleableState.On
                                    }
                                }.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TriStateCheckbox(states[index], onClick = null)
                                Text(name, Modifier.padding(start = 16.dp))
                            }
                        }
                    }
                }
            }
        }
        dialog().setTitle(R.string.action_tag_set).setView(content)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                packages.forEach { pkg ->
                    val existing = HailData.checkedList.firstOrNull { it.packageName == pkg }
                    val ids = existing?.tagIdList?.toMutableSet() ?: mutableSetOf()
                    tags.forEachIndexed { index, (_, id) ->
                        when (states[index]) {
                            ToggleableState.On -> ids.add(id)
                            ToggleableState.Off -> ids.remove(id)
                            ToggleableState.Indeterminate -> Unit
                        }
                    }
                    when {
                        ids.isEmpty() -> HailData.removeCheckedApp(pkg, false)
                        existing != null -> {
                            existing.tagIdList.clear()
                            existing.tagIdList.addAll(ids)
                        }
                        else -> {
                            HailData.addCheckedApp(pkg, ids.first(), false)
                            item(pkg).tagIdList.addAll(ids.drop(1))
                        }
                    }
                }
                saveApps()
                finishBatch()
            }.setNeutralButton(R.string.action_tag_add) { _, _ -> createTag(packages, true) }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private enum class TagEdit { Set, Add, Remove }

    private fun editTags(packages: List<String>, edit: TagEdit, finish: Boolean = false) {
        val tags = HailData.tags.toList()
        val names = tags.map { it.first }.toTypedArray()
        val picked = BooleanArray(tags.size) {
            edit == TagEdit.Set && tags[it].second in item(packages.first()).tagIdList
        }
        dialog().setTitle(when (edit) {
            TagEdit.Set -> R.string.action_tag_set
            TagEdit.Add -> R.string.action_tag_add
            TagEdit.Remove -> R.string.action_tag_remove
        }).setMultiChoiceItems(names, picked) { _, index, checked -> picked[index] = checked }
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val ids = tags.indices.filter { picked[it] }.map { tags[it].second }
                packages.forEach { pkg ->
                    if (!HailData.isChecked(pkg) && edit != TagEdit.Remove && ids.isNotEmpty()) {
                        HailData.addCheckedApp(pkg, ids.first(), false)
                    }
                    val entry = HailData.checkedList.firstOrNull { it.packageName == pkg } ?: return@forEach
                    when (edit) {
                        TagEdit.Set -> { entry.tagIdList.clear(); entry.tagIdList.addAll(ids) }
                        TagEdit.Add -> entry.tagIdList.addAll(ids.filterNot { it in entry.tagIdList })
                        TagEdit.Remove -> entry.tagIdList.removeAll(ids.toSet())
                    }
                    if (entry.tagIdList.isEmpty()) HailData.removeCheckedApp(pkg, false)
                }
                saveApps()
                if (finish) finishBatch()
            }.apply {
                if (edit != TagEdit.Remove) setNeutralButton(R.string.action_tag_add) { _, _ ->
                    createTag(packages, finish)
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun createTag(packages: List<String>, finish: Boolean) {
        val binding = DialogInputBinding.inflate(layoutInflater)
        binding.inputLayout.setHint(R.string.tag)
        dialog().setTitle(R.string.action_tag_add).setView(binding.root)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = binding.editText.text.toString().trim()
                val id = HailData.nextTagId()
                if (name.isEmpty() || HailData.tags.any { it.first == name || it.second == id }) return@setPositiveButton
                HailData.tags.add(name to id)
                HailData.saveTags()
                packages.forEach { pkg ->
                    if (HailData.isChecked(pkg)) item(pkg).tagIdList.add(id)
                    else HailData.addCheckedApp(pkg, id, false)
                }
                saveApps()
                if (finish) finishBatch()
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun export(entries: List<AppInfo>) {
        if (entries.isEmpty()) return
        HUI.copyText(if (entries.size == 1) entries.first().packageName else JSONArray(entries.map { it.packageName }).toString())
        HUI.showToast(R.string.msg_exported, if (entries.size == 1) entries.first().name else entries.size.toString())
    }

    private fun dialog() = SpringDialogBuilder(requireContext())

    private fun confirm(title: Int, detail: String, granted: () -> Unit) {
        dialog().setTitle(title).setMessage(detail)
            .setPositiveButton(android.R.string.ok) { _, _ -> granted() }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun publishSelection() {
        parentFragmentManager.setFragmentResult("frost_batch_result", bundleOf("packages" to ArrayList(selected)))
    }

    private fun finishBatch() {
        selected.clear()
        publishSelection()
        findNavController().navigateUp()
    }
}
