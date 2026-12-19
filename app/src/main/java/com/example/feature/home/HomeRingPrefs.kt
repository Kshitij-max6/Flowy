package com.example.feature.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Size of the spending ring on Home, in dp. It lives in a tiny preferences file (not the main
 * database), so changing it needs no migration, and both Home and Customize Home see the same
 * value live: the slider updates [sizeDp] as you drag and saves it when you let go.
 */
object HomeRingPrefs {
    /** The ring's original size, before the premium redesign. */
    const val DEFAULT_SIZE = 224f
    const val MIN_SIZE = 150f
    const val MAX_SIZE = 280f

    private const val PREFS = "flowly_home_prefs"
    private const val KEY_RING_SIZE = "ring_size_dp"

    var sizeDp by mutableStateOf(DEFAULT_SIZE)
        private set

    private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Reads the saved size once per app run. Safe to call from any composable. */
    fun load(context: Context) {
        if (loaded) return
        sizeDp = prefs(context).getFloat(KEY_RING_SIZE, DEFAULT_SIZE).coerceIn(MIN_SIZE, MAX_SIZE)
        loaded = true
    }

    /** Live update while the slider moves (not saved yet). */
    fun preview(value: Float) {
        sizeDp = value.coerceIn(MIN_SIZE, MAX_SIZE)
    }

    /** Saves the current size. */
    fun persist(context: Context) {
        prefs(context).edit().putFloat(KEY_RING_SIZE, sizeDp).apply()
    }

    fun reset(context: Context) {
        sizeDp = DEFAULT_SIZE
        persist(context)
    }
}
