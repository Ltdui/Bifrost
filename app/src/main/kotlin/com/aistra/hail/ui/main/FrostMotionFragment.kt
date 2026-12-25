package com.aistra.hail.ui.main

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.view.View
import androidx.fragment.app.Fragment
import androidx.core.view.OneShotPreDrawListener
import androidx.core.view.doOnPreDraw
import com.aistra.hail.R

/**
 * FragmentManager owns lifecycle and cancellation. One opaque incoming page
 * animates; the outgoing page retires immediately. No screenshot, overlay or alpha-zero seam.
 */
abstract class FrostMotionFragment : Fragment() {
    private var routeMotion: Animator? = null
    private var readiness: OneShotPreDrawListener? = null
    private var heldTicket: RouteTicket? = null
    private var layoutPage: View? = null
    private var layoutListener: View.OnLayoutChangeListener? = null

    /** Native SpecialEffectsController retains the old view until the new hierarchy is
     * measured and laid out. The trigger is pre-draw, not a millisecond timer. */
    internal fun awaitFirstLayout(page: View, ticket: RouteTicket) {
        releasePendingEnter()
        postponeEnterTransition()
        heldTicket = ticket
        fun waitForPreDraw() {
            val drawHost = page.parent as? View ?: page
            readiness = drawHost.doOnPreDraw {
                readiness = null
                if (heldTicket == ticket) {
                    heldTicket = null
                    startPostponedEnterTransition()
                }
            }
        }
        if (page.isLaidOut && page.width > 0 && page.height > 0) {
            waitForPreDraw()
        } else {
            // The parent may already be laid out while the incoming page has
            // never been measured. Do not release on an unrelated parent frame.
            layoutPage = page
            layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (heldTicket == ticket && page.width > 0 && page.height > 0) {
                    removeLayoutListener()
                    waitForPreDraw()
                }
            }.also(page::addOnLayoutChangeListener)
        }
    }

    private fun removeLayoutListener() {
        layoutListener?.let { layoutPage?.removeOnLayoutChangeListener(it) }
        layoutPage = null
        layoutListener = null
    }

    internal fun releasePendingEnter() {
        removeLayoutListener()
        readiness?.removeListener()
        readiness = null
        if (heldTicket != null) {
            heldTicket = null
            startPostponedEnterTransition()
        }
    }

    override fun onStop() {
        releasePendingEnter()
        super.onStop()
    }

    internal val isRouteAnimating get() = routeMotion?.isRunning == true

    override fun onCreateAnimator(transit: Int, enter: Boolean, nextAnim: Int): Animator? {
        val direction = when (nextAnim) {
            R.animator.frost_enter_left, R.animator.frost_exit_left -> -1
            R.animator.frost_enter_right, R.animator.frost_exit_right -> 1
            else -> return super.onCreateAnimator(transit, enter, nextAnim)
        }
        val page = view ?: return super.onCreateAnimator(transit, enter, nextAnim)
        // Root-to-root alpha fades made both pages transparent, and kept a paused Lock
        // route over the incoming content. Only the new route animates. The exit effect
        // is a visually inert, minimum seekable effect, avoiding a second visible motion layer.
        if (!enter) {
            routeMotion?.cancel()
            page.translationX = 0f
            page.alpha = 1f
            return ObjectAnimator.ofFloat(page, View.ALPHA, 1f).apply { duration = FrostNavMotion.EXIT_MS }
        }
        val duration = FrostNavMotion.ENTER_MS
        val distance = FrostNavMotion.DISTANCE_DP * page.resources.displayMetrics.density * direction
        val host = activity as? MainActivity
        if (!ValueAnimator.areAnimatorsEnabled() || host?.motionEnabled() == false) {
            page.translationX = 0f
            page.alpha = 1f
            // A nonzero no-op is necessary even with reduced motion because
            // FragmentManager may seek a saved transition during predictive back.
            return ObjectAnimator.ofFloat(page, View.ALPHA, 1f).apply {
                this.duration = FrostNavMotion.SAFE_SEEK_DURATION_MS
            }
        }
        val previous = routeMotion
        val fromX = if (previous?.isRunning == true) page.translationX else -distance
        previous?.cancel()
        // A full Compose/View hierarchy with fractional alpha can require an
        // offscreen composition layer even at .96. Keep the page opaque and move
        // only its RenderNode transform; the persistent shell supplies the edge.
        page.alpha = FrostNavMotion.ENTRY_OPACITY
        return ObjectAnimator.ofFloat(page, View.TRANSLATION_X, fromX, 0f).apply {
            this.duration = duration
            interpolator = TimeInterpolator { FrostNavMotion.springStep(it) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    routeMotion = animation
                    // Same frame clock as incoming page, not the preceding pre-draw.
                    host?.onRouteAnimatorStarted(this@FrostMotionFragment)
                }
                override fun onAnimationEnd(animation: Animator) {
                    if (routeMotion === animation) {
                        routeMotion = null
                        page.translationX = 0f
                        page.alpha = 1f
                    }
                }
            })
        }
    }

    override fun onDestroyView() {
        releasePendingEnter()
        routeMotion?.cancel()
        routeMotion = null
        super.onDestroyView()
    }
}
