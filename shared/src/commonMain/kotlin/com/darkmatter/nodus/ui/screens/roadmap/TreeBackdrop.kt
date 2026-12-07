package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.darkmatter.nodus.ui.theme.nebulaFill
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.nebula_photo
import nodus.shared.generated.resources.nebula_stars
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt

/** Бузкова основа світлої панелі (колір панелі в макеті без фото). */
private val LightBase = Color(0xFFF0CFEE)

/** Фото космосу поверх основи: opacity 15% у макеті. */
private const val LIGHT_PHOTO_ALPHA = 0.15f

/**
 * Фон полотна дерева. Темна тема: "туманність", як фон екранів. Світла: "Constellation Tree Panel"
 * з макетів "Desktop Onboarding 2 L" і "Desktop Main Page L", бузкова панель з фото космосу,
 * обрізаним під розмір елемента (як ContentScale.Crop).
 */
@Composable
internal fun Modifier.treeBackdrop(dark: Boolean, shape: Shape = RectangleShape): Modifier =
    if (dark) {
        nebulaFill(imageResource(Res.drawable.nebula_stars), shape)
    } else {
        lightTreeFill(imageResource(Res.drawable.nebula_photo), shape)
    }

private fun Modifier.lightTreeFill(photo: ImageBitmap, shape: Shape): Modifier = drawWithCache {
    // Вирізаємо з фото центральну частину з пропорціями елемента
    val ratio = size.width / size.height
    val photoRatio = photo.width.toFloat() / photo.height
    val srcSize = if (ratio > photoRatio) {
        IntSize(photo.width, (photo.width / ratio).roundToInt().coerceIn(1, photo.height))
    } else {
        IntSize((photo.height * ratio).roundToInt().coerceIn(1, photo.width), photo.height)
    }
    val srcOffset = IntOffset((photo.width - srcSize.width) / 2, (photo.height - srcSize.height) / 2)
    val dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
    val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }

    onDrawBehind {
        clipPath(outline) {
            drawRect(LightBase)
            drawImage(photo, srcOffset, srcSize, dstSize = dstSize, alpha = LIGHT_PHOTO_ALPHA)
        }
    }
}
