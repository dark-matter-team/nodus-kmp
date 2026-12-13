package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.ui.screens.ActionFormButton
import com.darkmatter.nodus.ui.screens.GoalFormDialog
import com.darkmatter.nodus.ui.screens.GoalFormDialogTitle
import com.darkmatter.nodus.ui.screens.GoalFormError
import com.darkmatter.nodus.ui.screens.GoalFormLabeled
import com.darkmatter.nodus.ui.screens.GoalFormPalette
import com.darkmatter.nodus.ui.screens.GoalSlider
import com.darkmatter.nodus.ui.screens.GoalTextField
import com.darkmatter.nodus.ui.screens.OptionChips
import com.darkmatter.nodus.ui.screens.OutlineFormButton
import com.darkmatter.nodus.ui.screens.ValueBadge
import com.darkmatter.nodus.ui.screens.khandTextStyle
import com.darkmatter.nodus.ui.theme.LocalThemeState

private const val NO_PARENT_LABEL = "No parent (start of the tree)"
private val PickerShape = RoundedCornerShape(10.dp)
private val MenuDark = Color(0xFF1A0F5C)
private val MenuLight = Color(0xFFF3D9F7)

/**
 * Додавання й редагування вузла (KNU-85) у стилі форми "Describe your goal": назва, опис, категорія,
 * час, батько й кроки чеклиста. Батьком не можна вибрати сам вузол чи його нащадка ([parentOptions]),
 * тож цикл не з'явиться; бекенд перевіряє це ще раз.
 * [node] null: новий вузол з батьком [editor].parentId.
 */
@Composable
internal fun NodeEditorDialog(
    node: NodeDto?,
    nodes: List<NodeDto>,
    editor: NodeEditorState,
    onSave: (NodeForm) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = remember(node?.id) { node?.let(NodeForm::from) ?: NodeForm.new(editor.parentId) }
    var title by rememberSaveable(node?.id) { mutableStateOf(initial.title) }
    var description by rememberSaveable(node?.id) { mutableStateOf(initial.description) }
    var category by rememberSaveable(node?.id) { mutableStateOf(initial.category) }
    var minutes by rememberSaveable(node?.id) { mutableStateOf(initial.minutes) }
    var parentId by rememberSaveable(node?.id) { mutableStateOf(initial.parentId) }
    // Кроки зберігаються як пари (id, назва) плюс стан відмітки: rememberSaveable вміє лише прості типи
    var stepIds by rememberSaveable(node?.id) { mutableStateOf(initial.checklist.map { it.id.orEmpty() }) }
    var stepTitles by rememberSaveable(node?.id) { mutableStateOf(initial.checklist.map { it.title }) }
    var stepDone by rememberSaveable(node?.id) { mutableStateOf(initial.checklist.map { it.isCompleted }) }

    val enabled = !editor.saving
    val palette = if (LocalThemeState.current.isDark) GoalFormPalette.Dark else GoalFormPalette.Light
    val form = NodeForm(
        title = title,
        description = description,
        category = category,
        minutes = minutes,
        parentId = parentId,
        checklist = stepTitles.indices.map { i -> ChecklistDraft(stepIds[i].ifEmpty { null }, stepTitles[i], stepDone[i]) },
    )

    GoalFormDialog(palette, onDismiss, dismissible = enabled) {
        GoalFormDialogTitle(if (node == null) "NEW NODE" else "EDIT NODE", palette)
        GoalFormLabeled("Title", palette) {
            GoalTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "What is this step about?",
                palette = palette,
                fontSize = 18.sp,
                singleLine = true,
                enabled = enabled,
                isError = editor.error != null && form.error() != null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        GoalFormLabeled("Description (optional)", palette) {
            GoalTextField(
                value = description,
                onValueChange = { description = it },
                placeholder = "What to learn or do",
                palette = palette,
                fontSize = 18.sp,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().height(96.dp),
            )
        }
        GoalFormLabeled("Category", palette) {
            OptionChips(
                options = NodeCategory.entries,
                selected = category,
                label = { it.name },
                onSelect = { category = it },
                palette = palette,
                fontSize = 15.sp,
                enabled = enabled,
            )
        }
        GoalFormLabeled("Time", palette, trailing = { ValueBadge(formatMinutes(minutes), palette, 16.sp) }) {
            GoalSlider(
                value = minutes,
                range = NODE_MINUTES_MIN..NODE_MINUTES_MAX,
                step = NODE_MINUTES_STEP,
                onChange = { minutes = it },
                palette = palette,
                startLabel = formatMinutes(NODE_MINUTES_MIN),
                endLabel = formatMinutes(NODE_MINUTES_MAX),
                hint = "",
                labelSize = 14.sp,
                enabled = enabled,
            )
        }
        GoalFormLabeled("Comes after", palette) {
            ParentPicker(
                options = nodes.parentOptions(node?.id),
                selectedId = parentId,
                onSelect = { parentId = it },
                palette = palette,
                enabled = enabled,
            )
        }
        GoalFormLabeled("Checklist", palette) {
            stepTitles.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalTextField(
                        value = step,
                        onValueChange = { value -> stepTitles = stepTitles.toMutableList().also { it[index] = value } },
                        placeholder = "Step ${index + 1}",
                        palette = palette,
                        fontSize = 16.sp,
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                    )
                    RemoveButton(palette, enabled) {
                        stepIds = stepIds.filterIndexed { i, _ -> i != index }
                        stepTitles = stepTitles.filterIndexed { i, _ -> i != index }
                        stepDone = stepDone.filterIndexed { i, _ -> i != index }
                    }
                }
            }
            OutlineFormButton(
                text = "+ ADD STEP",
                palette = palette,
                fontSize = 18.sp,
                enabled = enabled,
                onClick = {
                    stepIds = stepIds + ""
                    stepTitles = stepTitles + ""
                    stepDone = stepDone + false
                },
                modifier = Modifier.fillMaxWidth().height(38.dp),
            )
        }
        editor.error?.let { GoalFormError(it, palette) }
        DialogButtons(
            palette = palette,
            confirm = if (node == null) "ADD" else "SAVE",
            busy = editor.saving,
            onCancel = onDismiss,
            onConfirm = { onSave(form) },
        )
    }
}

/** Підтвердження видалення: діти вузла не зникають, а переходять до його батька. */
@Composable
internal fun DeleteNodeDialog(node: NodeDto, deleting: Boolean, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val palette = if (LocalThemeState.current.isDark) GoalFormPalette.Dark else GoalFormPalette.Light
    GoalFormDialog(palette, onDismiss, dismissible = !deleting) {
        GoalFormDialogTitle("DELETE NODE?", palette)
        BasicText(
            text = "\"${node.title}\" and its checklist will be deleted. The steps that come after it will move up to its place.",
            style = khandTextStyle(palette.description, 17.sp).copy(lineHeight = 22.sp),
            modifier = Modifier.fillMaxWidth(),
        )
        DialogButtons(palette, confirm = "DELETE", busy = deleting, onCancel = onDismiss, onConfirm = onDelete)
    }
}

@Composable
private fun DialogButtons(palette: GoalFormPalette, confirm: String, busy: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlineFormButton("CANCEL", palette, 20.sp, onCancel, Modifier.weight(1f).height(44.dp), enabled = !busy)
        ActionFormButton(
            text = confirm,
            palette = palette,
            fontSize = 20.sp,
            enabled = !busy,
            onClick = onConfirm,
            modifier = Modifier.weight(1f).height(44.dp),
            leading = if (busy) {
                { CircularProgressIndicator(Modifier.size(18.dp), color = palette.actionText, strokeWidth = 2.dp) }
            } else {
                null
            },
        )
    }
}

/** Поле вибору батька: тап відкриває список вузлів, що можуть бути батьком, і варіант "без батька". */
@Composable
private fun ParentPicker(
    options: List<NodeDto>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    palette: GoalFormPalette,
    enabled: Boolean,
) {
    var open by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.id == selectedId }?.title ?: NO_PARENT_LABEL
    val textStyle = khandTextStyle(palette.fieldText, 17.sp, TextAlign.Start).copy(shadow = null)
    Box {
        GoalTextField(
            value = selected,
            onValueChange = {},
            placeholder = "",
            palette = palette,
            fontSize = 17.sp,
            singleLine = true,
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
        )
        // Поле вимкнене (лише показує вибір), тож тап ловить прозорий шар поверх нього
        Box(Modifier.matchParentSize().clip(PickerShape).clickable(enabled = enabled) { open = true })
        BasicText("▾", style = textStyle, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = if (palette.dark) MenuDark else MenuLight,
        ) {
            (listOf<NodeDto?>(null) + options).forEach { option ->
                DropdownMenuItem(
                    text = {
                        BasicText(
                            text = option?.title ?: NO_PARENT_LABEL,
                            style = textStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = {
                        onSelect(option?.id)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun RemoveButton(palette: GoalFormPalette, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText("✕", style = khandTextStyle(palette.placeholder, 20.sp).copy(shadow = null))
    }
}
