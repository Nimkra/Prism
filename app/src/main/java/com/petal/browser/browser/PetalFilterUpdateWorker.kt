/*
 * PetalFilterUpdateWorker.kt
 * Compatibility worker for canceling schedules from older app versions.
 */

package com.petal.browser.browser

import android.content.Context
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters

class PetalFilterUpdateWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "petal_filter_list_update"
        const val FIRST_RUN_WORK_NAME = "petal_filter_list_first_download"
        @JvmStatic
        fun cancelScheduled(context: Context) {
            val appContext = context.applicationContext
            val workManager = WorkManager.getInstance(appContext)
            workManager.cancelUniqueWork(WORK_NAME)
            workManager.cancelUniqueWork(FIRST_RUN_WORK_NAME)
        }
    }
}
