package com.darkmatter.nodus.data.model

import kotlinx.serialization.Serializable

/**
 * Елемент відповіді GET /api/public-roadmaps. [hoursPerWeek] бекенд додає в KNU-110;
 * поки його нема, у картці показується лише рівень.
 */
@Serializable
data class PublicRoadmapSummaryDto(
    val id: String,
    val title: String? = null,
    val publicDescription: String? = null,
    val authorNickname: String? = null,
    val authorAvatarUrl: String? = null,
    val knowledgeLevel: KnowledgeLevel,
    val hoursPerWeek: Int? = null,
    val tags: List<String>? = null,
    val nodesCount: Int = 0,
    val clonesCount: Int = 0,
)

/** GET /api/public-roadmaps/{id}: публічне дерево з вузлами для перегляду (доступне без входу). */
@Serializable
data class PublicRoadmapFullDto(
    val id: String,
    val title: String? = null,
    val publicDescription: String? = null,
    val authorNickname: String? = null,
    val authorAvatarUrl: String? = null,
    val knowledgeLevel: KnowledgeLevel,
    val hoursPerWeek: Int? = null,
    val tags: List<String>? = null,
    val clonesCount: Int = 0,
    val nodes: List<NodeDto> = emptyList(),
)
