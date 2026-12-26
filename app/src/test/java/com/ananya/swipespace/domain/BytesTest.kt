package com.ananya.swipespace.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class BytesTest {
    private fun f(b: Long) = formatBytes(b, Locale.US)

    @Test fun bytes() = assertEquals("999 B", f(999))
    @Test fun kilobytes() = assertEquals("1.0 KB", f(1_000))
    @Test fun megabytesWithDecimal() = assertEquals("4.2 MB", f(4_200_000))
    @Test fun largeValuesDropDecimal() = assertEquals("512 MB", f(512_000_000))
    @Test fun gigabytes() = assertEquals("12.3 GB", f(12_300_000_000))
    @Test fun zero() = assertEquals("0 B", f(0))

    @Test fun durations() {
        assertEquals("0:05", formatDuration(5_000))
        assertEquals("1:05", formatDuration(65_000))
        assertEquals("1:02:03", formatDuration(3_723_000))
    }
}
