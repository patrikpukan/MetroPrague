package dev.pukan.metroprague.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeToRemoveCardTest {

    @Test
    fun `calculateDetentOffset clamps non-positive drag and zero width to zero`() {
        assertEquals(0f, calculateDetentOffset(rawDragPx = 0f, widthPx = 400f, isArmed = false), 0.001f)
        assertEquals(0f, calculateDetentOffset(rawDragPx = -50f, widthPx = 400f, isArmed = false), 0.001f)
        assertEquals(0f, calculateDetentOffset(rawDragPx = 100f, widthPx = 0f, isArmed = false), 0.001f)
    }

    @Test
    fun `calculateDetentOffset follows finger linearly before detent zone`() {
        val width = 400f
        val drag = width * 0.20f
        assertEquals(drag, calculateDetentOffset(drag, width, isArmed = false), 0.001f)
    }

    @Test
    fun `calculateDetentOffset applies sticky resistance inside middle detent zone`() {
        val width = 400f
        val detentStart = width * DETENT_START_FRACTION
        val midDetentDrag = width * 0.40f
        val visual = calculateDetentOffset(midDetentDrag, width, isArmed = false)

        val expected = detentStart + (midDetentDrag - detentStart) * DETENT_RESISTANCE
        assertEquals(expected, visual, 0.001f)
        assertTrue(visual < midDetentDrag)
    }

    @Test
    fun `calculateDetentOffset tracks finger directly once armed and clamps at width`() {
        val width = 400f
        assertEquals(200f, calculateDetentOffset(200f, width, isArmed = true), 0.001f)
        assertEquals(width, calculateDetentOffset(500f, width, isArmed = true), 0.001f)
    }
}
