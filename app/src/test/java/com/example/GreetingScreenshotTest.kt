package com.example

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.model.ConnectionState
import com.example.model.StatusState
import com.example.ui.components.StatusHeader
import com.example.ui.theme.V2RayPassportTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GreetingScreenshotTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun greeting_screenshot() {
        composeTestRule.setContent {
            V2RayPassportTheme {
                StatusHeader(
                    connectionState = ConnectionState(
                        status = StatusState.CONNECTED,
                        activeServerRemarks = "Tokyo High-Speed 01",
                        socksPort = 10808,
                        httpPort = 10809,
                        uploadSpeedBytesPerSec = 1048576,
                        downloadSpeedBytesPerSec = 5242880,
                        uptimeSeconds = 3600
                    ),
                    onToggleConnect = {}
                )
            }
        }

        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
    }
}
