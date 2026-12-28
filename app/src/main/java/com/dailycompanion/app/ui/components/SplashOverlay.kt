package com.dailycompanion.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailycompanion.app.R
import com.dailycompanion.app.ui.theme.MotionTokens
import kotlinx.coroutines.delay

/**
 * 东南大学大礼堂主题开屏过渡层（单界面严格 1 张主图 + 非线性弹簧视差与毛玻璃铭牌入场）
 * 支持轻触任意位置立即跳过，不拖沓、不花哨。
 */
@Composable
fun SplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            entered = true
            delay(1450L)
            onFinished()
        }
    }

    val bgScale by animateFloatAsState(
        targetValue = if (entered) 1.0f else 1.06f,
        animationSpec = MotionTokens.slowSpatialSpring(),
        label = "splashBgScale"
    )

    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = MotionTokens.slowEffectsSpring(),
        label = "splashCardAlpha"
    )

    val cardTranslateY by animateFloatAsState(
        targetValue = if (entered) 0f else 36f,
        animationSpec = MotionTokens.defaultSpatialSpring(),
        label = "splashCardOffset"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(180)),
        exit = fadeOut(
            animationSpec = tween(durationMillis = 360, easing = MotionTokens.EmphasizedAccelerate)
        ) + scaleOut(
            targetScale = 1.03f,
            animationSpec = tween(durationMillis = 360, easing = MotionTokens.EmphasizedAccelerate)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                )
        ) {
            // 唯一主视觉：东南大学四牌楼大礼堂艺术融合开屏插画
            Image(
                painter = painterResource(id = R.drawable.img_splash_seu),
                contentDescription = "东南大学大礼堂开屏插画",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = bgScale
                        scaleY = bgScale
                    }
            )

            // 柔和顶部与底部渐变遮罩，衬托白色与毛玻璃排版
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.16f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.42f)
                            )
                        )
                    )
            )

            // 右上角极简「跳过」胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.24f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = "跳过",
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // 底部 Cupertino 半透明磨砂铭牌
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 32.dp)
                    .graphicsLayer {
                        alpha = cardAlpha
                        translationY = cardTranslateY
                    }
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xCC1C1C1E),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "时光日伴",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "止于至善 · 伴你每一程校园晨昏",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.86f)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "DailyCompanion v2.1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.60f)
                        )
                    }
                }
            }
        }
    }
}
