package com.darkmatter.nodus.data.repository

import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.model.GenerationDto
import com.darkmatter.nodus.data.model.GenerationStatus
import com.darkmatter.nodus.data.storage.PendingGenerationStorage

/**
 * Пам'ятає генерацію, що триває, між запусками застосунку (п. 5 контракту):
 * 1. екран генерації викликає [onStarted], коли сервер прийняв запит, і [onFinished], коли є фінал;
 * 2. при запуску застосунку AppNavHost один раз викликає [checkSavedGeneration];
 * 3. якщо генерацію треба показати, екран генерації забирає її через [takeResume].
 */
class GenerationTracker(
    private val storage: PendingGenerationStorage,
    private val repository: RoadmapRepository,
) {
    private var toResume: GenerationDto? = null

    fun onStarted(generationId: String) = storage.saveId(generationId)

    fun onFinished() = storage.clear()

    /**
     * Один раз питає сервер про збережену генерацію. Повертає true, якщо треба відкрити екран генерації:
     * Queued або Generating (продовжити опитування) і Failed (показати помилку та "Retry").
     * Completed, Cancelled і 404 (генерації нема або вона чужа): забуваємо id. Помилка мережі:
     * id лишається до наступного запуску.
     */
    suspend fun checkSavedGeneration(): Boolean {
        val id = storage.getId() ?: return false
        return when (val result = repository.getGeneration(id)) {
            is ApiResult.Success -> {
                val generation = result.data
                when (generation.status) {
                    GenerationStatus.Queued,
                    GenerationStatus.Generating,
                    GenerationStatus.Failed,
                    -> {
                        toResume = generation
                        true
                    }
                    GenerationStatus.Completed,
                    GenerationStatus.Cancelled,
                    -> {
                        storage.clear()
                        false
                    }
                }
            }
            is ApiResult.Error -> {
                if (result.code == 404) storage.clear()
                false
            }
        }
    }

    /** Віддає генерацію, знайдену [checkSavedGeneration], один раз: далі повертає null. */
    fun takeResume(): GenerationDto? {
        val generation = toResume
        toResume = null
        return generation
    }
}
