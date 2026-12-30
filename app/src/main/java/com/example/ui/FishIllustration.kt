package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.game.FishSpecies

@Composable
fun FishIllustration(
    species: FishSpecies,
    modifier: Modifier = Modifier,
    silhouetteOnly: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.48f
        val cy = h * 0.52f
        val rx = w * 0.30f * species.scale.coerceIn(0.8f, 1.15f)
        val ry = h * 0.24f * species.scale.coerceIn(0.85f, 1.15f)

        val bodyColor = if (silhouetteOnly) Color(0xFFCBD5E1) else species.bodyColor
        val bellyColor = if (silhouetteOnly) Color(0xFFE2E8F0) else species.bellyColor
        val finColor = if (silhouetteOnly) Color(0xFF94A3B8) else species.finColor

        // Tail fin
        val tail = Path().apply {
            moveTo(cx + rx * 0.85f, cy)
            lineTo(cx + rx * 1.48f, cy - ry * 0.9f)
            lineTo(cx + rx * 1.24f, cy)
            lineTo(cx + rx * 1.48f, cy + ry * 0.9f)
            close()
        }
        drawPath(tail, finColor)

        // Dorsal fin
        val dorsal = Path().apply {
            moveTo(cx - rx * 0.2f, cy - ry * 0.85f)
            lineTo(cx + rx * 0.35f, cy - ry * 1.38f)
            lineTo(cx + rx * 0.6f, cy - ry * 0.65f)
            close()
        }
        drawPath(dorsal, finColor)

        // Main fish body
        drawOval(
            color = bodyColor,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
        )

        // Soft belly highlight
        drawOval(
            color = bellyColor.copy(alpha = 0.72f),
            topLeft = Offset(cx - rx * 0.78f, cy + ry * 0.05f),
            size = Size(rx * 1.56f, ry * 0.85f),
        )

        if (!silhouetteOnly) {
            // Pattern stripes / bars / spots
            when (species.pattern) {
                "stripe" -> {
                    drawLine(
                        color = species.accentColor.copy(alpha = 0.75f),
                        start = Offset(cx - rx * 0.45f, cy - ry * 0.28f),
                        end = Offset(cx + rx * 0.62f, cy - ry * 0.14f),
                        strokeWidth = h * 0.055f,
                        cap = StrokeCap.Round,
                    )
                }
                "bars" -> {
                    for (i in -1..2) {
                        val bx = cx + i * rx * 0.28f
                        drawLine(
                            color = species.accentColor.copy(alpha = 0.55f),
                            start = Offset(bx, cy - ry * 0.7f),
                            end = Offset(bx + rx * 0.08f, cy + ry * 0.15f),
                            strokeWidth = w * 0.035f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                "spot" -> {
                    drawCircle(species.accentColor, h * 0.055f, Offset(cx - rx * 0.12f, cy - ry * 0.25f))
                    drawCircle(species.accentColor, h * 0.045f, Offset(cx + rx * 0.25f, cy - ry * 0.1f))
                    drawCircle(species.accentColor, h * 0.04f, Offset(cx + rx * 0.08f, cy + ry * 0.2f))
                }
            }

            // Smile & Eye
            drawCircle(Color.White, h * 0.085f, Offset(cx - rx * 0.54f, cy - ry * 0.18f))
            drawCircle(Color(0xFF1E293B), h * 0.052f, Offset(cx - rx * 0.56f, cy - ry * 0.18f))
            drawCircle(Color.White, h * 0.02f, Offset(cx - rx * 0.59f, cy - ry * 0.23f))
            drawArc(
                color = Color(0xFF1E293B).copy(alpha = 0.4f),
                startAngle = 290f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - rx * 0.36f, cy - ry * 0.42f),
                size = Size(rx * 0.25f, ry * 0.85f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round),
            )
        }
    }
}
