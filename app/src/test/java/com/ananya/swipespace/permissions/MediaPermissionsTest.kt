package com.ananya.swipespace.permissions

import android.Manifest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaPermissionsTest {

    private fun grantedOnly(vararg perms: String): (String) -> Boolean = { it in perms }

    @Test fun android11_usesReadExternalStorage() {
        assertArrayEquals(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), MediaPermissions.toRequest(30))
        assertEquals(MediaAccess.Full, MediaPermissions.resolve(30, grantedOnly(Manifest.permission.READ_EXTERNAL_STORAGE)))
        assertEquals(MediaAccess.None, MediaPermissions.resolve(32, grantedOnly()))
    }

    @Test fun android13_needsImagesAndVideoForFullAccess() {
        assertEquals(2, MediaPermissions.toRequest(33).size)
        assertEquals(
            MediaAccess.Full,
            MediaPermissions.resolve(33, grantedOnly(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)),
        )
        assertEquals(MediaAccess.Partial, MediaPermissions.resolve(33, grantedOnly(Manifest.permission.READ_MEDIA_IMAGES)))
        assertEquals(MediaAccess.None, MediaPermissions.resolve(33, grantedOnly()))
    }

    @Test fun android13_ignoresUserSelectedPermission() {
        // That permission doesn't exist before Android 14, so it must not count as access.
        assertEquals(
            MediaAccess.None,
            MediaPermissions.resolve(33, grantedOnly(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)),
        )
    }

    @Test fun android14_selectedPhotosOnly_isPartial() {
        assertEquals(3, MediaPermissions.toRequest(34).size)
        assertEquals(
            MediaAccess.Partial,
            MediaPermissions.resolve(34, grantedOnly(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)),
        )
    }

    @Test fun android14_allowAll_isFull() {
        val all = grantedOnly(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        assertEquals(MediaAccess.Full, MediaPermissions.resolve(37, all))
    }

    @Test fun androidOldVersion_readExternalStorageIgnoredOn13Plus() {
        assertEquals(MediaAccess.None, MediaPermissions.resolve(34, grantedOnly(Manifest.permission.READ_EXTERNAL_STORAGE)))
    }
}
