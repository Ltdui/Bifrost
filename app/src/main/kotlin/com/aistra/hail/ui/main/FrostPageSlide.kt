package com.aistra.hail.ui.main

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.view.View

/** Bounded live drag preview: only translationX, no bitmap/canvas/overlay allocation. */
internal class FrostPageSlide(private val current: () -> FrostMotionFragment?) {
    private var page: View? = null
    private var animator: ValueAnimator? = null
    private var dragging = false

    fun drag(dx: Float, begin: Boolean) {
        if (begin) {
            clear()
            val fragment = current() ?: return
            if (fragment.isRouteAnimating) return
            page = fragment.view?.takeIf { it.isShown } ?: return
            dragging = true
        }
        if (!dragging) return
        val v = page ?: return
        v.translationX = FrostNavMotion.dragOffset(dx, v.resources.displayMetrics.density)
    }

    fun release() {
        if (!dragging) return
        dragging = false
        val v = page ?: return
        if (!ValueAnimator.areAnimatorsEnabled()) { clear(); return }
        val from = v.translationX
        val next = ValueAnimator.ofFloat(from, 0f).apply {
            duration = FrostNavMotion.ENTER_MS
            interpolator = TimeInterpolator { FrostNavMotion.springStep(it) }
            addUpdateListener { v.translationX = it.animatedValue as Float }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) {
                        animator = null
                        page = null
                        v.translationX = 0f
                    }
                }
            })
        }
        animator = next
        next.start()
    }

    /** Transfer the current drag offset to FragmentManager's outgoing animator. */
    fun commit() {
        if (!dragging) { clear(); return }
        dragging = false
        page = null
    }

    fun finishBeforeTouch() {
        if (animator != null) clear()
    }

    fun clear() {
        val previous = animator
        animator = null
        previous?.cancel()
        page?.translationX = 0f
        page = null
        dragging = false
    }
}
