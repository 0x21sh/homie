package com.m57.hermescontrol.ui.profiles.character

import com.m57.hermescontrol.data.model.ProfileSoulResponse
import com.m57.hermescontrol.data.model.UpdateProfileSoulRequest
import com.m57.hermescontrol.data.remote.HermesApiService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CharacterViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val de = CharacterPhrases.German
    private val own = "# Nova\n\nMein Text.\n"
    private var server = own
    private var failReads = false
    private var failWrites = false
    private val api = mockk<HermesApiService>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { api.getProfileSoul("nova") } answers {
            if (failReads) error(500) else Response.success(ProfileSoulResponse(server))
        }
        coEvery { api.updateProfileSoul("nova", any()) } answers {
            if (failWrites) {
                error(500)
            } else {
                server = secondArg<UpdateProfileSoulRequest>().content
                Response.success(Unit)
            }
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun <T> error(code: Int): Response<T> = Response.error(code, "{}".toResponseBody(null))

    /** Failed reads are retried after a delay; this lets the retries run out. */
    private fun settle() = dispatcher.scheduler.advanceUntilIdle()

    private fun open() =
        CharacterViewModel("nova", api, dispatcher).apply {
            open()
            settle()
        }

    private val CharacterViewModel.state get() = uiState.value

    @Test
    fun failedLoadCanNeverSave() {
        failReads = true
        val vm = open()
        assertNotNull(vm.state.loadError)
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        vm.save()
        assertFalse(vm.state.canSave)
        coVerify(exactly = 0) { api.updateProfileSoul(any(), any()) }

        failReads = false
        vm.retryLoad()
        assertEquals(own, vm.state.draft)
        assertNull(vm.state.loadError)
    }

    @Test
    fun answerWithoutBodyIsAFailedLoad() {
        coEvery { api.getProfileSoul("nova") } returns Response.success(null)
        val vm = open()
        assertNull(vm.state.original)
        assertNotNull(vm.state.loadError)
    }

    @Test
    fun openingChangesNothing() {
        val vm = open()
        vm.show(CharacterPage.TUNE)
        vm.save()
        assertFalse(vm.state.canSave)
        assertTrue(vm.state.keep)
        coVerify(exactly = 0) { api.updateProfileSoul(any(), any()) }
    }

    @Test
    fun saveThenUndoRestoresTheText() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        vm.save()
        assertEquals(CharacterTemplate.COACH, CharacterText.read(server).template)
        assertEquals(own, CharacterText.withoutSection(server))
        assertFalse(vm.state.changed)

        vm.undo()
        assertEquals(own, server)
        assertEquals(own, vm.state.draft)
        assertNull(vm.state.undo)
    }

    @Test
    fun undoDoesNotOverwriteANewerServerText() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        vm.save()
        server = "newer"
        vm.undo()
        assertEquals("newer", server)
        assertEquals(CharacterProblem.UNDO_CHANGED, vm.state.problem)
    }

    @Test
    fun failedSaveKeepsTextAndChoices() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.EXPERT, de)
        vm.setExtra("ohne Listen", de)
        val draft = vm.state.draft
        failWrites = true
        vm.save()
        assertEquals(own, server)
        assertEquals(draft, vm.state.draft)
        assertEquals(CharacterTemplate.EXPERT, vm.state.selectedTemplate)
        assertEquals(CharacterProblem.SAVE, vm.state.problem)

        failWrites = false
        vm.save()
        assertEquals(draft, server)
        assertNull(vm.state.problem)
    }

    @Test
    fun failedCheckBeforeSavingWritesNothing() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.EXPERT, de)
        failReads = true
        vm.save()
        settle()
        assertEquals(CharacterProblem.SAVE, vm.state.problem)
        coVerify(exactly = 0) { api.updateProfileSoul(any(), any()) }
    }

    @Test
    fun saveWhoseAnswerGotLostIsNotAConflict() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.EXPERT, de)
        server = vm.state.draft
        vm.save()
        assertNull(vm.state.conflict)
        assertFalse(vm.state.changed)
        assertEquals(own, vm.state.undo)
    }

    @Test
    fun conflictAsksAndKeepMineKeepsTheOtherEdit() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        server = own + "Von woanders.\n"
        vm.save()
        assertEquals(own + "Von woanders.\n", server)
        assertNotNull(vm.state.conflict)

        vm.keepMine()
        assertEquals(own + "Von woanders.\n", CharacterText.withoutSection(server))
        assertEquals(CharacterTemplate.COACH, CharacterText.read(server).template)
    }

    @Test
    fun conflictCanTakeTheServerText() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        server = "theirs"
        vm.save()
        vm.takeTheirs()
        assertEquals("theirs", vm.state.draft)
        assertFalse(vm.state.changed)
        coVerify(exactly = 0) { api.updateProfileSoul(any(), any()) }
    }

    @Test
    fun keepCurrentTextAfterKeepMineKeepsTheOtherEdit() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        server = own + "Von woanders.\n"
        vm.save()
        vm.keepMine()
        vm.keepCurrentText()
        vm.save()
        assertEquals(own + "Von woanders.\n", server)
    }

    @Test
    fun keepCurrentTextAfterKeepMineKeepsAnotherEditOfTheSection() {
        server = "${CharacterText.START}\nMein eigener Ton.\n${CharacterText.END}\n"
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        vm.confirmTemplate(de)
        val theirs = server.replace("eigener", "neuer")
        server = theirs
        vm.save()
        vm.keepMine()
        assertEquals(CharacterTemplate.COACH, CharacterText.read(server).template)
        vm.keepCurrentText()
        vm.save()
        assertEquals(theirs, server)
    }

    @Test
    fun cancelledTextEditAfterFailedKeepMineAsksAgain() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        vm.show(CharacterPage.TEXT)
        vm.editText(vm.state.draft.replace("ermutigender", "strenger"))
        val theirs = own + "Von woanders.\n"
        server = theirs
        vm.save()
        failWrites = true
        vm.keepMine()
        assertEquals(CharacterProblem.SAVE, vm.state.problem)
        assertTrue("strenger" in vm.state.draft)
        failWrites = false
        vm.cancelTextEdit()
        vm.save()
        assertEquals(theirs, server)
        assertEquals(theirs, vm.state.conflict)

        vm.keepMine()
        assertEquals(theirs, CharacterText.withoutSection(server))
        assertEquals(server, vm.state.draft)
        vm.undo()
        assertEquals(theirs, server)
    }

    @Test
    fun textEditCanBeCancelledAfterTakingTheServerText() {
        val vm = open()
        vm.show(CharacterPage.TEXT)
        vm.editText("x")
        server = "theirs"
        vm.save()
        vm.takeTheirs()
        vm.editText("y")
        vm.cancelTextEdit()
        assertEquals(CharacterPage.TUNE, vm.state.page)
        assertEquals("theirs", vm.state.draft)
    }

    @Test
    fun textEditCanBeCancelledAfterUndo() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        vm.save()
        vm.show(CharacterPage.TEXT)
        vm.undo()
        vm.cancelTextEdit()
        assertEquals(CharacterPage.TUNE, vm.state.page)
        assertEquals(own, vm.state.draft)
    }

    @Test
    fun failedUndoCanBeRepeated() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.COACH, de)
        vm.save()
        failWrites = true
        vm.undo()
        assertEquals(CharacterProblem.UNDO, vm.state.problem)
        failWrites = false
        vm.undo()
        assertEquals(own, server)
    }

    @Test
    fun templateOverHandEditedTextAsksFirst() {
        server = "${CharacterText.START}\nMein eigener Ton.\n${CharacterText.END}\n"
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.DIRECT, de)
        assertEquals(server, vm.state.draft)
        assertEquals(CharacterTemplate.DIRECT, vm.state.confirmTemplate)
        vm.dismissTemplate()
        assertEquals(server, vm.state.draft)

        vm.chooseTemplate(CharacterTemplate.DIRECT, de)
        vm.confirmTemplate(de)
        assertEquals(CharacterTemplate.DIRECT, vm.state.selectedTemplate)

        vm.keepCurrentText()
        assertEquals(server, vm.state.draft)
        assertFalse(vm.state.changed)
    }

    @Test
    fun cancelledTextEditGoesBackToTheTemplate() {
        val vm = open()
        vm.chooseTemplate(CharacterTemplate.TEACHER, de)
        val draft = vm.state.draft
        vm.show(CharacterPage.TEXT)
        vm.editText("alles neu")
        vm.cancelTextEdit()
        assertEquals(draft, vm.state.draft)
        assertEquals(CharacterTemplate.TEACHER, vm.state.selectedTemplate)
        vm.keepCurrentText()
        assertEquals(own, vm.state.draft)
    }

    @Test
    fun emptyTextNeedsATemplateFirst() {
        server = ""
        val vm = open()
        assertFalse(vm.state.canContinue)
        vm.chooseTemplate(CharacterTemplate.BALANCED, de)
        assertTrue(vm.state.canContinue)
    }
}
