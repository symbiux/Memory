package com.symbiux.memory

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.symbiux.memory.ui.MemoryApp
import com.symbiux.memory.ui.MemoryViewModel

// Single activity for Memory. Compose handles every screen edge-to-edge.
class MainActivity : ComponentActivity() {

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
