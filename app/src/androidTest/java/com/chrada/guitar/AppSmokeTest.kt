package com.chrada.guitar

import android.content.ContentValues
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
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
        rule.onNode(hasText(strings.getString(R.string.chords)) and hasClickAction()).performClick()
        rule.onNodeWithText(strings.getString(R.string.search_chords)).assertIsDisplayed()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText(strings.getString(R.string.use_chord)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(strings.getString(R.string.use_chord))
            .performScrollTo().assertIsDisplayed().performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
        rule.onNodeWithText(strings.getString(R.string.change_chord)).assertIsDisplayed()
    }

    @Test fun moreScreenOpensSecondaryToolsAndReturns() {
        val strings = rule.activity.resources
        rule.onNode(hasText(strings.getString(R.string.more)) and hasClickAction()).performClick()
        rule.onNode(hasText(strings.getString(R.string.tools)) and hasClickAction()).performScrollTo().performClick()
        rule.onNode(hasText(strings.getString(R.string.metronome)) and hasClickAction()).performClick()
        rule.onNodeWithText(strings.getString(R.string.start)).assertIsDisplayed()
        rule.onNodeWithContentDescription(strings.getString(R.string.back)).performClick()
        rule.onNode(hasText(strings.getString(R.string.scales)) and hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
    }

    @Test fun instrumentSetupOpensAndReturnsToPlayableFretboard() {
        val strings = rule.activity.resources
        rule.onNodeWithTag("setup").performClick()
        val leftHand = rule.onNodeWithContentDescription(strings.getString(R.string.left_handed))
        leftHand.assertIsDisplayed()
        leftHand.performClick()
        leftHand.performClick()
        rule.onNodeWithText(strings.getString(R.string.done)).performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
    }

    @Test fun captureStudioScreens() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("captureScreens") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (Build.VERSION.SDK_INT < 29) return
        val resolver = instrumentation.targetContext.contentResolver
        fun capture(name: String) {
            rule.waitForIdle()
            val screenshot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.png")
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/chrada-ui-screens")
                }
                val image = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
                checkNotNull(resolver.openOutputStream(image)).use {
                    check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally {
                screenshot.recycle()
            }
        }
        capture("01-play-portrait")
        rule.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        rule.waitUntil(10_000) { rule.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.fretboard)).assertIsDisplayed()
        capture("02-play-landscape")
        rule.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        rule.waitUntil(10_000) { rule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT }

        val destinations = listOf(
            R.string.chords to "03-chords",
            R.string.scales to "04-scales",
            R.string.learn to "05-learn",
            R.string.backing to "06-backing",
            R.string.effects to "07-effects",
            R.string.tools to "08-tools",
            R.string.more to "09-more",
        )
        val secondary = setOf(R.string.scales, R.string.effects, R.string.tools)
        for ((id, name) in destinations) {
            if (id in secondary) {
                rule.onNode(hasText(rule.activity.getString(R.string.more)) and hasClickAction())
                    .performSemanticsAction(SemanticsActions.OnClick)
                rule.onNode(hasText(rule.activity.getString(id)) and hasClickAction())
                    .performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
            } else {
                rule.onNode(hasText(rule.activity.getString(id)) and hasClickAction())
                    .performSemanticsAction(SemanticsActions.OnClick)
            }
            if (id == R.string.chords) {
                rule.waitUntil(5_000) {
                    rule.onAllNodesWithText(rule.activity.getString(R.string.use_chord)).fetchSemanticsNodes().isNotEmpty()
                }
            } else if (id == R.string.backing) {
                val firstTrack = readBackingCatalog(instrumentation.targetContext.assets).first()
                val list = rule.onNodeWithTag("backing-tracks").assertIsDisplayed()
                val first = hasText(firstTrack.title) or hasText(firstTrack.titlePl)
                if (rule.onAllNodes(first).fetchSemanticsNodes().isEmpty()) {
                    list.performScrollToNode(first)
                }
                rule.onNode(first).assertIsDisplayed()
            }
            capture(name)
        }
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
