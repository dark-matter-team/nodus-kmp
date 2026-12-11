package com.darkmatter.nodus.ui.screens.goallab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import com.darkmatter.nodus.ui.screens.auth.softLightFill
import com.darkmatter.nodus.ui.theme.NodusColors
import com.darkmatter.nodus.ui.theme.iosevkaCharonFontFamily
import com.darkmatter.nodus.ui.theme.outerShadow
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.ic_delete
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.Shadow as TextShadow
import androidx.compose.ui.graphics.shadow.Shadow as BoxShadow

/** Кольори Goal Lab з макетів "IOS Main Page Dark / Light" (перший екран). */
internal class GoalLabPalette(
    val header: Color,
    val cardTitle: Color,
    val cardText: Color,
    val pillFill: Color,
    val pillText: Color,
    val accentFill: Brush,
    val accentText: Color,
    val archiveTitle: Brush,
    val arrowCircle: Color,
    val arrow: Color,
) {
    companion object {
        val Dark = GoalLabPalette(
            header = Color(0xFFECECEC),
            cardTitle = Color(0xFFF8F8F8),
            cardText = Color(0xFFADA9DA),
            pillFill = Color(0xFFE4DAFF).copy(alpha = 0.8f),
            pillText = Color(0xFF111C61),
            accentFill = Brush.horizontalGradient(
                0.317f to Color(0xFF8651AC),
                0.776f to Color(0xFF481969),
                1f to Color(0xFF340F4E),
            ),
            accentText = Color(0xFFF4EAF9),
            // Світліше, ніж у макеті (7D5BD7 -> C0AEF3): на фіолетовій картці той градієнт мав замалий контраст
            archiveTitle = Brush.horizontalGradient(0f to Color(0xFFC9B6FF), 0.78f to Color(0xFFF3E8FF)),
            arrowCircle = Color(0xFFAF9AE9).copy(alpha = 0.6f),
            arrow = Color(0xFF210372),
        )

        val Light = GoalLabPalette(
            header = Color(0xFFECECEC),
            cardTitle = Color(0xFF652C81),
            cardText = Color(0xFF822CAD),
            pillFill = Color(0xFFF5E1FB).copy(alpha = 0.8f),
            pillText = Color(0xFF652C81),
            accentFill = Brush.horizontalGradient(
                listOf(Color(0xFF9941B4).copy(alpha = 0.8f), Color(0xFF672484).copy(alpha = 0.8f)),
            ),
            accentText = Color(0xFFF4EAF9),
            archiveTitle = SolidColor(Color(0xFF652C81)),
            arrowCircle = Color.White.copy(alpha = 0.6f),
            arrow = Color(0xFF652C81),
        )
    }
}

private val CardShape = RoundedCornerShape(10.dp)
private val PillShape = RoundedCornerShape(14.dp)
private val CardFill = Color(0xFFF8F8F8).copy(alpha = 0.67f)
private val CardBorder = Color(0xFFF8F8F8)
private val ProgressTrackBottom = Color(0xFF9888E8).copy(alpha = 0.47f)
private val ProgressTrackTop = Color(0xFFE36AF3).copy(alpha = 0.47f)
private val ProgressFill = Color(0xFFE36AF3)

private val DropShadow = BoxShadow(radius = 4.dp, color = NodusColors.Shadow, offset = DpOffset(0.dp, 4.dp))

@Composable
internal fun goalLabTextStyle(
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Bold,
    brush: Brush? = null,
): TextStyle {
    val shadow = with(LocalDensity.current) {
        TextShadow(color = NodusColors.Shadow, offset = Offset(0f, 4.dp.toPx()), blurRadius = 4.dp.toPx())
    }
    val base = TextStyle(
        fontFamily = iosevkaCharonFontFamily(),
        fontWeight = fontWeight,
        fontSize = fontSize,
        shadow = shadow,
    )
    return if (brush != null) base.copy(brush = brush) else base.copy(color = color)
}

/** Скляна картка: напівпрозора заливка soft-light, тонка світла рамка й тінь знизу. */
@Composable
internal fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .outerShadow(CardShape, DropShadow)
            .softLightFill(CardFill, corner = 10.dp)
            .border(0.5.dp, CardBorder, CardShape),
    ) {
        content()
    }
}

/** Червона заливка небезпечних дій (Delete, Delete account), як плашка Advanced у формі цілі. */
internal val DangerFill = Brush.horizontalGradient(
    0f to Color(0xFFC71517).copy(alpha = 0.85f),
    0.5f to Color(0xFF951B1D).copy(alpha = 0.85f),
    1f to Color(0xFFC71517).copy(alpha = 0.85f),
)
internal val DangerText = Color(0xFFFFE3EA)

/**
 * Кнопка-пігулка з макета: Open з градієнтом, Archive світла, Delete червона ([DangerFill]).
 * [icon] малюється перед текстом кольором тексту; [leading] для іншого вмісту (індикатор, коло з плюсом).
 */
@Composable
internal fun PillButton(
    text: String,
    fill: Brush,
    textColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    fontSize: TextUnit = 14.sp,
    icon: DrawableResource? = null,
    leading: (@Composable () -> Unit)? = icon?.let { res ->
        { Icon(painterResource(res), contentDescription = null, tint = textColor, modifier = Modifier.size(fontSize.value.dp * 1.15f)) }
    },
) {
    Row(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.5f)
            .outerShadow(PillShape, DropShadow)
            .clip(PillShape)
            .background(fill)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Text(text, style = goalLabTextStyle(textColor, fontSize), maxLines = 1)
    }
}

/**
 * Кругла червона кнопка з кошиком: видалення, яке впізнається без підпису й займає мало місця в ряду кнопок.
 * [description] читає екранний диктор.
 */
@Composable
internal fun DeleteIconButton(enabled: Boolean, onClick: () -> Unit, description: String, size: Dp = 40.dp) =
    RoundIconButton(Res.drawable.ic_delete, description, DangerFill, DangerText, enabled, onClick, size)

/**
 * Кругла кнопка з іконкою без підпису (видалення, редагування). Сам кружок [size], а область натискання
 * не менша за 48 dp, як вимагають Material і HIG; [description] читає екранний диктор.
 */
@Composable
internal fun RoundIconButton(
    icon: DrawableResource,
    description: String,
    fill: Brush,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    size: Dp = 40.dp,
) {
    Box(
        modifier = Modifier
            .size(maxOf(size, MinTouchTarget))
            .clip(CircleShape)
            .clickable(enabled = enabled, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .alpha(if (enabled) 1f else 0.5f)
                .outerShadow(CircleShape, DropShadow)
                .clip(CircleShape)
                .background(fill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.55f))
        }
    }
}

/** Мінімальна область натискання за Material і HIG. */
internal val MinTouchTarget = 48.dp

@Composable
internal fun RoadmapCard(
    roadmap: RoadmapSummaryDto,
    palette: GoalLabPalette,
    busy: Boolean,
    // Пройдений час дерева; поки його нема, прогрес рахується за вузлами
    time: TimeProgress? = null,
    // Кнопка праворуч від рядка "Beginner | 5 Hours Per Week" (Publish для активних дерев)
    detailsAction: (@Composable (enabled: Boolean) -> Unit)? = null,
    actions: @Composable RowScope.(enabled: Boolean) -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                text = roadmap.title,
                style = goalLabTextStyle(palette.cardTitle, 24.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = roadmap.progressLabel(time),
                style = goalLabTextStyle(palette.cardText, 14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ProgressLine(roadmap.progress(time), Modifier.padding(top = 14.dp).fillMaxWidth())
            Row(modifier = Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = roadmap.detailsLabel(),
                    style = goalLabTextStyle(palette.cardText, 14.sp, FontWeight.Medium),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                detailsAction?.invoke(!busy)
            }
            Row(
                modifier = Modifier.padding(top = 18.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(15.dp),
            ) {
                actions(!busy)
            }
        }
    }
}

/** Смуга прогресу: доріжка з двох шарів soft-light, як у макеті, і заповнена частина. */
@Composable
internal fun ProgressLine(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(6.dp)
            .drawBehind {
                val corner = CornerRadius(size.height / 2f)
                drawRoundRect(ProgressTrackBottom, cornerRadius = corner, blendMode = BlendMode.Softlight)
                drawRoundRect(ProgressTrackTop, cornerRadius = corner, blendMode = BlendMode.Softlight)
                if (progress > 0f) {
                    drawRoundRect(ProgressFill, size = Size(size.width * progress, size.height), cornerRadius = corner)
                }
            }
            .border(0.5.dp, CardBorder, RoundedCornerShape(3.dp)),
    )
}

/** Згорнутий блок "Archive & Paused (N)" зі стрілкою; клік розгортає архів під ним. */
@Composable
internal fun ArchiveHeader(count: Int, expanded: Boolean, palette: GoalLabPalette, onClick: () -> Unit) {
    // На десктопі не ширший за картку дерева, як у колонці макета
    GlassCard(Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(CardShape).clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 85.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Archive & Paused ($count)",
                style = goalLabTextStyle(palette.cardTitle, 24.sp, brush = palette.archiveTitle),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier.padding(end = 12.dp).size(36.dp).background(palette.arrowCircle, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                ArrowDown(palette.arrow, Modifier.size(20.dp).rotate(if (expanded) 180f else 0f))
            }
        }
    }
}

@Composable
private fun ArrowDown(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 2.dp.toPx()
        val midX = size.width / 2f
        drawLine(color, Offset(midX, 0f), Offset(midX, size.height), stroke, StrokeCap.Round)
        drawLine(color, Offset(midX - size.width * 0.4f, size.height * 0.55f), Offset(midX, size.height), stroke, StrokeCap.Round)
        drawLine(color, Offset(midX + size.width * 0.4f, size.height * 0.55f), Offset(midX, size.height), stroke, StrokeCap.Round)
    }
}

/** Кнопка "+ NEW GOAL" у шапці; на широкому екрані більша, як на десктопному макеті. */
@Composable
internal fun NewGoalButton(large: Boolean, palette: GoalLabPalette, onClick: () -> Unit) {
    val circle = if (large) 44.dp else 28.dp
    PillButton(
        text = "NEW GOAL",
        fill = palette.accentFill,
        textColor = palette.accentText,
        enabled = true,
        onClick = onClick,
        height = if (large) 64.dp else 42.dp,
        fontSize = if (large) 24.sp else 18.sp,
        leading = {
            Box(Modifier.size(circle).background(palette.accentText.copy(alpha = 0.18f), CircleShape)) {
                PlusSign(palette.accentText, Modifier.matchParentSize().padding(circle * 0.27f))
            }
        },
    )
}

/** Плюс двома лініями: символ "+" зі шрифту зсунутий базовою лінією й не стає точно в центр кола. */
@Composable
private fun PlusSign(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.16f
        drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), stroke, StrokeCap.Round)
        drawLine(color, Offset(center.x, 0f), Offset(center.x, size.height), stroke, StrokeCap.Round)
    }
}
