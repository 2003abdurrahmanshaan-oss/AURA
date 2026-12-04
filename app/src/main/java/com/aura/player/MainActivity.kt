package com.aura.player

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.player.data.settings.SettingsRepository
import com.aura.player.data.settings.ThemeChoice
import com.aura.player.design.AuraTheme
import com.aura.player.ui.main.AuraRoot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val light = settingsRepository.settings.value.theme == ThemeChoice.Light
        val bars = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT, detectDarkMode = { !light })
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle()
            AuraTheme(settings) { AuraRoot() }
        }
    }
}
