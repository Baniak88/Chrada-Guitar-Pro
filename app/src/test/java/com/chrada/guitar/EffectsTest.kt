package com.chrada.guitar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectsTest {
    @Test fun sixtyDistinctPresetsCoverEveryEffect() {
        assertEquals(60, FxPresets.size)
        assertEquals(60, FxPresets.map { it.en }.distinct().size)
        assertEquals(60, FxPresets.map { it.chain }.distinct().size)
        assertEquals(20, Effect.entries.size)
        assertEquals(Effect.entries.toSet(), FxPresets.flatMap { it.chain.keys }.toSet())
        assertTrue(FxPresets.flatMap { it.chain.values }.all { it > 0 && it <= 1 })
    }
}
