package com.healer.hyperos.shadeblendcontroller.policy

import android.content.SharedPreferences

enum class PanelRole {
    CONTROL_CENTER,
    NOTIFICATION_SHADE,
    COMBINED_WINDOW,
}

enum class DimStrategy {
    BIONICS_SOFT_LIGHT,
    LINEAR_SCRIM;

    companion object {
        fun fromStorage(value: String?): DimStrategy =
            entries.firstOrNull { it.name == value } ?: BIONICS_SOFT_LIGHT
    }
}

data class DimSettings(
    val enabled: Boolean = true,
    val dimPercent: Float = DEFAULT_DIM_PERCENT,
    val dimStrategy: DimStrategy = DimStrategy.BIONICS_SOFT_LIGHT,
) {
    fun sanitized(): DimSettings = copy(
        dimPercent = ShadeDimPolicy.normalizePercent(dimPercent, DEFAULT_DIM_PERCENT),
    )

    companion object {
        const val DEFAULT_DIM_PERCENT = 20f
    }
}

object SettingsContract {
    const val PREFS_NAME = "shade_blend_settings"

    const val KEY_ENABLED = "enabled"
    const val KEY_UNIFIED_DIM_PERCENT = "unified_dim_percent"
    const val KEY_DIM_STRATEGY = "dim_strategy"

    fun read(prefs: SharedPreferences): DimSettings = DimSettings(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        dimPercent = prefs.getFloat(KEY_UNIFIED_DIM_PERCENT, DimSettings.DEFAULT_DIM_PERCENT),
        dimStrategy = DimStrategy.fromStorage(prefs.getString(KEY_DIM_STRATEGY, null)),
    ).sanitized()

    fun write(prefs: SharedPreferences, settings: DimSettings) {
        val clean = settings.sanitized()
        prefs.edit()
            .putBoolean(KEY_ENABLED, clean.enabled)
            .putFloat(KEY_UNIFIED_DIM_PERCENT, clean.dimPercent)
            .putString(KEY_DIM_STRATEGY, clean.dimStrategy.name)
            .apply()
    }
}
