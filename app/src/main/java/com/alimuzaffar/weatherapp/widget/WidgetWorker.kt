package com.alimuzaffar.weatherapp.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.alimuzaffar.weatherapp.WeatherApplication
import com.alimuzaffar.weatherapp.data.Problem
import com.alimuzaffar.weatherapp.data.WeatherException
import java.util.concurrent.TimeUnit

/** Loads the weather for the widgets once an hour, as long as there are any. */
class WidgetWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as WeatherApplication).repository
        val place = repository.current()
        val problem = try {
            if (place != null) repository.refresh(place)
            null
        } catch (e: WeatherException) {
            e.problem
        }
        updateWidgets(applicationContext)

        val mayPass = problem in listOf(Problem.OFFLINE, Problem.TIMEOUT, Problem.SERVER)
        return if (mayPass && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    companion object {
        private const val NAME = "widgets"
        private const val MAX_RETRIES = 3

        /**
         * This must be periodic work that is kept, not new work for each update: when WorkManager
         * runs out of work it switches off a component of the app, Android then updates all
         * widgets of the app, and that would add work again, without end.
         */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WidgetWorker>(1, TimeUnit.HOURS).build(),
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
