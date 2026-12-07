package com.darkmatter.nodus.ui.screens.goallab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.RoadmapSummaryDto

/**
 * Публікація дерева в каталог (KNU-82): назва, опис, теги через кому й рівень.
 * Назва й рівень заповнені з дерева; помилка бекенда чи перевірки назви показується під полями.
 */
@Composable
internal fun PublishDialog(
    roadmap: RoadmapSummaryDto,
    state: PublishState,
    onPublish: (PublishForm) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = PublishForm.from(roadmap)
    var title by rememberSaveable(roadmap.id) { mutableStateOf(initial.title) }
    var description by rememberSaveable(roadmap.id) { mutableStateOf(initial.description) }
    var tags by rememberSaveable(roadmap.id) { mutableStateOf(initial.tags) }
    var level by rememberSaveable(roadmap.id) { mutableStateOf(initial.level) }
    val enabled = !state.inProgress

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (roadmap.isPublic) "Update in catalog" else "Publish to catalog") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (roadmap.isPublic) {
                        // Опису й тегів у списку дерев нема, тож поля порожні й збереження їх замінить
                        "The description and tags in the catalog will be replaced with what you enter here."
                    } else {
                        "Anyone can find this tree in the catalog and clone it. Your progress stays private."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    enabled = enabled,
                    isError = state.error != null && PublishForm(title, description, tags, level).titleError() != null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    minLines = 3,
                    enabled = enabled,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags (optional)") },
                    placeholder = { Text("python, data, beginner") },
                    supportingText = { Text("Separate tags with commas") },
                    singleLine = true,
                    enabled = enabled,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Level", style = MaterialTheme.typography.labelLarge)
                // FlowRow: на вузькому телефоні третій чип переходить на новий рядок, а не ламає підпис
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KnowledgeLevel.entries.forEach { option ->
                        FilterChip(
                            selected = level == option,
                            onClick = { level = option },
                            label = { Text(option.name) },
                            enabled = enabled,
                        )
                    }
                }
                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPublish(PublishForm(title, description, tags, level)) }, enabled = enabled) {
                if (state.inProgress) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (roadmap.isPublic) "Update" else "Publish")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = enabled) { Text("Cancel") } },
    )
}
