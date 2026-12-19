package com.kingzcheung.xime.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Optional keyboard menu preference; never selects a schema by itself. */
internal object LayoutSchemeBindings {
    private fun key(language: InputLanguage, layoutId: String) = "layout_preferred_schema_${language.id}:$layoutId"

    fun saved(prefs: SharedPreferences, language: InputLanguage, layoutId: String): String? =
        prefs.getString(key(language, layoutId), null)

    fun save(context: Context, language: InputLanguage, layoutId: String, schemaId: String?) {
        val editor = SettingsPreferences.getPrefsPublic(context).edit()
        val bindingKey = key(language, layoutId)
        if (schemaId == null) editor.remove(bindingKey) else editor.putString(bindingKey, schemaId)
        editor.apply()
    }

    @Composable
    fun observe(language: InputLanguage, layouts: List<InputLayout>): Map<String, String> {
        val prefs = SettingsPreferences.getPrefsPublic(LocalContext.current)
        val keys = layouts.associate { it.id to key(language, it.id) }
        fun read() = keys.keys.mapNotNull { id -> saved(prefs, language, id)?.let { id to it } }.toMap()
        var value by remember(prefs, keys) { mutableStateOf(read()) }
        DisposableEffect(prefs, keys) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
                if (changed == null || changed in keys.values) value = read()
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            value = read()
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return value
    }

    /** Enabled, deployed keyboard entries only: invalid/stale choices are equivalent to no binding. */
    fun eligible(
        entries: List<SchemaInfo>,
        switchableIds: Set<String>,
        language: InputLanguage,
        layoutId: String,
        preferredSchemaId: String?,
        all: List<SchemaInfo> = entries,
    ): SchemaInfo? = preferredSchemaId?.takeIf { it in switchableIds }?.let { schemaId ->
        entries.firstOrNull { entry ->
            entry.schemaId == schemaId && entry.profile.language == language &&
                entry.profile.mode == InputMode.KEYBOARD && InputProfileSelection.offers(entry, layoutId, all)
        }
    }
}
