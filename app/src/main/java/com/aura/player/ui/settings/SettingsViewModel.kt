package com.aura.player.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.data.BackupRepository
import com.aura.player.data.settings.AppSettings
import com.aura.player.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val backup: BackupRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings
    fun update(transform: (AppSettings) -> AppSettings) = repository.update(transform)

    fun export(uri: Uri, onResult: (Boolean) -> Unit) { viewModelScope.launch { onResult(backup.export(uri)) } }
    fun restore(uri: Uri, onResult: (String?) -> Unit) { viewModelScope.launch { onResult(backup.restore(uri)) } }
}
