package com.personal.financemanager

import android.app.Application
import com.personal.financemanager.sms.InstallmentReminderWorker
import com.personal.financemanager.sms.NotificationHelper
import com.personal.financemanager.sync.SyncScheduler

class FinanceManagerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        InstallmentReminderWorker.createChannel(this)
        SyncScheduler.schedulePeriodic(this)
        SyncScheduler.recoverCommittedRequests(this)
        InstallmentReminderWorker.schedule(this)
    }
}
