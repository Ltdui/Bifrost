package com.aistra.hail.ui.frost

import dev.pranav.appintro.motion.SpringIconButton
import dev.pranav.appintro.motion.SpringSurface

import dev.pranav.applock.ui.theme.LocalBifrostWallpaperColors
import com.aistra.hail.ui.theme.frostPageColor

import androidx.compose.foundation.lazy.rememberLazyListState
import com.aistra.hail.ui.main.frostTopScrollFade
import com.aistra.hail.ui.main.frostFadeDistance
import com.aistra.hail.ui.main.frostBottomContentSpace
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.LabelOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.aistra.hail.R

internal enum class FrostDetailActionKind { Freeze, Unfreeze, Launch, More, AddTags, RemoveTags, Remove, Neutral }

internal data class FrostDetailAction(
    val title: String,
    val subtitle: String? = null,
    val enabled: Boolean = true,
    val kind: FrostDetailActionKind = FrostDetailActionKind.Neutral,
    val onClick: () -> Unit,
)

internal data class FrostDetailMetadata(val label: String, val value: String, val onCopy: (() -> Unit)? = null)
internal data class FrostDetailTag(val label: String, val onRemove: (() -> Unit)? = null)
internal data class FrostBatchApp(
    val name: String, val packageName: String, val icon: Drawable?, val onRemove: (() -> Unit)? = null,
)

/** The caller owns selected apps, tag state, and existing backend action callbacks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FrostDetails(
    appName: String,
    packageName: String,
    icon: Drawable?,
    status: String,
    onBack: () -> Unit,
    actions: List<FrostDetailAction>,
    modifier: Modifier = Modifier,
    metadata: List<FrostDetailMetadata> = emptyList(),
    tags: List<FrostDetailTag> = emptyList(),
    onAddTag: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val more = actions.firstOrNull { it.kind == FrostDetailActionKind.More }
    val isFrozen = actions.any { it.kind == FrostDetailActionKind.Unfreeze }
    val detailsScroll = rememberScrollState()
    Surface(modifier.fillMaxSize(), color = frostPageColor(), contentColor = MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                FrostPanelHeader("", onBack, more)
                Column(
                    Modifier.weight(1f).fillMaxWidth().frostTopScrollFade { detailsScroll.value.toFloat() }.verticalScroll(detailsScroll)
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp + frostBottomContentSpace()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FrostPanelAppIcon(icon, 80.dp)
                        Text(appName, style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() })
                        Text(packageName, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        if (status.isNotBlank()) {
                            val c = MaterialTheme.colorScheme
                            val colors = if (isFrozen) c.primary to c.onPrimary else frostActiveColors()
                            Surface(shape = CircleShape, color = colors.first, contentColor = colors.second) {
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (isFrozen) Icons.Default.AcUnit else Icons.Default.PlayArrow, null,
                                        Modifier.size(16.dp))
                                    Text(status, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    actions.take(3).takeIf { it.isNotEmpty() }?.let { quick ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            quick.forEach { action -> FrostPanelAction(action, Modifier.weight(1f), vertical = true) }
                        }
                    }
                    content()
                    if (metadata.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Column(Modifier.fillMaxWidth()) {
                                metadata.forEachIndexed { index, entry ->
                                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 14.dp, end = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Icon(when (index) {
                                            0 -> Icons.Default.Info
                                            1 -> Icons.Default.Tune
                                            2 -> Icons.Default.Storefront
                                            else -> Icons.Default.Storage
                                        }, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                            Text(entry.label, style = MaterialTheme.typography.labelLarge)
                                            Text(entry.value, style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        entry.onCopy?.let { copy ->
                                            SpringIconButton(onClick = copy) {
                                                Icon(Icons.Default.ContentCopy,
                                                    stringResource(R.string.frost_detail_copy, entry.label), Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (tags.isNotEmpty() || onAddTag != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FrostPanelHeading(stringResource(R.string.frost_detail_tags))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                tags.forEach { tag ->
                                    val scheme = MaterialTheme.colorScheme
                                    if (tag.onRemove == null) {
                                        Surface(shape = CircleShape, color = scheme.secondaryContainer,
                                            contentColor = scheme.onSecondaryContainer,
                                            modifier = Modifier.padding(vertical = 7.dp)) {
                                            Text(tag.label, Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                                style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        SpringSurface(onClick = tag.onRemove, shape = CircleShape,
                                            color = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer) {
                                            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(tag.label, style = MaterialTheme.typography.labelMedium)
                                                Icon(Icons.Default.Close, stringResource(R.string.frost_detail_remove_tag, tag.label),
                                                    Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                                onAddTag?.let {
                                    SpringSurface(onClick = it, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 11.dp),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                                            Text(stringResource(R.string.action_tag_add), style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    actions.drop(3).forEach { FrostPanelAction(it, Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

/** Uses a lazy list so selections can contain hundreds of packages without composing them all. */
@Composable
internal fun FrostBatch(
    count: Int,
    onBack: () -> Unit,
    actions: List<FrostDetailAction>,
    modifier: Modifier = Modifier,
    selected: List<FrostBatchApp> = emptyList(),
    onClear: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val batchScroll = rememberLazyListState()
    Surface(modifier.fillMaxSize(), color = frostPageColor(), contentColor = MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                FrostPanelHeader(stringResource(R.string.frost_detail_batch_title), onBack)
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().frostTopScrollFade { batchScroll.frostFadeDistance() }.padding(horizontal = 16.dp),
                    state = batchScroll,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(bottom = frostBottomContentSpace()),
                ) {
                    item(key = "selection-summary") {
                        val c = MaterialTheme.colorScheme
                        Surface(Modifier.fillMaxWidth().padding(bottom = 8.dp), RoundedCornerShape(19.dp),
                            color = c.secondaryContainer, contentColor = c.onSecondaryContainer) {
                            Row(Modifier.heightIn(min = 60.dp).padding(start = 14.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, null, Modifier.size(24.dp), tint = c.primary)
                                Text(pluralStringResource(R.plurals.frost_detail_selection_count, count, count),
                                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                onClear?.let { clear ->
                                    SpringIconButton(onClick = clear) {
                                        Icon(Icons.Default.Close, stringResource(R.string.frost_detail_clear_selection))
                                    }
                                }
                            }
                        }
                    }
                    itemsIndexed(selected, key = { index, app -> "selected:$index:${app.packageName}" }) { _, app ->
                        val c = MaterialTheme.colorScheme
                        Surface(shape = RoundedCornerShape(17.dp), color = c.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.heightIn(min = 62.dp).padding(start = 10.dp, end = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (app.onRemove != null) {
                                    SpringIconButton(onClick = app.onRemove, modifier = Modifier.size(48.dp)) {
                                        FrostSelectedMark(stringResource(R.string.frost_detail_remove_selection, app.name))
                                    }
                                } else FrostSelectedMark(null)
                                FrostPanelAppIcon(app.icon, 38.dp)
                                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                    Text(app.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(app.packageName, style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    if (actions.isNotEmpty()) {
                        item(key = "actions-heading") {
                            Box(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
                                FrostPanelHeading(stringResource(R.string.frost_detail_apply_selected))
                            }
                        }
                        itemsIndexed(actions, key = { index, _ -> "action:$index" }) { _, action ->
                            FrostPanelAction(action, Modifier.fillMaxWidth(), batch = true)
                        }
                    }
                    item(key = "extra") { Column(Modifier.padding(bottom = 16.dp), content = content) }
                }
            }
        }
    }
}

@Composable
private fun FrostPanelHeader(title: String, back: () -> Unit, more: FrostDetailAction? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SpringIconButton(onClick = back) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.frost_detail_back))
        }
        Text(title, Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        more?.let { SpringIconButton(onClick = it.onClick, enabled = it.enabled) { Icon(Icons.Default.MoreVert, it.title) } }
    }
}

@Composable
private fun FrostPanelHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
}

@Composable
private fun FrostPanelAppIcon(drawable: Drawable?, side: Dp) {
    val bitmap = remember(drawable) {
        drawable?.let { runCatching { it.toBitmap(128, 128).asImageBitmap() }.getOrNull() }
    }
    val iconShape = RoundedCornerShape(side * 0.28f)
    if (bitmap != null) {
        Image(bitmap, null, Modifier.size(side).clip(iconShape))
    } else {
        Surface(Modifier.size(side), iconShape, MaterialTheme.colorScheme.surfaceContainerHigh) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Android, null, Modifier.size(side * 0.55f)) }
        }
    }
}

@Composable
private fun FrostSelectedMark(description: String?) {
    val c = MaterialTheme.colorScheme
    Surface(Modifier.size(23.dp), CircleShape, c.primary, c.onPrimary) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Check, description, Modifier.size(16.dp))
        }
    }
}

@Composable
private fun FrostPanelAction(action: FrostDetailAction, modifier: Modifier = Modifier,
    vertical: Boolean = false, batch: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val actionColors = when (action.kind) {
        FrostDetailActionKind.Freeze -> {
            if (batch && !LocalBifrostWallpaperColors.current && c.background.luminance() < 0.4f) Color(0xFFBCE2FF) to Color(0xFF0B1020)
            else c.primary to c.onPrimary
        }
        FrostDetailActionKind.Unfreeze -> if (batch) frostActiveColors() else c.primary to c.onPrimary
        FrostDetailActionKind.Remove -> c.errorContainer to c.onErrorContainer
        else -> c.surfaceContainerHigh to c.onSurface
    }
    val (container, ink) = if (action.enabled) actionColors
        else c.onSurface.copy(alpha = 0.10f) to c.onSurfaceVariant
    val icon = when (action.kind) {
        FrostDetailActionKind.Freeze -> Icons.Default.AcUnit
        FrostDetailActionKind.Unfreeze -> Icons.Default.PlayArrow
        FrostDetailActionKind.Launch -> Icons.AutoMirrored.Filled.OpenInNew
        FrostDetailActionKind.More -> Icons.Default.MoreVert
        FrostDetailActionKind.AddTags -> Icons.AutoMirrored.Filled.Label
        FrostDetailActionKind.RemoveTags -> Icons.AutoMirrored.Filled.LabelOff
        FrostDetailActionKind.Remove -> Icons.Default.DeleteOutline
        else -> Icons.Default.Info
    }
    SpringSurface(onClick = action.onClick, enabled = action.enabled, modifier = modifier.semantics { role = Role.Button },
        shape = RoundedCornerShape(18.dp), color = container, contentColor = ink) {
        if (vertical) {
            Column(Modifier.heightIn(min = 76.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                Icon(icon, null, Modifier.size(22.dp))
                Text(action.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        } else {
            val center = action.kind == FrostDetailActionKind.Freeze || action.kind == FrostDetailActionKind.Unfreeze
            Row(Modifier.heightIn(min = 50.dp).padding(horizontal = 15.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp, if (center) Alignment.CenterHorizontally else Alignment.Start)) {
                Icon(icon, null, Modifier.size(21.dp))
                Column {
                    Text(action.title, style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (center) FontWeight.Bold else FontWeight.Medium)
                    action.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun frostActiveColors(): Pair<Color, Color> =
    if (LocalBifrostWallpaperColors.current)
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    else if (MaterialTheme.colorScheme.background.luminance() < 0.4f)
        Color(0xFFC0DDB9) to Color(0xFF0D2311)
    else Color(0xFFD5EBD0) to Color(0xFF15321B)
