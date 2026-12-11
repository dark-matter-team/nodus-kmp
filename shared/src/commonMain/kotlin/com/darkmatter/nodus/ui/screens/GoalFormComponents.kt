package com.darkmatter.nodus.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.ui.onboarding.onboardingTextStyle
import com.darkmatter.nodus.ui.screens.auth.softLightFill
import com.darkmatter.nodus.ui.screens.goallab.DangerFill
import com.darkmatter.nodus.ui.screens.goallab.DangerText
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NodusColors
import com.darkmatter.nodus.ui.theme.iosevkaCharonFontFamily
import com.darkmatter.nodus.ui.theme.khandFontFamily
import com.darkmatter.nodus.ui.theme.nebulaFill
import com.darkmatter.nodus.ui.theme.outerShadow
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.nebula_stars
import org.jetbrains.compose.resources.imageResource
import androidx.compose.ui.graphics.shadow.Shadow as BoxShadow
import kotlin.math.roundToInt

/**
 * Елементи форми "Describe your goal" з макетів "Android/Desktop Onboarding 1" (темна й світла версії):
 * поле цілі, скляні картки, кольорові плашки рівня, чипи часу, приклади тем і кнопки знизу.
 * Ними зібрані екран генерації і діалог публікації дерева.
 */
internal class GoalFormPalette(
    val dark: Boolean,
    val title: Color,
    val step: Color,
    val description: Color,
    val cardTitle: Color,
    val fieldFill: Color,
    val fieldText: Color,
    val placeholder: Color,
    val trackActive: Brush,
    val trackInactive: Color,
    val thumbBorder: Color,
    val tagFill: Color,
    val tagText: Color,
    val outline: Color,
    val actionText: Color,
    val error: Color,
) {
    companion object {
        val Dark = GoalFormPalette(
            dark = true,
            title = NodusColors.Title,
            step = NodusColors.StepLabel,
            description = NodusColors.Description,
            cardTitle = Color(0xFFAD9AE2),
            fieldFill = Color(0xFF9984FF).copy(alpha = 0.47f),
            fieldText = Color(0xFFE6DDF8),
            placeholder = Color(0xFFA6ADEB).copy(alpha = 0.75f),
            trackActive = Brush.horizontalGradient(listOf(Color(0xFF6A51E8), Color(0xFFB39CFF))),
            trackInactive = Color.White.copy(alpha = 0.25f),
            thumbBorder = Color(0xFF8B74F0),
            tagFill = Color(0xFFEAE1FB).copy(alpha = 0.4f),
            tagText = Color(0xFFB3BBEB),
            outline = Color(0xFF7D8BD6),
            actionText = NodusColors.StartLabel,
            error = Color(0xFFFF9CA8),
        )

        // Світлі макети експортовані растром: кольори зняті піпеткою й зведені до палітри Goal Lab
        val Light = GoalFormPalette(
            dark = false,
            title = Color(0xFF5E2E91),
            step = Color(0xFF623492),
            description = Color(0xFF3A1D55),
            cardTitle = Color(0xFF652C81),
            fieldFill = Color.White.copy(alpha = 0.55f),
            fieldText = Color(0xFF3F1C5A),
            placeholder = Color(0xFF9C6FB4),
            trackActive = Brush.horizontalGradient(listOf(Color(0xFF9941B4), Color(0xFF672484))),
            trackInactive = Color(0xFF652C81).copy(alpha = 0.2f),
            thumbBorder = Color(0xFF8A3AAE),
            tagFill = Color.White.copy(alpha = 0.55f),
            tagText = Color(0xFF652C81),
            outline = Color(0xFF8C5BB4),
            actionText = Color(0xFFF4EAF9),
            error = Color(0xFFB3261E),
        )
    }
}

private val FieldShape = RoundedCornerShape(10.dp)
private val CardShape = RoundedCornerShape(15.dp)
private val ChipShape = RoundedCornerShape(10.dp)
private val TagShape = RoundedCornerShape(18.dp)
private val ButtonShape = RoundedCornerShape(10.dp)
private val DropShadow = BoxShadow(radius = 4.dp, color = NodusColors.Shadow, offset = DpOffset(0.dp, 4.dp))

// Плашки рівня з макета: радіальний градієнт від темнішого центру до яскравішого краю, 80% непрозорості
private val LevelColors = mapOf(
    KnowledgeLevel.Beginner to (Color(0xFF239E61) to Color(0xFF18BC5F)),
    KnowledgeLevel.Intermediate to (Color(0xFFB2741E) to Color(0xFFEA8C13)),
    KnowledgeLevel.Advanced to (Color(0xFF951B1D) to Color(0xFFC71517)),
)

// Заливка NEXT з онбордингу (темна тема) і акцентна пігулка Goal Lab (світла)
private val ActionFillDark = listOf(NodusColors.NextFillBottom, NodusColors.NextFillTop)
private val ActionFillLight = Brush.horizontalGradient(listOf(Color(0xFF9941B4), Color(0xFF672484)))

@Composable
internal fun goalFormTextStyle(color: Color, fontSize: TextUnit, bold: Boolean = true, align: TextAlign = TextAlign.Start): TextStyle =
    onboardingTextStyle(
        fontFamily = iosevkaCharonFontFamily(),
        fontSize = fontSize,
        color = color,
        shadowOffsetY = 2.dp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        textAlign = align,
    ).copy(lineHeight = fontSize * 1.2f)

@Composable
internal fun khandTextStyle(color: Color, fontSize: TextUnit, align: TextAlign = TextAlign.Center): TextStyle =
    onboardingTextStyle(khandFontFamily(), fontSize, color, shadowOffsetY = 2.dp, fontWeight = FontWeight.Medium, textAlign = align)

/** Скляна картка з макета ("Knowledge Level", "Time Commitment"): біла заливка soft-light і тінь; [title] null без заголовка, [trailing] праворуч від нього. */
@Composable
internal fun GoalFormCard(
    title: String?,
    palette: GoalFormPalette,
    modifier: Modifier = Modifier,
    titleSize: TextUnit = 20.sp,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .outerShadow(CardShape, DropShadow)
            .softLightFill(Color.White.copy(alpha = 0.6f), corner = 15.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(title, style = goalFormTextStyle(palette.cardTitle, titleSize), modifier = Modifier.weight(1f))
                trailing?.invoke()
            }
        }
        content()
    }
}

/**
 * Поле "Write your goal here..." з макета: велика скляна плашка, лічильник символів унизу праворуч.
 * [singleLine] для коротких полів (назва й теги в діалозі публікації).
 */
@Composable
internal fun GoalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: GoalFormPalette,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    maxLength: Int? = null,
    singleLine: Boolean = false,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
) {
    val textStyle = khandTextStyle(palette.fieldText, fontSize, TextAlign.Start).copy(shadow = null, lineHeight = fontSize * 1.25f)
    Box(
        modifier = modifier
            .outerShadow(FieldShape, DropShadow)
            .softLightFill(palette.fieldFill, corner = 10.dp)
            .then(if (isError) Modifier.border(1.5.dp, palette.error, FieldShape) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = textStyle,
            singleLine = singleLine,
            enabled = enabled,
            cursorBrush = SolidColor(palette.fieldText),
            keyboardOptions = keyboardOptions,
            modifier = Modifier.fillMaxWidth().padding(bottom = if (maxLength != null) 18.dp else 0.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) BasicText(placeholder, style = textStyle.copy(color = palette.placeholder))
                    inner()
                }
            },
        )
        if (maxLength != null) {
            BasicText(
                text = "${value.length}/$maxLength",
                style = khandTextStyle(palette.placeholder, 14.sp).copy(shadow = null),
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

/** Три кольорові плашки рівня. Вибрана яскрава з білою рамкою, інші приглушені. */
@Composable
internal fun LevelChips(
    selected: KnowledgeLevel,
    onSelect: (KnowledgeLevel) -> Unit,
    fontSize: TextUnit,
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KnowledgeLevel.entries.forEach { level ->
            val (center, edge) = LevelColors.getValue(level)
            val isSelected = level == selected
            ChipBox(
                text = level.name,
                textColor = Color.White,
                fill = Brush.radialGradient(listOf(center, edge)),
                border = if (isSelected) 2.dp else 0.5.dp,
                borderColor = Color.White,
                fontSize = fontSize,
                enabled = enabled,
                onClick = { onSelect(level) },
                modifier = Modifier.weight(1f).alpha(if (isSelected) 1f else 0.5f),
            )
        }
    }
}

/**
 * "Time Commitment": повзунок цілих годин на тиждень у межах бекенда ([range]), без рисок кроків.
 * Значення показує бейдж біля заголовка картки ([HoursBadge]); під повзунком межі й скільки це в день.
 */
@Composable
internal fun HoursSlider(
    hours: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    palette: GoalFormPalette,
    labelSize: TextUnit,
) {
    GoalSlider(
        value = hours,
        range = range,
        step = 1,
        onChange = onChange,
        palette = palette,
        startLabel = "${range.first} h",
        endLabel = "${range.last} h",
        hint = perDayLabel(hours),
        labelSize = labelSize,
    )
}

/**
 * Повзунок цілих значень з кроком [step] у стилі форми: градієнтна доріжка без рисок, біла кулька,
 * під ним межі ([startLabel], [endLabel]) і підказка [hint] посередині.
 */
@Composable
internal fun GoalSlider(
    value: Int,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit,
    palette: GoalFormPalette,
    startLabel: String,
    endLabel: String,
    hint: String,
    labelSize: TextUnit,
    enabled: Boolean = true,
) {
    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(((it / step).roundToInt() * step).coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / step - 1,
            enabled = enabled,
            thumb = { SliderThumb(palette) },
            track = { state ->
                val span = state.valueRange.endInclusive - state.valueRange.start
                SliderTrack((state.value - state.valueRange.start) / span, palette)
            },
            modifier = Modifier.fillMaxWidth().height(36.dp),
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText(startLabel, style = khandTextStyle(palette.placeholder, labelSize).copy(shadow = null))
            BasicText(
                text = hint,
                style = khandTextStyle(palette.description, labelSize).copy(shadow = null),
                modifier = Modifier.weight(1f),
            )
            BasicText(endLabel, style = khandTextStyle(palette.placeholder, labelSize).copy(shadow = null))
        }
    }
}

/** Бейдж зі значенням повзунка праворуч від заголовка "Time Commitment". */
@Composable
internal fun HoursBadge(hours: Int, palette: GoalFormPalette, fontSize: TextUnit) = ValueBadge(hoursPerWeekText(hours), palette, fontSize)

/** Градієнтна пігулка зі значенням (години на тиждень, час вузла). */
@Composable
internal fun ValueBadge(text: String, palette: GoalFormPalette, fontSize: TextUnit) {
    BasicText(
        text = text,
        style = khandTextStyle(palette.actionText, fontSize).copy(shadow = null),
        maxLines = 1,
        modifier = Modifier
            .clip(TagShape)
            .background(palette.trackActive, TagShape)
            .padding(horizontal = 14.dp, vertical = 2.dp),
    )
}

/** Чипи одного вибору (категорія вузла): прозорі з рамкою, вибраний з градієнтною заливкою. */
@Composable
internal fun <T> OptionChips(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    palette: GoalFormPalette,
    fontSize: TextUnit,
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            ChipBox(
                text = label(option),
                textColor = if (isSelected) palette.actionText else palette.fieldText,
                fill = if (isSelected) palette.trackActive else SolidColor(Color.Transparent),
                border = if (isSelected) 1.5.dp else 0.5.dp,
                borderColor = if (isSelected) Color.White else palette.placeholder,
                fontSize = fontSize,
                enabled = enabled,
                onClick = { onSelect(option) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Підпис над полем форми, як заголовки карток. */
@Composable
internal fun GoalFormLabeled(
    label: String,
    palette: GoalFormPalette,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(label, style = goalFormTextStyle(palette.cardTitle, 16.sp), modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        content()
    }
}

private val DialogShape = RoundedCornerShape(15.dp)
private val DialogBorder = Color(0xFFF8F8F8)

// Світла тема: бузковий градієнт фону застосунку (у діалогу немає екрана позаду, з яким змішувати скло)
private val LightDialogFill = Brush.verticalGradient(listOf(Color(0xFFEBC6F2), Color(0xFFD39DE0)))

/**
 * Діалог у стилі форми: картка на "туманності" (у світлій темі на бузковому градієнті), вміст гортається.
 * [dismissible] false, поки йде запит: тап поза діалогом його не закриває.
 */
@Composable
internal fun GoalFormDialog(
    palette: GoalFormPalette,
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill = if (palette.dark) {
        Modifier.nebulaFill(imageResource(Res.drawable.nebula_stars), DialogShape)
    } else {
        Modifier.background(LightDialogFill)
    }
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(DialogShape)
                .then(fill)
                .border(0.5.dp, DialogBorder, DialogShape)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

/** Заголовок діалогу форми по центру. */
@Composable
internal fun GoalFormDialogTitle(text: String, palette: GoalFormPalette) {
    BasicText(text, style = goalFormTextStyle(palette.title, 26.sp, align = TextAlign.Center), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun SliderThumb(palette: GoalFormPalette) {
    Box(
        Modifier
            .size(26.dp)
            .outerShadow(CircleShape, DropShadow)
            .background(Color.White, CircleShape)
            .border(3.dp, palette.thumbBorder, CircleShape),
    )
}

/** Доріжка: пройдена частина ([fraction] від початку) градієнтом, решта напівпрозора. */
@Composable
private fun SliderTrack(fraction: Float, palette: GoalFormPalette) {
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val corner = CornerRadius(size.height / 2f)
        drawRoundRect(palette.trackInactive, cornerRadius = corner)
        val activeWidth = size.width * fraction.coerceIn(0f, 1f)
        if (activeWidth > 0f) {
            drawRoundRect(palette.trackActive, size = Size(activeWidth, size.height), cornerRadius = corner)
        }
    }
}

@Composable
private fun ChipBox(
    text: String,
    textColor: Color,
    fill: Brush,
    border: Dp,
    borderColor: Color,
    fontSize: TextUnit,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 32.dp)
            .outerShadow(ChipShape, DropShadow)
            .clip(ChipShape)
            .background(fill)
            .border(border, borderColor, ChipShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = khandTextStyle(textColor, fontSize).copy(shadow = null), maxLines = 1)
    }
}

/** "Quick Example Tags": пігулки з темами, тап підставляє тему в поле цілі. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExampleTags(
    tags: List<ExampleTag>,
    onTag: (ExampleTag) -> Unit,
    palette: GoalFormPalette,
    titleSize: TextUnit,
    tagSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BasicText("Quick Example Tags", style = goalFormTextStyle(palette.cardTitle, titleSize))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tags.forEach { tag ->
                BasicText(
                    text = tag.label,
                    style = goalFormTextStyle(palette.tagText, tagSize),
                    maxLines = 1,
                    modifier = Modifier
                        .clip(TagShape)
                        .background(palette.tagFill, TagShape)
                        .clickable { onTag(tag) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Кнопка з рамкою, як SKIP в онбордингу (SKIP, BACK, CANCEL). */
@Composable
internal fun OutlineFormButton(
    text: String,
    palette: GoalFormPalette,
    fontSize: TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .outerShadow(ButtonShape, BoxShadow(radius = 4.dp, color = NodusColors.Shadow, offset = DpOffset(0.dp, 2.dp)))
            .border(1.dp, palette.outline, ButtonShape)
            .clip(ButtonShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = khandTextStyle(palette.outline, fontSize), maxLines = 1)
    }
}

/** Головна дія (NEXT, GENERATE, PUBLISH): у темній темі заливка NEXT з онбордингу, у світлій акцентна. */
@Composable
internal fun ActionFormButton(
    text: String,
    palette: GoalFormPalette,
    fontSize: TextUnit,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .outerShadow(ButtonShape, DropShadow)
            .drawBehind {
                val corner = CornerRadius(10.dp.toPx())
                if (danger) {
                    drawRoundRect(DangerFill, cornerRadius = corner)
                } else if (palette.dark) {
                    ActionFillDark.forEach { drawRoundRect(it, cornerRadius = corner, blendMode = BlendMode.Softlight) }
                } else {
                    drawRoundRect(ActionFillLight, cornerRadius = corner)
                }
            }
            .clip(ButtonShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        BasicText(text, style = khandTextStyle(if (danger) DangerText else palette.actionText, fontSize), maxLines = 1)
    }
}

/** CANCEL і головна дія діалогу; поки йде запит, на дії крутиться індикатор, обидві кнопки вимкнені. */
@Composable
internal fun GoalFormDialogButtons(
    palette: GoalFormPalette,
    confirm: String,
    busy: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    danger: Boolean = false,
) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlineFormButton("CANCEL", palette, 20.sp, onCancel, Modifier.weight(1f).height(44.dp), enabled = !busy)
        ActionFormButton(
            text = confirm,
            palette = palette,
            fontSize = 20.sp,
            enabled = !busy,
            onClick = onConfirm,
            modifier = Modifier.weight(1f).height(44.dp),
            danger = danger,
            leading = if (busy) {
                { CircularProgressIndicator(Modifier.size(18.dp), color = if (danger) DangerText else palette.actionText, strokeWidth = 2.dp) }
            } else {
                null
            },
        )
    }
}

/**
 * Підтвердження дії в стилі форми (видалення дерева, вузла, акаунта): заголовок, пояснення й дві кнопки.
 * [danger]: незворотна дія, кнопка червона.
 */
@Composable
internal fun GoalFormConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    danger: Boolean = true,
) {
    val palette = if (LocalThemeState.current.isDark) GoalFormPalette.Dark else GoalFormPalette.Light
    GoalFormDialog(palette, onDismiss, dismissible = !busy) {
        GoalFormDialogTitle(title, palette)
        BasicText(
            text = text,
            style = khandTextStyle(palette.description, 17.sp).copy(lineHeight = 22.sp),
            modifier = Modifier.fillMaxWidth(),
        )
        GoalFormDialogButtons(palette, confirm, busy, onCancel = onDismiss, onConfirm = onConfirm, danger = danger)
    }
}

/** Рядок помилки під формою (зарезервованої висоти не має: з'являється лише після невдалої дії). */
@Composable
internal fun GoalFormError(text: String, palette: GoalFormPalette, modifier: Modifier = Modifier) {
    BasicText(text, style = khandTextStyle(palette.error, 16.sp, TextAlign.Start).copy(shadow = null), modifier = modifier.fillMaxWidth())
}

/** Відступ між блоками форми. */
internal val GoalFormGap = 16.dp

/** Висота поля цілі: у макеті 252 з 1024 px на десктопі й близько 220 з 917 на телефоні. */
internal fun goalFieldHeight(expanded: Boolean): Dp = if (expanded) 220.dp else 190.dp
