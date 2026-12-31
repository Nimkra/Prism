/*
 * MIT License
 * Copyright (c) 2026 Prism Browser
 */

package com.petal.browser.unit

import android.content.Context
import androidx.preference.PreferenceManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.petal.browser.logger.PetalAppLogger
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * PetalExitWorkWorker
 * Background worker to guarantee execution of heavy exit cleanup and backup
 * tasks even if the activity or application process terminates unexpectedly.
 */
class PetalExitWorkWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        return try {
            val sp = PreferenceManager.getDefaultSharedPreferences(applicationContext)
            val isPending = sp.getBoolean(PetalBrowserUtils.PREF_PENDING_EXIT_CLEANUP, false)
            if (!isPending || PetalBrowserUtils.isLiveSessionActive()) {
                // Exit cleanup already completed by the primary executor or a new live session is active
                return Result.success()
            }
            val clearQuit = sp.getBoolean("sp_clear_quit", true) || sp.getBoolean("sp_clear_on_exit", true)
            val backupQuit = sp.getBoolean("sp_backup_quit", false)
            if (clearQuit) {
                val completion = CountDownLatch(1)
                var cleanupSucceeded = false
                PetalBrowserUtils.performClearOnExitInternal(
                    applicationContext,
                    clearPendingOnSuccess = !backupQuit,
                    onCompleted = {
                        cleanupSucceeded = it
                        completion.countDown()
                    }
                )
                if (!completion.await(120, TimeUnit.SECONDS) || !cleanupSucceeded) {
                    return Result.retry()
                }
            }
            if (backupQuit) PetalBackupManager.backupData(applicationContext, 0)
            if (!clearQuit || backupQuit) {
                sp.edit().putBoolean(PetalBrowserUtils.PREF_PENDING_EXIT_CLEANUP, false).commit()
            }
            Result.success()
        } catch (t: Throwable) {
            PetalAppLogger.w(TAG, "Error in PetalExitWorkWorker", t)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "PetalExitWorkWorker"
        const val WORK_NAME = "petal_exit_work"
    }
}
