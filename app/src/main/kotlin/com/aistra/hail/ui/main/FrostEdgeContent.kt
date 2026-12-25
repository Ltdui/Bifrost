package com.aistra.hail.ui.main

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal const val FROST_PILL_SCROLL_CLEARANCE_DP = 84

@Composable
internal fun frostBottomContentSpace(): Dp {
    var context: Context? = LocalContext.current
    while (context is ContextWrapper && context !is MainActivity && context.baseContext !== context)
        context = context.baseContext
    val host = context as? MainActivity
    return WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        (if (host?.usesNavigationRail == false) FROST_PILL_SCROLL_CLEARANCE_DP.dp else 0.dp)
}


/** The inset belongs to the moving header, not the fixed page viewport. */
@Composable
internal fun frostTopHeaderSpace(): Dp =
    WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
