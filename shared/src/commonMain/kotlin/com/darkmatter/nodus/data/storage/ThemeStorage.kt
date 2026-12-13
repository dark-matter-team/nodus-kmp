package com.darkmatter.nodus.data.storage

import com.russhwolf.settings.Settings

/** Вибрана тема на цьому пристрої: без збереженого вибору застосунок темний, як у макетах. */
class ThemeStorage(private val settings: Settings) {

    fun isDark(): Boolean = settings.getBoolean(KEY_DARK_THEME, true)

    fun setDark(dark: Boolean) = settings.putBoolean(KEY_DARK_THEME, dark)

    private companion object {
        const val KEY_DARK_THEME = "dark_theme"
    }
}
