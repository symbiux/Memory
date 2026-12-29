package com.symbiux.memory

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.symbiux.memory.ui.MemoryApp
import com.symbiux.memory.ui.MemoryViewModel

// Single activity for Memory. Extends FragmentActivity so BiometricPrompt works cleanly.
class MainActivity : FragmentActivity() {

    private val viewModel: MemoryViewModel by viewModels {
        val app = application as MemoryApplication
        MemoryViewModel.Factory(app, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MemoryApp(viewModel = viewModel)
        }
    }
}
