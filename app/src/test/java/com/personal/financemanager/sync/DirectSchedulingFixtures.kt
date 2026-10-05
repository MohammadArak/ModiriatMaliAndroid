package com.personal.financemanager.sync

import java.util.concurrent.Executor

/** Deterministic legacy state-transition fixtures; new blocking tests use real/queued executors. */
internal fun directMonitor(
    deadline: SyncSchedulingDeadline = SyncSchedulingDeadlines,
    onCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {}
) = SyncOperationMonitor(deadline, onCheckpoint, Executor { it.run() }, Executor { it.run() })

internal fun directCoordinator(
    deadline: SyncSchedulingDeadline = SyncSchedulingDeadlines,
    onImmediateCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {},
    onPeriodicCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {}
) = SyncSchedulingCoordinator(deadline, onImmediateCheckpoint, onPeriodicCheckpoint,
    Executor { it.run() }, Executor { it.run() })

