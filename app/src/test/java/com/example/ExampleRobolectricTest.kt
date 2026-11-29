package com.example

import android.content.Context
import android.graphics.Bitmap
import android.view.OrientationEventListener
import android.view.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.camera.CameraRotationUtils
import com.example.camera.FilmFilterProcessor
import com.example.camera.QrCodeParser
import com.example.model.CameraUiState
import com.example.model.CaptureLogEntry
import com.example.model.ControlHandedness
import com.example.model.FilmFilter
import com.example.model.ManualControlType
import com.example.model.QrPayloadType
import com.example.model.QrScanResult
import com.example.model.ShootMode
import com.example.ui.components.FilmFilterOverlay
import com.example.ui.components.LeftHandControlDeck
import com.example.ui.components.LiveHistogramCard
import com.example.ui.components.QrDetectionPill
import com.example.ui.components.TelemetryHud
import com.example.ui.components.rememberLnsHaptics
import com.example.ui.theme.LnsTheme
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun appName_isLns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("LNS", appName)
    }

    @Test
    fun captureLogEntry_roundTripsThroughJson() {
        val original = CaptureLogEntry(
            id = "shot-1",
            timestampIso = "2026-11-16T10:25:00.000-0800",
            epochMs = 1794853500000L,
            mode = ShootMode.PRO_PHOTO,
            formatLabel = "RAW (DNG)",
            fileName = "LNS_20261116.dng",
            mediaUriString = "content://media/external/images/1",
            cameraId = "0",
            lensFacing = "REAR",
            iso = 400,
            isManualExposure = true,
            shutterNs = 4_000_000L,
            shutterLabel = "1/250",
            evCompensationStops = 0f,
            aperture = 1.8f,
            focalLengthMm = 24f,
            zoomRatio = 2.0f,
            focusDistanceDiopters = 1.0f,
            resolutionLabel = "4000x3000",
            fps = null,
            durationMs = null,
            fileSizeBytes = 18_500_000L,
            meanLumaPct = 48.5f,
            shadowClipPct = 1.2f,
            highlightClipPct = 0.4f,
            aeState = "MANUAL",
            afState = "LOCKED",
            filmFilter = FilmFilter.FILM_35MM,
            exifSummary = mapOf("Device" to "Pixel", "WhiteBalance" to "Auto")
        )

        val jsonStr = CaptureLogEntry.listToJsonString(listOf(original))
        val parsedArray = JSONArray(jsonStr)
        assertEquals(1, parsedArray.length())
        val restored = CaptureLogEntry.fromJsonObject(parsedArray.getJSONObject(0))
        assertEquals(original.id, restored.id)
        assertEquals(original.iso, restored.iso)
        assertEquals(original.formatLabel, restored.formatLabel)
        assertEquals(FilmFilter.FILM_35MM, restored.filmFilter)
        assertEquals("Pixel", restored.exifSummary["Device"])
    }

    @Test
    fun leftHandControlDeck_displaysControlsZoomSliderAndExpandsManualDial() {
        var selectedControl = ManualControlType.NONE
        var selectedMode = ShootMode.PRO_PHOTO

        composeTestRule.setContent {
            LnsTheme {
                val haptics = rememberLnsHaptics(enabled = true)
                LeftHandControlDeck(
                    state = CameraUiState(
                        hasCameraPermission = true,
                        shootMode = selectedMode,
                        activeControl = ManualControlType.ISO
                    ),
                    haptics = haptics,
                    onSelectMode = { selectedMode = it },
                    onTriggerShutter = {},
                    onFlipCamera = {},
                    onOpenSettings = {},
                    onSelectControl = { selectedControl = it },
                    onEvChange = {},
                    onIsoChange = {},
                    onShutterChange = {},
                    onResetAuto = {},
                    onZoomChange = {},
                    onToggleHistogram = {},
                    onTogglePeaking = {},
                    onCycleGrid = {},
                    onCycleFormat = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("left_hand_control_deck").assertIsDisplayed()
        composeTestRule.onNodeWithTag("zoom_slider_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_precision_dial").assertIsDisplayed()
        composeTestRule.onNodeWithTag("primary_shutter_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("control_pill_shutter").performClick()
        assertEquals(ManualControlType.SHUTTER, selectedControl)

        composeTestRule.onNodeWithTag("mode_pro_video").performClick()
        assertTrue(selectedMode == ShootMode.PRO_VIDEO)
    }

    @Test
    fun telemetryHudAndHistogram_renderWhenVisible() {
        composeTestRule.setContent {
            LnsTheme {
                TelemetryHud(
                    state = CameraUiState(
                        isRecording = true,
                        recordingDurationMs = 15_000L,
                        isManualExposure = true,
                        manualIso = 800
                    )
                )
                LiveHistogramCard(
                    histogram = CameraUiState().histogram,
                    visible = true
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("telemetry_hud").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recording_tally_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_histogram_card").assertIsDisplayed()
    }

    @Test
    fun rightHandedControlDeckAndFilmPicker_renderAndSelectStocks() {
        var selectedFilter = FilmFilter.NONE

        composeTestRule.setContent {
            LnsTheme {
                val haptics = rememberLnsHaptics(enabled = true)
                LeftHandControlDeck(
                    state = CameraUiState(
                        hasCameraPermission = true,
                        controlHandedness = ControlHandedness.RIGHT,
                        isFilmPickerOpen = true,
                        filmFilter = selectedFilter
                    ),
                    haptics = haptics,
                    onSelectMode = {},
                    onTriggerShutter = {},
                    onFlipCamera = {},
                    onOpenSettings = {},
                    onSelectControl = {},
                    onEvChange = {},
                    onIsoChange = {},
                    onShutterChange = {},
                    onResetAuto = {},
                    onZoomChange = {},
                    onToggleHistogram = {},
                    onTogglePeaking = {},
                    onCycleGrid = {},
                    onCycleFormat = {},
                    onToggleFilmPicker = {},
                    onSelectFilmFilter = { selectedFilter = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("left_hand_control_deck").assertIsDisplayed()
        composeTestRule.onNodeWithTag("zoom_slider_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("film_stock_picker_panel").assertIsDisplayed()

        composeTestRule.onNodeWithTag("film_option_polaroid_frame").performClick()
        assertEquals(FilmFilter.POLAROID_FRAME, selectedFilter)

        composeTestRule.onNodeWithTag("film_option_super_8mm").performClick()
        assertEquals(FilmFilter.SUPER_8MM, selectedFilter)
    }

    @Test
    fun filmFilterOverlayAndProcessor_renderAllStocks() {
        composeTestRule.setContent {
            LnsTheme {
                FilmFilterOverlay(filter = FilmFilter.FILM_35MM)
                FilmFilterOverlay(filter = FilmFilter.FILM_16MM)
                FilmFilterOverlay(filter = FilmFilter.SUPER_8MM)
                FilmFilterOverlay(filter = FilmFilter.POLAROID_FRAME)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("film_filter_overlay_film_35mm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("film_filter_overlay_film_16mm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("film_filter_overlay_super_8mm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("film_filter_overlay_polaroid_frame").assertIsDisplayed()

        val source = Bitmap.createBitmap(200, 150, Bitmap.Config.ARGB_8888)
        val out35 = FilmFilterProcessor.applyToBitmap(source, FilmFilter.FILM_35MM)
        assertEquals(200, out35.width)
        val out16 = FilmFilterProcessor.applyToBitmap(source, FilmFilter.FILM_16MM)
        assertEquals(200, out16.width)
        val outS8 = FilmFilterProcessor.applyToBitmap(source, FilmFilter.SUPER_8MM)
        assertEquals(200, outS8.width)
        val outPolaroid = FilmFilterProcessor.applyToBitmap(source, FilmFilter.POLAROID_FRAME)
        assertTrue(outPolaroid.width > source.width && outPolaroid.height > source.height)
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun drawVideoOverlay_rendersAllFilmFiltersAndClearsForNone() {
        val bitmap = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)

        // Active filters should paint non-transparent pixels (frames, vignettes, stamps)
        listOf(
            FilmFilter.FILM_35MM,
            FilmFilter.FILM_16MM,
            FilmFilter.SUPER_8MM,
            FilmFilter.POLAROID_FRAME
        ).forEachIndexed { idx, filter ->
            FilmFilterProcessor.drawVideoOverlay(
                canvas = canvas,
                width = 160,
                height = 120,
                filter = filter,
                frameTick = idx.toLong()
            )
            // Corner pixel (0,0) has cinema bar / gate mask / paper border
            val cornerAlpha = android.graphics.Color.alpha(bitmap.getPixel(0, 0))
            assertTrue("Expected opaque frame corner for $filter", cornerAlpha > 200)
        }

        // Switching back to NONE must clear the overlay canvas to transparent
        FilmFilterProcessor.drawVideoOverlay(
            canvas = canvas,
            width = 160,
            height = 120,
            filter = FilmFilter.NONE,
            frameTick = 10L
        )
        val clearedAlpha = android.graphics.Color.alpha(bitmap.getPixel(0, 0))
        assertEquals(0, clearedAlpha)
    }

    @Test
    fun qrCodeParser_classifiesPayloadsAndBlocksUnsafeSchemes() {
        val urlQr = QrCodeParser.parseRawPayload("https://www.example.com/studio/")
        assertEquals(QrPayloadType.URL, urlQr?.type)
        assertEquals("example.com/studio", urlQr?.displayText)
        assertEquals("https://www.example.com/studio/", urlQr?.actionUri)

        val wifiQr = QrCodeParser.parseRawPayload("WIFI:T:WPA;S:LNS_Studio_5G;P:Shutter24;;")
        assertEquals(QrPayloadType.WIFI, wifiQr?.type)
        assertEquals("LNS_Studio_5G", wifiQr?.wifiSsid)
        assertEquals("Shutter24", wifiQr?.wifiPassword)

        val textQr = QrCodeParser.parseRawPayload("Camera Rig B - 24fps")
        assertEquals(QrPayloadType.TEXT, textQr?.type)
        assertEquals(null, textQr?.actionUri)

        // Unsafe URI schemes must never become clickable actionUri
        assertEquals(null, QrCodeParser.sanitizeActionUri("javascript:alert(1)"))
        assertEquals(null, QrCodeParser.sanitizeActionUri("file:///etc/passwd"))
        assertEquals(null, QrCodeParser.sanitizeActionUri("intent://scan/#Intent;end"))
    }

    @Test
    fun qrDetectionPill_triggersOpenAndDismissCleanly() {
        var openedUri: String? = null
        var dismissed = false
        val sampleQr = QrScanResult(
            rawValue = "https://example.com/rig",
            displayText = "example.com/rig",
            type = QrPayloadType.URL,
            actionUri = "https://example.com/rig"
        )

        composeTestRule.setContent {
            LnsTheme {
                val haptics = rememberLnsHaptics(enabled = true)
                QrDetectionPill(
                    qrResult = sampleQr,
                    haptics = haptics,
                    onOpenUri = { openedUri = it },
                    onCopyText = {},
                    onExpandDetail = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("qr_detection_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("qr_action_button").performClick()
        assertEquals("https://example.com/rig", openedUri)

        composeTestRule.onNodeWithTag("qr_dismiss_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun cameraRotationUtils_mapsAllQuadrantsAndPreservesHysteresis() {
        // Upright portrait
        assertEquals(
            Surface.ROTATION_0,
            CameraRotationUtils.orientationDegreesToSurfaceRotation(0, Surface.ROTATION_0)
        )
        // Landscape (top of phone pointing left -> 270 deg -> Surface.ROTATION_90)
        assertEquals(
            Surface.ROTATION_90,
            CameraRotationUtils.orientationDegreesToSurfaceRotation(270, Surface.ROTATION_0)
        )
        // Reverse landscape (top of phone pointing right -> 90 deg -> Surface.ROTATION_270)
        assertEquals(
            Surface.ROTATION_270,
            CameraRotationUtils.orientationDegreesToSurfaceRotation(90, Surface.ROTATION_0)
        )
        // Reverse portrait (upside down -> 180 deg -> Surface.ROTATION_180)
        assertEquals(
            Surface.ROTATION_180,
            CameraRotationUtils.orientationDegreesToSurfaceRotation(180, Surface.ROTATION_0)
        )
        // Hysteresis keeps current rotation near the 45-degree diagonal boundary
        assertEquals(
            Surface.ROTATION_0,
            CameraRotationUtils.orientationDegreesToSurfaceRotation(50, Surface.ROTATION_0)
        )
        assertEquals(
            Surface.ROTATION_270,
            CameraRotationUtils.orientationDegreesToSurfaceRotation(60, Surface.ROTATION_0)
        )
        // Flat device (ORIENTATION_UNKNOWN) retains previous rotation
        assertEquals(
            Surface.ROTATION_90,
            CameraRotationUtils.orientationDegreesToSurfaceRotation(
                OrientationEventListener.ORIENTATION_UNKNOWN,
                Surface.ROTATION_90
            )
        )
    }
}
