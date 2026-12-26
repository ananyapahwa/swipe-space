package com.ananya.swipespace.data.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaQueryTest {

    @Test fun all_includesPhotosAndVideos_andSkipsEmptyFiles() {
        val s = MediaQuery.selection(MediaFilter.All)
        assertEquals("media_type IN (1, 3) AND _size > 0", s.sql)
        assertEquals(0, s.args.size)
    }

    @Test fun photosAndVideos_filterByType() {
        assertTrue(MediaQuery.selection(MediaFilter.Photos).sql.startsWith("media_type = 1"))
        assertTrue(MediaQuery.selection(MediaFilter.Videos).sql.startsWith("media_type = 3"))
    }

    @Test fun screenshots_areImagesInAScreenshotsFolder() {
        val s = MediaQuery.selection(MediaFilter.Screenshots)
        assertEquals("media_type = 1 AND relative_path LIKE ? AND _size > 0", s.sql)
        assertArrayEquals(arrayOf("%Screenshots%"), s.args)
    }

    @Test fun nextPage_startsStrictlyAfterTheLastItem() {
        val s = MediaQuery.selection(MediaFilter.Videos, after = PageKey(sizeBytes = 5_000, id = 42))
        assertTrue(s.sql.endsWith("AND (_size < ? OR (_size = ? AND _id < ?))"))
        assertArrayEquals(arrayOf("5000", "5000", "42"), s.args)
    }

    @Test fun screenshotArgsComeBeforePagingArgs() {
        // The ? placeholders are filled in order, so the argument order must match the SQL.
        val s = MediaQuery.selection(MediaFilter.Screenshots, after = PageKey(10, 7))
        assertArrayEquals(arrayOf("%Screenshots%", "10", "10", "7"), s.args)
    }

    @Test fun sortOrder_isLargestFirst_withStableTieBreak() {
        assertEquals("_size DESC, _id DESC", MediaQuery.SORT_ORDER)
    }
}
