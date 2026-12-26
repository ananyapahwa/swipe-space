package com.ananya.swipespace

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import com.ananya.swipespace.data.db.SwipeSpaceDatabase
import com.ananya.swipespace.data.media.MediaStoreSource
import com.ananya.swipespace.data.repo.DecisionRepository
import com.ananya.swipespace.data.repo.MediaRepository
import com.ananya.swipespace.data.repo.MediaStoreRepository
import com.ananya.swipespace.data.repo.RoomDecisionRepository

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

    private val database: SwipeSpaceDatabase by lazy { SwipeSpaceDatabase.create(appContext) }

    val decisionRepository: DecisionRepository by lazy { RoomDecisionRepository(database.decisionDao()) }
}

/** Shortcut so any Context can reach the container: `context.appContainer`. */
val Context.appContainer: AppContainer
    get() = (applicationContext as SwipeSpaceApp).container
