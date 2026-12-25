package dev.pranav.appintro

import dev.pranav.appintro.motion.SpringPressTokens
import org.junit.Assert.*
import org.junit.Test

class SpringPressTokensTest {
    @Test fun pressScaleUsesSmallNonLayoutChangingTransforms() {
        assertTrue(SpringPressTokens.Card in 0.95f..1f)
        assertTrue(SpringPressTokens.Button in 0.90f..SpringPressTokens.Card)
        assertTrue(SpringPressTokens.Icon in 0.85f..SpringPressTokens.Button)
    }
    @Test fun springIsDampedAndResponsive() {
        assertTrue(SpringPressTokens.Damping in 0.7f..1f)
        assertTrue(SpringPressTokens.Stiffness in 300f..800f)
    }
}
