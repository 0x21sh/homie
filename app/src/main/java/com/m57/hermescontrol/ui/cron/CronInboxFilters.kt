package com.m57.hermescontrol.ui.cron

import com.m57.hermescontrol.data.ws.InboxAttentionSnapshot
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.ui.inbox.InboxFilter

/** Which cron deliveries a filter shows; attention (waiting sessions) is shown for ALL and ACTION. */
internal fun cronInboxItemsFor(
    items: List<InboxItem>,
    filter: InboxFilter,
): List<InboxItem> =
    when (filter) {
        InboxFilter.ALL, InboxFilter.CRON -> items
        InboxFilter.FINISHED -> items.filterNot { it.running }
        InboxFilter.ACTION -> emptyList()
    }

internal fun cronInboxAttentionFor(
    attention: InboxAttentionSnapshot?,
    filter: InboxFilter,
): InboxAttentionSnapshot? = attention.takeIf { filter == InboxFilter.ALL || filter == InboxFilter.ACTION }
