package com.m57.hermescontrol.ui.kanban

import com.m57.hermescontrol.data.model.KanbanTask

/** Backend priority level from which a task counts as "Hoch" (2 = high, 3 = urgent). */
internal const val KANBAN_HIGH_PRIORITY = 2

/** True for high and urgent tasks; a missing priority counts as normal. */
internal fun isKanbanHighPriority(task: KanbanTask): Boolean = (task.priority ?: 0) >= KANBAN_HIGH_PRIORITY

/**
 * Filters the board by the search text, the sheet filters and the quick "Hoch" chip.
 * [query] matches title, description, assignee and id case-insensitively.
 */
internal fun filterKanbanBoardTasks(
    tasks: List<KanbanTask>,
    query: String = "",
    selectedAssignee: String? = null,
    selectedTenant: String? = null,
    workflowTemplateId: String? = null,
    currentStepKey: String? = null,
    highPriorityOnly: Boolean = false,
): List<KanbanTask> =
    filterKanbanTasks(tasks, workflowTemplateId, currentStepKey).filter { task ->
        val matchesQuery =
            query.isBlank() ||
                task.title.contains(query, ignoreCase = true) ||
                task.description?.contains(query, ignoreCase = true) == true ||
                task.assignedTo?.contains(query, ignoreCase = true) == true ||
                task.id.contains(query, ignoreCase = true)
        val matchesAssignee = selectedAssignee == null || task.assignee.equals(selectedAssignee, ignoreCase = true)
        val matchesTenant = selectedTenant == null || task.tenant.equals(selectedTenant, ignoreCase = true)
        val matchesPriority = !highPriorityOnly || isKanbanHighPriority(task)
        matchesQuery && matchesAssignee && matchesTenant && matchesPriority
    }
