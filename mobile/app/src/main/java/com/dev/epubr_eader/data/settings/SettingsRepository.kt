package com.dev.epubr_eader.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<ReaderSettings> = dataStore.data.map { it.toSettings() }.distinctUntilChanged()

    suspend fun update(transform: (ReaderSettings) -> ReaderSettings) {
        val next = transform(settings.first()).clamped()
        dataStore.edit {
            it[FONT] = next.font.name
            it[SIZE] = next.fontSizeSp
            it[LINE] = next.lineHeight
            it[MARGIN] = next.marginDp
            it[THEME] = next.theme.name
        }
    }

    private fun Preferences.toSettings(): ReaderSettings {
        val d = ReaderSettings()
        return ReaderSettings(
            font = this[FONT]?.let { runCatching { ReaderFont.valueOf(it) }.getOrNull() } ?: d.font,
            fontSizeSp = this[SIZE] ?: d.fontSizeSp,
            lineHeight = this[LINE] ?: d.lineHeight,
            marginDp = this[MARGIN] ?: d.marginDp,
            theme = this[THEME]?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: d.theme,
        ).clamped()
    }

    private companion object {
        val FONT = stringPreferencesKey("font")
        val SIZE = intPreferencesKey("font_size_sp")
        val LINE = floatPreferencesKey("line_height")
        val MARGIN = intPreferencesKey("margin_dp")
        val THEME = stringPreferencesKey("theme")
    }
}
