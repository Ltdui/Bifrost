package dev.pranav.applock.features.lockscreen.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.pranav.applock.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Presentation-only identity; the icon resolves asynchronously to a stable footprint. */
@Composable
internal fun ProtectedAppIdentity(
    packageName: String?,
    appName: String?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val manager = LocalContext.current.applicationContext.packageManager
    val iconSize = if (compact) 36.dp else 50.dp
    val iconPixels = with(LocalDensity.current) { iconSize.roundToPx() }.coerceAtLeast(1)
    val icon by produceState<ImageBitmap?>(null, packageName, iconPixels) {
        value = null
        if (!packageName.isNullOrBlank()) {
            value = withContext(Dispatchers.IO) {
                try {
                    manager.getApplicationIcon(packageName)
                        .toBitmap(width = iconPixels, height = iconPixels)
                        .asImageBitmap()
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                } catch (_: RuntimeException) {
                    null
                }
            }
        }
    }
    val c = MaterialTheme.colorScheme
    Surface(modifier = modifier, shape = RoundedCornerShape(32.dp),
        color = c.surfaceContainerHigh, contentColor = c.onSurface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = if (compact) 12.dp else 16.dp,
            vertical = if (compact) 9.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = CircleShape, color = c.surface, modifier = Modifier.size(iconSize)) {
                Box(contentAlignment = Alignment.Center) {
                    val bitmap = icon
                    if (bitmap != null) Image(bitmap, null, Modifier.size(iconSize))
                    else Icon(Icons.Outlined.Lock, null, Modifier.size(iconSize * .5f), tint = c.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(appName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.this_app),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.SemiBold, fontSize = if (compact) 16.sp else 18.sp,
                        letterSpacing = 0.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.lock_identity_verify), style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.SansSerif, letterSpacing = 0.sp), color = c.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Surface(shape = CircleShape, color = c.primaryContainer, contentColor = c.onPrimaryContainer,
                modifier = Modifier.size(if (compact) 30.dp else 36.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.VerifiedUser, null, Modifier.size(20.dp)) }
            }
        }
    }
}
