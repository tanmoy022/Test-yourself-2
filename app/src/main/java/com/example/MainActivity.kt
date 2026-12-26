package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.TestYourselfNavApp
import com.example.ui.theme.TestYourselfTheme
import com.example.ui.viewmodel.AppViewModelFactory
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as TestYourselfApp).container
        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = AppViewModelFactory(appContainer)
            )
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
            TestYourselfTheme(themeMode = themeMode) {
                TestYourselfNavApp(
                    container = appContainer,
                    mainViewModel = mainViewModel
                )
            }
        }
    }
}
