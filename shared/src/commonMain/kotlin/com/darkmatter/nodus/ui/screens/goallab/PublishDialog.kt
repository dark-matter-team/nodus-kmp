package com.darkmatter.nodus.ui.screens.goallab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import com.darkmatter.nodus.ui.screens.ActionFormButton
import com.darkmatter.nodus.ui.screens.GoalFormError
import com.darkmatter.nodus.ui.screens.GoalFormDialog
import com.darkmatter.nodus.ui.screens.GoalFormDialogTitle
import com.darkmatter.nodus.ui.screens.GoalFormLabeled
import com.darkmatter.nodus.ui.screens.GoalFormPalette
import com.darkmatter.nodus.ui.screens.GoalTextField
import com.darkmatter.nodus.ui.screens.LevelChips
import com.darkmatter.nodus.ui.screens.OutlineFormButton
import com.darkmatter.nodus.ui.screens.khandTextStyle
import com.darkmatter.nodus.ui.theme.LocalThemeState

/**
 * Публікація дерева в каталог (KNU-82): назва, опис, теги через кому й рівень. Окремого макета немає,
 * тож діалог зібраний з елементів форми "Describe your goal": скляні поля, кольорові плашки рівня
 * й кнопки онбордингу на "туманності" (у світлій темі на бузковому градієнті).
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
    val dark = LocalThemeState.current.isDark
    val palette = if (dark) GoalFormPalette.Dark else GoalFormPalette.Light

    GoalFormDialog(palette, onDismiss, dismissible = enabled) {
        GoalFormDialogTitle(if (roadmap.isPublic) "UPDATE IN CATALOG" else "PUBLISH TO CATALOG", palette)
        BasicText(
            text = if (roadmap.isPublic) {
                // Опису й тегів у списку дерев нема, тож поля порожні й збереження їх замінить
                "The description and tags in the catalog will be replaced with what you enter here."
            } else {
                "Anyone can find this tree in the catalog and clone it. Your progress stays private."
            },
            style = khandTextStyle(palette.description, 16.sp).copy(lineHeight = 20.sp),
            modifier = Modifier.fillMaxWidth(),
        )
        GoalFormLabeled("Title", palette) {
            GoalTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "Name of the tree",
                palette = palette,
                fontSize = 18.sp,
                singleLine = true,
                enabled = enabled,
                isError = state.error != null && PublishForm(title, description, tags, level).titleError() != null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        GoalFormLabeled("Description (optional)", palette) {
            GoalTextField(
                value = description,
                onValueChange = { description = it },
                placeholder = "What will people learn from this tree?",
                palette = palette,
                fontSize = 18.sp,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().height(110.dp),
            )
        }
        GoalFormLabeled("Tags (optional)", palette) {
            GoalTextField(
                value = tags,
                onValueChange = { tags = it },
                placeholder = "python, data, beginner",
                palette = palette,
                fontSize = 18.sp,
                singleLine = true,
                enabled = enabled,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            BasicText("Separate tags with commas", style = khandTextStyle(palette.placeholder, 14.sp, TextAlign.Start).copy(shadow = null))
        }
        GoalFormLabeled("Level", palette) {
            LevelChips(selected = level, onSelect = { level = it }, fontSize = 14.sp, enabled = enabled)
        }
        state.error?.let { GoalFormError(it, palette) }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlineFormButton(
                text = "CANCEL",
                palette = palette,
                fontSize = 20.sp,
                onClick = onDismiss,
                enabled = enabled,
                modifier = Modifier.weight(1f).height(44.dp),
            )
            ActionFormButton(
                text = if (roadmap.isPublic) "UPDATE" else "PUBLISH",
                palette = palette,
                fontSize = 20.sp,
                enabled = enabled,
                onClick = { onPublish(PublishForm(title, description, tags, level)) },
                modifier = Modifier.weight(1f).height(44.dp),
                leading = if (state.inProgress) {
                    { CircularProgressIndicator(Modifier.size(18.dp), color = palette.actionText, strokeWidth = 2.dp) }
                } else {
                    null
                },
            )
        }
    }
}
