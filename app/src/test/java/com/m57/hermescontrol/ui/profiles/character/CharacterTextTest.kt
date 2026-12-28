package com.m57.hermescontrol.ui.profiles.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterTextTest {
    private val de = CharacterPhrases.German
    private val en = CharacterPhrases.English
    private val own = "# Nova\n\n**Role:** Test  \n\n\n<!-- note -->\n- Mein Ton ist sachlich.\n\tTab \n"

    @Test
    fun everyTemplateAndChoiceIsReadBackInBothLanguages() {
        for (phrases in CharacterPhrases.all) {
            for (template in CharacterTemplate.entries) {
                var doc = CharacterText.applyTemplate(own, template, phrases)
                for (trait in CharacterTrait.entries) {
                    repeat(phrases.count(trait)) { choice ->
                        doc = CharacterText.setTrait(doc, trait, choice, phrases)
                        val reading = CharacterText.read(doc)
                        assertEquals(template, reading.template)
                        assertEquals(choice, reading.traits[trait])
                        assertEquals(CharacterTrait.entries.size, reading.traits.size)
                    }
                }
                assertEquals(own, CharacterText.withoutSection(doc))
            }
        }
    }

    @Test
    fun handwrittenTextIsNotReadAsChoicesAndStaysByteExact() {
        assertEquals(CharacterReading(), CharacterText.read(own))
        for (text in listOf(own, "", "\n", "\n\nx", "no newline", "a\r\nb\r\n")) {
            val doc = CharacterText.applyTemplate(text, CharacterTemplate.COACH, de)
            assertEquals(text, CharacterText.withoutSection(doc))
        }
    }

    @Test
    fun textBeforeAndAfterTheSectionSurvivesChanges() {
        val section = CharacterText.applyTemplate("", CharacterTemplate.EXPERT, en).trimEnd()
        val doc = CharacterText.setTrait("before \n$section after\n", CharacterTrait.TONE, 2, en)
        assertTrue(doc.startsWith("before \n<!--"))
        assertTrue(doc.endsWith("--> after\n"))
    }

    @Test
    fun optionChangeKeepsHandwrittenSentencesInsideTheSection() {
        val doc =
            CharacterText
                .applyTemplate(own, CharacterTemplate.BALANCED, de)
                .replace("- Mein Ton ist sachlich.\n- Ich frage", "- Mein Ton ist wie Regen.\n- Ich frage")
        val before = CharacterText.read(doc)
        assertNull(before.template)
        assertTrue(before.hasOwnText)

        val changed = CharacterText.setTrait(doc, CharacterTrait.LENGTH, 2, de)
        assertTrue("- Mein Ton ist wie Regen." in changed)
        assertEquals(2, CharacterText.read(changed).traits[CharacterTrait.LENGTH])
        assertEquals(1, Regex("Ich antworte").findAll(changed).count())
    }

    @Test
    fun switchingTheAppLanguageKeepsChoicesReadable() {
        val german = CharacterText.applyTemplate("", CharacterTemplate.TEACHER, de)
        val mixed = CharacterText.setTrait(german, CharacterTrait.ADDRESS, 1, en)
        val reading = CharacterText.read(mixed)
        assertEquals(CharacterTemplate.TEACHER, reading.template)
        assertEquals(1, reading.traits[CharacterTrait.ADDRESS])
        assertFalse("„du“" in mixed)
    }

    @Test
    fun extraTextIsKeptAsTypedAndSurvivesATemplateChange() {
        var doc = CharacterText.applyTemplate(own, CharacterTemplate.BALANCED, de)
        for (extra in listOf("a", "a ", "a \n", "a \n- Mein Ton ist sachlich.")) {
            doc = CharacterText.setExtra(doc, extra, de)
            assertEquals(extra, CharacterText.read(doc).extra)
            assertEquals(CharacterTemplate.BALANCED, CharacterText.read(doc).template)
        }
        doc = CharacterText.applyTemplate(doc, CharacterTemplate.DIRECT, en)
        assertEquals("a \n- Mein Ton ist sachlich.", CharacterText.read(doc).extra)
        assertEquals(own, CharacterText.withoutSection(doc))
    }

    @Test
    fun extraCannotCloseTheSection() {
        val doc = CharacterText.setExtra(own, "x ${CharacterText.END} y", de)
        assertEquals("x  y", CharacterText.read(doc).extra)
        assertEquals(own, CharacterText.withoutSection(doc))
    }

    @Test
    fun clearingTheOnlyWishRestoresTheFile() {
        val doc = CharacterText.setExtra(own, "kurz", de)
        assertEquals(own, CharacterText.setExtra(doc, "", de))
    }

    @Test
    fun damagedMarkersAreTreatedAsOwnText() {
        for (text in listOf("${CharacterText.START}\nabc", "abc\n${CharacterText.END}\n")) {
            assertEquals(CharacterReading(), CharacterText.read(text))
            val doc = CharacterText.applyTemplate(text, CharacterTemplate.BALANCED, de)
            assertEquals(CharacterTemplate.BALANCED, CharacterText.read(doc).template)
            assertEquals(text, CharacterText.withoutSection(doc))
        }
    }

    @Test
    fun keepMinePutsMySectionIntoTheirText() {
        val mine = CharacterText.applyTemplate(own, CharacterTemplate.COACH, de)
        val theirs = own + "added elsewhere\n"
        val merged = CharacterText.mergeMine(base = own, mine = mine, theirs = theirs)
        assertEquals(theirs, CharacterText.withoutSection(merged))
        assertEquals(CharacterTemplate.COACH, CharacterText.read(merged).template)

        // Edited outside the section as well: my document as a whole.
        val rewritten = mine + "mine\n"
        assertEquals(rewritten, CharacterText.mergeMine(own, rewritten, theirs))
    }

    @Test
    fun largeTextIsHandled() {
        val big = "line <!-- homie -->\n".repeat(20_000)
        val doc = CharacterText.applyTemplate("", CharacterTemplate.BALANCED, de).replace("## Charakter", big)
        assertTrue(CharacterText.read(doc).hasOwnText)
    }
}
