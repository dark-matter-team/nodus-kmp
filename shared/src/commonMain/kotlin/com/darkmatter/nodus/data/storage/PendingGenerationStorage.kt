package com.darkmatter.nodus.data.storage

import com.russhwolf.settings.Settings

/**
 * Зберігає id генерації, що триває, щоб після перезапуску застосунку її можна було підхопити
 * (п. 5 контракту). Лежить там само, де токен: у Settings.
 */
class PendingGenerationStorage(private val settings: Settings) {

    fun getId(): String? = settings.getStringOrNull(KEY_PENDING_GENERATION_ID)

    fun saveId(generationId: String) = settings.putString(KEY_PENDING_GENERATION_ID, generationId)

    fun clear() = settings.remove(KEY_PENDING_GENERATION_ID)

    private companion object {
        const val KEY_PENDING_GENERATION_ID = "generation.pending_id"
    }
}
