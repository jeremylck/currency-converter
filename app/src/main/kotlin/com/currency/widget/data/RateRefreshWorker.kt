package com.currency.widget.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.currency.widget.widget.CurrencyWidget

class RateRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = RatesRepository.getInstance(applicationContext)
        return when (repository.refresh(force = false)) {
            is RefreshOutcome.Updated -> {
                CurrencyWidget().updateAll(applicationContext)
                Result.success()
            }
            is RefreshOutcome.SkippedFresh -> Result.success()
            is RefreshOutcome.Failed -> {
                if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        }
    }
}
