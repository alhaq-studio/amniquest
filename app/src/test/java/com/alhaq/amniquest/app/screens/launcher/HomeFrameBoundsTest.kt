package com.alhaq.amniquest.app.screens.launcher

import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFrameBoundsTest {

    @Test
    fun clampTransformToFrame_keepsWidgetInsideFrameWhenExtremeOffsetsGiven() {
        val frameW = 1080f
        val frameH = 1920f
        val itemLeft = 50f
        val itemTop = 100f
        val itemW = 400f
        val itemH = 400f
        val padding = 10f

        val (txRight, tyBottom, effScale) = clampTransformToFrame(
            frameWidth = frameW,
            frameHeight = frameH,
            itemLeft = itemLeft,
            itemTop = itemTop,
            itemWidth = itemW,
            itemHeight = itemH,
            desiredScale = 1.5f,
            desiredOffsetX = 9999f,
            desiredOffsetY = 9999f,
            paddingPx = padding
        )

        val scaledW = itemW * effScale
        val scaledH = itemH * effScale
        val centerX = itemLeft + itemW / 2f
        val centerY = itemTop + itemH / 2f
        val rightEdge = centerX + scaledW / 2f + txRight
        val bottomEdge = centerY + scaledH / 2f + tyBottom

        assertTrue("Right edge ($rightEdge) exceeded frame ($frameW - $padding)", rightEdge <= frameW - padding + 0.01f)
        assertTrue("Bottom edge ($bottomEdge) exceeded frame ($frameH - $padding)", bottomEdge <= frameH - padding + 0.01f)

        val (txLeft, tyTop, _) = clampTransformToFrame(
            frameWidth = frameW,
            frameHeight = frameH,
            itemLeft = itemLeft,
            itemTop = itemTop,
            itemWidth = itemW,
            itemHeight = itemH,
            desiredScale = 1.5f,
            desiredOffsetX = -9999f,
            desiredOffsetY = -9999f,
            paddingPx = padding
        )
        val leftEdge = centerX - scaledW / 2f + txLeft
        val topEdge = centerY - scaledH / 2f + tyTop

        assertTrue("Left edge ($leftEdge) exited frame ($padding)", leftEdge >= padding - 0.01f)
        assertTrue("Top edge ($topEdge) exited frame ($padding)", topEdge >= padding - 0.01f)
    }

    @Test
    fun clampTransformToFrame_capsOversizedScaleToFitFrame() {
        val frameW = 300f
        val frameH = 300f
        val (_, _, effScale) = clampTransformToFrame(
            frameWidth = frameW,
            frameHeight = frameH,
            itemLeft = 20f,
            itemTop = 20f,
            itemWidth = 260f,
            itemHeight = 260f,
            desiredScale = 1.6f,
            desiredOffsetX = 0f,
            desiredOffsetY = 0f,
            paddingPx = 10f
        )
        assertTrue("Effective scale ($effScale) should fit inside 280px", 260f * effScale <= 280f + 0.01f)
    }
}
