package com.aistra.hail.ui.main

import dev.pranav.applock.ui.theme.BifrostGlass
import dev.pranav.applock.ui.theme.BifrostPalette
import dev.pranav.applock.R as LockR

import android.os.Bundle
import android.content.Intent
import android.content.SharedPreferences
import android.view.Menu
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import android.graphics.Rect
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.SeekBar
import android.widget.ImageView
import android.provider.Settings
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.animation.ValueAnimator
import android.view.accessibility.AccessibilityManager
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.graphics.ColorUtils
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavOptions
import androidx.compose.ui.platform.ComposeView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isGone
import kotlin.math.abs
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.view.ViewCompat
import androidx.preference.PreferenceManager
import com.google.android.material.color.MaterialColors
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.MenuCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.appcompat.widget.Toolbar
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.fragment.NavHostFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.aistra.hail.R
import com.aistra.hail.app.HailData
import com.aistra.hail.databinding.ActivityMainBinding
import com.aistra.hail.extensions.*
import com.aistra.hail.utils.HPolicy
import com.aistra.hail.utils.HUI
import com.aistra.hail.utils.SuiteEntrypoints
import com.google.android.material.appbar.AppBarLayout
import com.aistra.hail.ui.motion.SpringDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton

class MainActivity : AppCompatActivity(), NavController.OnDestinationChangedListener {
    // Only Freeze's single XML row type. Activity scope guarantees theme/config
    // consistency and avoids retaining old Fragments or a Compose dashboard.
    internal val freezeRowPool = androidx.recyclerview.widget.RecyclerView.RecycledViewPool().apply {
        setMaxRecycledViews(0, 24)
    }
    private var diagnostics: FrostFrameDiagnostics? = null
    private lateinit var hostNavController: NavController
    private lateinit var pageFragments: FragmentManager
    private var pageSlide: FrostPageSlide? = null
    private val tabRequests = LatestTabRequest()
    private val routeHandoff = RouteHandoff()
    private var lastRouteDestination: Int? = null
    private var renderedHeaderDestination: Int? = null
    private val tabFrame = Choreographer.FrameCallback {
        val request = tabRequests.take() ?: return@FrameCallback
        if (!isDestroyed && !isFinishing && ::hostNavController.isInitialized &&
            request.destination != hostNavController.currentDestination?.id) {
            dispatchPrimary(request.destination, request.movingLeft, request.swipe)
        } else pageSlide?.clear()
    }

    private fun clearTabRequests() {
        tabRequests.clear()
        Choreographer.getInstance().removeFrameCallback(tabFrame)
    }
    private var appCanvas: Int = Color.TRANSPARENT
    internal var frostBackdrop: FrostBackdrop? = null
        private set
    private var glass = false
    private var wallpaper = false
    private fun appearanceChanged() = BifrostGlass.enabled(this) != glass ||
        BifrostPalette.enabled(this) != wallpaper

    private val visualStyleChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if ((key == BifrostGlass.KEY || key == BifrostPalette.KEY) && appearanceChanged()) {
            // Reinflate Views and Compose together after the preference has actually persisted.
            window.decorView.post {
                if (!isFinishing && !isDestroyed && appearanceChanged()) recreate()
            }
        }
    }

    private val pageLifecycle = object : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentViewCreated(fm: FragmentManager, fragment: Fragment, page: View, savedInstanceState: Bundle?) {
            if (!glass && page.background == null) page.setBackgroundColor(appCanvas)
            if (!::hostNavController.isInitialized) return
            val destination = hostNavController.currentDestination as? androidx.navigation.fragment.FragmentNavigator.Destination ?: return
            if (destination.className != fragment.javaClass.name) return
            val ticket = routeHandoff.forDestination(destination.id) ?: return
            applyRouteHeader(destination)
            (fragment as? FrostMotionFragment)?.awaitFirstLayout(page, ticket)
        }

        // Restored/reused destinations can resume without an ordinary new-view callback.
        // Settle any unconsumed ticket using the same current-destination/fragment checks.
        override fun onFragmentResumed(fm: FragmentManager, fragment: Fragment) {
            if (::hostNavController.isInitialized)
                routeHandoff.forDestination(hostNavController.currentDestination?.id)?.let { finishRouteHandoff(fragment, it) }
        }
    }

    internal fun onRouteAnimatorStarted(fragment: Fragment) {
        if (!::hostNavController.isInitialized) return
        val ticket = routeHandoff.forDestination(hostNavController.currentDestination?.id) ?: return
        finishRouteHandoff(fragment, ticket)
    }

    internal fun finishRouteHandoff(fragment: Fragment, ticket: RouteTicket) {
        if (!::pageFragments.isInitialized || pageFragments.primaryNavigationFragment !== fragment ||
            hostNavController.currentDestination?.id != ticket.destination) return
        routeHandoff.complete(ticket)?.let {
            hostNavController.currentDestination?.let(::applyRouteHeader)
            android.os.Trace.beginSection("Bifrost:route-ready")
            try { updateSelectedTab(it) } finally { android.os.Trace.endSection() }
        }
    }

    private fun retirePendingRoute() {
        routeHandoff.cancel()
        if (::pageFragments.isInitialized) {
            (pageFragments.primaryNavigationFragment as? FrostMotionFragment)?.releasePendingEnter()
        }
    }

    private fun NavOptions.Builder.withFadeThrough(movingLeft: Boolean): NavOptions.Builder {
        if (!motionEnabled()) return setEnterAnim(0).setExitAnim(0).setPopEnterAnim(0).setPopExitAnim(0)
        return setEnterAnim(if (movingLeft) R.animator.frost_enter_left else R.animator.frost_enter_right)
            .setExitAnim(if (movingLeft) R.animator.frost_exit_left else R.animator.frost_exit_right)
            .setPopEnterAnim(if (movingLeft) R.animator.frost_enter_right else R.animator.frost_enter_left)
            .setPopExitAnim(if (movingLeft) R.animator.frost_exit_right else R.animator.frost_exit_left)
    }

    internal fun pinHomeHeader(pinned: Boolean) {
        if (::hostNavController.isInitialized && hostNavController.currentDestination?.id == R.id.nav_home)
            configureHeaderScroll(!pinned)
    }

    private fun configureHeaderScroll(enabled: Boolean) {
        if (!::masthead.isInitialized) return
        val lp = masthead.layoutParams as AppBarLayout.LayoutParams
        val flags = if (!enabled) 0 else AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL or
            AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS
        if (lp.scrollFlags != flags) {
            lp.scrollFlags = flags
            masthead.layoutParams = lp
        }
        if (!enabled) appbar.setExpanded(true, false)
    }

    fun openSettingsTab() = navigateTab(R.id.nav_settings)

    fun openHomeTab() = navigateTab(R.id.nav_home)

    fun openFirewallTab() = openFilteredApps(R.id.nav_firewall, com.aistra.hail.ui.apps.FreezeState.NetworkBlocked)

    fun openAppLockTab() = openFilteredApps(R.id.nav_app_lock, com.aistra.hail.ui.apps.FreezeState.Locked)

    fun openSuiteApp(packageName: String) =
        openFrostPanel(R.id.nav_app_details, androidx.core.os.bundleOf("packageName" to packageName, "suiteOrigin" to (hostNavController.currentDestination?.id ?: R.id.nav_apps)))

    fun openSuiteAbout() = openFrostPanel(R.id.nav_about, Bundle())

    override fun onSupportNavigateUp(): Boolean {
        clearTabRequests()
        retirePendingRoute()
        return hostNavController.navigateUp() || super.onSupportNavigateUp()
    }

    private var requestedAppsFilter: com.aistra.hail.ui.apps.FreezeState? = null
    private var requestedAppsDestination: Int? = null
    internal fun consumeAppsFilter(destination: Int): com.aistra.hail.ui.apps.FreezeState? {
        if (requestedAppsDestination != destination) return null
        requestedAppsDestination = null
        return requestedAppsFilter.also { requestedAppsFilter = null }
    }
    fun openAppsTab() = openFilteredApps(R.id.nav_apps, com.aistra.hail.ui.apps.FreezeState.Frozen)
    private fun openFilteredApps(destination: Int, filter: com.aistra.hail.ui.apps.FreezeState) {
        requestedAppsDestination = destination
        requestedAppsFilter = filter
        if (hostNavController.currentDestination?.id == destination) {
            (pageFragments.primaryNavigationFragment as? com.aistra.hail.ui.apps.AppsFragment)?.consumeDashboardFilter()
        } else navigateTab(destination)
    }

    private data class FrostTab(
        val root: LinearLayout, val icon: ImageView, val label: AppCompatTextView,
        val selectedColor: ColorStateList, val normalColor: ColorStateList,
        val selectedRipple: RippleDrawable, val normalRipple: RippleDrawable,
        var renderedSelection: Boolean? = null,
    )
    private val navTabs = mutableMapOf<Int, FrostTab>()
    private var capsuleView: View? = null
    private var capsuleMotion: FrostCapsuleMotion? = null
    private var selectedPrimaryId: Int? = null
    internal fun frostScrollClearance() = if (usesNavigationRail) 0 else dp(FROST_PILL_SCROLL_CLEARANCE_DP)

    private lateinit var mainContent: View
    private data class SwipeStart(val destination: Int, val x: Float, val y: Float, val onPill: Boolean)
    private var swipeStart: SwipeStart? = null
    private var swipeClaimed = false
    private var dragMotionEnabled = false
    private val hitBounds = Rect()
    private val verticalGestureSlop by lazy { android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat() }

    private fun dp(value: Int) = (resources.displayMetrics.density * value + .5f).toInt()
    private var transitionMotionEnabled = true
    private val motionSettings = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            transitionMotionEnabled = Settings.Global.getFloat(contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) > 0f
            if (!motionEnabled()) {
                pageSlide?.clear()
                capsuleMotion?.release()
                if (::pageFragments.isInitialized && ::hostNavController.isInitialized) {
                    val fragment = pageFragments.primaryNavigationFragment
                    val ticket = routeHandoff.forDestination(hostNavController.currentDestination?.id)
                    if (fragment != null && ticket != null) finishRouteHandoff(fragment, ticket)
                    (fragment as? FrostMotionFragment)?.releasePendingEnter()
                }
                moveCapsule(false)
                navTabs.values.forEach { alignTabIcon(it, animate = false) }
            }
        }
    }
    // Animator scale is maintained by the platform; cache the transition setting via
    // its observer rather than issuing Settings reads on every gesture and tab selection.
    internal fun motionEnabled() = ValueAnimator.areAnimatorsEnabled() && transitionMotionEnabled
    private fun touchExploration() = getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    private val tabIds = intArrayOf(R.id.nav_home, R.id.nav_apps, R.id.nav_firewall, R.id.nav_app_lock, R.id.nav_settings)
    private val tabNames = intArrayOf(R.string.title_home, R.string.suite_freeze, R.string.hail_fw_title, R.string.frost_app_lock, R.string.title_settings)
    private val tabIcons = intArrayOf(R.drawable.ic_suite_home, R.drawable.ic_round_frozen, R.drawable.ic_frost_firewall, R.drawable.ic_frost_app_lock, R.drawable.ic_outline_settings)

    private fun isAppsSection(id: Int?) = id == R.id.nav_apps || id == R.id.nav_firewall || id == R.id.nav_app_lock

    private fun navigateTab(id: Int) {
        if (requestedAppsDestination != id) {
            requestedAppsDestination = null
            requestedAppsFilter = null
        }
        val current = hostNavController.currentDestination?.id
        if (current == id) {
            clearTabRequests()
            pageSlide?.clear()
            return
        }
        val from = tabIds.indexOf(current ?: R.id.nav_home).takeIf { it >= 0 } ?: 1
        val towardEnd = tabIds.indexOf(id) > from
        val movingLeft = if (isRtl) !towardEnd else towardEnd
        navigatePrimary(id, movingLeft)
    }

    private fun navigatePrimary(id: Int, movingLeft: Boolean, swipe: Boolean = false) {
        if (requestedAppsDestination != id) {
            requestedAppsDestination = null
            requestedAppsFilter = null
        }
        // One dispatch at the next natural frame boundary, not a timed debounce.
        if (tabRequests.offer(TabRequest(id, movingLeft, swipe))) {
            Choreographer.getInstance().postFrameCallback(tabFrame)
        }
    }

    private fun dispatchPrimary(id: Int, movingLeft: Boolean, swipe: Boolean) {
        if (pageFragments.isStateSaved) { pageSlide?.clear(); return }
        retirePendingRoute()
        val options = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setPopUpTo(hostNavController.graph.findStartDestination().id, false, true)
            .withFadeThrough(movingLeft)
        if (swipe && motionEnabled()) pageSlide?.commit() else pageSlide?.clear()
        android.os.Trace.beginSection("Bifrost:primary-navigation")
        try {
            hostNavController.navigate(id, null, options.build())
        } finally {
            android.os.Trace.endSection()
        }
    }

    internal fun openFrostPanel(id: Int, args: Bundle) {
        clearTabRequests()
        if (hostNavController.currentDestination?.id == id) return
        if (pageFragments.isStateSaved) return
        retirePendingRoute()
        pageSlide?.clear()
        hostNavController.navigate(id, args, NavOptions.Builder().withFadeThrough(!isRtl).build())
    }

    private fun configureCapsule(bar: LinearLayout) {
        capsuleView = bar
        val capsule = FrostCapsuleMotion(
            MaterialColors.getColor(bar, com.google.android.material.R.attr.colorSurfaceContainerHigh),
            MaterialColors.getColor(bar, androidx.appcompat.R.attr.colorPrimary),
            glassEnd = if (glass) ContextCompat.getColor(this, LockR.color.bf_glass_nav_end) else null,
            glassStart = if (glass) ContextCompat.getColor(this, LockR.color.bf_glass_nav_start) else null,
            glassEdge = if (glass) ContextCompat.getColor(this, LockR.color.bf_glass_border) else 0,
        )
        capsuleMotion = capsule
        bar.background = capsule
        bar.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) moveCapsule(false)
        }
        ViewCompat.setAccessibilityPaneTitle(bar, getString(R.string.board_navigation))
        val showLabels = resources.configuration.fontScale <= 1.3f && resources.configuration.screenWidthDp >= 320
        for (i in tabIds.indices) {
            val name = getString(tabNames[i])
            val iconView = ImageView(this).apply {
                setImageResource(tabIcons[i])
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val labelView = AppCompatTextView(this).apply {
                text = name
                textSize = 12f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                visibility = if (showLabels) View.INVISIBLE else View.GONE
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val tab = com.aistra.hail.ui.motion.FrostNavPressView(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumWidth = dp(48)
                minimumHeight = dp(48)
                setPadding(dp(2), 0, dp(2), 0)
                contentDescription = name
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                isFocusable = true
                setOnClickListener { navigateTab(tabIds[i]) }
                addView(iconView, LinearLayout.LayoutParams(dp(24), dp(24)))
                addView(labelView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(3) })
            }
            bar.addView(tab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            val selectedColor = ColorStateList.valueOf(MaterialColors.getColor(tab, com.google.android.material.R.attr.colorOnPrimary))
            val normalColor = ColorStateList.valueOf(MaterialColors.getColor(tab, com.google.android.material.R.attr.colorOnSurface))
            fun ripple(color: Int) = RippleDrawable(
                ColorStateList.valueOf((color and 0x00ffffff) or 0x22000000), null,
                GradientDrawable().apply { cornerRadius = dp(33).toFloat(); setColor(Color.WHITE) })
            val item = FrostTab(tab, iconView, labelView, selectedColor, normalColor,
                ripple(selectedColor.defaultColor), ripple(normalColor.defaultColor))
            navTabs[tabIds[i]] = item
            tab.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                alignTabIcon(item, animate = false)
            }
        }
        updateSelectedTab(selectedPrimaryId ?: hostNavController.currentDestination?.id)
    }

    private fun alignTabIcon(tab: FrostTab, animate: Boolean) {
        val icon = tab.icon
        if (tab.root.height <= 0 || icon.height <= 0) return
        val target = navIconOffset(tab.root.height, icon.top, icon.height,
            tab.renderedSelection == true, tab.label.visibility != View.GONE)
        icon.animate().cancel()
        if (animate && motionEnabled() && icon.translationY != target) {
            icon.animate().translationY(target)
                .setDuration(FrostNavMotion.ENTER_MS)
                .setInterpolator(android.animation.TimeInterpolator { FrostNavMotion.springStep(it) })
                .start()
        } else icon.translationY = target
    }

    private fun moveCapsule(animate: Boolean) {
        val view = navTabs[selectedPrimaryId]?.root ?: return
        if (view.width > 0 && view.height > 0) capsuleMotion?.moveTo(
            Rect(view.left, view.top, view.right, view.bottom), animate && motionEnabled())
    }

    private fun updateSelectedTab(id: Int?) {
        selectedPrimaryId = id
        for ((destination, tab) in navTabs) {
            val view = tab.root
            val selected = destination == id
            if (tab.renderedSelection == selected) continue
            tab.renderedSelection = selected
            view.isSelected = selected
            val foreground = if (selected) tab.selectedColor else tab.normalColor
            tab.label.setTextColor(foreground)
            if (tab.label.visibility != View.GONE) tab.label.visibility = if (selected) View.VISIBLE else View.INVISIBLE
            tab.icon.imageTintList = foreground
            alignTabIcon(tab, animate = true)
            view.background = if (selected) tab.selectedRipple else tab.normalRipple
        }
        moveCapsule(true)
    }

    internal fun canStartFrostSwipe(destination: Int): Boolean =
        ::hostNavController.isInitialized && ::mainContent.isInitialized && destination in tabIds &&
            hostNavController.currentDestination?.id == destination && !touchExploration() &&
            ViewCompat.getRootWindowInsets(mainContent)?.isVisible(WindowInsetsCompat.Type.ime()) != true

    internal fun beginFrostSwipe(destination: Int, dx: Float): Boolean =
        canStartFrostSwipe(destination) &&
            frostSwipeTarget(tabIds.indexOf(destination), tabIds.size, if (dx < 0) -64f else 64f, 0f, isRtl) != null

    internal fun updateFrostSwipe(dxPixels: Float, begin: Boolean = false) {
        if (begin) {
            dragMotionEnabled = motionEnabled()
            if (!dragMotionEnabled) pageSlide?.clear()
        }
        if (dragMotionEnabled) pageSlide?.drag(dxPixels, begin)
    }

    internal fun cancelFrostSwipe() { pageSlide?.release() }

    internal fun completeFrostSwipe(destination: Int, dx: Float, dy: Float): Boolean {
        if (!canStartFrostSwipe(destination)) return false
        val target = frostSwipeTarget(tabIds.indexOf(destination), tabIds.size, dx, dy, isRtl) ?: return false
        navigatePrimary(tabIds[target], dx < 0, swipe = true)
        return true
    }

    private fun View.containsPoint(x: Float, y: Float): Boolean {
        if (!isShown || width <= 0 || height <= 0) return false
        return getGlobalVisibleRect(hitBounds) && hitBounds.contains(x.toInt(), y.toInt())
    }

    private fun hasHorizontalGesture(view: View, x: Float, y: Float): Boolean {
        if (!view.containsPoint(x, y)) return false
        if (view is EditText || view is SeekBar || view is HorizontalScrollView || view is ComposeView ||
            view.canScrollHorizontally(-1) || view.canScrollHorizontally(1)
        ) return true
        if (view is ViewGroup) {
            for (i in view.childCount - 1 downTo 0)
                if (hasHorizontalGesture(view.getChildAt(i), x, y)) return true
        }
        return false
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (!::hostNavController.isInitialized || !::mainContent.isInitialized)
            return super.dispatchTouchEvent(event)
        val density = resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                swipeStart = null
                swipeClaimed = false
                pageSlide?.finishBeforeTouch()
                val tab = hostNavController.currentDestination?.id
                val x = event.rawX
                val y = event.rawY
                val nav = capsuleView?.containsPoint(x, y) == true
                val viewTab = tab == R.id.nav_home || isAppsSection(tab)
                // Full Compose pages arbitrate their own gestures after their child controls.
                if (tab != null && (nav || (viewTab && mainContent.containsPoint(x, y))) && canStartFrostSwipe(tab)) {
                    val edges = ViewCompat.getRootWindowInsets(mainContent)
                        ?.getInsets(WindowInsetsCompat.Type.systemGestures())
                    val edgeStart = maxOf(dp(28), edges?.left ?: 0)
                    val edgeEnd = maxOf(dp(28), edges?.right ?: 0)
                    if (x >= edgeStart && x <= window.decorView.width - edgeEnd)
                        swipeStart = SwipeStart(tab, x, y, nav)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                swipeStart = null
                val claimed = swipeClaimed
                swipeClaimed = false
                if (claimed) { cancelFrostSwipe(); return true }
            }
            MotionEvent.ACTION_MOVE -> swipeStart?.let { (destination, x, y, onPill) ->
                val dx = event.rawX - x
                val dy = event.rawY - y
                if (!swipeClaimed && frostSwipeShouldYield(dx, dy, verticalGestureSlop)) {
                    swipeStart = null
                } else if (swipeClaimed) {
                    updateFrostSwipe(dx)
                    return true
                } else if (abs(dx) >= dp(16) && abs(dx) >= abs(dy) * 1.8f &&
                    (onPill || !hasHorizontalGesture(mainContent, x, y)) &&
                    beginFrostSwipe(destination, dx)
                ) {
                    val cancel = MotionEvent.obtain(event)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    swipeClaimed = true
                    updateFrostSwipe(dx, begin = true)
                    return true
                }
            }
            MotionEvent.ACTION_UP -> {
                val start = swipeStart
                val claimed = swipeClaimed
                swipeStart = null
                swipeClaimed = false
                if (start != null && claimed) {
                    val dx = (event.rawX - start.x) / density
                    val dy = (event.rawY - start.y) / density
                    if (!completeFrostSwipe(start.destination, dx, dy)) cancelFrostSwipe()
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    lateinit var fab: FloatingActionButton
        private set
    private var homeFreezeShortcutOwner: Fragment? = null

    internal fun homeFreezeScrollClearance(): Int = frostScrollClearance() + dp(72)

    internal fun setHomeFreezeShortcut(
        owner: Fragment, action: (() -> Unit)?, onHold: (() -> Unit)? = null
    ) {
        if (action == null) {
            if (homeFreezeShortcutOwner === owner) {
                homeFreezeShortcutOwner = null
                fab.setOnClickListener(null)
                fab.setOnLongClickListener(null)
                fab.isLongClickable = false
                fab.hide()
            }
            return
        }
        if (!owner.isResumed || hostNavController.currentDestination?.id != R.id.nav_home) return
        homeFreezeShortcutOwner = owner
        fab.setOnClickListener {
            if (homeFreezeShortcutOwner === owner && owner.isResumed &&
                hostNavController.currentDestination?.id == R.id.nav_home) action()
        }
        fab.setOnLongClickListener(if (onHold == null) null else View.OnLongClickListener {
            if (homeFreezeShortcutOwner !== owner || !owner.isResumed ||
                hostNavController.currentDestination?.id != R.id.nav_home) return@OnLongClickListener false
            onHold()
            true // Consume the hold; it must not also trigger the short-tap batch.
        })
        fab.isLongClickable = onHold != null
        fab.show()
    }
    lateinit var appbar: AppBarLayout
    private lateinit var masthead: Toolbar
    private var mastheadHeight = 0
    private var mastheadTopPadding = 0
    private var statusInset = 0
    private var statusDestination = R.id.nav_home

    private fun placeStatusInset() {
        if (!::masthead.isInitialized) return
        val insetInToolbar = statusDestination == R.id.nav_home
        val insetInPage = isAppsSection(statusDestination) || statusDestination == R.id.nav_settings
        val toolbarInset = if (insetInToolbar) statusInset else 0
        val fixedInset = if (insetInToolbar || insetInPage) 0 else statusInset
        if (appbar.paddingTop != fixedInset)
            appbar.setPadding(appbar.paddingLeft, fixedInset, appbar.paddingRight, appbar.paddingBottom)
        if (masthead.paddingTop != mastheadTopPadding + toolbarInset)
            masthead.setPadding(masthead.paddingLeft, mastheadTopPadding + toolbarInset,
                masthead.paddingRight, masthead.paddingBottom)
        val height = if (insetInToolbar) mastheadHeight + toolbarInset else 0
        if (masthead.layoutParams.height != height)
            masthead.layoutParams = masthead.layoutParams.apply { this.height = height }
    }
    var usesNavigationRail: Boolean = false
        private set

    private var entryAllowed = false
    private var pendingEntry: Int? = null

    private fun entryDestination(action: String?) = when (action) {
        SuiteEntrypoints.OPEN_FREEZE -> R.id.nav_apps
        SuiteEntrypoints.OPEN_FIREWALL -> R.id.nav_firewall
        SuiteEntrypoints.OPEN_APP_LOCK -> R.id.nav_app_lock
        else -> null
    }

    private fun openPendingEntry() {
        if (!entryAllowed || !::pageFragments.isInitialized || pageFragments.isStateSaved) return
        val destination = pendingEntry ?: return
        pendingEntry = null
        when (destination) {
            R.id.nav_firewall, R.id.nav_app_lock, R.id.nav_apps -> navigateTab(destination)
            else -> navigateTab(destination)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        entryDestination(intent.action)?.let { pendingEntry = it }
    }

    override fun onStart() {
        super.onStart()
        if (com.aistra.hail.BuildConfig.FROST_DIAGNOSTICS)
            diagnostics = FrostFrameDiagnostics(window)
    }

    override fun onStop() {
        diagnostics?.stop()
        diagnostics = null
        super.onStop()
    }

    override fun onPostResume() {
        super.onPostResume()
        com.aistra.hail.utils.InstalledAppsRepository.requestRefresh()
        openPendingEntry()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("unifiedRouteSchema", 2)
        requestedAppsDestination?.let { outState.putInt("sectionPendingDestination", it) }
        requestedAppsFilter?.let { outState.putString("unifiedPendingFilter", it.name) }
        pendingEntry?.let { outState.putInt("bifrost_entry", it) }
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        glass = BifrostGlass.enabled(this)
        wallpaper = BifrostPalette.enabled(this)
        if (wallpaper) {
            theme.applyStyle(com.google.android.material.R.style.ThemeOverlay_Material3_DynamicColors_DayNight, true)
        } else if (glass) {
            setTheme(R.style.Theme_Hail_Glass)
        }
        if (glass) theme.applyStyle(R.style.ThemeOverlay_Hail_GlassSurfaces, true)
        // Previous unified graph may contain incompatible selection/filter state. Do not restore
        // the obsolete transient graph after an update; all persisted app data stays intact.
        val restored = savedInstanceState?.takeIf { it.getInt("unifiedRouteSchema") == 2 }
        super.onCreate(restored)
        if ((application as? dev.pranav.applock.AppLockApplication)?.repositoryReady != true) {
            android.widget.Toast.makeText(this, "App Lock could not initialize; Byfrost cannot safely continue", android.widget.Toast.LENGTH_LONG).show()
            finish()
            return
        }
        requestedAppsDestination = restored?.getInt("sectionPendingDestination")?.takeIf(::isAppsSection)
        requestedAppsFilter = restored?.getString("unifiedPendingFilter")?.let {
            runCatching { com.aistra.hail.ui.apps.FreezeState.valueOf(it) }.getOrNull()
        }
        transitionMotionEnabled = Settings.Global.getFloat(contentResolver,
            Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) > 0f
        runCatching {
            contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.TRANSITION_ANIMATION_SCALE), false, motionSettings)
            contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, motionSettings)
        }
        PreferenceManager.getDefaultSharedPreferences(this)
            .registerOnSharedPreferenceChangeListener(visualStyleChanged)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val binding = initView()
        com.aistra.hail.utils.InstalledAppsRepository.start(applicationContext)
        pendingEntry = if (restored == null) entryDestination(intent.action)
            else restored.getInt("bifrost_entry", View.NO_ID).takeIf { it in tabIds || it == R.id.nav_firewall || it == R.id.nav_app_lock }
        if (!HailData.biometricLogin || BiometricManager.from(this)
                .canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL) != BiometricManager.BIOMETRIC_SUCCESS
        ) {
            entryAllowed = true
            return
        }
        binding.root.isVisible = false
        val biometricPrompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    HUI.showToast(errString)
                    finishAndRemoveTask()
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    binding.root.isVisible = true
                    entryAllowed = true
                    openPendingEntry()
                }
            })
        val promptInfo = BiometricPrompt.PromptInfo.Builder().setTitle(getString(R.string.action_biometric))
            .setSubtitle(getString(R.string.msg_biometric)).setNegativeButtonText(getString(android.R.string.cancel))
            .build()
        biometricPrompt.authenticate(promptInfo)
    }

    private fun initView() = ActivityMainBinding.inflate(layoutInflater).apply {
        usesNavigationRail = navRail != null
        val canvas = MaterialColors.getColor(root, com.google.android.material.R.attr.colorSurface)
        appCanvas = canvas
        val tones = if (glass) intArrayOf(
            ContextCompat.getColor(this@MainActivity, LockR.color.bf_glass_top),
            ContextCompat.getColor(this@MainActivity, LockR.color.bf_glass_mid),
            ContextCompat.getColor(this@MainActivity, LockR.color.bf_glass_bottom),
        ) else intArrayOf(canvas)
        val backdrop = FrostBackdrop(root, tones)
        frostBackdrop = backdrop
        root.background = backdrop.background()
        setContentView(root)
        setSupportActionBar(appBarMain.toolbar)
        fab = appBarMain.fab
        fab.layoutParams = (fab.layoutParams as ViewGroup.MarginLayoutParams).apply {
            if (bottomNav != null) bottomMargin += dp(FROST_PILL_SCROLL_CLEARANCE_DP)
        }
        appbar = appBarMain.appBarLayout
        findViewById<View>(R.id.nav_host_fragment).background = null
        appbar.isLiftOnScroll = false
        appbar.stateListAnimator = null
        appbar.elevation = 0f
        appbar.statusBarForeground = null
        appbar.background = null
        appBarMain.toolbar.background = null
        WindowInsetsControllerCompat(window, root).apply {
            isAppearanceLightStatusBars = ColorUtils.calculateLuminance(canvas) >= 0.179
            isAppearanceLightNavigationBars = isAppearanceLightStatusBars
        }
        if (android.os.Build.VERSION.SDK_INT < 35) {
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.TRANSPARENT
        }
        // Keep system icons visible. Scrollable content passes behind a feathered,
        // shadowless scrim instead of stopping at an opaque divider.
        val statusCover = View(root.context).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            outlineProvider = null // retain drawing order without casting a shadow
            elevation = dp(4).toFloat()
        }
        root.addView(statusCover, ConstraintLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0).apply {
            topToTop = ConstraintLayout.LayoutParams.PARENT_ID
        })
        val statusFadeTail = dp(18)
        val scrim = FrostStatusScrim(backdrop)
        statusCover.background = scrim
        root.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) scrim.update(statusInset)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()).top
            if (top != statusInset) {
                statusInset = top
                statusCover.layoutParams = statusCover.layoutParams.apply {
                    height = if (top > 0) top + statusFadeTail else 0
                }
                scrim.update(top)
                placeStatusInset()
            }
            insets
        }
        mainContent = findViewById(R.id.nav_host_fragment)
        masthead = appBarMain.toolbar
        mastheadHeight = masthead.layoutParams.height
        mastheadTopPadding = masthead.paddingTop
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        pageFragments = navHostFragment.childFragmentManager
        pageSlide = FrostPageSlide { pageFragments.primaryNavigationFragment as? FrostMotionFragment }
        mainContent.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) pageSlide?.clear()
        }
        pageFragments.registerFragmentLifecycleCallbacks(pageLifecycle, false)
        if (!glass) pageFragments.primaryNavigationFragment?.view?.let {
            if (it.background == null) it.setBackgroundColor(canvas)
        }
        val navController = navHostFragment.navController
        hostNavController = navController
        navController.addOnDestinationChangedListener(this@MainActivity)
        val appBarConfiguration = AppBarConfiguration.Builder(
            R.id.nav_home, R.id.nav_apps, R.id.nav_firewall, R.id.nav_app_lock, R.id.nav_settings
        ).build()
        setupActionBarWithNavController(navController, appBarConfiguration)
        bottomNav?.let(::configureCapsule)
        navRail?.also { rail ->
            if (glass) rail.background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@MainActivity, LockR.color.bf_glass_nav_end))
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), ContextCompat.getColor(this@MainActivity, LockR.color.bf_glass_border))
            }
            rail.setupWithNavController(navController)
            rail.setOnItemSelectedListener { item ->
                if (item.itemId !in tabIds) false else { navigateTab(item.itemId); true }
            }
        }

        val isRtl = isRtl
        val baseBarPadding = Rect(appbar.paddingLeft, 0, appbar.paddingRight, appbar.paddingBottom)
        ViewCompat.setOnApplyWindowInsetsListener(appbar) { bar, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            bar.setPadding(baseBarPadding.left + if (!usesNavigationRail || isRtl) safe.left else 0,
                bar.paddingTop, baseBarPadding.right + if (!usesNavigationRail || !isRtl) safe.right else 0,
                baseBarPadding.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        bottomNav?.applyDefaultInsetter { marginRelative(isRtl, start = true, end = true, bottom = true) }
        navRail?.applyDefaultInsetter { paddingRelative(isRtl, start = true, top = true, bottom = true) }
        fab.applyDefaultInsetter { marginRelative(isRtl, end = true, bottom = true) }
    }

    override fun onDestroy() {
        runCatching { contentResolver.unregisterContentObserver(motionSettings) }
        PreferenceManager.getDefaultSharedPreferences(this)
            .unregisterOnSharedPreferenceChangeListener(visualStyleChanged)
        clearTabRequests()
        retirePendingRoute()
        pageSlide?.clear()
        if (::pageFragments.isInitialized) pageFragments.unregisterFragmentLifecycleCallbacks(pageLifecycle)
        capsuleMotion?.release()
        navTabs.values.forEach { it.icon.animate().cancel() }
        super.onDestroy()
        freezeRowPool.clear()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menu?.let { MenuCompat.setGroupDividerEnabled(it, true) }
        return super.onCreateOptionsMenu(menu)
    }

    fun ownerRemoveDialog() {
        SpringDialogBuilder(this).setTitle(R.string.title_remove_owner).setMessage(R.string.msg_remove_owner)
            .setPositiveButton(R.string.action_continue) { _, _ ->
                HPolicy.setOrganizationName()
                HPolicy.removeDeviceOwner()
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    /* override fun onStop() {
        super.onStop()
        if (HailData.biometricLogin) finishAndRemoveTask()
    } */

    private fun applyRouteHeader(destination: NavDestination) {
        if (renderedHeaderDestination == destination.id) return
        renderedHeaderDestination = destination.id
        val ownsHeading = destination.id == R.id.nav_app_details || destination.id == R.id.nav_batch_actions ||
            isAppsSection(destination.id) || destination.id == R.id.nav_settings
        if (::masthead.isInitialized) {
            appbar.setExpanded(true, false)
            configureHeaderScroll(destination.id == R.id.nav_home)
            masthead.setTitleTextAppearance(this, when (destination.id) {
                R.id.nav_home -> R.style.TextAppearance_Hail_BifrostToolbarTitle
                R.id.nav_settings -> R.style.TextAppearance_Hail_FrostToolbarTitle
                else -> com.google.android.material.R.style.TextAppearance_Material3_TitleLarge
            })
            statusDestination = destination.id
            placeStatusInset()
            masthead.importantForAccessibility = if (ownsHeading) android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else android.view.View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        }
        if (isAppsSection(destination.id) || destination.id == R.id.nav_about) {
            masthead.post {
                if (hostNavController.currentDestination?.id == destination.id && supportActionBar?.title == destination.label)
                    supportActionBar?.title = ""
            }
        }
    }

    override fun onDestinationChanged(
        controller: NavController, destination: NavDestination, arguments: Bundle?
    ) {
        val selected = when (destination.id) {
            R.id.nav_about -> R.id.nav_settings
            R.id.nav_app_details -> arguments?.getInt("suiteOrigin", R.id.nav_apps) ?: R.id.nav_apps
            R.id.nav_batch_actions -> R.id.nav_apps
            else -> destination.id
        }
        if (lastRouteDestination != null && lastRouteDestination != destination.id &&
            lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) && motionEnabled()) {
            routeHandoff.begin(destination.id, selected)
        } else if (routeHandoff.forDestination(destination.id) == null) {
            routeHandoff.cancel()
            updateSelectedTab(selected)
        }
        lastRouteDestination = destination.id
        capsuleView?.visibility = View.VISIBLE
        if (routeHandoff.forDestination(destination.id) == null) applyRouteHeader(destination)
        if (destination.id != R.id.nav_home) {
            homeFreezeShortcutOwner = null
            fab.setOnClickListener(null)
            fab.setOnLongClickListener(null)
            fab.isLongClickable = false
            fab.hide()
        }
    }
}