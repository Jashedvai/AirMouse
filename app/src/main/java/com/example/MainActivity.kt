package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AirMouseApp
import com.example.ui.AirMouseViewModel
import com.example.ui.theme.AirMouseTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: AirMouseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.bluetoothController.registerSystemReceiver()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val baseConfig = LocalConfiguration.current
            val localizedConfig = remember(baseConfig, settings.language.code) {
                Configuration(baseConfig).apply {
                    setLocale(Locale.forLanguageTag(settings.language.code))
                }
            }
            val localizedContext = remember(this@MainActivity, localizedConfig) {
                val configCtx = createConfigurationContext(localizedConfig)
                LocalizedActivityContextWrapper(
                    base = this@MainActivity,
                    localizedResources = configCtx.resources,
                    localizedAssets = configCtx.assets
                )
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity
            ) {
                AirMouseTheme(themeMode = settings.themeMode) {
                    AirMouseApp(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.bluetoothController.refreshState()
    }

    override fun onPause() {
        super.onPause()
        // Guarantee all held keys and buttons are released when leaving foreground
        viewModel.releaseAllOnBackground()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            viewModel.bluetoothController.unregisterSystemReceiver()
        }
    }
}

/**
 * Wraps the hosting Activity while serving localized Resources/Assets so
 * ContextWrapper traversal still resolves ComponentActivity, Window, and owners.
 */
private class LocalizedActivityContextWrapper(
    base: Context,
    private val localizedResources: Resources,
    private val localizedAssets: AssetManager
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedAssets
}
