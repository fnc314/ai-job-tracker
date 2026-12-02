package dev.fnc314.aijobtracker.frontend.core.widgets

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import dev.fnc314.aijobtracker.frontend.core.designsystem.BrandPalette
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes

private object BrandLogoGeometry {
    const val VIEWBOX_SIZE: Float = 64f
    const val ORBIT_FULL_DEGREES: Float = 360f
    const val ORBIT_DURATION_MS: Int = 4000
    const val GLIDER_HOVER_TARGET_Y: Float = -0.04f
    const val GLIDER_HOVER_DURATION_MS: Int = 1800
    const val SPARK_MIN_SCALE: Float = 0.9f
    const val SPARK_MAX_SCALE: Float = 1.25f
    const val SPARK_DURATION_MS: Int = 1400

    const val ORBIT_CENTER_COORD: Float = 32f
    const val ORBIT_RADIUS: Float = 24f
    const val ORBIT_ALPHA: Float = 0.45f
    const val ORBIT_SWEEP_DEGREES: Float = 270f
    const val ORBIT_DIAMETER_FACTOR: Float = 2f
    const val ORBIT_STROKE_WIDTH: Float = 1.8f

    const val GLIDER_APEX_X: Float = 39f
    const val GLIDER_APEX_Y: Float = 21f
    const val GLIDER_KEEL_TIP_X: Float = 26f
    const val GLIDER_KEEL_TIP_Y: Float = 42f
    const val GLIDER_FOLD_X: Float = 30f
    const val GLIDER_FOLD_Y: Float = 39f
    const val GLIDER_LEFT_TIP_X: Float = 17f
    const val GLIDER_LEFT_TIP_Y: Float = 34f
    const val GLIDER_RIGHT_TIP_X: Float = 43f
    const val GLIDER_RIGHT_TIP_Y: Float = 35f

    const val SPARK_CENTER_X: Float = 46f
    const val SPARK_CENTER_Y: Float = 16f
    const val SPARK_BASE_RADIUS: Float = 4f
    const val SPARK_CURVE_CONTROL_RATIO: Float = 0.4f
}

/**
 * Brand logo rendering the supersonic Delta Glider, orbital radar arc, and AI North Star spark.
 *
 * Fully supports optional idle animations (orbit rotation, glider float, spark shimmer).
 *
 * @param modifier The layout modifier for sizing and positioning.
 * @param size Target dimension (square) for the logo.
 * @param animated Whether to animate the orbital arc, glider hover, and spark pulse.
 * @param backgroundColor Optional background fill color (null for transparent).
 */
@Composable
public fun BrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = MaterialTheme.componentSizes.companyLogoMedium,
    animated: Boolean = true,
    backgroundColor: Color? = null,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "BrandLogoTransition")

    val orbitAngle by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = BrandLogoGeometry.ORBIT_FULL_DEGREES,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BrandLogoGeometry.ORBIT_DURATION_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orbitAngle",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val gliderHoverOffsetY by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = BrandLogoGeometry.GLIDER_HOVER_TARGET_Y,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BrandLogoGeometry.GLIDER_HOVER_DURATION_MS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "gliderHover",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val sparkScale by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = BrandLogoGeometry.SPARK_MIN_SCALE,
            targetValue = BrandLogoGeometry.SPARK_MAX_SCALE,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BrandLogoGeometry.SPARK_DURATION_MS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "sparkScale",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val canvasSize = this.size.minDimension
            val scale = canvasSize / BrandLogoGeometry.VIEWBOX_SIZE

            // Optional background
            backgroundColor?.let { bg ->
                drawRect(color = bg, size = this.size)
            }

            // Draw orbital compass arc
            drawOrbitalArc(scale, orbitAngle)

            // Draw glider
            drawGlider(scale, gliderHoverOffsetY)

            // Draw 4-point AI spark
            drawAiSpark(scale, sparkScale)
        }
    }
}

private fun DrawScope.drawOrbitalArc(scale: Float, angle: Float) {
    val center = Offset(
        BrandLogoGeometry.ORBIT_CENTER_COORD * scale,
        BrandLogoGeometry.ORBIT_CENTER_COORD * scale,
    )
    val radius = BrandLogoGeometry.ORBIT_RADIUS * scale
    val arcColor = BrandPalette.GliderArcCyan.copy(alpha = BrandLogoGeometry.ORBIT_ALPHA)

    drawArc(
        color = arcColor,
        startAngle = angle,
        sweepAngle = BrandLogoGeometry.ORBIT_SWEEP_DEGREES,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(
            radius * BrandLogoGeometry.ORBIT_DIAMETER_FACTOR,
            radius * BrandLogoGeometry.ORBIT_DIAMETER_FACTOR,
        ),
        style = Stroke(
            width = BrandLogoGeometry.ORBIT_STROKE_WIDTH * scale,
            cap = StrokeCap.Round,
        ),
    )
}

private fun DrawScope.drawGlider(scale: Float, hoverRatio: Float) {
    val dy = hoverRatio * BrandLogoGeometry.VIEWBOX_SIZE * scale
    val apexX = BrandLogoGeometry.GLIDER_APEX_X * scale
    val apexY = BrandLogoGeometry.GLIDER_APEX_Y * scale + dy
    val foldX = BrandLogoGeometry.GLIDER_FOLD_X * scale
    val foldY = BrandLogoGeometry.GLIDER_FOLD_Y * scale + dy

    // Underside Keel (39, 21) -> (26, 42) -> (30, 39)
    val keelPath = Path().apply {
        moveTo(apexX, apexY)
        lineTo(BrandLogoGeometry.GLIDER_KEEL_TIP_X * scale, BrandLogoGeometry.GLIDER_KEEL_TIP_Y * scale + dy)
        lineTo(foldX, foldY)
        close()
    }
    drawPath(keelPath, BrandPalette.GliderKeelSlate)

    // Left Wing (White top illuminated) (39, 21) -> (17, 34) -> (30, 39)
    val leftWing = Path().apply {
        moveTo(apexX, apexY)
        lineTo(BrandLogoGeometry.GLIDER_LEFT_TIP_X * scale, BrandLogoGeometry.GLIDER_LEFT_TIP_Y * scale + dy)
        lineTo(foldX, foldY)
        close()
    }
    drawPath(leftWing, Color.White)

    // Right Wing (Slate shaded) (39, 21) -> (30, 39) -> (43, 35)
    val rightWing = Path().apply {
        moveTo(apexX, apexY)
        lineTo(foldX, foldY)
        lineTo(BrandLogoGeometry.GLIDER_RIGHT_TIP_X * scale, BrandLogoGeometry.GLIDER_RIGHT_TIP_Y * scale + dy)
        close()
    }
    drawPath(rightWing, BrandPalette.GliderWingSlate)
}

private fun DrawScope.drawAiSpark(scale: Float, sparkScale: Float) {
    val sparkCenter = Offset(
        BrandLogoGeometry.SPARK_CENTER_X * scale,
        BrandLogoGeometry.SPARK_CENTER_Y * scale,
    )
    val baseRadius = BrandLogoGeometry.SPARK_BASE_RADIUS * scale * sparkScale
    val controlOffset = baseRadius * BrandLogoGeometry.SPARK_CURVE_CONTROL_RATIO
    val sparkColor = BrandPalette.AmberDraft

    val sparkPath = Path().apply {
        moveTo(sparkCenter.x, sparkCenter.y - baseRadius)
        cubicTo(
            sparkCenter.x, sparkCenter.y - controlOffset,
            sparkCenter.x + controlOffset, sparkCenter.y,
            sparkCenter.x + baseRadius, sparkCenter.y,
        )
        cubicTo(
            sparkCenter.x + controlOffset, sparkCenter.y,
            sparkCenter.x, sparkCenter.y + controlOffset,
            sparkCenter.x, sparkCenter.y + baseRadius,
        )
        cubicTo(
            sparkCenter.x, sparkCenter.y + controlOffset,
            sparkCenter.x - controlOffset, sparkCenter.y,
            sparkCenter.x - baseRadius, sparkCenter.y,
        )
        cubicTo(
            sparkCenter.x - controlOffset, sparkCenter.y,
            sparkCenter.x, sparkCenter.y - controlOffset,
            sparkCenter.x, sparkCenter.y - baseRadius,
        )
        close()
    }
    drawPath(sparkPath, sparkColor)
}
