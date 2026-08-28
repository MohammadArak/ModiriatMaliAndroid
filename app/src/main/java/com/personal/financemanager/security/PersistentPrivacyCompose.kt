
package com.personal.financemanager.security

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private class PersistentAmountState(
    private val preferences: PrivacyPreferences,
) : MutableState<Boolean> {
    private var backing by mutableStateOf(preferences.hideAmounts)

    override var value: Boolean
        get() = backing
        set(value) {
            backing = value
            preferences.hideAmounts = value
        }

    override operator fun component1(): Boolean = value

    override operator fun component2(): (Boolean) -> Unit = { value = it }

    fun refresh() { backing = preferences.hideAmounts }
}

/** Makes the existing dashboard visibility toggle survive process death and settings changes. */
@Composable
fun rememberPersistentAmountVisibility(): MutableState<Boolean> {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) { PrivacyPreferences.get(context) }
    val state = remember(preferences) { PersistentAmountState(preferences) }
    DisposableEffect(preferences) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "hide_amounts") state.refresh()
        }
        preferences.registerListener(listener)
        onDispose { preferences.unregisterListener(listener) }
    }
    return state
}
