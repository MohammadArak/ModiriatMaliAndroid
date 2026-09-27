package com.personal.financemanager.sync

import com.personal.financemanager.data.TransactionEntity

/**
 * Applies a server row on top of what this device already has.
 *
 * The server never stores the raw SMS (it is stripped or redacted before upload) and
 * only receives a masked sender. Those fields are device-local evidence, so a pull
 * must not overwrite them with the server's empty/masked copy.
 */
internal fun mergeRemoteTransaction(
    remote: TransactionEntity,
    local: TransactionEntity?,
    localRawSmsPolicy: (String) -> String = { it }
): TransactionEntity {
    if (local == null) return remote.copy(rawSms = localRawSmsPolicy(remote.rawSms))
    // A server older than 1.5.0 does not store tags or splits and echoes our own row back
    // without them; keep the local values unless the row was really changed elsewhere.
    val sameEdit = remote.updatedAt <= local.updatedAt
    return remote.copy(
        rawSms = local.rawSms.ifBlank { localRawSmsPolicy(remote.rawSms) },
        sender = local.sender.ifBlank { remote.sender },
        tags = if (remote.tags == null && sameEdit) local.tags else remote.tags,
        splits = if (remote.splits == null && sameEdit) local.splits else remote.splits
    )
}
