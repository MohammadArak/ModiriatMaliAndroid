package com.personal.financemanager.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Device-local review decisions; hashed snapshots only, not financial records. */
internal class DuplicateReviewStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("duplicate_review", Context.MODE_PRIVATE)
    private val keys = MutableStateFlow(preferences.getStringSet("kept_both", emptySet()).orEmpty().toSet())
    val keptBoth = keys.asStateFlow()
    @Synchronized fun keepBoth(candidate: DuplicateCandidate) {
        val updated = (keys.value + candidate.decisionKey).toList().takeLast(5000).toSet()
        check(preferences.edit().putStringSet("kept_both", updated).commit())
        keys.value = updated
    }
    @Synchronized fun reset() {
        check(preferences.edit().remove("kept_both").commit())
        keys.value = emptySet()
    }
}
