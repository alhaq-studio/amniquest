package com.alhaq.amniquest.app.screens.launcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

object HomeLayoutPresets {
    val all: List<String> = listOf(
        "Classic",
        "Light Split",
        "Bento Top",
        "Focus Carousel",
        "Mint Bento",
        "Editorial",
        "Brutalist",
        "Glass Aura"
    )
}

object HomeCustomizationBounds {
    const val MIN_WIDGET_SCALE = 0.5f
    const val MAX_WIDGET_SCALE = 1.6f
    const val MIN_WIDGET_ALPHA = 0.15f
    const val MAX_WIDGET_ALPHA = 1.0f

    const val MIN_CLOCK_SIZE_SP = 22f
    const val MAX_CLOCK_SIZE_SP = 60f

    const val MIN_TODAY_QUESTS_SIZE_SP = 16f
    const val MAX_TODAY_QUESTS_SIZE_SP = 40f

    const val MIN_QUEST_ITEM_SIZE_SP = 14f
    const val MAX_QUEST_ITEM_SIZE_SP = 28f

    const val MIN_SHORTCUT_SIZE_SP = 14f
    const val MAX_SHORTCUT_SIZE_SP = 26f

    const val SLIDER_OFFSET_MIN = -140f
    const val SLIDER_OFFSET_MAX = 140f
}

/**
 * Computes clamped translation (tx, ty) and effective scale so an element of unscaled size
 * [itemSize] positioned at [itemTopLeft] inside a frame of [frameSize] never exits the frame.
 */
fun clampTransformToFrame(
    frameWidth: Float,
    frameHeight: Float,
    itemLeft: Float,
    itemTop: Float,
    itemWidth: Float,
    itemHeight: Float,
    desiredScale: Float,
    desiredOffsetX: Float,
    desiredOffsetY: Float,
    paddingPx: Float = 0f
): Triple<Float, Float, Float> {
    if (frameWidth <= 0f || frameHeight <= 0f || itemWidth <= 0f || itemHeight <= 0f) {
        return Triple(
            desiredOffsetX.coerceIn(HomeCustomizationBounds.SLIDER_OFFSET_MIN, HomeCustomizationBounds.SLIDER_OFFSET_MAX),
            desiredOffsetY.coerceIn(HomeCustomizationBounds.SLIDER_OFFSET_MIN, HomeCustomizationBounds.SLIDER_OFFSET_MAX),
            desiredScale.coerceIn(HomeCustomizationBounds.MIN_WIDGET_SCALE, HomeCustomizationBounds.MAX_WIDGET_SCALE)
        )
    }

    val safeW = (frameWidth - 2f * paddingPx).coerceAtLeast(1f)
    val safeH = (frameHeight - 2f * paddingPx).coerceAtLeast(1f)
    val maxScaleX = safeW / itemWidth
    val maxScaleY = safeH / itemHeight
    val effectiveScale = desiredScale
        .coerceIn(HomeCustomizationBounds.MIN_WIDGET_SCALE, HomeCustomizationBounds.MAX_WIDGET_SCALE)
        .coerceAtMost(minOf(maxScaleX, maxScaleY).coerceAtLeast(HomeCustomizationBounds.MIN_WIDGET_SCALE))

    val scaledW = itemWidth * effectiveScale
    val scaledH = itemHeight * effectiveScale

    val centerX = itemLeft + itemWidth / 2f
    val centerY = itemTop + itemHeight / 2f

    val minTx = paddingPx - (centerX - scaledW / 2f)
    val maxTx = (frameWidth - paddingPx) - (centerX + scaledW / 2f)
    val clampedTx = if (minTx > maxTx) (minTx + maxTx) / 2f else desiredOffsetX.coerceIn(minTx, maxTx)

    val minTy = paddingPx - (centerY - scaledH / 2f)
    val maxTy = (frameHeight - paddingPx) - (centerY + scaledH / 2f)
    val clampedTy = if (minTy > maxTy) (minTy + maxTy) / 2f else desiredOffsetY.coerceIn(minTy, maxTy)

    return Triple(clampedTx, clampedTy, effectiveScale)
}

fun Modifier.boundedTransformInFrame(
    frameCoordinates: LayoutCoordinates?,
    desiredScale: Float = 1f,
    desiredOffsetX: Float = 0f,
    desiredOffsetY: Float = 0f,
    alpha: Float = 1f
): Modifier = composed {
    val paddingPx = with(LocalDensity.current) { 4.dp.toPx() }
    var itemTopLeft by remember { mutableStateOf(Offset.Zero) }
    var itemSize by remember { mutableStateOf(IntSize.Zero) }

    val frameSize = frameCoordinates?.takeIf { it.isAttached }?.size ?: IntSize.Zero
    val (tx, ty, effScale) = clampTransformToFrame(
        frameWidth = frameSize.width.toFloat(),
        frameHeight = frameSize.height.toFloat(),
        itemLeft = itemTopLeft.x,
        itemTop = itemTopLeft.y,
        itemWidth = itemSize.width.toFloat(),
        itemHeight = itemSize.height.toFloat(),
        desiredScale = desiredScale,
        desiredOffsetX = desiredOffsetX,
        desiredOffsetY = desiredOffsetY,
        paddingPx = paddingPx
    )

    this
        .onGloballyPositioned { coords ->
            itemSize = coords.size
            val parent = frameCoordinates?.takeIf { it.isAttached }
            if (parent != null && coords.isAttached) {
                itemTopLeft = parent.localPositionOf(coords, Offset.Zero)
            }
        }
        .graphicsLayer {
            scaleX = effScale
            scaleY = effScale
            translationX = tx
            translationY = ty
            this.alpha = alpha
        }
}
