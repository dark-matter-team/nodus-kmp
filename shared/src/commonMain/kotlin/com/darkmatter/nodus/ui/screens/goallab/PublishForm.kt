package com.darkmatter.nodus.ui.screens.goallab

import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.PublishRoadmapRequest
import com.darkmatter.nodus.data.model.RoadmapSummaryDto

/** Ліміт назви на бекенді (FieldLimits.Title): довшу він відхиляє з 400. */
internal const val PUBLISH_TITLE_MAX_LENGTH = 200

/** Поля діалогу публікації: [tags] як ввів користувач, через кому. */
data class PublishForm(
    val title: String,
    val description: String,
    val tags: String,
    val level: KnowledgeLevel,
) {
    /** Та сама перевірка, що на бекенді, щоб не слати запит, який точно повернеться з 400. */
    fun titleError(): String? {
        val trimmed = title.trim()
        return when {
            trimmed.isEmpty() -> "Enter a title"
            trimmed.length > PUBLISH_TITLE_MAX_LENGTH -> "Title can be at most $PUBLISH_TITLE_MAX_LENGTH characters"
            else -> null
        }
    }

    fun toRequest() = PublishRoadmapRequest(
        title = title.trim(),
        publicDescription = description.trim(),
        tags = parseTags(tags),
        knowledgeLevel = level,
    )

    companion object {
        /** Опису й тегів у списку дерев нема, тож і при повторній публікації їх вводять заново. */
        fun from(roadmap: RoadmapSummaryDto) = PublishForm(
            title = roadmap.title,
            description = "",
            tags = "",
            level = roadmap.knowledgeLevel,
        )
    }
}

/** "Python, AI,, data " -> [Python, AI, data]; регістр і дублікати прибирає бекенд. */
internal fun parseTags(text: String): List<String> =
    text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
