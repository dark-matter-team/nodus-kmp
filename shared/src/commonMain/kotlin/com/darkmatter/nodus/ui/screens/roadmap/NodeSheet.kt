package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmatter.nodus.data.model.ChecklistItemDto
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeResourceDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.ui.screens.goallab.GlassCard
import com.darkmatter.nodus.ui.screens.goallab.GoalLabPalette
import com.darkmatter.nodus.ui.screens.goallab.DeleteIconButton
import com.darkmatter.nodus.ui.screens.goallab.PillButton
import com.darkmatter.nodus.ui.screens.goallab.RoundIconButton
import com.darkmatter.nodus.ui.screens.goallab.goalLabTextStyle
import com.darkmatter.nodus.ui.theme.LocalThemeState
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.ic_add
import nodus.shared.generated.resources.ic_edit

// Панель "Node Checklist" з макета "Desktop Onboarding 2 D": скляна картка, фіолетові заголовки,
// квадратні чекбокси. Опису, часу й ресурсів у макеті немає, вони в тому ж стилі
internal val PanelTitle = Color(0xFFAE73F1)
internal val PanelText = Color(0xFFE6DDF8)
internal val PanelMuted = Color(0xFFC5B6EC)
private val CheckboxFill = Color(0xFFB142C8).copy(alpha = 0.2f)
private val CheckboxBorder = Color(0xFF582880)
private val CheckboxMark = Color(0xFFF8F8F8)
/** Тексти картки: на темному фоні світлі, у світлій темі темно-фіолетові, як "Node Checklist" у макетах L. */
private class SheetInk(val title: Color, val text: Color, val muted: Color)

private val DarkSheetInk = SheetInk(PanelTitle, PanelText, PanelMuted)
private val LightSheetInk = SheetInk(title = Color(0xFF652C81), text = Color(0xFF3F1C5A), muted = Color(0xFF8A5DA6))
private val LocalSheetInk = staticCompositionLocalOf { DarkSheetInk }

private val ChipShape = RoundedCornerShape(5.dp)
private val CheckboxShape = RoundedCornerShape(8.dp)

/**
 * Картка вибраного вузла: назва, категорія, час, опис, чеклист і ресурси.
 * [node] null: вузол не вибрано (на десктопі панель стоїть завжди й показує підказку).
 * [onClose] null: кнопки закриття немає. Пункти відмічаються лише на доступному вузлі;
 * [pendingItemIds] ще йдуть на бекенд, [completing]: вузол зараз завершується.
 * [onAddAfter], [onEdit], [onDelete]: новий вузол після цього, редагування й видалення (KNU-85).
 */
@Composable
internal fun NodeSheet(
    node: NodeDto?,
    onClose: (() -> Unit)?,
    onToggleItem: (itemId: String) -> Unit,
    onComplete: (nodeId: String) -> Unit,
    onAddAfter: (nodeId: String) -> Unit,
    onEdit: (nodeId: String) -> Unit,
    onDelete: (nodeId: String) -> Unit,
    pendingItemIds: Set<String>,
    completing: Boolean,
    modifier: Modifier = Modifier,
) {
    val ink = if (LocalThemeState.current.isDark) DarkSheetInk else LightSheetInk
    CompositionLocalProvider(LocalSheetInk provides ink) {
        GlassCard(modifier) {
            Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Node Checklist",
                        style = goalLabTextStyle(ink.title, 24.sp),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Другорядні дії іконками в заголовку: місце в картці лишається чеклисту
                    if (node != null) {
                        RoundIconButton(
                            icon = Res.drawable.ic_edit,
                            description = "Edit node",
                            fill = SolidColor(GoalLabPalette.Dark.pillFill),
                            tint = GoalLabPalette.Dark.pillText,
                            enabled = true,
                            onClick = { onEdit(node.id) },
                            size = 36.dp,
                        )
                        DeleteIconButton(enabled = true, onClick = { onDelete(node.id) }, description = "Delete node", size = 36.dp)
                    }
                    if (onClose != null) {
                        // 48 dp: мінімальна область натискання за Material і HIG, хоча сам хрестик менший
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CheckboxShape)
                                .clickable(onClickLabel = "Close", onClick = onClose)
                                .semantics { contentDescription = "Close" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("✕", style = goalLabTextStyle(ink.title, 22.sp))
                        }
                    }
                }
                if (node == null) {
                    Text(
                        text = "Tap a star to see what to do in this step",
                        style = goalLabTextStyle(ink.muted, 16.sp, FontWeight.Medium),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                } else {
                    NodeDetails(node, onToggleItem, { onAddAfter(node.id) }, pendingItemIds, Modifier.weight(1f, fill = false))
                    if (node.status == NodeStatus.Available) {
                        CompleteButton(
                            enabled = node.canComplete() && pendingItemIds.isEmpty() && !completing,
                            hint = if (node.canComplete()) null else "Tick every step to complete this node",
                            onClick = { onComplete(node.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NodeDetails(
    node: NodeDto,
    onToggleItem: (String) -> Unit,
    onAddAfter: () -> Unit,
    pendingItemIds: Set<String>,
    modifier: Modifier = Modifier,
) {
    val ink = LocalSheetInk.current
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(node.title, style = goalLabTextStyle(ink.title, 22.sp, FontWeight.Medium))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(node.category.name)
            Chip("~ ${formatMinutes(node.estimatedMinutes)}")
            if (node.status != NodeStatus.Available) Chip(node.status.name)
        }
        if (node.description.isNotBlank()) {
            Text(node.description, style = goalLabTextStyle(ink.text, 15.sp, FontWeight.Medium))
        }
        val items = node.checklist.sortedBy { it.sortOrder }
        if (items.isNotEmpty()) {
            SectionTitle("Checklist")
            val editable = node.canEditChecklist()
            items.forEach { item ->
                ChecklistRow(
                    item = item,
                    onClick = if (editable && item.id !in pendingItemIds) ({ onToggleItem(item.id) }) else null,
                )
            }
        }
        if (node.resources.isNotEmpty()) {
            SectionTitle("Resources")
            node.resources.forEach { ResourceRow(it) }
        }
        // Новий крок після цього вузла: у кінці вмісту картки, не забирає місця в чеклиста
        PillButton(
            text = "ADD STEP AFTER",
            fill = GoalLabPalette.Dark.accentFill,
            textColor = GoalLabPalette.Dark.accentText,
            enabled = true,
            onClick = onAddAfter,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            height = 40.dp,
            fontSize = 15.sp,
            icon = Res.drawable.ic_add,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    val ink = LocalSheetInk.current
    Text(text, style = goalLabTextStyle(ink.title, 18.sp), modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun Chip(text: String) {
    val ink = LocalSheetInk.current
    Text(
        text = text,
        style = goalLabTextStyle(ink.text, 13.sp, FontWeight.Medium),
        modifier = Modifier
            .border(0.5.dp, ink.muted, ChipShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Рядок чеклиста; [onClick] null: рядок лише для читання (вузол не доступний або відмітка ще йде). */
@Composable
private fun ChecklistRow(item: ChecklistItemDto, onClick: (() -> Unit)?) {
    val ink = LocalSheetInk.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CheckboxShape)
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChecklistBox(item.isCompleted)
        Text(
            text = item.title,
            style = goalLabTextStyle(if (item.isCompleted) ink.muted else ink.text, 15.sp, FontWeight.Medium).copy(
                textDecoration = if (item.isCompleted) TextDecoration.LineThrough else null,
            ),
        )
    }
}

/** Кнопка COMPLETE NODE з макета "Focus & Tracker": світла пігулка на всю ширину. */
@Composable
private fun CompleteButton(enabled: Boolean, hint: String?, onClick: () -> Unit) {
    val ink = LocalSheetInk.current
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hint != null) Text(hint, style = goalLabTextStyle(ink.muted, 13.sp, FontWeight.Medium))
        PillButton(
            text = "COMPLETE NODE",
            fill = SolidColor(GoalLabPalette.Dark.pillFill),
            textColor = GoalLabPalette.Dark.pillText,
            enabled = enabled,
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            height = 40.dp,
            fontSize = 16.sp,
        )
    }
}

/** Квадратний чекбокс з макета (44 px на десктопі; тут 32 dp, щоб рядки були щільнішими). */
@Composable
internal fun ChecklistBox(checked: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(32.dp)
            .background(CheckboxFill, CheckboxShape)
            .border(0.5.dp, CheckboxBorder, CheckboxShape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Canvas(Modifier.size(18.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.1f, size.height * 0.55f)
                    lineTo(size.width * 0.4f, size.height * 0.82f)
                    lineTo(size.width * 0.92f, size.height * 0.2f)
                }
                drawPath(path, CheckboxMark, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
private fun ResourceRow(resource: NodeResourceDto) {
    val uriHandler = LocalUriHandler.current
    val url = resource.url.takeIf(::isWebLink)
    val details = listOfNotNull(resource.type.takeIf { it.isNotBlank() }, if (resource.isFree) "Free" else "Paid")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ChipShape)
            .clickable(enabled = url != null) { url?.let { runCatching { uriHandler.openUri(it) } } }
            .padding(vertical = 4.dp),
    ) {
    val ink = LocalSheetInk.current
        Text(
            text = resource.title,
            style = goalLabTextStyle(ink.text, 15.sp, FontWeight.Medium).copy(
                textDecoration = if (url != null) TextDecoration.Underline else null,
            ),
        )
        Text(details.joinToString(" • "), style = goalLabTextStyle(ink.muted, 13.sp, FontWeight.Medium))
    }
}

/** Відкриваємо в браузері лише http(s): посилання приходять від ШІ, інші схеми не запускаємо. */
internal fun isWebLink(url: String): Boolean {
    val lower = url.trim().lowercase()
    return lower.startsWith("https://") || lower.startsWith("http://")
}
