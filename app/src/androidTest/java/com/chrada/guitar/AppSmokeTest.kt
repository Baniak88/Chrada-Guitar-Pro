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

    private fun go(screen: Int) {
        rule.waitForIdle()
        if (rule.onAllNodesWithTag("nav-$screen").fetchSemanticsNodes().isEmpty()) {
            if (rule.onAllNodesWithTag("nav-0").fetchSemanticsNodes().isNotEmpty()) {
                rule.onNodeWithTag("nav-0").performSemanticsAction(SemanticsActions.OnClick)
                rule.waitForIdle()
            }
            if (rule.onAllNodesWithTag("nav-$screen").fetchSemanticsNodes().isEmpty()) {
                rule.onNodeWithContentDescription(rule.activity.getString(R.string.menu)).performClick()
                rule.waitForIdle()
            }
        }
        rule.onNodeWithTag("nav-$screen").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
    }

    @Test fun launchAndBrowseChords() {
        val strings = rule.activity.resources
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).performTouchInput {
            swipe(centerLeft + androidx.compose.ui.geometry.Offset(20f, 4f), centerRight)
        }
        rule.onNodeWithContentDescription(strings.getString(R.string.chords)).performClick()
        rule.onNodeWithText(strings.getString(R.string.search_chords)).assertIsDisplayed()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText(strings.getString(R.string.use_chord)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(strings.getString(R.string.use_chord))
            .performScrollTo().assertIsDisplayed().performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithContentDescription(chordName(0, 0)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription(chordName(0, 0)).assertIsDisplayed()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).performTouchInput {
            swipe(topCenter + androidx.compose.ui.geometry.Offset(0f, 4f), bottomCenter - androidx.compose.ui.geometry.Offset(0f, 4f))
        }
    }

    @Test fun moreScreenOpensSecondaryToolsAndReturns() {
        val strings = rule.activity.resources
        go(SCREEN_CHORDS)
        go(SCREEN_MORE)
        rule.onNode(hasText(strings.getString(R.string.tools)) and hasClickAction()).performScrollTo().performClick()
        rule.onNode(hasText(strings.getString(R.string.metronome)) and hasClickAction()).performClick()
        rule.onNodeWithText(strings.getString(R.string.start)).assertIsDisplayed()
        rule.onNodeWithContentDescription(strings.getString(R.string.back)).performClick()
        rule.onNode(hasText(strings.getString(R.string.scales)) and hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
        go(SCREEN_EFFECTS)
        rule.onNodeWithText(Effect.TONE.en).performScrollTo().assertIsDisplayed()
    }

    @Test fun optionsChangeCapoAndReturnToStage() {
        val strings = rule.activity.resources
        rule.onNodeWithContentDescription(strings.getString(R.string.options)).performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.capo_up)).performClick()
        rule.onNodeWithText(strings.getString(R.string.capo, 1)).assertIsDisplayed()
        rule.onNodeWithContentDescription(strings.getString(R.string.capo_down)).performClick()
        rule.onNodeWithText(strings.getString(R.string.done)).performClick()
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
    }

    /** Opens the zoom dialog, moves the slider and confirms; [beforeConfirm] runs while the dialog is shown. */
    private fun setZoom(frets: Float, beforeConfirm: () -> Unit = {}) {
        rule.onNodeWithTag("zoom").performClick()
        rule.onNodeWithText(rule.activity.getString(R.string.zoom_title)).assertIsDisplayed()
        rule.onNodeWithTag("zoom-slider").performSemanticsAction(SemanticsActions.SetProgress) { it(frets) }
        rule.waitForIdle()
        beforeConfirm()
        rule.onNodeWithTag("zoom-ok").performClick()
        rule.waitForIdle()
    }

    @Test fun zoomDialogShowsWholeNeckAndRestores() {
        val strings = rule.activity.resources
        setZoom(MaxZoom.toFloat())
        rule.onNodeWithTag("zoom").assertTextContains("∞", substring = true)
        rule.onNodeWithContentDescription(strings.getString(R.string.zoom_out)).assertIsNotEnabled()
        setZoom(5f)
        rule.onNodeWithTag("zoom").assertTextContains("5", substring = true)
        rule.onNodeWithContentDescription(strings.getString(R.string.zoom_in)).performClick()
        rule.onNodeWithTag("zoom").assertTextContains("4", substring = true)
        rule.onNodeWithContentDescription(strings.getString(R.string.zoom_in)).assertIsNotEnabled()
        setZoom(7f)
        rule.onNodeWithContentDescription(strings.getString(R.string.fretboard)).assertIsDisplayed()
    }

    @Test fun effectSwitchReachesTheAudioEngine() {
        go(SCREEN_EFFECTS)
        val polish = rule.activity.resources.configuration.locales[0].language == "pl"
        val name = if (polish) Effect.DISTORTION.pl else Effect.DISTORTION.en
        rule.onNodeWithContentDescription(name).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(0.5f, GuitarEffects.levels[Effect.DISTORTION.ordinal])
        assertEquals(0.5f, NativeAudio.effectLevel(Effect.DISTORTION.ordinal))
        rule.onNodeWithTag("fx-test-chord").performClick()
        rule.onNodeWithContentDescription(name).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(0f, NativeAudio.effectLevel(Effect.DISTORTION.ordinal))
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
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.fretboard)).assertIsDisplayed()
        Thread.sleep(1_000)
        capture("01-play-portrait")
        rule.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        rule.waitUntil(10_000) { rule.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.fretboard)).assertIsDisplayed()
        capture("02-play-landscape")
        setZoom(MaxZoom.toFloat()) { capture("02a-zoom-dialog") }
        rule.onNodeWithTag("zoom").assertTextContains("∞", substring = true)
        Thread.sleep(500)
        capture("02b-whole-neck-landscape")
        setZoom(7f)
        rule.onNode(hasText(rule.activity.getString(R.string.chord_mode)) and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(10_000) {
            rule.onAllNodesWithContentDescription(chordName(7, 0)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        Thread.sleep(1_000)
        capture("03-play-chords-landscape")
        rule.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        rule.waitUntil(10_000) { rule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT }
        capture("04-play-chords-portrait")

        val destinations = listOf(
            R.string.chords to "05-chords",
            R.string.scales to "06-scales",
            R.string.learn to "07-learn",
            R.string.backing to "08-backing",
            R.string.effects to "09-effects",
            R.string.tools to "10-tools",
            R.string.more to "11-more",
        )
        val screens = mapOf(R.string.chords to SCREEN_CHORDS, R.string.scales to SCREEN_SCALES, R.string.learn to SCREEN_LEARN,
            R.string.backing to SCREEN_BACKING, R.string.effects to SCREEN_EFFECTS, R.string.tools to SCREEN_TOOLS,
            R.string.more to SCREEN_MORE)
        for ((id, name) in destinations) {
            go(screens.getValue(id))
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
        rule.onNode(hasText(rule.activity.getString(R.string.options)) and hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.capo_up)).assertIsDisplayed()
        capture("12-options")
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
