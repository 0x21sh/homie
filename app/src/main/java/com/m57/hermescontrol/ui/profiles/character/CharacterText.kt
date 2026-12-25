package com.m57.hermescontrol.ui.profiles.character

/*
 * Fork (homie, #70): the character section inside a bot's SOUL.md. The app owns only the lines
 * between the two markers; everything outside them is carried over unchanged.
 *
 * Choices are not stored anywhere else. They are read back from the text, and changing one edits
 * exactly its line, so text the user wrote by hand inside the section survives every option change.
 */

internal enum class CharacterTemplate { BALANCED, DIRECT, COACH, EXPERT, TEACHER, CREATIVE }

/** One fine-tuning question. A choice is the index into its phrases (and into its UI labels). */
internal enum class CharacterTrait { LENGTH, TONE, INITIATIVE, DISAGREEMENT, ADDRESS }

/** What the text in the character section says. */
internal data class CharacterReading(
    /** Null when the section has no template text, or text that was changed by hand. */
    val template: CharacterTemplate? = null,
    /** The section holds sentences that are neither a template nor an option. */
    val hasOwnText: Boolean = false,
    val traits: Map<CharacterTrait, Int> = emptyMap(),
    val extra: String = "",
)

internal object CharacterText {
    const val START = "<!-- homie:character start -->"
    const val END = "<!-- homie:character end -->"

    private class Section(
        val before: String,
        val body: String,
        val after: String,
    )

    fun read(document: String): CharacterReading {
        val body = find(document)?.body ?: return CharacterReading()
        val (main, extra) = splitExtra(body.lines())
        val own = main.filter { traitOf(it) == null && it.trim() !in headings }.joinToString("\n").trim()
        val template = CharacterTemplate.entries.firstOrNull { t -> CharacterPhrases.all.any { it.intro(t) == own } }
        return CharacterReading(
            template = template,
            hasOwnText = template == null && own.isNotEmpty(),
            traits = main.mapNotNull(::traitOf).toMap(),
            extra = extra.orEmpty(),
        )
    }

    /** Replaces the section's template and options. The user's additional wishes stay. */
    fun applyTemplate(
        document: String,
        template: CharacterTemplate,
        phrases: CharacterPhrases,
    ): String {
        val current = read(document)
        val address = current.traits[CharacterTrait.ADDRESS] ?: 0
        val traits = presets.getValue(template) + (CharacterTrait.ADDRESS to address)
        val main =
            listOf(phrases.heading, "", phrases.intro(template), "") +
                CharacterTrait.entries.map { phrases.trait(it, traits.getValue(it)) }
        return replaceBody(document, join(main, current.extra, phrases))
    }

    fun setTrait(
        document: String,
        trait: CharacterTrait,
        choice: Int,
        phrases: CharacterPhrases,
    ): String {
        val (main, extra) = splitExtra(bodyLines(document, phrases))
        val lines = main.dropLastWhile { it.isBlank() }.toMutableList()
        val line = phrases.trait(trait, choice)
        val existing = lines.indexOfLast { traitOf(it)?.first == trait }
        val lastTrait = lines.indexOfLast { traitOf(it) != null }
        when {
            existing >= 0 -> lines[existing] = line
            lastTrait >= 0 -> lines.add(lastTrait + 1, line)
            else -> lines += listOf("", line)
        }
        return replaceBody(document, join(lines, extra.orEmpty(), phrases))
    }

    fun setExtra(
        document: String,
        extra: String,
        phrases: CharacterPhrases,
    ): String {
        val (main, _) = splitExtra(bodyLines(document, phrases))
        return replaceBody(document, join(main, extra.replace(START, "").replace(END, ""), phrases))
    }

    /** The document as it would be without the character section. */
    fun withoutSection(document: String): String {
        val section = find(document) ?: return document
        val after =
            when {
                section.after.startsWith("\n\n") -> section.after.drop(2)
                else -> section.after.removePrefix("\n")
            }
        return section.before + after
    }

    /**
     * "Keep mine" after someone else changed the file: puts my section into their file. Only when I
     * edited the text outside the section too does my whole document win.
     */
    fun mergeMine(
        base: String,
        mine: String,
        theirs: String,
    ): String =
        if (withoutSection(mine) == withoutSection(base)) {
            find(mine)?.let { replaceBody(theirs, it.body) } ?: withoutSection(theirs)
        } else {
            mine
        }

    private fun bodyLines(
        document: String,
        phrases: CharacterPhrases,
    ): List<String> = find(document)?.body?.lines() ?: listOf(phrases.heading)

    private fun join(
        main: List<String>,
        extra: String,
        phrases: CharacterPhrases,
    ): String {
        val head = main.dropLastWhile { it.isBlank() }
        return (if (extra.isEmpty()) head else head + listOf("", phrases.extraHeading, extra)).joinToString("\n")
    }

    private fun splitExtra(lines: List<String>): Pair<List<String>, String?> {
        val index = lines.indexOfFirst { line -> CharacterPhrases.all.any { it.extraHeading == line.trim() } }
        return if (index < 0) lines to null else lines.take(index) to lines.drop(index + 1).joinToString("\n")
    }

    private fun traitOf(line: String): Pair<CharacterTrait, Int>? = traitLines[line.trim()]

    private fun replaceBody(
        document: String,
        body: String,
    ): String {
        // Nothing but our heading left: drop the section, so undoing every choice restores the file.
        if (body.lines().all { it.isBlank() || it.trim() in headings }) return withoutSection(document)
        val block = "$START\n$body\n$END"
        val section = find(document)
        return when {
            section != null -> section.before + block + section.after
            document.isEmpty() -> block + "\n"
            else -> block + "\n\n" + document
        }
    }

    /** The first start marker directly followed by an end marker; stray markers are plain text. */
    private fun find(document: String): Section? {
        val end = Regex.escape(END)
        val start = Regex.escape(START)
        val match = Regex("$start((?:(?!$start|$end)[\\s\\S])*+)$end").find(document) ?: return null
        return Section(
            before = document.substring(0, match.range.first),
            body = match.groupValues[1].removePrefix("\n").removeSuffix("\n"),
            after = document.substring(match.range.last + 1),
        )
    }

    private val headings = CharacterPhrases.all.map { it.heading }.toSet()

    private val traitLines: Map<String, Pair<CharacterTrait, Int>> =
        buildMap {
            for (phrases in CharacterPhrases.all) {
                for (trait in CharacterTrait.entries) {
                    repeat(phrases.count(trait)) { put(phrases.trait(trait, it), trait to it) }
                }
            }
        }

    private fun preset(
        length: Int,
        tone: Int,
        initiative: Int,
        disagreement: Int,
    ) = mapOf(
        CharacterTrait.LENGTH to length,
        CharacterTrait.TONE to tone,
        CharacterTrait.INITIATIVE to initiative,
        CharacterTrait.DISAGREEMENT to disagreement,
    )

    private val presets =
        mapOf(
            CharacterTemplate.BALANCED to preset(length = 1, tone = 0, initiative = 0, disagreement = 1),
            CharacterTemplate.DIRECT to preset(length = 0, tone = 3, initiative = 2, disagreement = 1),
            CharacterTemplate.COACH to preset(length = 1, tone = 1, initiative = 1, disagreement = 1),
            CharacterTemplate.EXPERT to preset(length = 1, tone = 0, initiative = 1, disagreement = 2),
            CharacterTemplate.TEACHER to preset(length = 2, tone = 1, initiative = 0, disagreement = 1),
            CharacterTemplate.CREATIVE to preset(length = 1, tone = 2, initiative = 1, disagreement = 2),
        )
}
