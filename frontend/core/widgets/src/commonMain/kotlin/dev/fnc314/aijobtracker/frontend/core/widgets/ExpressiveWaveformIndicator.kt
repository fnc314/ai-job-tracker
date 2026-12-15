package dev.fnc314.aijobtracker.frontend.core.widgets

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.widget_loading_default
import org.jetbrains.compose.resources.stringResource
import kotlin.math.sin

private object ExpressiveWaveformGeometry {
  const val CYCLE_RADIANS: Float = 6.2831855f
  const val PHASE_DURATION_MS: Int = 4200
  const val BREATH_DURATION_MS: Int = 1800
  const val SAMPLE_COUNT: Int = 48
  const val MIN_AMPLITUDE_FRACTION: Float = 0.14f
  const val AMPLITUDE_RANGE_FRACTION: Float = 0.16f
  const val TRACK_STROKE_FRACTION: Float = 0.08f
  const val WAVE_STROKE_FRACTION: Float = 0.14f
}

/**
 * Displays an indeterminate Material 3 Expressive waveform while work is in progress.
 *
 * The animated Canvas combines several harmonics to create smooth, organic wave motion. Its track
 * and active wave use the theme's secondary container and primary colors. The indicator exposes
 * indeterminate progress semantics and a single accessible description.
 *
 * @param modifier Layout modifier applied to the indicator and optional message.
 * @param message Optional status text shown below the waveform and used as its accessible description.
 *   A localized loading label is used when this is null or blank.
 * @return Unit after emitting the waveform indicator UI.
 */
@Composable
public fun ExpressiveWaveformIndicator(modifier: Modifier = Modifier, message: String? = null) {
  val transition = rememberInfiniteTransition(label = "ExpressiveWaveformTransition")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = ExpressiveWaveformGeometry.CYCLE_RADIANS,
    animationSpec = infiniteRepeatable(
      animation = tween(
        durationMillis = ExpressiveWaveformGeometry.PHASE_DURATION_MS,
        easing = LinearEasing,
      ),
      repeatMode = RepeatMode.Restart,
    ),
    label = "wavePhase",
  )
  val breath by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(
        durationMillis = ExpressiveWaveformGeometry.BREATH_DURATION_MS,
        easing = FastOutSlowInEasing,
      ),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "waveBreath",
  )

  val visibleMessage = message?.takeIf { it.isNotBlank() }
  val accessibleDescription = visibleMessage ?: stringResource(Res.string.widget_loading_default)
  val trackColor = MaterialTheme.colorScheme.secondaryContainer
  val waveColor = MaterialTheme.colorScheme.primary

  Column(
    modifier = modifier.clearAndSetSemantics {
      contentDescription = accessibleDescription
      progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(MaterialTheme.componentSizes.iconButtonSize),
    ) {
      if (size.width <= 0f || size.height <= 0f) return@Canvas

      val centerY = size.height / 2f
      val amplitude = size.height * (
        ExpressiveWaveformGeometry.MIN_AMPLITUDE_FRACTION +
          breath * ExpressiveWaveformGeometry.AMPLITUDE_RANGE_FRACTION
        )
      val points = FloatArray(ExpressiveWaveformGeometry.SAMPLE_COUNT + 1) { index ->
        val progress = index.toFloat() / ExpressiveWaveformGeometry.SAMPLE_COUNT
        val primaryHarmonic = sin(
          (progress * ExpressiveWaveformGeometry.CYCLE_RADIANS * 1.35f + phase).toDouble(),
        ).toFloat()
        val secondaryHarmonic = sin(
          (progress * ExpressiveWaveformGeometry.CYCLE_RADIANS * 2.6f - phase * 2f + 1.7f).toDouble(),
        ).toFloat()
        val tertiaryHarmonic = sin(
          (progress * ExpressiveWaveformGeometry.CYCLE_RADIANS * 4.1f + phase * 3f + 3.9f).toDouble(),
        ).toFloat()
        centerY + amplitude * (
          primaryHarmonic * 0.56f + secondaryHarmonic * 0.29f + tertiaryHarmonic * 0.15f
          )
      }
      val sampleStep = size.width / ExpressiveWaveformGeometry.SAMPLE_COUNT
      val path = Path().apply {
        moveTo(0f, points.first())
        for (index in 0 until ExpressiveWaveformGeometry.SAMPLE_COUNT) {
          val startX = index.toFloat() * sampleStep
          val endX = (index + 1).toFloat() * sampleStep
          val startY = points[index]
          val endY = points[index + 1]
          val previousY = points[(index - 1).coerceAtLeast(0)]
          val followingY = points[(index + 2).coerceAtMost(ExpressiveWaveformGeometry.SAMPLE_COUNT)]
          cubicTo(
            x1 = startX + sampleStep / 3f,
            y1 = startY + (endY - previousY) / 6f,
            x2 = endX - sampleStep / 3f,
            y2 = endY - (followingY - startY) / 6f,
            x3 = endX,
            y3 = endY,
          )
        }
      }

      drawLine(
        color = trackColor,
        start = Offset(0f, centerY),
        end = Offset(size.width, centerY),
        strokeWidth = size.height * ExpressiveWaveformGeometry.TRACK_STROKE_FRACTION,
        cap = StrokeCap.Round,
      )
      drawPath(
        path = path,
        color = waveColor,
        style = Stroke(
          width = size.height * ExpressiveWaveformGeometry.WAVE_STROKE_FRACTION,
          cap = StrokeCap.Round,
        ),
      )
    }

    if (visibleMessage != null) {
      Text(
        text = visibleMessage,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
