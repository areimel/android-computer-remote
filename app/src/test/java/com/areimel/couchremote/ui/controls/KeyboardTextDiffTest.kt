package com.areimel.couchremote.ui.controls

import com.areimel.couchremote.protocol.Keys
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.remote.RemoteAction.Press.Backspace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardTextDiffTest {
    private val ctrl = listOf(Keys.CTRL)

    private fun type(text: String) = RemoteAction.TypeText(text)

    private fun actions(old: String, new: String) = planTyping(old, new, emptyList()).actions

    @Test fun append() = assertEquals(TextEdit(0, "lo"), diffText("hel", "hello"))

    @Test fun delete() = assertEquals(TextEdit(2, ""), diffText("hello", "hel"))

    @Test fun replaceWord() = assertEquals(TextEdit(2, "he "), diffText("say teh", "say the "))

    @Test fun fullClear() = assertEquals(TextEdit(5, ""), diffText("hello", ""))

    @Test fun identical() = assertEquals(TextEdit(0, ""), diffText("same", "same"))

    @Test fun midStringEditRetypesTheTail() =
        assertEquals(TextEdit(3, "Xrld"), diffText("hello world", "hello woXrld"))

    @Test fun nonAsciiIsOneBackspaceEach() = assertEquals(TextEdit(1, "e"), diffText("café", "cafe"))

    @Test fun emojiCountsOnce() = assertEquals(TextEdit(1, ""), diffText("a😀", "a"))

    @Test fun surrogatePairIsNotSplit() = assertEquals(TextEdit(1, "😁"), diffText("a😀", "a😁"))

    @Test fun typeableCharacters() {
        assertTrue("aZ09 ~!\n\t".all(::isTypeable))
        assertFalse("é€•\r\u007f\u0000".any(::isTypeable))
    }

    @Test fun planBackspacesThenTypes() =
        assertEquals(listOf(Backspace, Backspace, type("he")), actions("teh", "the"))

    @Test fun untypeableIsNotSent() {
        assertEquals(emptyList<RemoteAction>(), actions("a", "a😀é"))
        assertEquals(listOf(type("bc")), actions("a", "abéc"))
    }

    @Test fun backspacesCountOnlySentCharacters() {
        assertEquals(emptyList<RemoteAction>(), actions("aé😀", "a"))
        assertEquals(listOf(Backspace), actions("aé", ""))
        assertEquals(listOf(Backspace, type("x")), actions("abé", "ax"))
    }

    @Test fun replacingAnUntypeableKeepsTheRestInStep() =
        assertEquals(listOf(type("e")), actions("café", "cafe"))

    @Test fun longPasteIsChunked() {
        val sent = actions("", "x".repeat(1201)).map { (it as RemoteAction.TypeText).text.length }
        assertEquals(listOf(500, 500, 201), sent)
    }

    @Test fun chordKeys() {
        assertEquals("KEY_A", chordKey('a'))
        assertEquals("KEY_Z", chordKey('Z'))
        assertEquals("KEY_0", chordKey('0'))
        assertNull(chordKey('-'))
        assertNull(chordKey('é'))
    }

    @Test fun modifiedCharacterIsAKeyStrokeAndStaysOutOfTheBuffer() = assertEquals(
        TypingPlan(listOf(RemoteAction.KeyStroke("KEY_C", ctrl)), "ab", usedModifiers = true),
        planTyping("ab", "abc", ctrl),
    )

    @Test fun onlyTheFirstOfSeveralCharactersIsModified() = assertEquals(
        TypingPlan(listOf(RemoteAction.KeyStroke("KEY_A", ctrl), type("bc")), "bc", usedModifiers = true),
        planTyping("", "abc", ctrl),
    )

    @Test fun unmappedCharacterClearsModifiersAndIsTyped() = assertEquals(
        TypingPlan(listOf(type("-")), "-", usedModifiers = true),
        planTyping("", "-", ctrl),
    )

    @Test fun untypeableKeepsModifiers() =
        assertFalse(planTyping("", "é", ctrl).usedModifiers)

    @Test fun modifiedDeletionIsAKeyStrokeAndEmptiesTheBuffer() = assertEquals(
        TypingPlan(listOf(RemoteAction.KeyStroke(Keys.BACKSPACE, ctrl)), "", usedModifiers = true),
        planTyping("one two", "one tw", ctrl),
    )

    @Test fun specialKeys() {
        assertEquals(RemoteAction.Press.Escape, specialKeyAction(Keys.ESC, emptyList()))
        assertEquals(RemoteAction.Press.Tab, specialKeyAction(Keys.TAB, emptyList()))
        assertEquals(RemoteAction.Press.Enter, specialKeyAction(Keys.ENTER, emptyList()))
        assertEquals(Backspace, specialKeyAction(Keys.BACKSPACE, emptyList()))
        assertEquals(RemoteAction.KeyStroke(Keys.UP), specialKeyAction(Keys.UP, emptyList()))
        assertEquals(RemoteAction.KeyStroke(Keys.TAB, ctrl), specialKeyAction(Keys.TAB, ctrl))
    }

    @Test fun droppingTheLastSentCharacter() {
        assertEquals("a", dropLastSent("abé😀"))
        assertEquals("", dropLastSent(""))
    }

    @Test fun noticesOnlyNewUntypeables() {
        assertTrue(addsUntypeable("a", "aé"))
        assertFalse(addsUntypeable("aé", "aéb"))
    }
}
