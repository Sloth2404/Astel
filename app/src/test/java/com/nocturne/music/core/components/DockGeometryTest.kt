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
        assertEquals(54.dp, DockGeometry.MiniPlayerHeight)
        assertEquals(8.dp, DockGeometry.BarGap)
        assertEquals(12.dp, DockGeometry.HorizontalMargin)
        assertEquals(4.dp, DockGeometry.BottomMargin)
        // Mini-player is vertically slimmer than the navigation row.
        assertTrue(DockGeometry.MiniPlayerHeight < DockGeometry.BarHeight)
        // Total dock height above the system navigation inset.
        assertEquals(
            126.dp,
            DockGeometry.TotalDockHeight,
        )
        assertEquals(
            DockGeometry.MiniPlayerHeight + DockGeometry.BarGap + DockGeometry.BarHeight + DockGeometry.BottomMargin,
            DockGeometry.TotalDockHeight,
        )
        // Mini-player is a full capsule; the navigation bar keeps its own rounded-rect shape.
        assertEquals(DockGeometry.MiniPlayerHeight / 2, 27.dp)
        assertEquals(24.dp, DockGeometry.NavCornerRadius)
        assertNotEquals(DockGeometry.MiniPlayerHeight / 2, DockGeometry.NavCornerRadius)
    }

    @Test
    fun miniPlayerRestoresOriginalFullWidthAlignment() {
        // Mini-player shares the exact left/right margin of the navigation row again.
        assertEquals(DockGeometry.HorizontalMargin, DockGeometry.MiniPlayerSideMargin)
        assertEquals(12.dp, DockGeometry.MiniPlayerSideMargin)
        assertEquals(76.dp, DockGeometry.SearchPillWidth)
        assertEquals(8.dp, DockGeometry.NavPillGap)
        assertTrue(DockGeometry.NavPillGap > 0.dp)
    }

    @Test
    fun miniPlayerArtworkIsCenteredInCapsuleAndLeavesGapBeforeText() {
        assertEquals(40.dp, DockGeometry.ArtworkSize)
        assertEquals(
            (DockGeometry.MiniPlayerHeight - DockGeometry.ArtworkSize) / 2,
            DockGeometry.ArtworkInset,
        )
        assertEquals(7.dp, DockGeometry.ArtworkInset)
        assertEquals(55.dp, DockGeometry.TitleStartFromLeft)
        assertEquals(
            DockGeometry.ArtworkInset + DockGeometry.ArtworkSize + DockGeometry.TitleGap,
            DockGeometry.TitleStartFromLeft,
        )
        // Artwork fits inside the shorter capsule with symmetric top/bottom breathing room.
        assertEquals(
            DockGeometry.MiniPlayerHeight,
            DockGeometry.ArtworkSize + DockGeometry.ArtworkInset * 2,
        )
    }

    @Test
    fun playbackControlCentersMatchDockedCapsuleLayout() {
        // Row: [prev 44][play 44][next 44] with 2dp end padding, zero spacing.
        assertEquals(24.dp, DockGeometry.NextCenterFromRight)
        assertEquals(68.dp, DockGeometry.PlayCenterFromRight)
        assertEquals(112.dp, DockGeometry.PrevCenterFromRight)

        // Centers are evenly spaced by one button width and stay inside the capsule.
        assertEquals(
            DockGeometry.ControlButtonSize,
            DockGeometry.PlayCenterFromRight - DockGeometry.NextCenterFromRight,
        )
        assertEquals(
            DockGeometry.ControlButtonSize,
            DockGeometry.PrevCenterFromRight - DockGeometry.PlayCenterFromRight,
        )
        assertEquals(44.dp, DockGeometry.ControlButtonSize)
        // Comfortable 44dp touch targets fit vertically inside the shorter 54dp capsule.
        assertTrue(DockGeometry.ControlButtonSize <= DockGeometry.MiniPlayerHeight)
        assertTrue(DockGeometry.NextCenterFromRight > DockGeometry.ControlsEndPadding)
        assertTrue(DockGeometry.PrevCenterFromRight + DockGeometry.ControlButtonSize / 2 <= 160.dp)
    }

    @Test
    fun titleColumnStillHasRoomOnCompactScreens() {
        // 7 start + 40 art + 8 gap + 4 title-end + 2 controls-end + 3 x 44 buttons = 193dp.
        assertEquals(193.dp, DockGeometry.MiniPlayerFixedWidth)
        // 320dp-wide screen minus the original 2 x 12dp dock margins leaves 103dp for text.
        val compactBarWidth = 320.dp - DockGeometry.MiniPlayerSideMargin * 2
        val flexibleTextWidth = compactBarWidth - DockGeometry.MiniPlayerFixedWidth
        assertEquals(103.dp, flexibleTextWidth)
        assertTrue(flexibleTextWidth >= 64.dp)
    }
}
