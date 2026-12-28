package com.m57.hermescontrol.voice.live

import java.text.Normalizer
import java.util.Locale

/** The Hermes turn a live delegation becomes, read off the call's transcript. */
data class VoiceLiveDelegationTurn(
    /** The user's own words for this request, empty when they said none. */
    val prompt: String,
    /** The same words, kept separately for the settled/restatement split. */
    val said: String,
    /** The recent spoken exchange, formatted for the model-only context. */
    val context: String,
    /** The last user fragment this turn took, so a later delegation never re-files it. */
    val through: LiveTranscriptFragment?,
)

/** What a delegation's chat turn says, plus the model-only restatement line. */
data class VoiceLiveDelegationWords(
    val prompt: String,
    val restatement: String,
)

/**
 * Turns the live transcript into Hermes turns and recognises what the user said outside a request:
 * stop phrases, task cancels, status questions and barge-in cuts.
 *
 * Mirrors `apps/desktop/src/app/chat/composer/hooks/live-voice-prompt.ts` and `voice-stop-word.ts`.
 */
object LiveVoicePromptBuilder {
    const val CONTEXT_WINDOW_MS: Long = 5 * 60_000L
    const val CONTEXT_MAX_CHARS: Int = 6_000

    private val CLEAN_WHITESPACE = Regex("\\s+")
    private val WORD_SPLIT = Regex("[^\\p{L}\\p{N}'-]+")
    private val JOIN_WORDS = Regex("\\b(?:and|also|then)\\b", RegexOption.IGNORE_CASE)
    private val SENTENCE = Regex("[^.!?;:]+[.!?;:]*")

    private val WH =
        Regex(
            "^(?:what|what's|whats|who|who's|whom|whose|where|where's|when|when's|why|how|how's|which|" +
                "was|wer|wen|wem|wie|wo|wann|warum|wieso|weshalb|welche|welcher|welches|welchem|welchen|" +
                "wohin|woher|wieviel|wieviele)$",
        )
    private val ASKS_FOR_WORK =
        Regex(
            "^(?:can|could|would|will) (?:you|we)\\b|^(?:please|do you mind)\\b|" +
                "^(?:kannst|könntest|würdest|machst|holst|schaust|prüfst|besorgst|kümmert) du\\b|^bitte\\b",
        )
    private val AUX =
        Regex(
            "^(?:is|isn't|are|aren't|was|were|do|does|did|can|could|will|would|should|shall|may|might|has|have|am|" +
                "ist|sind|war|waren|bin|bist|kann|kannst|können|könnte|könntest|wird|werden|wirst|soll|sollst|" +
                "sollte|darf|darfst|hat|hast|haben|habe|will|willst|wollen|möchtest|möchten|magst|muss|musst)$",
        )

    /** Words below which a voice line reads as an acknowledgement ("Go on."). */
    private const val ANSWER_MIN_WORDS = 5
    private const val PROMISE_MAX_WORDS = 16

    private val PROMISE =
        Regex(
            listOf(
                "\\b(?:i'?ll|i will|let me|let's|i'?m going to|i'?m gonna)\\s+" +
                    "(?:just\\s+|quickly\\s+|go\\s+(?:and\\s+)?)?$WORK\\b",
                "$LEAD(?:(?:checking|comparing)(?=\\s+(?!is\\b|means\\b|was\\b|in\\b)\\w|\\W*$)|on it(?!')|" +
                    "(?:looking|pulling) (?:it|that|this|them|those) up|looking (?:into|for)|searching|grabbing|fetching)\\b",
                "$LEAD(?:one|just a|give me a)\\s+(?:moment|sec|second|minute)\\b(?!\\s+(?:is|means|was|ago)\\b)",
                "$LEAD(?:hang on|hold on)\\b(?! to\\b)",
                // German: "Ja, mach ich", "Das prüfe ich", "Ich schaue mal nach", "Wird gemacht"
                "$DE_LEAD(?:(?:das\\s+)?$DE_WORK\\s+ich\\b|kümmer(?:e)?\\s+ich\\s+mich\\b)",
                // German: "Ich prüfe das", "Ich kümmere mich darum", "Ich suche das raus"
                "$DE_LEAD" +
                    "ich\\s+(?:mach|mache|erledige|erledig|prüfe|prüf|checke|check|schaue|schau|gucke|guck|" +
                    "kümmere|kümmre|hole|hol|suche|such|besorge|besorg|übernehme|übernehm)" +
                    "(?:\\s+\\p{L}+){0,4}?\\s+(?:das|es|nach|raus|dir|drum|darum|mal|gleich|sofort)\\b",
                // German: "Ich sag Bescheid", "Wird gemacht"
                "$DE_LEAD(?:ich\\s+(?:sag|sage|melde|gebe)\\s+(?:dir\\s+)?(?:dann\\s+)?bescheid|" +
                    "(?:wird|ist)\\s+(?:schon\\s+)?(?:gemacht|erledigt))\\b",
                // German hold lines: "Einen Moment", "Moment mal", "Eine Sekunde"
                "$DE_LEAD(?:einen?\\s+|eine\\s+)?(?:moment|augenblick|sekündchen|sekunde|minute)(?:\\s+mal)?\\b" +
                    "(?!\\s+(?:ist|war|dauert|später)\\b)",
            ).joinToString("|"),
            RegexOption.IGNORE_CASE,
        )

    private const val WORK =
        "(?:check|look|find|search|pull|grab|fetch|dig|take a look|compare|add|save|send|schedule|book|write|" +
            "draft|create|set up|run(?! (?:you|through)\\b)|get(?! (?:this|that|it) (?:straight|right)\\b))"

    private const val LEAD =
        "^(?:(?:sure|okay|ok|alright|all right|yes|yeah|yep|got it|great|right|of course)\\b[\\s,.!-]*)*"

    /** German promise verbs only Hermes can act on (check, look up, fetch, sort out). */
    private const val DE_WORK =
        "(?:mach|mache|erledige|erledig|prüfe|prüf|checke|check|schaue|schau|gucke|guck|kümmere|kümmre|" +
            "hole|hol|suche|such|besorge|besorg|übernehme|übernehm)"

    /** German acknowledgement openers ("Ja, ", "Klar, ", "Also gut, "). */
    private const val DE_LEAD =
        "^(?:(?:ja|klar|na klar|alles klar|gerne|gern|natürlich|gut|also gut|also|super|prima|sicher|" +
            "ok|okay|so)\\b[\\s,.!-]*)*"

    private val OPENERS =
        setOf(
            "about",
            "also",
            "and",
            "but",
            "cool",
            "hey",
            "me",
            "nice",
            "now",
            "oh",
            "ok",
            "okay",
            "remind",
            "so",
            "tell",
            "then",
            "um",
            "uh",
            "well",
            // Deutsch
            "aber",
            "ach",
            "ähm",
            "äh",
            "also",
            "danke",
            "dann",
            "doch",
            "gut",
            "hmm",
            "ja",
            "jetzt",
            "kurz",
            "mal",
            "na",
            "nein",
            "sag",
            "so",
            "und",
        )

    private val REACTIONS =
        setOf(
            "afternoon",
            "all",
            "alright",
            "awesome",
            "bye",
            "cheers",
            "cool",
            "evening",
            "first",
            "good",
            "goodbye",
            "got",
            "great",
            "hello",
            "hey",
            "hi",
            "hiya",
            "it",
            "later",
            "morning",
            "nice",
            "night",
            "no",
            "nope",
            "ok",
            "okay",
            "oh",
            "one",
            "perfect",
            "please",
            "question",
            "quick",
            "right",
            "see",
            "so",
            "start",
            "sure",
            "thank",
            "thanks",
            "thing",
            "to",
            "well",
            "wow",
            "yeah",
            "yep",
            "yes",
            "you",
            // Deutsch
            "abend",
            "ach",
            "alles",
            "bitte",
            "ciao",
            "danke",
            "doch",
            "genau",
            "gerne",
            "gern",
            "gut",
            "guten",
            "hallo",
            "hm",
            "ja",
            "klar",
            "klasse",
            "morgen",
            "na",
            "nacht",
            "nein",
            "ok",
            "okay",
            "passt",
            "perfekt",
            "prima",
            "richtig",
            "schön",
            "stimmt",
            "super",
            "tag",
            "toll",
            "tschüss",
            "tschüs",
        )

    private val DEFAULT_STOP_PHRASES =
        listOf(
            "stop",
            "stop listening",
            "stop it",
            "stop please",
            "please stop",
            "stop stop",
            "that is all",
            "that's all",
            "never mind",
            "nevermind",
            "end conversation",
            "end the conversation",
            "hang up",
            "end call",
            "end the call",
            "goodbye",
            "good bye",
            "bye",
            "cancel",
            // Deutsch: eine ganze Äußerung, die den Anruf beendet.
            "stopp",
            "stop bitte",
            "halt",
            "halt bitte",
            "hör auf",
            "hör bitte auf",
            "aufhören",
            "ende",
            "beenden",
            "das gespräch beenden",
            "gespräch beenden",
            "beende das gespräch",
            "auflegen",
            "leg auf",
            "anruf beenden",
            "beende den anruf",
            "das war's",
            "das wars",
            "schluss",
            "genug",
            "tschüss",
            "tschüs",
            "ciao",
        )

    private val ADDRESS_PREFIXES = listOf("hey hermes", "hermes", "ok", "okay", "hey")

    private val TASK_CANCEL_PHRASES =
        listOf(
            "cancel that",
            "cancel it",
            "cancel the task",
            "stop that",
            "stop the task",
            "never mind",
            "nevermind",
            "forget it",
            "forget that",
            "scrap that",
            "abort",
            "abort that",
            // Deutsch: die laufende Aufgabe stoppen, das Gespräch geht weiter.
            "abbrechen",
            "brich ab",
            "brich das ab",
            "das abbrechen",
            "aufgabe abbrechen",
            "stopp das",
            "stopp die aufgabe",
            "vergiss das",
            "vergiss es",
            "lass das",
            "lass es",
            "lass gut sein",
            "nicht weiter",
            "reicht",
        )

    private val STATUS_QUESTIONS =
        listOf(
            "how far(?: along| on| in)? (?:are you|are we|is it|have you got)(?: with (?:it|that|this))?",
            "how (?:s|is) (?:it|that|this) (?:going|coming|coming along)",
            "(?:are you|is it) (?:done|finished|ready)",
            "(?:any|got any) (?:update|updates|news|progress)",
            "what (?:s|is) the (?:status|update|progress)",
            "status(?: update| check)?",
            "(?:are you )?still (?:working|on it|working on it)",
            "how much longer",
            "what s taking so long",
            "where are you (?:at|with (?:it|that))",
            // Deutsch (nach normalizePhrase: ohne Satzzeichen, klein geschrieben).
            "wie weit (?:bist|sind|seid) (?:du|sie|ihr)(?: (?:denn|damit|schon))?",
            "(?:bist|seid) du (?:schon )?(?:fertig|dran|durch)",
            "(?:ist|sind) (?:es|sie) (?:schon )?(?:fertig|durch)",
            "(?:gibt es|gibts) (?:schon )?(?:was neues|neues|neuigkeiten|ein update|ergebnisse)",
            "wie (?:steht|sieht) es (?:aus|aus damit|denn aus)",
            "wie lange (?:dauert|brauchst du|braucht das)(?: das| es)?(?: noch)?",
            "wo (?:bist|stehst) du(?: gerade| denn)?",
            "was macht (?:die aufgabe|die recherche|das)",
            "wie ist der (?:stand|status)",
            "was ist der (?:stand|status)",
            "schon fertig",
        )

    private val STATUS_QUESTION =
        Regex(
            "^(?:(?:so|and|um|uh|okay|ok|hey|hermes|thanks|thank you|great|cool|nice|alright|all right|" +
                "got it|perfect|ja|danke|gut|also|und|super|schön) )*(?:${STATUS_QUESTIONS.joinToString("|")})" +
                "(?: (?:yet|now|so far|there|denn|schon|inzwischen))?$",
        )

    /** Recent conversation, oldest first, bounded by time and total characters (newest kept). */
    fun contextWindow(
        transcript: List<LiveTranscriptFragment>,
        windowMs: Long = CONTEXT_WINDOW_MS,
        maxChars: Int = CONTEXT_MAX_CHARS,
    ): List<LiveTranscriptFragment> {
        val last = transcript.lastOrNull() ?: return emptyList()
        val floor = last.endMs - windowMs
        val kept = ArrayDeque<LiveTranscriptFragment>()
        var chars = 0
        for (index in transcript.indices.reversed()) {
            val fragment = transcript[index]
            if (fragment.endMs < floor || chars + fragment.text.length > maxChars) break
            chars += fragment.text.length
            kept.addFirst(fragment)
        }
        return kept.toList()
    }

    /** The spoken exchange formatted for the model-only `voice_context` field. */
    fun transcriptText(fragments: List<LiveTranscriptFragment>): String =
        mergeTurns(fragments)
            .mapNotNull { turn ->
                val text = clean(turn.text)
                if (text.isEmpty()) {
                    null
                } else {
                    "${if (turn.speaker == LiveSpeaker.USER) "User" else "Voice assistant"}: $text"
                }
            }.joinToString("\n")

    /**
     * The request is the user's words after [delegatedThrough] that nobody handled. A voice line
     * alone never ends a request: only a question the user asked and the voice answered in a full
     * sentence ends what came before it. Assistant monologues are never filed as the user's turn.
     */
    fun delegationPrompt(
        context: List<LiveTranscriptFragment>,
        delegatedThrough: LiveTranscriptFragment? = null,
    ): VoiceLiveDelegationTurn {
        val turns = mergeTurns(context)
        val fresh =
            if (delegatedThrough == null) {
                turns
            } else {
                val index = context.lastIndexOf(delegatedThrough)
                if (index >= 0) mergeTurns(context.subList(index + 1, context.size)) else turns
            }

        val requestParts = ArrayDeque<String>()
        for (index in fresh.indices.reversed()) {
            val turn = fresh[index]
            if (turn.speaker == LiveSpeaker.USER) {
                val text = clean(turn.text)
                if (text.isNotEmpty()) requestParts.addFirst(text)
            } else if (requestParts.isNotEmpty() && answered(fresh.getOrNull(index - 1), turn)) {
                break
            }
        }

        val prompt = requestParts.joinToString(" ")
        return VoiceLiveDelegationTurn(
            prompt = prompt,
            said = prompt,
            context = transcriptText(context),
            through = context.lastOrNull { it.speaker == LiveSpeaker.USER } ?: delegatedThrough,
        )
    }

    /**
     * What a delegation's turn says. Once the transport has every word the user said ([settled]),
     * the chat shows those words and the voice's restated request rides the model-only context.
     */
    fun delegationTurn(
        heard: VoiceLiveDelegationTurn,
        request: String?,
        settled: Boolean,
    ): VoiceLiveDelegationWords {
        val restated = request?.trim().orEmpty()
        val own = if (settled) heard.said else ""
        val restatement =
            if (own.isNotEmpty() && restated.isNotEmpty() && restated != own) {
                "\nVoice assistant's restatement of the request: $restated"
            } else {
                ""
            }
        return VoiceLiveDelegationWords(
            prompt = own.ifEmpty { restated.ifEmpty { heard.prompt } },
            restatement = restatement,
        )
    }

    /** The engine's own request wins over the words read off the transcript; a cancel has no turn. */
    fun delegationTurn(
        heard: VoiceLiveDelegationTurn,
        options: VoiceLiveDelegationOptions?,
        settled: Boolean,
    ): VoiceLiveDelegationWords {
        if (options?.action == VoiceLiveDelegationAction.CANCEL) {
            return VoiceLiveDelegationWords(prompt = "", restatement = "")
        }
        return delegationTurn(heard, options?.request, settled)
    }

    /** An engine's request in comparable form; null when it named none. */
    fun requestKey(request: String?): String? {
        val key =
            Normalizer
                .normalize(request.orEmpty(), Normalizer.Form.NFKC)
                .lowercase(Locale.ROOT)
                .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                .trim()
        return key.ifEmpty { null }
    }

    /**
     * True when the entire spoken utterance is a stop command (optionally addressed to Hermes), so
     * "stop the docker container" is never swallowed.
     */
    fun isStopPhrase(
        transcript: String,
        phrases: List<String> = DEFAULT_STOP_PHRASES,
    ): Boolean {
        if (transcript.isEmpty()) return false
        val normalized = normalizePhrase(transcript)
        if (normalized.isEmpty()) return false
        val candidates = setOf(normalized, stripAddress(normalized))
        return phrases
            .map(::normalizePhrase)
            .any { it.isNotEmpty() && it in candidates }
    }

    /** Said while a task runs, these stop the task (the chat goes on). */
    fun isTaskCancel(transcript: String): Boolean {
        val normalized = normalizePhrase(transcript)
        return isStopPhrase(transcript) ||
            normalized in TASK_CANCEL_PHRASES.map(::normalizePhrase) ||
            stripAddress(normalized) in TASK_CANCEL_PHRASES.map(::normalizePhrase)
    }

    /** True when the whole utterance asks how the running task is going. */
    fun isStatusQuestion(transcript: String): Boolean = STATUS_QUESTION.matches(normalizePhrase(transcript))

    /** The user said something that can be a request of its own: not a reaction, stop or status. */
    fun isRequestWords(transcript: String): Boolean {
        val words = transcript.split(CLEAN_WHITESPACE).count { it.isNotBlank() }
        return words >= 3 && !isStopPhrase(transcript) && !isStatusQuestion(transcript)
    }

    /** [transcript] without the sentences that only ask how the task is going. */
    fun withoutStatusQuestions(transcript: String): String =
        transcript
            .split(Regex("(?<=[.?!])\\s+"))
            .filterNot(::isStatusQuestion)
            .joinToString(" ")
            .trim()

    /**
     * The words of a reply the user heard before cutting it off: its transcript arrives ahead of
     * the audio, so the share said is the share of its audio played, back to the last whole word.
     */
    fun heardPrefix(
        text: String,
        heardMs: Long,
        audioMs: Long,
    ): String {
        if (audioMs <= 0L || heardMs >= audioMs) return text
        val share = maxOf(0L, heardMs).toDouble() / audioMs.toDouble()
        val cutLength = (text.length * share).toInt().coerceIn(0, text.length)
        val cut = text.substring(0, cutLength)
        if (cut.isEmpty()) return ""
        val atBoundary = cutLength < text.length && text[cutLength].isWhitespace()
        val hasSpaces = text.any { it.isWhitespace() }
        val whole = if (atBoundary || !hasSpaces) cut else cut.replace(Regex("\\S*$"), "")
        return whole.trim()
    }

    private fun clean(text: String): String = text.replace(CLEAN_WHITESPACE, " ").trim()

    private fun normalizePhrase(text: String): String =
        Normalizer
            .normalize(text, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("\\p{P}+"), " ")
            .replace(CLEAN_WHITESPACE, " ")
            .trim()

    private fun stripAddress(text: String): String {
        for (prefix in ADDRESS_PREFIXES) {
            if (text == prefix) continue
            if (text.startsWith("$prefix ")) return text.substring(prefix.length + 1).trim()
        }
        return text
    }

    private class Turn(
        val speaker: LiveSpeaker,
        var text: String,
    )

    private fun mergeTurns(fragments: List<LiveTranscriptFragment>): List<Turn> {
        val turns = mutableListOf<Turn>()
        for (fragment in fragments) {
            val last = turns.lastOrNull()
            if (last != null && last.speaker == fragment.speaker) {
                last.text += fragment.text
            } else {
                turns += Turn(fragment.speaker, fragment.text)
            }
        }
        return turns
    }

    /** The voice answered the user's question itself: they asked one and it replied in full. */
    private fun answered(
        question: Turn?,
        reply: Turn,
    ): Boolean {
        val line = clean(reply.text)
        return question?.speaker == LiveSpeaker.USER &&
            onlyAsks(question.text) &&
            !line.endsWith("?") &&
            !promisesWork(line) &&
            line.split(CLEAN_WHITESPACE).count { it.isNotBlank() } >= ANSWER_MIN_WORDS
    }

    /** Every part of the user's words is a question or a greeting: nothing in them asks for work. */
    private fun onlyAsks(text: String): Boolean {
        val parts = parts(text)
        return parts.isNotEmpty() &&
            parts.all { spoken ->
                val start = spoken.indexOfFirst { it !in OPENERS }
                val first = spoken.getOrNull(start) ?: ""
                val asked =
                    (WH.matches(first) || AUX.matches(first)) &&
                        !ASKS_FOR_WORK.containsMatchIn(spoken.drop(maxOf(start, 0)).joinToString(" "))
                asked || spoken.all { it in REACTIONS }
            }
    }

    /** Sentences kept with their end marks; an unpunctuated sentence splits at its joining words. */
    private fun parts(text: String): List<List<String>> =
        (SENTENCE.findAll(clean(text)).map { it.value }.toList())
            .flatMap { sentence ->
                if (sentence.trim().endsWith("?")) listOf(sentence) else JOIN_WORDS.split(sentence)
            }.map(::words)
            .filter { it.isNotEmpty() }

    private fun words(text: String): List<String> =
        clean(text)
            .lowercase(Locale.ROOT)
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .split(WORD_SPLIT)
            .filter { it.isNotEmpty() }

    /**
     * A short first-person promise to do work only Hermes can do ("Sure, I'll check that." /
     * "Ja, mach ich"). GPT-Live says its hand-off line and opens no delegation when it fails, so the
     * reply's words are the only signal left; the delegation hold recovers the request from them.
     */
    fun promisesWork(reply: String): Boolean {
        val text = clean(reply).replace('’', '\'').replace('‘', '\'').lowercase(Locale.ROOT)
        if (text.isEmpty() || text.split(CLEAN_WHITESPACE).count { it.isNotBlank() } > PROMISE_MAX_WORDS) return false
        if (Regex("\\?|:\\s*\\S").containsMatchIn(text)) return false
        return PROMISE.containsMatchIn(text)
    }
}
