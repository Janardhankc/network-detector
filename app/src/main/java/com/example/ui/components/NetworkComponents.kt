package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DeviceType
import com.example.data.PortRisk
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletService

@Composable
fun RadarHeroGraphic(
    isScanning: Boolean,
    nodeCount: Int,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 1800 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )
    val pulseRadius by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(92.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f - 4f

            // Concentric rings
            listOf(0.32f, 0.62f, 0.94f).forEach { factor ->
                drawCircle(
                    color = CyanPrimary.copy(alpha = 0.16f),
                    radius = maxR * factor,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Crosshair
            drawLine(
                color = CyanPrimary.copy(alpha = 0.10f),
                start = Offset(center.x, center.y - maxR),
                end = Offset(center.x, center.y + maxR),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = CyanPrimary.copy(alpha = 0.10f),
                start = Offset(center.x - maxR, center.y),
                end = Offset(center.x + maxR, center.y),
                strokeWidth = 1.dp.toPx()
            )

            // Expanding pulse ring when actively scanning
            if (isScanning) {
                drawCircle(
                    color = CyanPrimary.copy(alpha = (1f - pulseRadius) * 0.45f),
                    radius = maxR * pulseRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Rotating radar sweep sector
            rotate(degrees = sweepAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.75f to Color.Transparent,
                        1.0f to CyanPrimary.copy(alpha = if (isScanning) 0.55f else 0.25f)
                    ),
                    startAngle = -60f,
                    sweepAngle = 60f,
                    useCenter = true,
                    topLeft = Offset(center.x - maxR, center.y - maxR),
                    size = Size(maxR * 2f, maxR * 2f)
                )
            }

            // Discovered node dots
            val dotPositions = listOf(
                Offset(center.x + maxR * 0.46f, center.y - maxR * 0.28f),
                Offset(center.x - maxR * 0.34f, center.y - maxR * 0.45f),
                Offset(center.x + maxR * 0.18f, center.y + maxR * 0.54f),
                Offset(center.x - maxR * 0.58f, center.y + maxR * 0.20f)
            )
            val dotsToDraw = nodeCount.coerceIn(0, dotPositions.size)
            for (i in 0 until dotsToDraw) {
                val p = dotPositions[i]
                drawCircle(color = ElectricBlue.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = p)
                drawCircle(color = ElectricBlue, radius = 3.dp.toPx(), center = p)
            }

            // Center beacon
            drawCircle(color = CyanPrimary.copy(alpha = 0.28f), radius = 9.dp.toPx(), center = center)
            drawCircle(color = CyanPrimary, radius = 4.dp.toPx(), center = center)
        }
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurfaceElevated.copy(alpha = 0.92f))
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
    }
}

@Composable
fun SignalBars(
    qualityPercent: Int,
    modifier: Modifier = Modifier
) {
    val activeBars = when {
        qualityPercent >= 78 -> 4
        qualityPercent >= 54 -> 3
        qualityPercent >= 30 -> 2
        qualityPercent > 0 -> 1
        else -> 0
    }
    val activeColor = when {
        activeBars >= 3 -> EmeraldOnline
        activeBars == 2 -> AmberWarn
        else -> CoralAlert
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(6.dp, 10.dp, 14.dp, 18.dp).forEachIndexed { idx, barHeight ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (idx < activeBars) activeColor else SlateBorder)
            )
        }
    }
}

@Composable
fun SecurityBadge(
    security: String,
    isOpen: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (isOpen) AmberContainer else CyanContainer
    val fg = if (isOpen) AmberWarn else CyanPrimary
    val icon = if (isOpen) Icons.Rounded.LockOpen else Icons.Rounded.Lock

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = security,
            tint = fg,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = security,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
fun RiskBadge(
    risk: PortRisk,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (risk) {
        PortRisk.LOW -> EmeraldContainer to EmeraldOnline
        PortRisk.MEDIUM -> BlueContainer to ElectricBlue
        PortRisk.HIGH -> AmberContainer to AmberWarn
        PortRisk.CRITICAL -> CoralContainer to CoralAlert
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = "Risk ${risk.label}",
            tint = fg,
            modifier = Modifier.size(11.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = risk.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
fun MonoPill(
    text: String,
    bgColor: Color = SlateSurfaceElevated,
    textColor: Color = TextSecondary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, SlateBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor
        )
    }
}

fun deviceTypeIcon(type: DeviceType): ImageVector = when (type) {
    DeviceType.ROUTER -> Icons.Rounded.Router
    DeviceType.THIS_DEVICE -> Icons.Rounded.PhoneAndroid
    DeviceType.COMPUTER -> Icons.Rounded.Computer
    DeviceType.PHONE -> Icons.Rounded.PhoneAndroid
    DeviceType.PRINTER -> Icons.Rounded.Print
    DeviceType.MEDIA -> Icons.Rounded.Cast
    DeviceType.SERVER -> Icons.Rounded.Dns
    DeviceType.IOT -> Icons.Rounded.Memory
    DeviceType.UNKNOWN -> Icons.Rounded.Devices
}

fun deviceTypeColor(type: DeviceType): Color = when (type) {
    DeviceType.ROUTER -> CyanPrimary
    DeviceType.THIS_DEVICE -> EmeraldOnline
    DeviceType.COMPUTER -> ElectricBlue
    DeviceType.PHONE -> VioletService
    DeviceType.PRINTER -> AmberWarn
    DeviceType.MEDIA -> VioletService
    DeviceType.SERVER -> CoralAlert
    DeviceType.IOT -> AmberWarn
    DeviceType.UNKNOWN -> TextSecondary
}
