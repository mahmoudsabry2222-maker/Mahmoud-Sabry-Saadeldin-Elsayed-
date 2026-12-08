package com.example

import com.example.core.ui.CollapsibleHeaderScrollCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class CollapsibleHeaderScrollCalculatorTest {

    @Test
    fun scrollDownCollapsesAndScrollUpRevealsImmediatelyWithinBounds() {
        val calc = CollapsibleHeaderScrollCalculator(maxCollapsePx = 120f)
        assertEquals(0f, calc.offsetPx, 0.001f)
        assertEquals(0f, calc.collapseFraction, 0.001f)
        assertEquals(120f, calc.visibleHeightPx, 0.001f)

        // Scroll down 50px (negative deltaY in Compose NestedScroll coordinates)
        val consumed1 = calc.onVerticalScrollDelta(-50f)
        assertEquals(-50f, consumed1, 0.001f)
        assertEquals(-50f, calc.offsetPx, 0.001f)
        assertEquals(70f, calc.visibleHeightPx, 0.001f)

        // Over-scroll down 200px -> clamped at -120px
        val consumed2 = calc.onVerticalScrollDelta(-200f)
        assertEquals(-70f, consumed2, 0.001f)
        assertEquals(-120f, calc.offsetPx, 0.001f)
        assertEquals(1f, calc.collapseFraction, 0.001f)
        assertEquals(0f, calc.visibleHeightPx, 0.001f)

        // Scroll up 30px -> immediately reveals 30px
        val consumed3 = calc.onVerticalScrollDelta(30f)
        assertEquals(30f, consumed3, 0.001f)
        assertEquals(-90f, calc.offsetPx, 0.001f)
        assertEquals(30f, calc.visibleHeightPx, 0.001f)

        // Scroll up past top -> clamped at 0px
        val consumed4 = calc.onVerticalScrollDelta(200f)
        assertEquals(90f, consumed4, 0.001f)
        assertEquals(0f, calc.offsetPx, 0.001f)
        assertEquals(0f, calc.collapseFraction, 0.001f)
    }

    @Test
    fun ensureExpandedAtTopAndZeroHeightGuardsWorkCorrectly() {
        val calc = CollapsibleHeaderScrollCalculator(maxCollapsePx = 100f)
        calc.onVerticalScrollDelta(-80f)
        assertEquals(-80f, calc.offsetPx, 0.001f)

        // List still scrolled -> remains collapsed
        calc.ensureExpandedAtTop(firstVisibleItemIndex = 2, firstVisibleItemScrollOffset = 0)
        assertEquals(-80f, calc.offsetPx, 0.001f)

        // List returned to top -> cleanly expands
        calc.ensureExpandedAtTop(firstVisibleItemIndex = 0, firstVisibleItemScrollOffset = 0)
        assertEquals(0f, calc.offsetPx, 0.001f)

        // Shrinking maxCollapsePx clamps offset safely
        calc.onVerticalScrollDelta(-90f)
        calc.updateMaxCollapsePx(60f)
        assertEquals(-60f, calc.offsetPx, 0.001f)

        // Zero max height prevents drift
        calc.updateMaxCollapsePx(0f)
        assertEquals(0f, calc.onVerticalScrollDelta(-40f), 0.001f)
        assertEquals(0f, calc.offsetPx, 0.001f)

        calc.updateMaxCollapsePx(100f)
        calc.onVerticalScrollDelta(-50f)
        calc.resetExpanded()
        assertEquals(0f, calc.offsetPx, 0.001f)
    }
}
