package com.symbiux.memory

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.symbiux.memory.ui.MemoryApp
import com.symbiux.memory.ui.MemoryViewModel

// Single activity for Memory. Extends FragmentActivity so BiometricPrompt works cleanly.
// Automatically requests the highest native-resolution refresh rate (90Hz / 120Hz+) supported by the device.
class MainActivity : FragmentActivity() {

    private val viewModel: MemoryViewModel by viewModels {
        val app = application as MemoryApplication
        MemoryViewModel.Factory(app, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyHighestRefreshRate()
        setContent {
            MemoryApp(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighestRefreshRate()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyHighestRefreshRate()
    }

    private fun applyHighestRefreshRate() {
        runCatching {
            val activeDisplay = getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)
                ?: return
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: return
            if (bestMode.refreshRate > 60f) {
                val lp: WindowManager.LayoutParams = window.attributes
                if (lp.preferredDisplayModeId != bestMode.modeId) {
                    lp.preferredDisplayModeId = bestMode.modeId
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        lp.preferredRefreshRate = bestMode.refreshRate
                    }
                    window.attributes = lp
                }
            }
        }
    }
}
