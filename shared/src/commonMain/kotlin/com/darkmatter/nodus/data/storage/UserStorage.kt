package com.darkmatter.nodus.data.storage

import com.russhwolf.settings.Settings

/**
 * Зберігає нікнейм поточного користувача між запусками, щоб бічне меню
 * показувало ім'я одразу й без мережі. Актуальне значення приходить із GET /api/users/me.
 */
class UserStorage(private val settings: Settings) {

    fun getNickname(): String? = settings.getStringOrNull(KEY_NICKNAME)

    fun saveNickname(nickname: String) = settings.putString(KEY_NICKNAME, nickname)

    fun clear() = settings.remove(KEY_NICKNAME)

    private companion object {
        const val KEY_NICKNAME = "user.nickname"
    }
}
