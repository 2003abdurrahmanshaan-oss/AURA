package com.aura.player.ui.equalizer

import androidx.lifecycle.ViewModel
import com.aura.player.audio.AudioEffectsController
import com.aura.player.audio.BuiltInPreset
import com.aura.player.audio.CustomPreset
import com.aura.player.audio.EqSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class EqualizerViewModel @Inject constructor(private val controller: AudioEffectsController) : ViewModel() {
    val settings = controller.settings
    val capabilities = controller.capabilities
    val status = controller.status
    val customPresets = controller.customPresets

    fun update(transform: (EqSettings) -> EqSettings) = controller.update(transform)
    fun setEnabled(on: Boolean) = controller.update { it.copy(enabled = on) }
    fun applyBuiltIn(p: BuiltInPreset) = controller.applyBuiltIn(p)
    fun applyCustom(p: CustomPreset) = controller.applyCustom(p)
    fun savePreset(name: String) = controller.saveCurrentAsPreset(name)
    fun deletePreset(name: String) = controller.deleteCustom(name)
    fun reset() = controller.reset()

    fun setBand(index: Int, bandCount: Int, db: Float) = controller.update { s ->
        val levels = MutableList(bandCount) { s.bandLevelsMb.getOrElse(it) { 0 } }
        levels[index] = (db * 100f).roundToInt()
        s.copy(bandLevelsMb = levels, presetName = "Custom")
    }
}
