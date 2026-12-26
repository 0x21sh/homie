package com.m57.hermescontrol.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.HubSkill
import com.m57.hermescontrol.data.model.Skill

/**
 * Mappers that turn a domain model into the rows shown by [DetailDialog].
 * Keeping these here (instead of inline in each screen) avoids the
 * showDetail + DetailDialog wiring being copied across six screens.
 */

@Composable
fun Skill.toDetailRows(): List<DetailRow> =
    listOf(
        DetailRow(stringResource(R.string.detail_dialog_category), category),
        DetailRow(stringResource(R.string.detail_dialog_source), source),
        DetailRow(
            stringResource(R.string.detail_dialog_lock_status),
            if (locked == true) {
                stringResource(R.string.skills_detail_locked)
            } else {
                stringResource(R.string.skills_detail_unlocked)
            },
            if (locked == true) DetailRowTone.WARNING else DetailRowTone.NEUTRAL,
        ),
        DetailRow(stringResource(R.string.detail_dialog_description), description),
    )

@Composable
fun HubSkill.toDetailRows(): List<DetailRow> =
    listOf(
        DetailRow(stringResource(R.string.detail_dialog_category), category),
        DetailRow(stringResource(R.string.detail_dialog_source), source),
        DetailRow(stringResource(R.string.detail_dialog_description), description),
        DetailRow(stringResource(R.string.detail_dialog_tags), tags.orEmpty().joinToString(", ")),
        DetailRow(stringResource(R.string.detail_dialog_trust_level), trustLevel),
    )

