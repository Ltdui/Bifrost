package dev.pranav.applock.features.lockscreen.ui

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel

/** Retain only in RAM across recreation of this one prompt. Never use SavedStateHandle for a PIN. */
internal class PinPromptSession : ViewModel() {
    val digits = mutableStateOf("")
    val requestClaim = LockRequestClaim()

    fun clear() { digits.value = "" }

    override fun onCleared() { clear() }
}
