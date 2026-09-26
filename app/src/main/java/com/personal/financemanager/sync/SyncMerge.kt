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
    return remote.copy(
        rawSms = local.rawSms.ifBlank { localRawSmsPolicy(remote.rawSms) },
        sender = local.sender.ifBlank { remote.sender }
    )
}
