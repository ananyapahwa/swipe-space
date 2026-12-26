package com.ananya.swipespace.data.media

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

/**
 * The content:// address of this file, used to load thumbnails, play videos and ask the system
 * to trash or delete it. Image and video URIs are the forms the trash/delete requests accept.
 */
val MediaItem.contentUri: Uri
    get() = ContentUris.withAppendedId(
        when (type) {
            MediaType.Photo -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            MediaType.Video -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        },
        id,
    )
