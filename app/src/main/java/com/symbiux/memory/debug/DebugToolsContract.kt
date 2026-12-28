package com.symbiux.memory.debug

import androidx.compose.runtime.Composable

// Bridge so the Settings screen can show debug-only tools in debug builds
// while release builds compile with zero debug screens or Nearby code.
interface DebugToolsContract {
    val isAvailable: Boolean

    @Composable
    fun NearbyTestScreen(onBack: () -> Unit, onMessage: (String) -> Unit)
}
