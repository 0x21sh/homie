package com.m57.hermescontrol.ui.kanban

import com.m57.hermescontrol.data.model.KanbanTaskFull
import com.m57.hermescontrol.data.model.UpdateTaskBody
import com.m57.hermescontrol.data.remote.OkHttpProvider
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KanbanTaskEditModelsTest {
    @Test
    fun testUpdateTaskBodySendsOnlySetFields() {
        val body = OkHttpProvider.json.encodeToString(UpdateTaskBody(title = "New title"))
        val keys = Json.parseToJsonElement(body).jsonObject.keys
        assertEquals(setOf("title"), keys)
    }

    @Test
    fun testUpdateTaskBodySerializesEditableFieldsWithWireNames() {
        val body =
            OkHttpProvider.json.encodeToString(
                UpdateTaskBody(
                    priority = 2,
                    workspaceKind = "dir",
                    workspacePath = "/srv/work",
                    skills = listOf("git", "tests"),
                    goalMode = true,
                ),
            )
        val obj = Json.parseToJsonElement(body).jsonObject
        assertEquals(setOf("priority", "workspace_kind", "workspace_path", "skills", "goal_mode"), obj.keys)
        assertEquals("dir", obj["workspace_kind"].toString().trim('"'))
        assertEquals("/srv/work", obj["workspace_path"].toString().trim('"'))
        assertEquals("[\"git\",\"tests\"]", obj["skills"].toString())
        assertEquals("true", obj["goal_mode"].toString())
    }

    @Test
    fun testUpdateTaskBodyEmptySkillsSerializesAsEmptyArray() {
        val body = OkHttpProvider.json.encodeToString(UpdateTaskBody(skills = emptyList()))
        val obj = Json.parseToJsonElement(body).jsonObject
        assertEquals(setOf("skills"), obj.keys)
        assertEquals("[]", obj["skills"].toString())
    }

    @Test
    fun testUpdateTaskBodyGoalModeFalseIsSentExplicitly() {
        val body = OkHttpProvider.json.encodeToString(UpdateTaskBody(goalMode = false))
        val obj = Json.parseToJsonElement(body).jsonObject
        assertEquals(setOf("goal_mode"), obj.keys)
        assertEquals("false", obj["goal_mode"].toString())
    }

    @Test
    fun testKanbanTaskFullReadsSkillsAndGoalMode() {
        val task =
            OkHttpProvider.json.decodeFromString<KanbanTaskFull>(
                """{"id":"t_1","title":"Task","status":"todo","skills":["git","kanban"],"goal_mode":true,"workspace_kind":"worktree","workspace_path":"/srv/w"}""",
            )
        assertEquals(listOf("git", "kanban"), task.skills)
        assertEquals(true, task.goalMode)
        assertEquals("worktree", task.workspaceKind)
    }

    @Test
    fun testKanbanTaskFullDefaultsMissingSkillsAndGoalMode() {
        val task =
            OkHttpProvider.json.decodeFromString<KanbanTaskFull>(
                """{"id":"t_1","title":"Task","status":"todo"}""",
            )
        assertTrue(task.skills == null)
        assertTrue(task.goalMode == null)
    }

    @Test
    fun testParseKanbanSkillsTrimsAndDropsEmptyEntries() {
        assertEquals(listOf("git", "tests"), parseKanbanSkills(" git , tests,, "))
        assertTrue(parseKanbanSkills("   ").isEmpty())
    }

    @Test
    fun testUpdateTaskBodyDoesNotCarryUnrelatedFlags() {
        val body = OkHttpProvider.json.encodeToString(UpdateTaskBody(priority = 0))
        assertFalse(body.contains("clear_model_override"))
        assertFalse(body.contains("title"))
    }
}
