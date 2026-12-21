package com.crqch.gitgut.widget

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-process invalidation signal. Glance sessions stay alive for ~45 seconds after an update; a
 * refresh worker or config save bumps this tick so active widget compositions reload from disk
 * immediately instead of waiting for the session to expire.
 */
object WidgetEvents {
    private val _tick = MutableStateFlow(0L)
    val tick: StateFlow<Long> = _tick.asStateFlow()

    fun bump() {
        _tick.update { it + 1 }
    }
}
