package com.example

import com.example.model.CameraFormatters
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun formatShutterSpeed_handlesFractionalAndLongExposures() {
        assertEquals("1/1000", CameraFormatters.formatShutterSpeed(1_000_000L))
        assertEquals("1/60", CameraFormatters.formatShutterSpeed(16_666_667L))
        assertEquals("1/2", CameraFormatters.formatShutterSpeed(500_000_000L))
        assertEquals("1\"", CameraFormatters.formatShutterSpeed(1_000_000_000L))
    }

    @Test
    fun formatEv_formatsSignedAndZeroStops() {
        assertEquals("0.0", CameraFormatters.formatEv(0f))
        assertEquals("+1.3", CameraFormatters.formatEv(1.33f))
        assertEquals("-0.7", CameraFormatters.formatEv(-0.67f))
    }

    @Test
    fun formatTimecode_formatsHoursMinutesSeconds() {
        assertEquals("00:00:00", CameraFormatters.formatTimecode(0L))
        assertEquals("00:01:25", CameraFormatters.formatTimecode(85_000L))
        assertEquals("01:02:03", CameraFormatters.formatTimecode(3_723_000L))
    }

    @Test
    fun formatFocusDistance_formatsMetersCentimetersAndInfinity() {
        assertEquals("INF", CameraFormatters.formatFocusDistance(0.01f))
        assertEquals("2.0m", CameraFormatters.formatFocusDistance(0.5f))
        assertEquals("25cm", CameraFormatters.formatFocusDistance(4.0f))
    }
}
