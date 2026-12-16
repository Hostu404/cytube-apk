package com.cytube.mobile.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** YouTube in the app's own player: on until turned off in Settings. */
class YouTubeSettingTest {

    @Test fun onUntilTurnedOff() {
        assertTrue(Settings().youTubeNative)
    }
}
