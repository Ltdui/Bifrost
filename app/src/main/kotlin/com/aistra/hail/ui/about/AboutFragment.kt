package com.aistra.hail.ui.about

import dev.pranav.appintro.motion.SpringTextButton
import dev.pranav.appintro.motion.SpringSurface

import com.aistra.hail.ui.theme.frostPageColor

import com.aistra.hail.ui.main.frostTopScrollFade
import com.aistra.hail.ui.main.frostBottomContentSpace
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.HailData
import com.aistra.hail.ui.main.MainFragment
import com.aistra.hail.ui.main.frostComposeSwipe
import com.aistra.hail.ui.theme.AppTheme
import com.aistra.hail.utils.HPackages
import com.aistra.hail.utils.HUI
import com.aistra.hail.ui.motion.SpringDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import java.text.DateFormat
import java.util.Date

private const val GPL_URL = "https://www.gnu.org/licenses/gpl-3.0.html"
private const val ISSUES_URL = HailData.URL_GITHUB + "/issues"
private const val UPSTREAM_FDROID_URL = "https://f-droid.org/packages/com.aistra.hail/"

class AboutFragment : MainFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            val installTime = HPackages.getUnhiddenPackageInfoOrNull(app.packageName)?.firstInstallTime
            setContent { AppTheme { AboutScreen(installTime, Modifier.frostComposeSwipe(activity, R.id.nav_about)) } }
        }

    @Preview(showBackground = true)
    @Composable
    fun PreviewAboutScreen() = AppTheme { AboutScreen(System.currentTimeMillis()) }

    @Composable
    private fun AboutScreen(installTime: Long?, modifier: Modifier = Modifier) {
        var openCredits by rememberSaveable { mutableStateOf(false) }
        var openSource by rememberSaveable { mutableStateOf(false) }
        if (openCredits) LicenseDialog { openCredits = false }
        if (openSource) OpenSourceDialog { openSource = false }
        val scroll = rememberScrollState()
        Surface(color = frostPageColor(), contentColor = MaterialTheme.colorScheme.onBackground, modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.fillMaxSize().frostTopScrollFade { scroll.value.toFloat() }.verticalScroll(scroll),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(23.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(76.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_launcher_background),
                                    contentDescription = null,
                                    modifier = Modifier.size(76.dp),
                                    tint = androidx.compose.ui.graphics.Color.Unspecified,
                                )
                                Icon(
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = null,
                                    modifier = Modifier.size(76.dp),
                                    tint = androidx.compose.ui.graphics.Color.Unspecified,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            HailData.VERSION,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(Modifier.height(12.dp + frostBottomContentSpace()))
                        Text(
                            stringResource(R.string.frost_about_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 360.dp),
                        )
                    }

                    AboutItem(Icons.Outlined.Balance, R.string.frost_about_open_source,
                        stringResource(R.string.frost_about_license_caption)) { openSource = true }
                    AboutItem(Icons.Outlined.Code, R.string.frost_about_repository,
                        HailData.URL_GITHUB.removePrefix("https://"), external = true) {
                        HUI.openLink(HailData.URL_GITHUB)
                    }
                    AboutItem(Icons.Outlined.Download, R.string.frost_about_releases,
                        stringResource(R.string.frost_about_releases_caption), external = true) {
                        HUI.openLink(HailData.URL_RELEASES)
                    }
                    AboutItem(Icons.Outlined.BugReport, R.string.frost_about_report,
                        stringResource(R.string.frost_about_report_caption), external = true) {
                        HUI.openLink(ISSUES_URL)
                    }
                    AboutItem(Icons.Outlined.FavoriteBorder, R.string.frost_about_credits,
                        stringResource(R.string.frost_about_credits_caption)) { openCredits = true }

                    Text(
                        stringResource(R.string.frost_about_community),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 2.dp, top = 12.dp).semantics { heading() },
                    )
                    AboutItem(Icons.AutoMirrored.Filled.Send, R.string.action_telegram, external = true) {
                        HUI.openLink(HailData.URL_TELEGRAM)
                    }
                    AboutItem(Icons.Outlined.Group, R.string.action_qq, external = true) {
                        HUI.openLink(HailData.URL_QQ)
                    }
                    AboutItem(Icons.Outlined.LocalMall, R.string.action_fdroid, external = true) {
                        HUI.openLink(UPSTREAM_FDROID_URL)
                    }
                    AboutItem(Icons.Outlined.Translate, R.string.action_translate, external = true) {
                        HUI.openLink(HailData.URL_TRANSLATE)
                    }
                    AboutItem(Icons.Outlined.CardGiftcard, R.string.action_donate, onClick = ::openDonateDialog)
                    AboutItem(Icons.Outlined.Info, R.string.frost_about_why_free, external = true) {
                        HUI.openLink(HailData.URL_WHY_FREE_SOFTWARE)
                    }
                    if (installTime != null && installTime > 0L) {
                        val formatted = remember(installTime) { DateFormat.getDateInstance().format(Date(installTime)) }
                        AboutItem(Icons.Outlined.InstallMobile, R.string.label_time, formatted) {
                            HUI.showToast("\uD83E\uDD76\uD83D\uDCA8\uD83D\uDC09")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    @Composable
    private fun AboutItem(
        icon: ImageVector,
        @StringRes title: Int,
        description: String? = null,
        external: Boolean = false,
        onClick: () -> Unit,
    ) {
        SpringSurface(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    if (description != null) {
                        Text(description, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Icon(
                    if (external) Icons.AutoMirrored.Outlined.OpenInNew else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    @Composable
    private fun OpenSourceDialog(onDismiss: () -> Unit) = AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.frost_about_open_source)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.frost_about_license_caption))
                Text(stringResource(R.string.frost_about_copyright))
            }
        },
        confirmButton = {
            SpringTextButton(onClick = { HUI.openLink(GPL_URL) }) {
                Text(stringResource(R.string.frost_about_view_license))
            }
        },
        dismissButton = { SpringTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) } },
    )

    @Composable
    private fun LicenseDialog(onDismiss: () -> Unit) = AlertDialog(
        title = { Text(text = stringResource(R.string.frost_about_credits)) },
        text = {
            val entries = remember {
                resources.openRawResource(R.raw.licenses).bufferedReader().useLines { lines ->
                    lines.filter(String::isNotBlank).map { it.substringBefore(": ") to it.substringAfter(": ") }.toList()
                }
            }
            val primary = MaterialTheme.colorScheme.primary
            SelectionContainer {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.frost_about_copyright))
                    Text(
                        buildAnnotatedString {
                            entries.forEachIndexed { index, (label, url) ->
                                if (index > 0) append("\n\n")
                                withLink(LinkAnnotation.Url(url, TextLinkStyles(style = SpanStyle(color = primary)))) {
                                    append(label)
                                }
                            }
                        },
                    )
                }
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = { SpringTextButton(onClick = onDismiss) { Text(text = stringResource(android.R.string.ok)) } },
    )

    private fun openDonateDialog() {
        SpringDialogBuilder(activity).setTitle(R.string.title_donate)
            .setSingleChoiceItems(R.array.donate_payment_entries, 0) { dialog, which ->
                dialog.dismiss()
                when (which) {
                    0 -> if (HUI.openLink(HailData.URL_ALIPAY_API).not()) {
                        HUI.openLink(HailData.URL_ALIPAY)
                    }

                    1 -> SpringDialogBuilder(activity).setTitle(R.string.title_donate)
                        .setView(ShapeableImageView(activity).apply {
                            val padding = resources.getDimensionPixelOffset(R.dimen.padding_large)
                            setPadding(0, padding, 0, padding)
                            setImageResource(R.mipmap.qr_wechat)
                        }).setPositiveButton(R.string.donate_wechat_scan) { _, _ ->
                            app.packageManager.getLaunchIntentForPackage("com.tencent.mm")?.let {
                                it.putExtra("LauncherUI.From.Scaner.Shortcut", true)
                                startActivity(it)
                            } ?: HUI.showToast(R.string.app_not_installed)
                        }.setNegativeButton(android.R.string.cancel, null).show()

                    2 -> SpringDialogBuilder(activity).setTitle(R.string.title_donate)
                        .setMessage(R.string.donate_bilibili_msg)
                        .setPositiveButton(R.string.donate_bilibili_space) { _, _ ->
                            HUI.openLink(HailData.URL_BILIBILI)
                        }.setNegativeButton(R.string.donate_bilibili_cancel, null).show()

                    3 -> HUI.openLink(HailData.URL_LIBERAPAY)
                    4 -> HUI.openLink(HailData.URL_PAYPAL)
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }
}
