package com.dailycompanion.app.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * 全局非线性物理动效规范（融合 Apple Fluid Interface 阻尼弹簧与 Material 3 Expressive Motion Tokens）
 *
 * 设计原则：
 * 1. Spatial（位移/缩放/尺寸变化）采用欠阻尼弹簧，具备自然可打断的速度继承与轻盈微回弹；
 * 2. Effects（透明度/颜色渐变）严格采用临界阻尼（dampingRatio = 1.0f），绝不过冲闪烁；
 * 3. 克制不花哨：微交互回弹快速干脆，页面转场轻柔连贯。
 */
object MotionTokens {

    // --- 1. 空间物理弹簧 (Spatial Springs) ---
    fun <T> fastSpatialSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.68f, stiffness = 760f)

    fun <T> defaultSpatialSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.80f, stiffness = 380f)

    fun <T> slowSpatialSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.84f, stiffness = 210f)

    // --- 2. 视觉特效临界阻尼弹簧 (Effects Springs - No Overshoot) ---
    fun <T> fastEffectsSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 3800f)

    fun <T> defaultEffectsSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1600f)

    fun <T> slowEffectsSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f)

    // --- 3. M3 / iOS 三阶贝塞尔曲线与进出场编排 ---
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)
    val EmphasizedAccelerate = CubicBezierEasing(0.30f, 0.00f, 0.80f, 0.15f)
    val CupertinoSmooth = CubicBezierEasing(0.25f, 0.10f, 0.25f, 1.00f)

    fun tabTransition(forward: Boolean): ContentTransform {
        val direction = if (forward) 1 else -1
        return (
            slideInHorizontally(
                animationSpec = defaultSpatialSpring(),
                initialOffsetX = { fullWidth -> (fullWidth * 0.09f * direction).toInt() }
            ) + fadeIn(animationSpec = defaultEffectsSpring()) +
                scaleIn(
                    initialScale = 0.985f,
                    animationSpec = defaultSpatialSpring()
                )
            ).togetherWith(
            slideOutHorizontally(
                animationSpec = fastEffectsSpring(),
                targetOffsetX = { fullWidth -> (-fullWidth * 0.05f * direction).toInt() }
            ) + fadeOut(animationSpec = fastEffectsSpring())
        )
    }

    fun <T> splashSettleTween(durationMillis: Int = 900): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)
}
