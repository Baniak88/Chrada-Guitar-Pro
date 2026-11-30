package com.chrada.guitar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectsTest {
    @Test fun fiftyDistinctPresetsCoverEveryEffect() {
        assertEquals(50, FxPresets.size)
        assertEquals(50, FxPresets.map { it.en }.distinct().size)
        assertEquals(50, FxPresets.map { it.chain }.distinct().size)
        assertEquals(Effect.entries.toSet(), FxPresets.flatMap { it.chain.keys }.toSet())
        assertTrue(FxPresets.flatMap { it.chain.values }.all { it > 0 && it <= 1 })
    }
}
