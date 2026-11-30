package com.chrada.guitar

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun launchAndBrowseChords() {
        val strings = rule.activity.resources
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).performTouchInput {
            swipe(centerLeft + androidx.compose.ui.geometry.Offset(20f, 4f), centerRight)
        }
        rule.onNodeWithText(strings.getString(R.string.chords)).performClick()
        rule.onNodeWithText(strings.getString(R.string.search_chords)).assertIsDisplayed()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText(strings.getString(R.string.use_chord)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(strings.getString(R.string.use_chord)).performScrollTo().performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertExists()
    }

    @Test fun bundledAudioCanBeReadByAndroidAndRenderedNatively() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val tracks = readBackingCatalog(assets)
        assertEquals(100, tracks.size)
        assets.openFd("backing/${tracks.first().file}").use { assertTrue(it.length > 0) }
        assertTrue(NativeAudio.prepare(assets))
        val handle = NativeAudio.createRender()
        assertTrue(handle != 0L)
        try {
            val buffer = ShortArray(512)
            NativeAudio.renderEvent(handle, 0, 40, 92, 1, 0)
            var peak = 0
            repeat(8) {
                NativeAudio.renderFrames(handle, buffer, buffer.size, 44_100)
                peak = maxOf(peak, buffer.maxOf { sample -> kotlin.math.abs(sample.toInt()) })
            }
            assertTrue(peak > 80)
        } finally {
            NativeAudio.destroyRender(handle)
        }
    }
}
