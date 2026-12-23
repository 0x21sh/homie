package com.m57.hermescontrol.ui.settings

/**
 * Fork (homie): settings hub in the simple view. Rows marked [SettingsRow.technical] leave their
 * section and are gathered at the end in one collapsed section [moreTitle]; empty sections drop.
 * The advanced view returns [sections] unchanged, so nothing is ever unreachable.
 */
internal fun foldTechnicalRows(
    sections: List<SettingsSection>,
    advanced: Boolean,
    moreTitle: String,
): List<SettingsSection> {
    if (advanced) return sections
    val technical = sections.flatMap { section -> section.items.filter { it.technical } }
    val kept =
        sections
            .map { section -> section.copy(items = section.items.filterNot { it.technical }) }
            .filter { it.items.isNotEmpty() }
    return if (technical.isEmpty()) kept else kept + SettingsSection(moreTitle, technical, collapsed = true)
}
