package com.example.game.diepio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TitanOneFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Clean diep.io-inspired animated hero logo for "POLY CLASH":
 * bold "POLY CLASH" wordmark with the live bullet-shooting Triplet tank
 * positioned directly beside the "CLASH" badge.
 */
@Composable
fun WildClashAnimatedLogo(
    quality: GraphicsQuality,
    modifier: Modifier = Modifier
) {
    val isLow = quality == GraphicsQuality.LOW
    val entranceScale = remember { Animatable(0.76f) }
    val entranceAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        entranceAlpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        entranceScale.animateTo(
            1f,
            spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    val infinite = rememberInfiniteTransition(label = "poly_clash_shot_logo")

    // Continuous bullet firing loop clock (0f -> 1f per volley cycle)
    val fireCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fire_cycle"
    )

    // Subtle aiming sway firing outward to the right beside CLASH
    val aimSway by infinite.animateFloat(
        initialValue = -14f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aim_sway"
    )

    val badgeBounce by infinite.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "clash_badge_bounce"
    )

    val activePhase = if (isLow) 0.25f else fireCycle
    val activeAimDeg = if (isLow) -4f else aimSway

    Row(
        modifier = modifier
            .scale(entranceScale.value)
            .alpha(entranceAlpha.value)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Classic diep.io bright cyan "POLY" wordmark with crisp dark outline
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "POLY",
                fontFamily = TitanOneFont,
                fontSize = 42.sp,
                color = Color(0xFF263238),
                style = TextStyle(
                    fontFamily = TitanOneFont,
                    fontSize = 42.sp,
                    letterSpacing = 1.sp,
                    drawStyle = Stroke(width = 18f),
                    shadow = Shadow(
                        color = Color(0x99000000),
                        offset = Offset(0f, 5f),
                        blurRadius = 5f
                    )
                )
            )
            Text(
                text = "POLY",
                fontFamily = TitanOneFont,
                fontSize = 42.sp,
                color = Color(0xFF00B2E1),
                style = TextStyle(
                    fontFamily = TitanOneFont,
                    fontSize = 42.sp,
                    letterSpacing = 1.sp
                )
            )
        }

        // Clean cyan-rimmed "CLASH" plate matching the diep.io arena aesthetic
        Surface(
            color = Color(0xF0263238),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(3.dp, Color(0xFF00B2E1)),
            shadowElevation = 7.dp,
            modifier = Modifier.offset(y = if (isLow) 0.dp else badgeBounce.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CLASH",
                    fontFamily = TitanOneFont,
                    fontSize = 30.sp,
                    color = Color(0xFF102027),
                    style = TextStyle(
                        fontFamily = TitanOneFont,
                        fontSize = 30.sp,
                        letterSpacing = 1.2.sp,
                        drawStyle = Stroke(width = 8f)
                    )
                )
                Text(
                    text = "CLASH",
                    fontFamily = TitanOneFont,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    style = TextStyle(
                        fontFamily = TitanOneFont,
                        fontSize = 30.sp,
                        letterSpacing = 1.2.sp
                    )
                )
            }
        }

        // Live bullet-shooting Triplet tank animation positioned directly beside CLASH
        Canvas(
            modifier = Modifier.size(width = 118.dp, height = 66.dp)
        ) {
            val tankR = 20.dp.toPx()
            val tankCx = tankR + 4.dp.toPx()
            val tankCy = size.height * 0.5f

            // Triplet barrel specs: (perpendicular offset fraction, length fraction, stagger phase)
            val barrels = arrayOf(
                Triple(-0.34f, 1.56f, 0.33f), // left side barrel
                Triple(0.34f, 1.56f, 0.66f),  // right side barrel
                Triple(0.0f, 1.84f, 0.0f)     // center lead barrel
            )
            val aimRad = activeAimDeg * (PI / 180.0).toFloat()
            val cosA = cos(aimRad)
            val sinA = sin(aimRad)

            // Fired bullets flying cleanly rightward from the barrel tips
            val maxTravel = (size.width - tankCx - tankR * 1.4f).coerceAtLeast(36.dp.toPx())
            for (b in barrels.indices) {
                val (offFrac, lenFrac, phaseOffset) = barrels[b]
                val localT = (activePhase - phaseOffset + 1f) % 1f
                val muzzleDist = tankR * lenFrac
                val perpOff = tankR * offFrac

                val travelDist = muzzleDist + localT * maxTravel
                val bx = tankCx + cosA * travelDist - sinA * perpOff
                val by = tankCy + sinA * travelDist + cosA * perpOff
                val fadeAlpha = (1f - (localT - 0.62f).coerceAtLeast(0f) / 0.38f).coerceIn(0f, 1f)
                val bulletR = (tankR * 0.32f) * (1f - localT * 0.14f)

                val trailLen = (20.dp.toPx() * (0.4f + localT * 0.6f)).coerceAtMost(travelDist - muzzleDist + 6f)
                if (trailLen > 4f && fadeAlpha > 0.05f) {
                    val tx = bx - cosA * trailLen
                    val ty = by - sinA * trailLen
                    drawLine(
                        color = Color(0xFF00B2E1).copy(alpha = fadeAlpha * 0.42f),
                        start = Offset(tx, ty),
                        end = Offset(bx, by),
                        strokeWidth = bulletR * 1.15f,
                        cap = StrokeCap.Round
                    )
                }

                if (fadeAlpha > 0.05f) {
                    drawCircle(
                        color = Color(0xFF00B2E1).copy(alpha = fadeAlpha),
                        radius = bulletR,
                        center = Offset(bx, by)
                    )
                    drawCircle(
                        color = Color(0xFF0085A8).copy(alpha = fadeAlpha),
                        radius = bulletR,
                        center = Offset(bx, by),
                        style = Stroke(width = 2.6.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = fadeAlpha * 0.45f),
                        radius = bulletR * 0.30f,
                        center = Offset(bx - bulletR * 0.25f, by - bulletR * 0.25f)
                    )
                }
            }

            // Draw Triplet cannon barrels tucked BEHIND the circular tank body
            val barrelStroke = 2.8.dp.toPx()
            val barrelW = tankR * 0.58f
            rotate(degrees = activeAimDeg, pivot = Offset(tankCx, tankCy)) {
                for (b in barrels.indices) {
                    val (offFrac, lenFrac, phaseOffset) = barrels[b]
                    val localT = (activePhase - phaseOffset + 1f) % 1f
                    val kick = (exp(-localT * 11f) * tankR * 0.24f)
                    val bLen = (tankR * lenFrac - kick).coerceAtLeast(tankR * 0.8f)

                    drawRoundRect(
                        color = Color(0xFF999999),
                        topLeft = Offset(tankCx, tankCy + tankR * offFrac - barrelW * 0.5f),
                        size = Size(bLen, barrelW),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF555555),
                        topLeft = Offset(tankCx, tankCy + tankR * offFrac - barrelW * 0.5f),
                        size = Size(bLen, barrelW),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = barrelStroke)
                    )
                }
            }

            // Draw classic circular cyan diep.io tank body ON TOP of barrel bases
            drawCircle(
                color = Color(0xFF00B2E1),
                radius = tankR,
                center = Offset(tankCx, tankCy)
            )
            drawCircle(
                color = Color(0xFF0085A8),
                radius = tankR,
                center = Offset(tankCx, tankCy),
                style = Stroke(width = 3.2.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.26f),
                radius = tankR * 0.34f,
                center = Offset(tankCx - tankR * 0.28f, tankCy - tankR * 0.28f)
            )
        }
    }
}
