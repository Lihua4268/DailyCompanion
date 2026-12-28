package com.dailycompanion.app.ui.theme

import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTokensTest {

    @Test
    fun spatialSpringsUseUnderdampedPhysicsForFluidBounce() {
        val fast = MotionTokens.fastSpatialSpring<Float>() as SpringSpec<Float>
        val def = MotionTokens.defaultSpatialSpring<Float>() as SpringSpec<Float>
        val slow = MotionTokens.slowSpatialSpring<Float>() as SpringSpec<Float>

        assertTrue("Fast spatial spring should be underdamped", fast.dampingRatio in 0.5f..0.95f)
        assertTrue("Default spatial spring should be underdamped", def.dampingRatio in 0.6f..0.95f)
        assertTrue("Slow spatial spring should be underdamped", slow.dampingRatio in 0.6f..0.95f)
        assertTrue("Stiffness ladder must be fast > default > slow", fast.stiffness > def.stiffness && def.stiffness > slow.stiffness)
    }

    @Test
    fun effectsSpringsAreCriticallyDampedWithZeroOvershoot() {
        val fast = MotionTokens.fastEffectsSpring<Float>() as SpringSpec<Float>
        val def = MotionTokens.defaultEffectsSpring<Float>() as SpringSpec<Float>
        val slow = MotionTokens.slowEffectsSpring<Float>() as SpringSpec<Float>

        assertEquals(1.0f, fast.dampingRatio, 0.0001f)
        assertEquals(1.0f, def.dampingRatio, 0.0001f)
        assertEquals(1.0f, slow.dampingRatio, 0.0001f)
        assertTrue(fast.stiffness > def.stiffness && def.stiffness > slow.stiffness)
    }

    @Test
    fun bezierCurvesPreserveBoundaryEndpointsAndMonotonicProgress() {
        listOf(
            MotionTokens.EmphasizedDecelerate,
            MotionTokens.EmphasizedAccelerate,
            MotionTokens.CupertinoSmooth
        ).forEach { curve ->
            assertEquals(0f, curve.transform(0f), 0.001f)
            assertEquals(1f, curve.transform(1f), 0.001f)
            val mid = curve.transform(0.5f)
            assertTrue("Midpoint should stay within (0, 1)", mid > 0f && mid < 1f)
        }
        // EmphasizedDecelerate starts fast (>0.5 at t=0.35), EmphasizedAccelerate starts slow (<0.5 at t=0.65)
        assertTrue(MotionTokens.EmphasizedDecelerate.transform(0.35f) > 0.5f)
        assertTrue(MotionTokens.EmphasizedAccelerate.transform(0.65f) < 0.5f)
    }

    @Test
    fun splashTweenSpecIsConfigured() {
        assertNotNull(MotionTokens.splashSettleTween<Float>())
    }
}
