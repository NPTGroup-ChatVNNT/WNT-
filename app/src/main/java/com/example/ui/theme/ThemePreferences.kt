package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(
    val label: String,
    val subtitle: String
) {
    SYSTEM(
        label = "Theo điện thoại",
        subtitle = "Tự động sáng/tối theo cài đặt hệ thống"
    ),
    LIGHT(
        label = "Sáng (Xanh trời Hologram)",
        subtitle = "Nền xanh trời nhạt hologram rõ sáng"
    ),
    DARK(
        label = "Tối (Tiết kiệm pin)",
        subtitle = "Nền tối dịu mắt, giảm hao pin màn hình"
    );

    companion object {
        fun safeValueOf(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

class ThemePreferenceStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(
        AppThemeMode.safeValueOf(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name))
    )
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    companion object {
        private const val PREFS_NAME = "wnt_theme_preferences"
        private const val KEY_THEME_MODE = "app_theme_mode"

        @Volatile
        private var INSTANCE: ThemePreferenceStore? = null

        fun getInstance(context: Context): ThemePreferenceStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ThemePreferenceStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
