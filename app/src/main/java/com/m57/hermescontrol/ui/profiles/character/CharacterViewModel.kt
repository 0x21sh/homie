package com.m57.hermescontrol.ui.profiles.character

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.model.ProfileSoulResponse
import com.m57.hermescontrol.data.model.UpdateProfileSoulRequest
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.remote.safeApiRead
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal enum class CharacterPage { TEMPLATE, TUNE, TEXT }

internal enum class CharacterProblem { SAVE, UNDO, UNDO_CHANGED }

/** What [CharacterViewModel.cancelTextEdit] goes back to. */
internal data class CharacterDraft(
    val text: String,
    val keep: Boolean,
    val kept: String,
)

internal data class CharacterUiState(
    /** The text on the server as last seen. Null until a load succeeded; nothing can be saved before. */
    val original: String? = null,
    val draft: String = "",
    val loadError: String? = null,
    val page: CharacterPage = CharacterPage.TEMPLATE,
    /** "Keep my current text" is chosen; [kept] is the draft that card goes back to. */
    val keep: Boolean = true,
    val kept: String = "",
    val confirmTemplate: CharacterTemplate? = null,
    /** The server's text when it changed since it was loaded. */
    val conflict: String? = null,
    val busy: Boolean = false,
    val problem: CharacterProblem? = null,
    val problemDetail: String? = null,
    /** The text before the last save, while that save can be undone. */
    val undo: String? = null,
    /** Draft before the text editor was opened. */
    val beforeEdit: CharacterDraft? = null,
) {
    val reading: CharacterReading = CharacterText.read(draft)
    val changed: Boolean get() = original != null && draft != original
    val canSave: Boolean get() = changed && !busy
    val hasKeepCard: Boolean get() = kept.isNotBlank()
    val selectedTemplate: CharacterTemplate? get() = reading.template.takeUnless { keep }
    val canContinue: Boolean get() = original != null && (hasKeepCard || selectedTemplate != null)
}

/** Fork (homie, #70): guided character setup of one profile on top of the existing soul route. */
internal class CharacterViewModel(
    private val profileName: String,
    private val api: HermesApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CharacterUiState())
    val uiState: StateFlow<CharacterUiState> = _uiState.asStateFlow()
    private var job: Job? = null

    /** Loads the text once; a draft that is already open stays. */
    fun open() {
        if (_uiState.value.original == null && job?.isActive != true) retryLoad()
    }

    fun retryLoad() {
        job?.cancel()
        _uiState.value = CharacterUiState()
        job =
            viewModelScope.launch {
                when (val result = fetch()) {
                    is NetworkResult.Success -> _uiState.value = loaded(result.data)
                    is NetworkResult.Failure -> _uiState.update { it.copy(loadError = result.error.message) }
                }
            }
    }

    /** Leaving the flow: drops the draft, so the next visit starts from the server's text. */
    fun close() {
        job?.cancel()
        job = null
        _uiState.value = CharacterUiState()
    }

    fun show(page: CharacterPage) = _uiState.update { it.onPage(page) }

    fun cancelTextEdit() =
        _uiState.update {
            val before = it.beforeEdit ?: return@update it
            it.copy(
                draft = before.text,
                keep = before.keep,
                kept = before.kept,
                page = CharacterPage.TUNE,
                beforeEdit = null,
            )
        }

    fun chooseTemplate(
        template: CharacterTemplate,
        phrases: CharacterPhrases,
    ) = _uiState.update {
        when {
            it.reading.template == template -> it.copy(keep = false)
            it.reading.hasOwnText -> it.copy(confirmTemplate = template)
            else -> it.withTemplate(template, phrases)
        }
    }

    fun confirmTemplate(phrases: CharacterPhrases) =
        _uiState.update { state -> state.confirmTemplate?.let { state.withTemplate(it, phrases) } ?: state }

    fun dismissTemplate() = _uiState.update { it.copy(confirmTemplate = null) }

    fun keepCurrentText() = _uiState.update { if (it.keep) it else it.copy(draft = it.kept, keep = true) }

    fun setTrait(
        trait: CharacterTrait,
        choice: Int,
        phrases: CharacterPhrases,
    ) = _uiState.update { it.withDraft(CharacterText.setTrait(it.draft, trait, choice, phrases)) }

    fun setExtra(
        extra: String,
        phrases: CharacterPhrases,
    ) = _uiState.update { it.withDraft(CharacterText.setExtra(it.draft, extra, phrases)) }

    fun editText(text: String) = _uiState.update { it.withDraft(text) }

    fun save() {
        val state = _uiState.value
        val original = state.original ?: return
        if (state.canSave) write(state.draft, over = original)
    }

    /** Writes [text] only while the server still has [over]; anything else there is a conflict. */
    private fun write(
        text: String,
        over: String,
    ) = run(CharacterProblem.SAVE) {
        when (val server = fetch()) {
            is NetworkResult.Failure -> {
                fail(CharacterProblem.SAVE, server.error.message)
            }

            is NetworkResult.Success -> {
                when (server.data) {
                    // An earlier attempt arrived although its answer got lost.
                    text -> saved(text, previous = over)

                    over -> put(text, CharacterProblem.SAVE) { saved(text, previous = over) }

                    else -> _uiState.update { it.copy(busy = false, conflict = server.data) }
                }
            }
        }
    }

    /**
     * The state moves to the server's text only once the merge is written (see [saved]). Until then
     * every older text in it still belongs to [CharacterUiState.original], so saving one asks again.
     */
    fun keepMine() {
        val state = _uiState.value
        val base = state.original ?: return
        val theirs = state.conflict ?: return
        if (state.busy) return
        _uiState.update { it.copy(conflict = null) }
        write(CharacterText.mergeMine(base = base, mine = state.draft, theirs = theirs), over = theirs)
    }

    fun takeTheirs() = _uiState.update { state -> state.conflict?.let { loaded(it).onPage(state.page) } ?: state }

    fun dismissConflict() = _uiState.update { it.copy(conflict = null) }

    fun undo() {
        val state = _uiState.value
        val previous = state.undo ?: return
        val current = state.original ?: return
        if (state.busy) return
        run(CharacterProblem.UNDO) {
            when (val server = fetch()) {
                is NetworkResult.Failure -> {
                    fail(CharacterProblem.UNDO, server.error.message)
                }

                is NetworkResult.Success -> {
                    when (server.data) {
                        previous -> {
                            undone(previous, current)
                        }

                        current -> {
                            put(previous, CharacterProblem.UNDO) { undone(previous, current) }
                        }

                        else -> {
                            fail(CharacterProblem.UNDO_CHANGED, null)
                            undoExpired()
                        }
                    }
                }
            }
        }
    }

    fun undoExpired() = _uiState.update { if (it.busy) it else it.copy(undo = null) }

    private fun run(
        problem: CharacterProblem,
        block: suspend () -> Unit,
    ) {
        _uiState.update {
            it.copy(
                busy = true,
                problem = null,
                problemDetail = null,
                undo = it.undo.takeIf { problem == CharacterProblem.UNDO },
            )
        }
        job = viewModelScope.launch { block() }
    }

    private suspend fun fetch(): NetworkResult<String> =
        when (
            val result =
                withContext(ioDispatcher) { safeApiRead { api.getProfileSoul(profileName) } }
        ) {
            is NetworkResult.Failure -> {
                result
            }

            // An answer without a body is not an empty text.
            is NetworkResult.Success -> {
                (result.data as ProfileSoulResponse?)?.let { NetworkResult.Success(it.content) }
                    ?: NetworkResult.Failure(
                        IOException("Empty response").let { NetworkError.Connection("Empty response", it) },
                    )
            }
        }

    private suspend fun put(
        text: String,
        problem: CharacterProblem,
        onDone: () -> Unit,
    ) {
        val result =
            withContext(ioDispatcher) {
                safeApiCall { api.updateProfileSoul(profileName, UpdateProfileSoulRequest(text)) }
            }
        when (result) {
            is NetworkResult.Success -> onDone()
            is NetworkResult.Failure -> fail(problem, result.error.message)
        }
    }

    private fun fail(
        problem: CharacterProblem,
        detail: String?,
    ) = _uiState.update { it.copy(busy = false, problem = problem, problemDetail = detail) }

    private fun saved(
        text: String,
        previous: String,
    ) = _uiState.update {
        val page = if (it.page == CharacterPage.TEXT) CharacterPage.TUNE else it.page
        it.rebasedOn(previous).copy(
            busy = false,
            original = text,
            undo = previous.takeIf { previous != text },
            page = page,
            beforeEdit = null,
        )
    }

    private fun undone(
        previous: String,
        current: String,
    ) = _uiState.update {
        if (it.draft == current) {
            loaded(previous).onPage(it.page)
        } else {
            it.copy(busy = false, original = previous, undo = null)
        }
    }

    private fun loaded(text: String): CharacterUiState =
        CharacterUiState(original = text, draft = text, kept = text)
            .let { it.copy(keep = it.reading.template == null) }
}

private fun CharacterUiState.onPage(page: CharacterPage) =
    copy(page = page, beforeEdit = CharacterDraft(draft, keep, kept).takeIf { page == CharacterPage.TEXT })

/** Carries the edit someone else made to the file, [theirs], into the texts held here. */
private fun CharacterUiState.rebasedOn(theirs: String): CharacterUiState {
    val base = original ?: return this
    if (theirs == base) return this
    val outside = CharacterText.withoutSection(base)
    val keptMergeable = CharacterText.withoutSection(kept) == outside
    val draftMergeable = CharacterText.withoutSection(draft) == outside
    return copy(
        draft = CharacterText.mergeMine(base = base, mine = draft, theirs = theirs),
        kept =
            when {
                kept == base -> theirs

                keptMergeable -> CharacterText.mergeMine(base = base, mine = kept, theirs = theirs)

                // Their edit was merged into the draft, but cannot be merged into this text.
                draftMergeable -> theirs

                else -> kept
            },
    )
}

private fun CharacterUiState.withTemplate(
    template: CharacterTemplate,
    phrases: CharacterPhrases,
) = copy(draft = CharacterText.applyTemplate(draft, template, phrases), keep = false, confirmTemplate = null)

/** A changed draft. Text the user wrote becomes the one "Keep my current text" stands for. */
private fun CharacterUiState.withDraft(text: String): CharacterUiState {
    if (text == draft) return this
    val next = copy(draft = text)
    return if (keep || next.reading.template == null) next.copy(keep = true, kept = text) else next
}
