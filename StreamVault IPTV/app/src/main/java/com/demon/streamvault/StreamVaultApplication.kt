package com.demon.streamvault

import android.app.Application
import coil.Coil
import coil.ImageLoader
import dagger.hilt.android.HiltAndroidApp
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.demon.streamvault.data.sync.SyncScheduler
import javax.inject.Inject

@HiltAndroidApp
class StreamVaultApplication : Application(), Configuration.Provider {
    @Inject lateinit var imageLoader: ImageLoader
    @Inject lateinit var workerFactory: HiltWorkerFactory

    override fun onCreate() {
        super.onCreate()
        // Ensure Coil uses our shared OkHttp cache + tuned memory/disk caches.
        Coil.setImageLoader(imageLoader)
        // Kick off periodic background sync (no-op if not logged in).
        SyncScheduler(this).schedulePeriodicSync()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
