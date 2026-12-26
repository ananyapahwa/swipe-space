package com.ananya.swipespace

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import com.ananya.swipespace.data.media.MediaStoreSource
import com.ananya.swipespace.data.repo.DecisionRepository
import com.ananya.swipespace.data.repo.InMemoryDecisionRepository
import com.ananya.swipespace.data.repo.MediaRepository
import com.ananya.swipespace.data.repo.MediaStoreRepository

/**
 * Runs once when the app process starts, before any screen.
 * It owns the [AppContainer], so every screen shares the same repositories and database.
 * It also configures Coil (the thumbnail loader) to show a frame from videos.
 */
class SwipeSpaceApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    // No network module is included, so Coil can only load local content:// files.
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
}

/**
 * "Manual dependency injection": one place that creates the long-lived objects
 * (database, repositories) and hands them to ViewModels. Later steps add fields here.
 */
class AppContainer(val appContext: Context) {
    val mediaRepository: MediaRepository by lazy { MediaStoreRepository(MediaStoreSource(appContext)) }

    // In memory for now; step (d) swaps in the Room database here and nothing else changes.
    val decisionRepository: DecisionRepository by lazy { InMemoryDecisionRepository() }
}

/** Shortcut so any Context can reach the container: `context.appContainer`. */
val Context.appContainer: AppContainer
    get() = (applicationContext as SwipeSpaceApp).container
