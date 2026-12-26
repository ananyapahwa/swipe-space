package com.ananya.swipespace.permissions

import android.Manifest

/** How much of the user's gallery the app may read. */
enum class MediaAccess {
    /** Every photo and video. */
    Full,

    /** Android 14+: only the items the user picked ("Select photos and videos"). */
    Partial,

    /** Nothing. The app shows the permission screen. */
    None,
}

/**
 * Which permissions to ask for, and how to read the result, on each Android version.
 * Plain Kotlin with no Android framework calls, so it can be unit-tested on your computer.
 */
object MediaPermissions {
    private const val TIRAMISU = 33          // Android 13
    private const val UPSIDE_DOWN_CAKE = 34  // Android 14

    /** The permissions to pass to the system dialog on this [sdkInt]. */
    fun toRequest(sdkInt: Int): Array<String> = when {
        sdkInt >= UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            // Declaring this tells Android 14+ that we handle "selected photos only" properly.
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        sdkInt >= TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    /**
     * Work out the current [MediaAccess]. [isGranted] answers "is this permission granted right now?";
     * the real app passes ContextCompat.checkSelfPermission, and tests pass a fake.
     */
    fun resolve(sdkInt: Int, isGranted: (String) -> Boolean): MediaAccess {
        if (sdkInt < TIRAMISU) {
            return if (isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)) MediaAccess.Full else MediaAccess.None
        }
        val images = isGranted(Manifest.permission.READ_MEDIA_IMAGES)
        val videos = isGranted(Manifest.permission.READ_MEDIA_VIDEO)
        val selected = sdkInt >= UPSIDE_DOWN_CAKE &&
            isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        return when {
            images && videos -> MediaAccess.Full
            images || videos || selected -> MediaAccess.Partial
            else -> MediaAccess.None
        }
    }
}
