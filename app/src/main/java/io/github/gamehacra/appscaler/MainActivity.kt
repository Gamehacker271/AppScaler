package io.github.gamehacra.appscaler

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.gamehacra.appscaler.ui.AppScalerScreen
import io.github.gamehacra.appscaler.ui.AppScalerViewModel
import io.github.gamehacra.appscaler.ui.theme.AppScalerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppScalerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppScalerTheme {
                AppScalerScreen(viewModel = viewModel)
            }
        }
    }
}
