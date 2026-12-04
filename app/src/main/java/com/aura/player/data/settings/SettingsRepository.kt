package com.aura.player.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "aura_settings")
private val JSON_KEY = stringPreferencesKey("settings_json")

@OptIn(FlowPreview::class)
@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.settingsStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Read once, synchronously, so the very first frame already uses the saved theme (no flash of the default theme).
    private val _settings = MutableStateFlow(
        runBlocking { store.data.first()[JSON_KEY]?.let { runCatching { fromJson(JSONObject(it), AppSettings()) }.getOrNull() } ?: AppSettings() },
    )
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        scope.launch {
            _settings.drop(1).debounce(300).collect { s -> store.edit { it[JSON_KEY] = toJson(s).toString() } }
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) = _settings.update(transform)

    fun toJson(s: AppSettings): JSONObject = JSONObject()
        .put("theme", s.theme.name).put("customHue", s.customHue.toDouble())
        .apply { s.accentArgb?.let { put("accent", it) } }
        .put("dynamicColors", s.dynamicColors).put("font", s.font.name).put("artShape", s.artShape.name)
        .put("blur", s.blurBackground).put("animations", s.animations)
        .put("libraryTab", s.libraryTab).put("libraryGrid", s.libraryGrid)
        .put("excludedFolders", JSONArray(s.excludedFolders.toList()))
        .put("hiddenSongs", JSONArray(s.hiddenSongs.toList()))
        .put("layout", s.layout.name).put("doubleTap", s.doubleTap.name)
        .put("swipeTracks", s.swipeTracks).put("swipeDown", s.swipeDownMinimize)
        .put("miniProgress", s.miniProgress).put("miniNext", s.miniNext)
        .put("visualizerOn", s.visualizerOn).put("visualizerStyle", s.visualizerStyle)
        .put("trackFadeSec", s.trackFadeSec).put("sleepFadeSec", s.sleepFadeSec)

    fun fromJson(j: JSONObject, d: AppSettings): AppSettings {
        fun <T : Enum<T>> en(name: String, all: Array<T>, def: T): T = all.firstOrNull { it.name == j.optString(name) } ?: def
        val folders = j.optJSONArray("excludedFolders")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: d.excludedFolders
        val hidden = j.optJSONArray("hiddenSongs")?.let { a -> (0 until a.length()).map { a.getLong(it) }.toSet() } ?: d.hiddenSongs
        return AppSettings(
            theme = en("theme", ThemeChoice.entries.toTypedArray(), d.theme),
            customHue = j.optDouble("customHue", d.customHue.toDouble()).toFloat(),
            accentArgb = if (j.has("accent")) j.optInt("accent") else null,
            dynamicColors = j.optBoolean("dynamicColors", d.dynamicColors),
            font = en("font", FontChoice.entries.toTypedArray(), d.font),
            artShape = en("artShape", ArtShape.entries.toTypedArray(), d.artShape),
            blurBackground = j.optBoolean("blur", d.blurBackground),
            animations = j.optBoolean("animations", d.animations),
            libraryTab = j.optString("libraryTab", d.libraryTab),
            libraryGrid = j.optBoolean("libraryGrid", d.libraryGrid),
            excludedFolders = folders,
            hiddenSongs = hidden,
            layout = en("layout", NowPlayingLayout.entries.toTypedArray(), d.layout),
            doubleTap = en("doubleTap", DoubleTapAction.entries.toTypedArray(), d.doubleTap),
            swipeTracks = j.optBoolean("swipeTracks", d.swipeTracks),
            swipeDownMinimize = j.optBoolean("swipeDown", d.swipeDownMinimize),
            miniProgress = j.optBoolean("miniProgress", d.miniProgress),
            miniNext = j.optBoolean("miniNext", d.miniNext),
            visualizerOn = j.optBoolean("visualizerOn", d.visualizerOn),
            visualizerStyle = j.optInt("visualizerStyle", d.visualizerStyle),
            trackFadeSec = j.optInt("trackFadeSec", d.trackFadeSec),
            sleepFadeSec = j.optInt("sleepFadeSec", d.sleepFadeSec),
        )
    }
}
