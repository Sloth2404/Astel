package com.nocturne.music.core.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionBoundaryTrackerTest {

    private class FakeItem(
        override val index: Int,
        override val key: Any,
        override val offset: Int,
        override val size: Int,
    ) : LazyListItemInfo

    private class FakeLayout(
        override val visibleItemsInfo: List<LazyListItemInfo>,
        override val viewportStartOffset: Int = 0,
        override val viewportEndOffset: Int = 2400,
        override val totalItemsCount: Int = 10,
        override val mainAxisItemSpacing: Int = 0,
    ) : LazyListLayoutInfo {
        override val viewportSize: IntSize get() = IntSize(1080, 2400)
        override val orientation: Orientation get() = Orientation.Vertical
        override val reverseLayout: Boolean get() = false
        override val beforeContentPadding: Int get() = 0
        override val afterContentPadding: Int get() = 0
    }

    private fun item(index: Int, key: Any, offset: Int, size: Int = 900) =
        FakeItem(index, key, offset, size)

    private fun SectionBoundaryTracker.byIndex(): Map<Int, SectionSnapBoundary> =
        boundaries().associateBy { it.index }

    @Test
    fun tracksVisibleBoundariesAndShiftsThemAcrossScrolls() {
        val tracker = SectionBoundaryTracker(SectionStartSelector.AllItems, allItems = true)
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(0, "a", 0),
                    item(1, "b", 900),
                    item(2, "c", 1800),
                )
            )
        )
        var map = tracker.byIndex()
        assertEquals(3, map.size)
        assertEquals(0f, map.getValue(0).start, 0.01f)
        assertEquals(900f, map.getValue(0).height, 0.01f)
        assertEquals(900f, map.getValue(1).start, 0.01f)
        assertEquals(1800f, map.getValue(2).start, 0.01f)

        // Scroll forward 500px: item 0 moves off-screen top, item 3 enters from the bottom.
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(0, "a", -500),
                    item(1, "b", 400),
                    item(2, "c", 1300),
                    item(3, "d", 2200),
                )
            )
        )
        map = tracker.byIndex()
        assertEquals(-500f, tracker.startForIndex(0)!!, 0.01f)
        assertEquals(400f, map.getValue(1).start, 0.01f)
        assertEquals(1300f, map.getValue(2).start, 0.01f)
        assertEquals(2200f, map.getValue(3).start, 0.01f)
        assertEquals(900f, map.getValue(0).height, 0.01f)

        // Scroll forward another 600px: item 0 is no longer visible but must stay tracked
        // relative to the new rest line (absolute start 0, scroll position 1100 -> -1100).
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(1, "b", -200),
                    item(2, "c", 700),
                    item(3, "d", 1600),
                )
            )
        )
        assertEquals(-1100f, tracker.startForIndex(0)!!, 0.01f)
        assertEquals(-200f, tracker.startForIndex(1)!!, 0.01f)
        val boundaries = tracker.boundaries()
        assertEquals(listOf(0, 1, 2, 3), boundaries.map { it.index })
        assertEquals(900f, boundaries[0].height, 0.01f)
        assertEquals(900f, boundaries[1].height, 0.01f)
    }

    @Test
    fun multiItemSectionHeightSpansUntilNextTrackedBoundary() {
        val selector = SectionStartSelector.keys("header_a", "header_b")
        val tracker = SectionBoundaryTracker(selector, allItems = false)
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(0, "header_a", 0, 100),
                    item(1, "row", 100, 300),
                    item(2, "row", 400, 300),
                    item(3, "header_b", 700, 80),
                    item(4, "row", 780, 200),
                ),
                totalItemsCount = 8,
            )
        )
        val map = tracker.byIndex()
        assertEquals(setOf(0, 3), map.keys)
        assertEquals(700f, map.getValue(0).height, 0.01f)
        assertTrue(map.getValue(3).height.isInfinite())

        // Scrolling keeps the multi-item section start tracked above the viewport.
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(3, "header_b", 400, 80),
                    item(4, "row", 480, 200),
                ),
                totalItemsCount = 8,
            )
        )
        assertEquals(-300f, tracker.startForIndex(0)!!, 0.01f)
        assertEquals(700f, tracker.byIndex().getValue(0).height, 0.01f)
        assertEquals(400f, tracker.byIndex().getValue(3).start, 0.01f)
    }

    @Test
    fun lastBoundaryUsesItsMeasuredItemSize() {
        val selector = SectionStartSelector.keys("header")
        val tracker = SectionBoundaryTracker(selector, allItems = false)
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(0, "header", 0, 100),
                    item(1, "row", 100, 300),
                    item(2, "header", 400, 120),
                ),
                totalItemsCount = 3,
            )
        )
        val map = tracker.byIndex()
        assertEquals(400f, map.getValue(0).height, 0.01f)
        assertEquals(120f, map.getValue(2).height, 0.01f)
    }

    @Test
    fun listDataReplacementClearsStaleBoundaries() {
        val tracker = SectionBoundaryTracker(SectionStartSelector.AllItems, allItems = true)
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(item(0, "old_0", 0), item(1, "old_1", 900)),
                totalItemsCount = 2,
            )
        )
        // Completely new content at the same indices: no common key -> stale entries are dropped.
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(item(0, "new_0", 0), item(1, "new_1", 900)),
                totalItemsCount = 2,
            )
        )
        val boundaries = tracker.boundaries()
        assertEquals(listOf(0, 1), boundaries.map { it.index })
        assertEquals(0f, boundaries[0].start, 0.01f)
        assertEquals(900f, boundaries[1].start, 0.01f)
    }

    @Test
    fun boundariesOutsideTrackingWindowArePruned() {
        val tracker = SectionBoundaryTracker(SectionStartSelector.AllItems, allItems = true)
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(0, "i0", 0, 900),
                    item(1, "i1", 900, 900),
                    item(2, "i2", 1800, 900),
                ),
                totalItemsCount = 50,
            )
        )
        assertEquals(3, tracker.boundaries().size)

        // Scroll down 900px nine times, keeping one overlapping item per layout pass so tracked
        // boundaries shift accurately instead of resetting.
        for (step in 1..9) {
            val base = step * 900
            tracker.sync(
                FakeLayout(
                    visibleItemsInfo = listOf(
                        item(step, "i$step", base - base, 900),
                        item(step + 1, "i${step + 1}", 900, 900),
                        item(step + 2, "i${step + 2}", 1800, 900),
                    ),
                    totalItemsCount = 50,
                )
            )
        }
        // Item 0's boundary start is now -8100, beyond the 3-viewport tracking window.
        assertNull(tracker.startForIndex(0))
        // The boundary exactly at the window edge and near boundaries are retained.
        assertEquals(-7200f, tracker.startForIndex(1)!!, 0.01f)
        // Near boundaries are retained with their shifted positions.
        assertEquals(0f, tracker.startForIndex(9)!!, 0.01f)
        assertEquals(-900f, tracker.startForIndex(8)!!, 0.01f)
        assertEquals(900f, tracker.startForIndex(10)!!, 0.01f)
    }

    @Test
    fun inPlaceKeyChangeRemovesStaleBoundary() {
        val selector = SectionStartSelector.keys("section_a")
        val tracker = SectionBoundaryTracker(selector, allItems = false)
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(0, "section_a", 0, 400),
                    item(1, "section_a", 400, 400),
                ),
                totalItemsCount = 2,
            )
        )
        assertEquals(setOf(0, 1), tracker.byIndex().keys)

        // Item 1 is replaced in-place by a non-boundary item.
        tracker.sync(
            FakeLayout(
                visibleItemsInfo = listOf(
                    item(0, "section_a", 0, 400),
                    item(1, "row", 400, 400),
                ),
                totalItemsCount = 2,
            )
        )
        assertEquals(setOf(0), tracker.byIndex().keys)
    }

    @Test
    fun emptyLayoutResetsBoundaries() {
        val tracker = SectionBoundaryTracker(SectionStartSelector.AllItems, allItems = true)
        tracker.sync(FakeLayout(visibleItemsInfo = listOf(item(0, "a", 0))))
        tracker.sync(FakeLayout(visibleItemsInfo = emptyList(), totalItemsCount = 0))
        assertTrue(tracker.boundaries().isEmpty())
        assertNull(tracker.startForIndex(0))
    }
}
