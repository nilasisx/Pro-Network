package com.theastramind.pronetwork.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.theastramind.pronetwork.ui.theme.ProColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ProNetworkBackground(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val purpleAlpha by animateFloatAsState(
        targetValue = if (isActive) 0.25f else 0.14f,
        animationSpec = tween(550),
        label = "bg_purple_alpha"
    )
    val blueAlpha by animateFloatAsState(
        targetValue = if (isActive) 0.19f else 0.10f,
        animationSpec = tween(550),
        label = "bg_blue_alpha"
    )

    Box(
        modifier = modifier
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ProColors.DeepNavy,
                            Color(0xFF060A1E),
                            ProColors.NearBlack
                        )
                    )
                )

                // Soft Electric Purple glow behind power button (upper-middle)
                val purpleCenter = Offset(size.width * 0.5f, size.height * 0.28f)
                val purpleRadius = size.width * 0.82f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ProColors.ElectricPurple.copy(alpha = purpleAlpha),
                            ProColors.ElectricPurple.copy(alpha = purpleAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = purpleCenter,
                        radius = purpleRadius
                    ),
                    center = purpleCenter,
                    radius = purpleRadius
                )

                // Soft Neon Blue glow illuminating bottom-right edge
                val blueCenter = Offset(size.width * 0.92f, size.height * 0.88f)
                val blueRadius = size.width * 0.85f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ProColors.NeonBlue.copy(alpha = blueAlpha),
                            ProColors.DarkBlue.copy(alpha = blueAlpha * 0.5f),
                            Color.Transparent
                        ),
                        center = blueCenter,
                        radius = blueRadius
                    ),
                    center = blueCenter,
                    radius = blueRadius
                )
            },
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    isHighlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "glass_press_scale"
    )

    val fillColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            ProColors.ElectricPurple.copy(alpha = 0.14f)
        } else {
            ProColors.DarkBlue.copy(alpha = 0.68f)
        },
        animationSpec = tween(250),
        label = "glass_fill"
    )

    val borderBrush = if (isHighlighted) {
        Brush.linearGradient(
            colors = listOf(
                ProColors.ElectricPurple.copy(alpha = 0.65f),
                ProColors.NeonBlue.copy(alpha = 0.45f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.16f),
                ProColors.ElectricPurple.copy(alpha = 0.22f),
                ProColors.NeonBlue.copy(alpha = 0.14f)
            )
        )
    }

    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .scale(scale)
        .clip(shape)
        .background(fillColor)
        .border(width = 1.dp, brush = borderBrush, shape = shape)

    val finalModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        baseModifier
    }

    Box(modifier = finalModifier, content = content)
}

@Composable
fun ProNetworkEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.41f

        val gradient = Brush.linearGradient(
            colors = listOf(ProColors.ElectricPurple, ProColors.NeonBlue),
            start = Offset(0f, h),
            end = Offset(w, 0f)
        )

        val vertices = List(6) { i ->
            val angle = (-90.0 + i * 60.0) * PI / 180.0
            Offset(
                x = cx + (r * cos(angle)).toFloat(),
                y = cy + (r * sin(angle)).toFloat()
            )
        }

        val strokeW = (w * 0.065f).coerceAtLeast(1.8f)

        // Outer hexagon edges
        for (i in 0 until 6) {
            val a = vertices[i]
            val b = vertices[(i + 1) % 6]
            drawLine(
                brush = gradient,
                start = a,
                end = b,
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        // Inner mesh accents
        drawLine(
            brush = gradient,
            start = vertices[0],
            end = Offset(cx - r * 0.22f, cy - r * 0.18f),
            strokeWidth = strokeW * 0.72f,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = gradient,
            start = vertices[3],
            end = Offset(cx + r * 0.22f, cy + r * 0.18f),
            strokeWidth = strokeW * 0.72f,
            cap = StrokeCap.Round
        )

        // Stylized "P" core
        val pPath = Path().apply {
            moveTo(cx - r * 0.26f, cy + r * 0.42f)
            lineTo(cx - r * 0.26f, cy - r * 0.36f)
            lineTo(cx + r * 0.12f, cy - r * 0.36f)
            cubicTo(
                cx + r * 0.36f, cy - r * 0.36f,
                cx + r * 0.36f, cy + r * 0.04f,
                cx + r * 0.10f, cy + r * 0.04f
            )
            lineTo(cx - r * 0.26f, cy + r * 0.04f)
        }
        drawPath(
            path = pPath,
            brush = gradient,
            style = Stroke(width = strokeW * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Diagonal lightning accent
        val bolt = Path().apply {
            moveTo(vertices[4].x + r * 0.08f, vertices[4].y - r * 0.05f)
            lineTo(cx - r * 0.03f, cy - r * 0.06f)
            lineTo(cx + r * 0.07f, cy + r * 0.08f)
            lineTo(vertices[1].x - r * 0.08f, vertices[1].y + r * 0.05f)
        }
        drawPath(
            path = bolt,
            color = ProColors.TextPrimary,
            style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Hex vertex nodes
        val nodeR = strokeW * 0.9f
        vertices.forEach { pt ->
            drawCircle(color = ProColors.DeepNavy, radius = nodeR, center = pt)
            drawCircle(
                brush = gradient,
                radius = nodeR,
                center = pt,
                style = Stroke(width = strokeW * 0.7f)
            )
        }
    }
}

@Composable
fun PowerIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.095f
        val pad = stroke * 1.4f
        drawArc(
            color = color,
            startAngle = -52f,
            sweepAngle = 284f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2f, size.height - pad * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(size.width / 2f, pad * 0.45f),
            end = Offset(size.width / 2f, size.height * 0.48f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun SettingsGearIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.36f
        val innerR = size.minDimension * 0.16f
        val stroke = size.minDimension * 0.085f

        drawCircle(
            color = color,
            radius = outerR * 0.72f,
            center = Offset(cx, cy),
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = color,
            radius = innerR * 0.6f,
            center = Offset(cx, cy),
            style = Stroke(width = stroke * 0.8f)
        )
        for (i in 0 until 8) {
            val angle = i * 45.0 * PI / 180.0
            val sx = cx + (outerR * 0.74f * cos(angle)).toFloat()
            val sy = cy + (outerR * 0.74f * sin(angle)).toFloat()
            val ex = cx + (outerR * 1.05f * cos(angle)).toFloat()
            val ey = cy + (outerR * 1.05f * sin(angle)).toFloat()
            drawLine(
                color = color,
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun SignalStrengthBars(
    bars: Int,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = 4
        val gap = size.width * 0.11f
        val barWidth = (size.width - gap * (count - 1)) / count
        for (i in 0 until count) {
            val active = isConnected && (i < bars)
            val heightFraction = (i + 1) / count.toFloat()
            val barHeight = size.height * (0.28f + 0.72f * heightFraction)
            val left = i * (barWidth + gap)
            val top = size.height - barHeight
            drawRoundRect(
                color = if (active) ProColors.NeonGreen else ProColors.TextSecondary.copy(alpha = 0.32f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun StabilityNodeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.85f, h * 0.28f)
            lineTo(w * 0.85f, h * 0.56f)
            cubicTo(w * 0.85f, h * 0.78f, w * 0.5f, h * 0.92f, w * 0.5f, h * 0.92f)
            cubicTo(w * 0.5f, h * 0.92f, w * 0.15f, h * 0.78f, w * 0.15f, h * 0.56f)
            lineTo(w * 0.15f, h * 0.28f)
            close()
        }
        drawPath(path, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawLine(
            color = color,
            start = Offset(w * 0.36f, h * 0.52f),
            end = Offset(w * 0.46f, h * 0.62f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.46f, h * 0.62f),
            end = Offset(w * 0.66f, h * 0.40f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun SpeedometerIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        val pad = stroke
        drawArc(
            color = color,
            startAngle = 145f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(pad, pad + h * 0.06f),
            size = Size(w - pad * 2f, h - pad * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.60f),
            end = Offset(w * 0.73f, h * 0.35f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawCircle(color = color, radius = stroke * 0.85f, center = Offset(w * 0.5f, h * 0.60f))
    }
}

@Composable
fun LightningBoltIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.56f, h * 0.08f)
            lineTo(w * 0.22f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.92f)
            lineTo(w * 0.78f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        drawPath(path, color = color)
    }
}

@Composable
fun BackArrowIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        drawLine(
            color = color,
            start = Offset(w * 0.78f, h * 0.5f),
            end = Offset(w * 0.24f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.46f, h * 0.26f),
            end = Offset(w * 0.22f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.46f, h * 0.74f),
            end = Offset(w * 0.22f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun SearchGlyphIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        drawCircle(
            color = color,
            radius = w * 0.28f,
            center = Offset(w * 0.42f, h * 0.42f),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.62f, h * 0.62f),
            end = Offset(w * 0.84f, h * 0.84f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun CloseCrossIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f
        drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), stroke, StrokeCap.Round)
    }
}

@Composable
fun AppIconImage(
    packageName: String,
    loadIcon: suspend (String) -> ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val iconState by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = loadIcon(packageName)
    }

    val bitmap = iconState
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .background(ProColors.ElectricPurple.copy(alpha = 0.22f))
                .border(1.dp, ProColors.SoftViolet.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(ProColors.NeonBlue)
            )
        }
    }
}
