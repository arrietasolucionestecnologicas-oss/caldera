package co.ast.campo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteTextTest {
    @Test fun normalizeTrimsAndTurnsBlankIntoNoNote() {
        assertEquals("Fuga de aceite en el radiador", NoteText.normalize("  Fuga de aceite en el radiador \n"))
        assertNull(NoteText.normalize("   \n "))
        assertNull(NoteText.normalize(null))
        assertNull(NoteText.normalize(""))
    }

    @Test fun normalizeKeepsLineBreaksInsideAndAccents() {
        assertEquals("Línea 1\nLínea 2 año", NoteText.normalize("Línea 1\nLínea 2 año"))
    }

    @Test fun normalizeLimitsLength() {
        val long = "a".repeat(5_000)
        assertEquals(NoteText.MAX_LENGTH, NoteText.normalize(long)!!.length)
    }

    @Test fun dictationStartsTheNoteWithCapital() {
        assertEquals("Revisar el aislamiento", NoteText.appendDictation("", "revisar el aislamiento"))
    }

    @Test fun dictationIsAppendedAsANewLine() {
        assertEquals("Primera nota\nSegunda nota", NoteText.appendDictation("Primera nota  \n", " segunda nota "))
    }

    @Test fun emptyDictationChangesNothing() {
        assertEquals("Hola", NoteText.appendDictation("Hola", "   "))
    }

    @Test fun dictationNeverExceedsTheLimit() {
        val r = NoteText.appendDictation("x".repeat(3_990), "y".repeat(100))
        assertEquals(NoteText.MAX_LENGTH, r.length)
    }
}
