package com.nocturne.music.core.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockGeometryTest {

    @Test
    fun stackedBarsHaveIndependentHeightsAndVisibleGap() {
        assertEquals(60.dp, DockGeometry.BarHeight)
        assertEquals(8.dp, DockGeometry.BarGap)
        assertEquals(12.dp, DockGeometry.HorizontalMargin)
        assertEquals(4.dp, DockGeometry.BottomMargin)
        // Total dock height above the system navigation inset.
        assertEquals(
            132.dp,
            DockGeometry.TotalDockHeight,
        )
        assertEquals(
            DockGeometry.BarHeight * 2 + DockGeometry.BarGap + DockGeometry.BottomMargin,
            DockGeometry.TotalDockHeight,
        )
        // Mini-player is a full capsule; the navigation bar keeps its own rounded-rect shape.
        assertEquals(DockGeometry.BarHeight / 2, 30.dp)
        assertEquals(24.dp, DockGeometry.NavCornerRadius)
        assertNotEquals(DockGeometry.BarHeight / 2, DockGeometry.NavCornerRadius)
    }

    @Test
    fun miniPlayerIsSlimmerThanNavigationRow() {
        // Horizontal inset adds 18dp per side on top of the shared 12dp dock margin.
        assertEquals(30.dp, DockGeometry.MiniPlayerSideMargin)
        assertTrue(DockGeometry.MiniPlayerSideMargin > DockGeometry.HorizontalMargin)
        assertEquals(76.dp, DockGeometry.SearchPillWidth)
        assertEquals(8.dp, DockGeometry.NavPillGap)
        assertTrue(DockGeometry.NavPillGap > 0.dp)
    }

    @Test
    fun miniPlayerArtworkIsCenteredInCapsuleAndLeavesGapBeforeText() {
        assertEquals(40.dp, DockGeometry.ArtworkSize)
        assertEquals(
            (DockGeometry.BarHeight - DockGeometry.ArtworkSize) / 2,
            DockGeometry.ArtworkInset,
        )
        assertEquals(58.dp, DockGeometry.TitleStartFromLeft)
        assertEquals(
            DockGeometry.ArtworkInset + DockGeometry.ArtworkSize + DockGeometry.TitleGap,
            DockGeometry.TitleStartFromLeft,
        )
    }

    @Test
    fun playbackControlCentersMatchDockedCapsuleLayout() {
        // Row: [prev 44][play 44][next 44] with 2dp end padding, zero spacing.
        assertEquals(24.dp, DockGeometry.NextCenterFromRight)
        assertEquals(68.dp, DockGeometry.PlayCenterFromRight)
        assertEquals(112.dp, DockGeometry.PrevCenterFromRight)

        // Centers are evenly spaced by one button width and stay inside the bar.
        assertEquals(
            DockGeometry.ControlButtonSize,
            DockGeometry.PlayCenterFromRight - DockGeometry.NextCenterFromRight,
        )
        assertEquals(
            DockGeometry.ControlButtonSize,
            DockGeometry.PrevCenterFromRight - DockGeometry.PlayCenterFromRight,
        )
        assertEquals(44.dp, DockGeometry.ControlButtonSize)
        assertTrue(DockGeometry.NextCenterFromRight > DockGeometry.ControlsEndPadding)
        assertTrue(DockGeometry.PrevCenterFromRight < DockGeometry.BarHeight * 2)
    }

    @Test
    fun titleColumnStillHasRoomOnCompactScreens() {
        // 10 start + 40 art + 8 gap + 4 title-end + 2 controls-end + 3 x 44 buttons = 196dp.
        assertEquals(196.dp, DockGeometry.MiniPlayerFixedWidth)
        // 320dp-wide screen minus 2 x 30dp slimmer side margins leaves 64dp for title/artist.
        val compactBarWidth = 320.dp - DockGeometry.MiniPlayerSideMargin * 2
        val flexibleTextWidth = compactBarWidth - DockGeometry.MiniPlayerFixedWidth
        assertEquals(64.dp, flexibleTextWidth)
        assertTrue(flexibleTextWidth >= 64.dp)
    }
}
