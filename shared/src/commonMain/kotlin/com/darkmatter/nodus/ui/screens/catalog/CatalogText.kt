package com.darkmatter.nodus.ui.screens.catalog

import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus

/**
 * Вузли для перегляду чужого дерева: усі однакові зірки, як у макеті "Public Tree (Preview)".
 * Статуси автора (що він уже пройшов) для того, хто вибирає дерево, нічого не значать.
 */
internal fun List<NodeDto>.asPreviewNodes(): List<NodeDto> = map { it.copy(status = NodeStatus.Available) }
