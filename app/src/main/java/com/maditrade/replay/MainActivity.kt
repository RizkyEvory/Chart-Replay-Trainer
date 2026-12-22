package com.maditrade.replay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maditrade.replay.ui.ReplayViewModel
import com.maditrade.replay.ui.nav.ReplayNavHost
import com.maditrade.replay.ui.theme.ReplayTrainerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ReplayApp).container

        setContent {
            ReplayTrainerTheme {
                val vm: ReplayViewModel = viewModel(
                    factory = ReplayViewModel.Factory(
                        repository = container.repository,
                        preferences = container.preferences,
                        keyVault = container.keyVault
                    )
                )
                ReplayNavHost(viewModel = vm)
            }
        }
    }
}
