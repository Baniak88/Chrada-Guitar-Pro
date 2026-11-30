package com.chrada.guitar

import org.junit.Assert.assertEquals
import org.junit.Test

class FretGeometryTest {
    @Test fun handlesBothStrumDirectionsAndSkippedTouchCells() {
        assertEquals(listOf(1, 2, 3, 4), strummedStrings(0, 4, false).toList())
        assertEquals(listOf(3, 2, 1, 0), strummedStrings(4, 0, false).toList())
        assertEquals(listOf(4), strummedStrings(0, 4, true).toList())
    }

    @Test fun mapsMirroredFretsAndExtendedStringConfigurations() {
        assertEquals(11 to 12, fretCell(0f, 0f, 12, 7, 6, true))
        assertEquals(0 to 12, fretCell(1f, 1f, 7, 7, 6, false))
        assertEquals(3 to 10, fretCell(.6f, .01f, 4, 7, 6, false))
    }
}
