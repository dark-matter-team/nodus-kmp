package com.darkmatter.nodus.data.storage

import com.russhwolf.settings.Settings

class OnboardingStorage(
    private val settings: Settings = Settings(),
) {

    fun isCompleted(): Boolean =
        settings.getBoolean(KEY_COMPLETED, false)

    fun setCompleted() {
        settings.putBoolean(KEY_COMPLETED, true)
    }

    /**
     * Онбординг після входу (KNU-118) уже пройдено або пропущено на цьому пристрої.
     * Скидається при виході: інший акаунт без дерев на тому ж пристрої теж його побачить.
     */
    fun isGuidedCompleted(): Boolean =
        settings.getBoolean(KEY_GUIDED_COMPLETED, false)

    fun setGuidedCompleted() {
        settings.putBoolean(KEY_GUIDED_COMPLETED, true)
    }

    fun resetGuided() {
        settings.remove(KEY_GUIDED_COMPLETED)
    }

    private companion object {
        const val KEY_COMPLETED = "onboarding_completed"
        const val KEY_GUIDED_COMPLETED = "guided_onboarding_completed"
    }
}
