// Single activity hosting the Compose app.
package com.travelos.india

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.travelos.india.ui.AppRoot
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.theme.TosTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val light = viewModel.state.light
            LaunchedEffect(light) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (light) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            TosTheme(light = light, accent = viewModel.state.accent) {
                AppRoot(viewModel)
            }
        }
    }
}
