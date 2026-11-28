package com.Obenkyo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.data.settings.AppSettings
import com.Obenkyo.navigation.ObenkyoRoot
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.theme.ObenkyoTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repo = (application as ObenkyoApp).repository
        val systemAnimatorOn = ObenkyoMotion.isSystemAnimatorEnabled(this)

        setContent {
            val settings by repo.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            val bootstrapState by repo.bootstrapState.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                repo.initializeDatabase()
            }

            ObenkyoTheme(
                themeMode = settings.themeMode,
                languageCode = settings.languageCode,
                customFontPath = settings.customFontPath,
                hapticsEnabled = settings.hapticsEnabled,
                motionEnabled = systemAnimatorOn && settings.motionEnabledPref
            ) {
                ObenkyoRoot(
                    repository = repo,
                    bootstrapState = bootstrapState,
                    onRetryBootstrap = {
                        scope.launch { repo.initializeDatabase(forceReextract = true) }
                    }
                )
            }
        }
    }
}
