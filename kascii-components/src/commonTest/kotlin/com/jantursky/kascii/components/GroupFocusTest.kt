package com.jantursky.kascii.components

import androidx.compose.ui.input.key.Key
import com.jantursky.kascii.core.KasciiTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GroupFocusTest {
    private val theme = KasciiTheme.Dark

    @Test
    fun horizontalKeysMoveOneStepAndStopAtTheEnds() {
        assertEquals(2, groupKeyTarget(Key.DirectionRight, 1, 4, GroupKeys.Horizontal))
        assertEquals(0, groupKeyTarget(Key.DirectionLeft, 1, 4, GroupKeys.Horizontal))
        assertEquals(3, groupKeyTarget(Key.DirectionRight, 3, 4, GroupKeys.Horizontal))
        assertEquals(0, groupKeyTarget(Key.DirectionLeft, 0, 4, GroupKeys.Horizontal))
    }

    @Test
    fun verticalKeysOnlyMoveABothGroup() {
        assertNull(groupKeyTarget(Key.DirectionDown, 0, 3, GroupKeys.Horizontal))
        assertEquals(1, groupKeyTarget(Key.DirectionDown, 0, 3, GroupKeys.Both))
        assertEquals(0, groupKeyTarget(Key.DirectionUp, 1, 3, GroupKeys.Both))
    }

    @Test
    fun homeEndAndOtherKeys() {
        assertEquals(0, groupKeyTarget(Key.MoveHome, 2, 4, GroupKeys.Horizontal))
        assertEquals(3, groupKeyTarget(Key.MoveEnd, 0, 4, GroupKeys.Horizontal))
        assertNull(groupKeyTarget(Key.Enter, 0, 4, GroupKeys.Both))
        assertNull(groupKeyTarget(Key.DirectionRight, 0, 0, GroupKeys.Both))
    }

    @Test
    fun nothingSelectedStartsFromTheFirstOption() {
        assertEquals(0, groupKeyTarget(Key.DirectionDown, -1, 3, GroupKeys.Both))
    }

    @Test
    fun focusedTabDrawsAccentMarks() {
        val grid = renderTab("Home", true, ControlState(focused = true), theme)
        assertEquals('>', grid.glyphAt(1, 0))
        assertEquals('<', grid.glyphAt(grid.cols - 2, 0))
        assertEquals(theme.accent, grid.colorAt(1, 0))
        assertEquals(theme.accent, grid.colorAt(grid.cols - 2, 0))
    }

    @Test
    fun unfocusedTabDrawsNoMarks() {
        val grid = renderTab("Home", true, ControlState(), theme)
        assertEquals(' ', grid.glyphAt(1, 0))
    }
}
