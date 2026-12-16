package app.mimo.notes

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.mimo.notes.ui.text.InlineFormat
import app.mimo.notes.ui.text.ListFormat
import app.mimo.notes.ui.text.applyHeading
import app.mimo.notes.ui.text.applyInlineFormat
import app.mimo.notes.ui.text.extractRichSpans
import app.mimo.notes.ui.text.headingScale
import app.mimo.notes.ui.text.isInlineFormatActive
import app.mimo.notes.ui.text.isListActive
import app.mimo.notes.ui.text.lineBounds
import app.mimo.notes.ui.text.toggleList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextTest {

    @Test
    fun boldCanBeAppliedAndRemoved() {
        val initial = TextFieldValue("привет мир")
        val selected = initial.copy(selection = androidx.compose.ui.text.TextRange(0, 6))
        val bolded = applyInlineFormat(selected, InlineFormat.BOLD)
        assertTrue(isInlineFormatActive(bolded, InlineFormat.BOLD))
        val spans = extractRichSpans(bolded.annotatedString, 17f)
        assertEquals(1, spans.size)
        assertTrue(spans.first().bold)

        val unbolded = applyInlineFormat(bolded, InlineFormat.BOLD)
        assertFalse(isInlineFormatActive(unbolded, InlineFormat.BOLD))
        assertTrue(extractRichSpans(unbolded.annotatedString, 17f).isEmpty())
    }

    @Test
    fun collapsedCursorFormatsCurrentWord() {
        val value = TextFieldValue("один два три", selection = androidx.compose.ui.text.TextRange(5))
        val bolded = applyInlineFormat(value, InlineFormat.BOLD)
        val spans = extractRichSpans(bolded.annotatedString, 17f)
        assertEquals(1, spans.size)
        assertEquals(5, spans.first().start)
        assertEquals(8, spans.first().end)
    }

    @Test
    fun headingTogglesCurrentLine() {
        val value = TextFieldValue("Заголовок\nОбычная строка", selection = androidx.compose.ui.text.TextRange(3))
        val heading = applyHeading(value, 1.35f)
        assertTrue(headingScale(heading) > 1f)
        val normal = applyHeading(heading, 1.35f)
        assertEquals(1f, headingScale(normal), 0.01f)
    }

    @Test
    fun bulletsAreAddedAndRemoved() {
        val value = TextFieldValue("первая\nвторая", selection = androidx.compose.ui.text.TextRange(0, 13))
        val bulleted = toggleList(value, ListFormat.BULLETS)
        assertEquals("• первая\n• вторая", bulleted.text)
        val plain = toggleList(bulleted, ListFormat.BULLETS)
        assertEquals("первая\nвторая", plain.text)
    }

    @Test
    fun numberedListIsNumbered() {
        val value = TextFieldValue("один\nдва\nтри", selection = androidx.compose.ui.text.TextRange(0, 12))
        val numbered = toggleList(value, ListFormat.NUMBERS)
        assertEquals("1. один\n2. два\n3. три", numbered.text)
    }

    @Test
    fun formattingDoesNotBreakOtherSpans() {
        val value = TextFieldValue("слово другое", selection = androidx.compose.ui.text.TextRange(0, 5))
        val highlighted = applyInlineFormat(value, InlineFormat.HIGHLIGHT)
        assertEquals(1, extractRichSpans(highlighted.annotatedString, 17f).size)
        assertTrue(extractRichSpans(highlighted.annotatedString, 17f).first().highlight)
    }

    @Test
    fun lineBoundsHandlesEmptyFirstLine() {
        // Text that starts with a line break has an empty first line (offset 0 is before '\n').
        assertEquals(0 to 0, lineBounds("\nпароль", 0))
        assertEquals(1 to 7, lineBounds("\nпароль", 1))
        assertEquals(1 to 7, lineBounds("\nпароль", 7))
        assertEquals(0 to 3, lineBounds("abc\ndef", 3))
        assertEquals(4 to 7, lineBounds("abc\ndef", 4))
        assertEquals(4 to 4, lineBounds("abc\n", 4))
        assertEquals(0 to 0, lineBounds("", 0))
    }

    @Test
    fun listChecksAndToggleHandleLeadingNewlineAtCaretStart() {
        // Regression: opening a note whose body starts with an empty line crashed in isListActive().
        val note = TextFieldValue("\nпароль f34e8bca", selection = TextRange(0))
        assertFalse(isListActive(note, ListFormat.BULLETS))
        assertFalse(isListActive(note, ListFormat.NUMBERS))
        assertEquals(1f, headingScale(note), 0.01f)

        // Toggling a list with the caret on the empty first line must not throw.
        assertEquals("\nпароль f34e8bca", toggleList(note, ListFormat.BULLETS).text)

        // The second line still works normally.
        val secondLine = TextFieldValue("\nпароль", selection = TextRange(1))
        val bulleted = toggleList(secondLine, ListFormat.BULLETS)
        assertEquals("\n• пароль", bulleted.text)
        assertTrue(isListActive(TextFieldValue("\n• пароль", selection = TextRange(1)), ListFormat.BULLETS))

        // Heading formatting is also computed via lineBounds().
        val heading = applyHeading(TextFieldValue("\nзаголовок", selection = TextRange(1)), 1.35f)
        assertTrue(headingScale(heading) > 1f)
    }
}
