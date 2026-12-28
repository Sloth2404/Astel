package com.nocturne.music.core.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockGeometryTest {

    @Test
    fun stackedBarsHaveIndependentHeightsAndVisibleGap() {
        assertEquals(64.dp, DockGeometry.BarHeight)
        assertEquals(10.dp, DockGeometry.BarGap)
        assertEquals(12.dp, DockGeometry.HorizontalMargin)
        assertEquals(10.dp, DockGeometry.BottomMargin)
        // Total dock height above the system navigation inset.
        assertEquals(
            148.dp,
            DockGeometry.BarHeight * 2 + DockGeometry.BarGap + DockGeometry.BottomMargin,
        )
        // Mini-player is a full capsule; the navigation bar keeps its own rounded-rect shape.
        assertEquals(DockGeometry.BarHeight / 2, 32.dp)
        assertEquals(24.dp, DockGeometry.NavCornerRadius)
        assertNotEquals(DockGeometry.BarHeight / 2, DockGeometry.NavCornerRadius)
    }

    @Test
    fun miniPlayerArtworkIsCenteredInCapsuleAndLeavesGapBeforeText() {
        assertEquals(44.dp, DockGeometry.ArtworkSize)
        assertEquals(
            (DockGeometry.BarHeight - DockGeometry.ArtworkSize) / 2,
            DockGeometry.ArtworkInset,
        )
        assertEquals(64.dp, DockGeometry.TitleStartFromLeft)
        assertEquals(
            DockGeometry.ArtworkInset + DockGeometry.ArtworkSize + DockGeometry.TitleGap,
            DockGeometry.TitleStartFromLeft,
        )
    }

    @Test
    fun playbackControlCentersMatchDockedCapsuleLayout() {
        // Row: [prev 44][play 44][next 44] with 6dp end padding, zero spacing.
        assertEquals(28.dp, DockGeometry.NextCenterFromRight)
        assertEquals(72.dp, DockGeometry.PlayCenterFromRight)
        assertEquals(116.dp, DockGeometry.PrevCenterFromRight)

        // Centers are evenly spaced by one button width and stay inside the bar.
        assertEquals(
            DockGeometry.ControlButtonSize,
            DockGeometry.PlayCenterFromRight - DockGeometry.NextCenterFromRight,
        )
        assertEquals(
            DockGeometry.ControlButtonSize,
            DockGeometry.PrevCenterFromRight - DockGeometry.PlayCenterFromRight,
        )
        assertTrue(DockGeometry.NextCenterFromRight > DockGeometry.ControlsEndPadding)
        assertTrue(DockGeometry.PrevCenterFromRight < DockGeometry.BarHeight * 2)
    }

    @Test
    fun titleColumnStillHasRoomOnCompactScreens() {
        // 10 start + 44 art + 10 gap + 6 title-end + 6 controls-end + 3 x 44 buttons = 208dp.
        assertEquals(208.dp, DockGeometry.MiniPlayerFixedWidth)
        // 320dp-wide screen minus 2 x 12dp margins leaves ~88dp for flexible title/artist text.
        val compactBarWidth = 320.dp - DockGeometry.HorizontalMargin * 2
        val flexibleTextWidth = compactBarWidth - DockGeometry.MiniPlayerFixedWidth
        assertEquals(88.dp, flexibleTextWidth)
        assertTrue(flexibleTextWidth >= 64.dp)
    }
}
