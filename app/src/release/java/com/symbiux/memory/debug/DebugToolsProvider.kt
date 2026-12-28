package com.symbiux.memory.debug

import androidx.compose.runtime.Composable

// Release build stub: debug tools are completely excluded from release APKs.
object DebugToolsProvider : DebugToolsContract {
    override val isAvailable: Boolean = false

    @Composable
    override fun NearbyTestScreen(onBack: () -> Unit, onMessage: (String) -> Unit) {
        // Nothing rendered in release builds.
    }
}
