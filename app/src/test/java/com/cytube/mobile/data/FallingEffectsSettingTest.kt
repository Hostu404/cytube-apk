package com.cytube.mobile.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Falling effects as saved: on by default, following Channel
 *  backgrounds (which the snow followed before) until it's switched. */
class FallingEffectsSettingTest {

    @Test fun onByDefault() {
        assertTrue(fallingEffectsOf(falling = null, backgrounds = null))
        assertTrue(Settings().fallingEffects)
    }

    // Snow showed only with backgrounds on: whoever turned those off sees
    // no snow appear when this switch arrives.
    @Test fun followsBackgroundsUntilSwitched() {
        assertFalse(fallingEffectsOf(falling = null, backgrounds = false))
        assertTrue(fallingEffectsOf(falling = null, backgrounds = true))
    }

    @Test fun onceSwitchedItsOwn() {
        assertTrue(fallingEffectsOf(falling = true, backgrounds = false))
        assertFalse(fallingEffectsOf(falling = false, backgrounds = true))
    }
}
