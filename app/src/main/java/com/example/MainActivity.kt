package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import com.example.ui.screens.AppErrorScreen
import com.example.ui.screens.HouseDesignerApp
import com.example.ui.theme.HouseDesignerTheme
import com.example.ui.viewmodel.HouseDesignerViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }

        setContent {
            HouseDesignerTheme {
                var retryAttempt by remember { mutableIntStateOf(0) }
                val startupResult = remember(retryAttempt) {
                    runCatching {
                        ViewModelProvider(
                            this@MainActivity,
                            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
                        )[HouseDesignerViewModel::class.java]
                    }
                }

                val vm = startupResult.getOrNull()
                if (vm != null) {
                    HouseDesignerApp(viewModel = vm)
                } else {
                    val err = startupResult.exceptionOrNull()
                    AppErrorScreen(
                        title = "Unable to Initialize 3D House Designer",
                        message = err?.localizedMessage ?: err?.javaClass?.simpleName ?: "Unexpected startup error occurred.",
                        onRetry = { retryAttempt++ },
                        onResetDefault = { retryAttempt++ }
                    )
                }
            }
        }
    }
}
