package com.aistra.hail.work

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData

class FrozenWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        inputData.getString(HailData.KEY_PACKAGE)?.let {
            val frozen = inputData.getBoolean(HailData.KEY_FROZEN, true)
            if (it == applicationContext.packageName) return Result.failure()
            val done = runCatching { AppManager.isAppFrozen(it) == frozen ||
                (AppManager.setAppFrozen(it, frozen) && AppManager.isAppFrozen(it) == frozen) }.getOrDefault(false)
            return if (done) Result.success() else if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
        return Result.failure()
    }
}