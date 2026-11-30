package com.chrada.guitar

import org.junit.Assert.*
import org.junit.Test

class LessonsTest {
    @Test fun curriculumHasDistinctPlayablePhrases() {
        assertEquals(20, Lessons.size)
        val exercises = Lessons.flatMap { it.exercises }
        assertEquals(40, exercises.size)
        assertEquals(40, exercises.distinct().size)
        for (phrase in exercises) {
            assertEquals(phrase.map(Cue::eighth), phrase.map(Cue::eighth).distinct().sorted())
            assertTrue(phrase.flatMap { it.notes }.all { it.string in 0..5 && it.fret in 0..9 })
            val tab = checkNotNull(parseTab(lessonTab(phrase)))
            assertEquals(phrase.map { it.eighth * 3 }, tab.steps.map { it.column })
            assertEquals(phrase.map { it.notes }, tab.steps.map { it.notes.toSet() })
        }
    }

    @Test fun exerciseDistinguishesHitsFromMistimedAndWrongNotes() {
        val phrase = Lessons.first().exercises.first()
        val session = ExerciseSession(phrase, 400.0)
        session.attempt(TabNote(0, 0), 0)
        session.attempt(TabNote(1, 0), 350)
        session.attempt(TabNote(4, 0), 800)
        session.attempt(TabNote(1, 0), 810)
        assertEquals(ExerciseResult(2, 6, 2), session.result())
    }
}
