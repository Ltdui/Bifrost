package com.aistra.hail.ui.main

import androidx.fragment.app.Fragment

abstract class MainFragment : FrostMotionFragment() {
    protected val activity: MainActivity get() = requireActivity() as MainActivity
}