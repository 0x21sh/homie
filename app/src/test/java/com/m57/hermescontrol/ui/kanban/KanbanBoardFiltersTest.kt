package com.m57.hermescontrol.ui.kanban

import com.m57.hermescontrol.data.model.KanbanTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KanbanBoardFiltersTest {
    private fun task(
        id: String,
        title: String = id,
        body: String? = null,
        assignee: String? = null,
        priority: Int? = null,
        tenant: String? = null,
        workflow: String? = null,
        step: String? = null,
    ) = KanbanTask(
        id = id,
        title = title,
        body = body,
        status = "ready",
        assignee = assignee,
        priority = priority,
        tenant = tenant,
        workflowTemplateId = workflow,
        currentStepKey = step,
    )

    private val tasks =
        listOf(
            task("t_1", title = "Fix login", assignee = "cody", priority = 2),
            task("t_2", title = "Docs review", body = "Check the login docs", assignee = "alfred", priority = 1),
            task("t_3", title = "Urgent crash", assignee = "cody", priority = 3, tenant = "homie"),
            task("t_4", title = "Routine", workflow = "wf-1", step = "review"),
        )

    @Test
    fun highPriorityKeepsHighAndUrgentOnly() {
        assertFalse(isKanbanHighPriority(tasks[1]))
        assertTrue(isKanbanHighPriority(tasks[0]))
        assertEquals(listOf("t_1", "t_3"), filterKanbanBoardTasks(tasks, highPriorityOnly = true).map { it.id })
    }

    @Test
    fun queryMatchesTitleBodyAssigneeAndId() {
        assertEquals(listOf("t_1", "t_2"), filterKanbanBoardTasks(tasks, query = "LOGIN").map { it.id })
        assertEquals(listOf("t_2"), filterKanbanBoardTasks(tasks, query = "alfred").map { it.id })
        assertEquals(listOf("t_4"), filterKanbanBoardTasks(tasks, query = "t_4").map { it.id })
    }

    @Test
    fun sheetFiltersCombineWithQuickPriorityChip() {
        val filtered =
            filterKanbanBoardTasks(
                tasks,
                selectedAssignee = "cody",
                selectedTenant = "homie",
                highPriorityOnly = true,
            )
        assertEquals(listOf("t_3"), filtered.map { it.id })
        assertEquals(
            listOf("t_4"),
            filterKanbanBoardTasks(tasks, workflowTemplateId = "wf-1", currentStepKey = "review").map { it.id },
        )
    }
}
