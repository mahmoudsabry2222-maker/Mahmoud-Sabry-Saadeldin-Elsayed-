package com.example.core.ui

/**
 * Pure scroll-offset state controller for a collapsible feed header.
 *
 * Behavior:
 * - Scrolling down (negative available delta in Compose NestedScrollConnection.onPreScroll, or positive consumed scroll):
 *   header smoothly collapses from 0 down to `-maxCollapsePx`.
 * - Scrolling up (positive dy in NestedScrollConnection, or negative delta):
 *   header immediately reveals smoothly back toward 0.
 * - When the list is at the very top (`firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0`),
 *   header resets cleanly to 0 (fully expanded).
 */
class CollapsibleHeaderScrollCalculator(
    maxCollapsePx: Float = 0f
) {
    var maxCollapsePx: Float = maxCollapsePx.coerceAtLeast(0f)
        private set

    var offsetPx: Float = 0f
        private set

    fun updateMaxCollapsePx(heightPx: Float) {
        val normalized = heightPx.coerceAtLeast(0f)
        maxCollapsePx = normalized
        offsetPx = offsetPx.coerceIn(-normalized, 0f)
    }

    /**
     * Applies a vertical scroll delta in Compose NestedScroll coordinates:
     * negative delta.y = scrolling down (content moving up), which collapses the header;
     * positive delta.y = scrolling up (content moving down), which immediately reveals the header.
     */
    fun onVerticalScrollDelta(deltaY: Float): Float {
        if (maxCollapsePx <= 0f) {
            offsetPx = 0f
            return 0f
        }
        val previous = offsetPx
        val next = (previous + deltaY).coerceIn(-maxCollapsePx, 0f)
        offsetPx = next
        return next - previous
    }

    fun ensureExpandedAtTop(firstVisibleItemIndex: Int, firstVisibleItemScrollOffset: Int) {
        if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset <= 4) {
            offsetPx = 0f
        }
    }

    fun resetExpanded() {
        offsetPx = 0f
    }

    val collapseFraction: Float
        get() = if (maxCollapsePx <= 0f) 0f else (-offsetPx / maxCollapsePx).coerceIn(0f, 1f)

    val visibleHeightPx: Float
        get() = (maxCollapsePx + offsetPx).coerceIn(0f, maxCollapsePx)
}
