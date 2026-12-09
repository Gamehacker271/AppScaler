package io.github.gamehacra.appscaler

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.gamehacra.appscaler.data.LocaleHelper
import io.github.gamehacra.appscaler.ui.AppScalerScreen
import io.github.gamehacra.appscaler.ui.AppScalerViewModel
import io.github.gamehacra.appscaler.ui.theme.AppScalerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppScalerViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppScalerTheme {
                AppScalerScreen(
                    viewModel = viewModel,
                    onLanguageSelected = { tag ->
                        LocaleHelper.applyLanguage(this, tag)
                        viewModel.setSelectedLanguageTag(tag)
                        recreate()
                    }
                )
            }
        }
    }
}
