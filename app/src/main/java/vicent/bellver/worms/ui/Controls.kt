package vicent.bellver.worms.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vicent.bellver.worms.game.GameSnapshot
import vicent.bellver.worms.game.Phase
import vicent.bellver.worms.game.TEAM_PLAYER
import vicent.bellver.worms.game.Weapon
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun GameControls(
    snapshot: GameSnapshot,
    onAngle: (Float) -> Unit,
    onPower: (Float) -> Unit,
    onFlip: () -> Unit,
    onNudgeAngle: (Float) -> Unit,
    onNudgePower: (Float) -> Unit,
    onSelectWeapon: (Weapon) -> Unit,
    onFire: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerTurn = snapshot.phase == Phase.PLAYER_AIM && snapshot.currentTeam == TEAM_PLAYER
    val accent = if (snapshot.currentTeam == TEAM_PLAYER) GamePalette.Gold else GamePalette.Ai

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(GameDimens.ControlsHeight)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF10263C), Color(0xFF0A1828), Color(0xFF07111D))
                )
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BarControl(
                modifier = Modifier.weight(1.85f).fillMaxHeight(),
                title = "ANGLE",
                valueText = "${snapshot.aim.angle.roundToInt()}°",
                fraction = (snapshot.aim.angle / 90f).coerceIn(0f, 1f),
                startColor = Color(0xFFFFE066),
                endColor = Color(0xFFFFA51F),
                active = playerTurn,
                accent = accent,
                onFraction = { onAngle(it * 90f) },
                onMinus = { onNudgeAngle(-1f) },
                onPlus = { onNudgeAngle(1f) },
                trailing = {
                    FlipButton(
                        facing = snapshot.aim.facing,
                        enabled = playerTurn,
                        accent = accent,
                        onClick = onFlip,
                    )
                },
            )

            BarControl(
                modifier = Modifier.weight(2.05f).fillMaxHeight(),
                title = "FORÇA",
                valueText = "${snapshot.aim.power.roundToInt()}%",
                fraction = ((snapshot.aim.power - 20f) / 80f).coerceIn(0f, 1f),
                startColor = Color(0xFF7EE36B),
                endColor = Color(0xFFFF5A3C),
                active = playerTurn,
                accent = accent,
                onFraction = { onPower(20f + it * 80f) },
                onMinus = { onNudgePower(-1f) },
                onPlus = { onNudgePower(1f) },
            )

            Row(
                modifier = Modifier.weight(3.6f).fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    val currentAmmo = if (snapshot.currentTeam == TEAM_PLAYER) snapshot.playerAmmo else snapshot.aiAmmo
                    for (weapon in Weapon.entries) {
                        WeaponButton(
                            weapon = weapon,
                            ammo = currentAmmo[weapon.ordinal],
                            selected = snapshot.aim.weapon == weapon,
                            enabled = playerTurn,
                            accent = accent,
                            onClick = { onSelectWeapon(weapon) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }

                FireButton(
                    snapshot = snapshot,
                    playerTurn = playerTurn,
                    onFire = onFire,
                )
            }
        }
    }
}

@Composable
private fun BarControl(
    title: String,
    valueText: String,
    fraction: Float,
    startColor: Color,
    endColor: Color,
    active: Boolean,
    accent: Color,
    onFraction: (Float) -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1A3552), Color(0xFF0F2235)))
            )
            .border(
                width = 1.dp,
                color = if (active) accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.07f),
                shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = GamePalette.Muted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                    maxLines = 1,
                )
                Text(
                    text = valueText,
                    color = if (active) Color(0xFFFFF3C4) else Color(0xFFC8D6E4),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 22.sp,
                    maxLines = 1,
                )
            }
            if (trailing != null) {
                trailing()
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            StepButton(symbol = "−", enabled = active, accent = accent, onClick = onMinus, description = "Redueix $title")
            DragBar(
                fraction = fraction,
                enabled = active,
                active = active,
                startColor = startColor,
                endColor = endColor,
                accent = accent,
                onFraction = onFraction,
                modifier = Modifier.weight(1f).height(28.dp),
            )
            StepButton(symbol = "+", enabled = active, accent = accent, onClick = onPlus, description = "Augmenta $title")
        }
    }
}

@Composable
private fun StepButton(
    symbol: String,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    description: String,
) {
    Box(
        modifier = Modifier
            .size(27.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (enabled) Color(0xFF24425F) else Color(0xFF172C41))
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.14f else 0.05f), RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            color = if (enabled) GamePalette.Text else Color(0xFF6F879D),
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DragBar(
    fraction: Float,
    enabled: Boolean,
    active: Boolean,
    startColor: Color,
    endColor: Color,
    accent: Color,
    onFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val latestOnFraction by rememberUpdatedState(onFraction)
    val latestEnabled by rememberUpdatedState(enabled)

    Canvas(
        modifier = modifier
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                val inset = 9.dp.toPx()
                val denom = (widthPx - inset * 2f).coerceAtLeast(1f)
                fun at(x: Float): Float = ((x - inset) / denom).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    latestOnFraction(at(down.position.x))
                    down.consume()
                    drag(down.id) { change ->
                        latestOnFraction(at(change.position.x))
                        change.consume()
                    }
                }
            }
    ) {
        val inset = 9.dp.toPx()
        val trackLeft = inset
        val trackWidth = (size.width - inset * 2f).coerceAtLeast(1f)
        val trackHeight = 10.dp.toPx()
        val trackTop = (size.height - trackHeight) / 2f
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        drawRoundRect(
            color = Color(0xFF071523),
            topLeft = Offset(trackLeft, trackTop),
            size = Size(trackWidth, trackHeight),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.08f),
            topLeft = Offset(trackLeft, trackTop),
            size = Size(trackWidth, trackHeight),
            cornerRadius = radius,
            style = Stroke(1.dp.toPx()),
        )

        val clamped = fraction.coerceIn(0f, 1f)
        val fillWidth = trackWidth * clamped
        if (fillWidth > 0.5f) {
            clipRect(left = trackLeft, top = 0f, right = trackLeft + fillWidth, bottom = size.height) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = if (active) {
                            listOf(startColor, endColor)
                        } else {
                            listOf(Color(0xFF56728E), Color(0xFF7793AE))
                        },
                        startX = trackLeft,
                        endX = trackLeft + trackWidth,
                    ),
                    topLeft = Offset(trackLeft, trackTop),
                    size = Size(trackWidth, trackHeight),
                    cornerRadius = radius,
                )
                // Subtle glossy strip on top of the filled part.
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(trackLeft + 4.dp.toPx(), trackTop + 1.5.dp.toPx()),
                    size = Size((trackWidth - 8.dp.toPx()).coerceAtLeast(0f), trackHeight * 0.28f),
                    cornerRadius = CornerRadius(trackHeight * 0.14f, trackHeight * 0.14f),
                )
            }
            for (i in 1..3) {
                val x = trackLeft + trackWidth * (i / 4f)
                drawLine(
                    color = Color(0xFF071523).copy(alpha = 0.35f),
                    start = Offset(x, trackTop + 2.dp.toPx()),
                    end = Offset(x, trackTop + trackHeight - 2.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }

        val thumbCenter = Offset(trackLeft + trackWidth * clamped, size.height / 2f)
        val thumbR = 7.5.dp.toPx()
        drawCircle(
            color = (if (active) accent else Color(0xFF8AA3BC)).copy(alpha = 0.32f),
            radius = thumbR + 4.dp.toPx(),
            center = thumbCenter,
        )
        drawCircle(color = Color(0xFF07131F), radius = thumbR + 2.dp.toPx(), center = thumbCenter)
        drawCircle(color = if (active) Color.White else Color(0xFFDCE7F1), radius = thumbR, center = thumbCenter)
        if (active) {
            drawCircle(color = accent, radius = thumbR * 0.38f, center = thumbCenter)
        }
    }
}

@Composable
private fun FlipButton(
    facing: Int,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .background(if (enabled) Color(0xFF24425F) else Color(0xFF172C41))
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.16f else 0.05f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Gira la direcció del llançament" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val w = size.width
            val h = size.height
            val dim = Color(0xFF6F879D)
            val topColor = if (enabled && facing >= 0) accent else dim
            val bottomColor = if (enabled && facing < 0) accent else dim
            val stroke = 2.2.dp.toPx()
            // Right-pointing arrow.
            drawLine(topColor, Offset(w * 0.16f, h * 0.3f), Offset(w * 0.82f, h * 0.3f), stroke, StrokeCap.Round)
            drawLine(topColor, Offset(w * 0.82f, h * 0.3f), Offset(w * 0.62f, h * 0.12f), stroke, StrokeCap.Round)
            drawLine(topColor, Offset(w * 0.82f, h * 0.3f), Offset(w * 0.62f, h * 0.48f), stroke, StrokeCap.Round)
            // Left-pointing arrow.
            drawLine(bottomColor, Offset(w * 0.84f, h * 0.72f), Offset(w * 0.18f, h * 0.72f), stroke, StrokeCap.Round)
            drawLine(bottomColor, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.38f, h * 0.54f), stroke, StrokeCap.Round)
            drawLine(bottomColor, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.38f, h * 0.9f), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun WeaponButton(
    weapon: Weapon,
    ammo: Int,
    selected: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val available = ammo != 0
    val shape = RoundedCornerShape(14.dp)
    val borderColor = when {
        selected -> accent
        else -> Color.White.copy(alpha = 0.08f)
    }
    val bg = if (selected) {
        Brush.verticalGradient(listOf(Color(0xFF2C4C6C), Color(0xFF193351)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF162D45), Color(0xFF0E2033)))
    }
    Box(
        modifier = modifier
            .graphicsLayer(alpha = if (available) 1f else 0.42f)
            .clip(shape)
            .background(bg)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(enabled = enabled && available, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "${weapon.displayName}, ${if (ammo < 0) "munició infinita" else "$ammo municions"}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
        ) {
            WeaponIcon(weapon = weapon, modifier = Modifier.size(27.dp))
            Spacer(Modifier.height(1.dp))
            Text(
                text = weapon.shortName,
                color = if (selected) Color.White else GamePalette.Muted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
        // Ammo badge.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (selected) accent else Color(0xCC0A1828))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        ) {
            Text(
                text = if (ammo < 0) "∞" else ammo.toString(),
                color = if (selected) Color(0xFF132336) else if (ammo == 0) GamePalette.Red else GamePalette.Text,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 10.sp,
            )
        }
    }
}

@Composable
internal fun WeaponIcon(weapon: Weapon, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = min(w, h)
        when (weapon) {
            Weapon.BAZOOKA -> rotate(degrees = -32f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                val cy = h * 0.5f
                // Flame
                val flame = Path().apply {
                    moveTo(w * 0.2f, cy - s * 0.12f)
                    lineTo(w * 0.02f, cy)
                    lineTo(w * 0.2f, cy + s * 0.12f)
                    close()
                }
                drawPath(flame, color = Color(0xFFFFA51F))
                // Fins
                val fin = Path().apply {
                    moveTo(w * 0.28f, cy - s * 0.1f)
                    lineTo(w * 0.17f, cy - s * 0.27f)
                    lineTo(w * 0.31f, cy - s * 0.1f)
                    close()
                }
                drawPath(fin, color = Color(0xFF3C4C5C))
                val fin2 = Path().apply {
                    moveTo(w * 0.28f, cy + s * 0.1f)
                    lineTo(w * 0.17f, cy + s * 0.27f)
                    lineTo(w * 0.31f, cy + s * 0.1f)
                    close()
                }
                drawPath(fin2, color = Color(0xFF3C4C5C))
                // Body
                drawRoundRect(
                    color = Color(0xFF7DA046),
                    topLeft = Offset(w * 0.24f, cy - s * 0.13f),
                    size = Size(w * 0.5f, s * 0.26f),
                    cornerRadius = CornerRadius(s * 0.09f, s * 0.09f),
                )
                drawRoundRect(
                    color = Color(0xFF102030),
                    topLeft = Offset(w * 0.24f, cy - s * 0.13f),
                    size = Size(w * 0.5f, s * 0.26f),
                    cornerRadius = CornerRadius(s * 0.09f, s * 0.09f),
                    style = Stroke(s * 0.045f),
                )
                // Nose
                val nose = Path().apply {
                    moveTo(w * 0.73f, cy - s * 0.14f)
                    lineTo(w * 0.94f, cy)
                    lineTo(w * 0.73f, cy + s * 0.14f)
                    close()
                }
                drawPath(nose, color = Color(0xFFE6402F))
                drawPath(nose, color = Color(0xFF102030), style = Stroke(s * 0.045f, join = StrokeJoin.Round))
            }
            Weapon.GRENADE -> {
                val cx = w * 0.5f
                val cy = h * 0.58f
                val r = s * 0.27f
                drawCircle(Color(0xFF4D7A3C), radius = r, center = Offset(cx, cy))
                drawCircle(Color(0xFF102030), radius = r, center = Offset(cx, cy), style = Stroke(s * 0.055f))
                drawLine(Color(0xFF102030), Offset(cx - r * 0.7f, cy), Offset(cx + r * 0.7f, cy), s * 0.04f)
                drawLine(Color(0xFF102030), Offset(cx, cy - r * 0.7f), Offset(cx, cy + r * 0.7f), s * 0.04f)
                drawCircle(Color.White.copy(alpha = 0.35f), radius = r * 0.24f, center = Offset(cx - r * 0.36f, cy - r * 0.4f))
                drawRoundRect(
                    color = Color(0xFFB4BEC8),
                    topLeft = Offset(cx - r * 0.38f, cy - r - s * 0.17f),
                    size = Size(r * 0.76f, s * 0.2f),
                    cornerRadius = CornerRadius(s * 0.05f, s * 0.05f),
                )
                drawRoundRect(
                    color = Color(0xFF102030),
                    topLeft = Offset(cx - r * 0.38f, cy - r - s * 0.17f),
                    size = Size(r * 0.76f, s * 0.2f),
                    cornerRadius = CornerRadius(s * 0.05f, s * 0.05f),
                    style = Stroke(s * 0.045f),
                )
                drawCircle(Color(0x55FFD34E), radius = s * 0.12f, center = Offset(cx, cy - r - s * 0.22f))
                drawCircle(Color(0xFFFFD34E), radius = s * 0.065f, center = Offset(cx, cy - r - s * 0.22f))
            }
            Weapon.MISSILE -> rotate(degrees = -32f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                val cy = h * 0.5f
                val flame = Path().apply {
                    moveTo(w * 0.18f, cy - s * 0.15f)
                    lineTo(-w * 0.03f, cy)
                    lineTo(w * 0.18f, cy + s * 0.15f)
                    close()
                }
                drawPath(flame, color = Color(0xFFFFC83D))
                val flame2 = Path().apply {
                    moveTo(w * 0.2f, cy - s * 0.08f)
                    lineTo(w * 0.06f, cy)
                    lineTo(w * 0.2f, cy + s * 0.08f)
                    close()
                }
                drawPath(flame2, color = Color(0xFFFFF0A8))
                val fin = Path().apply {
                    moveTo(w * 0.26f, cy - s * 0.12f)
                    lineTo(w * 0.12f, cy - s * 0.34f)
                    lineTo(w * 0.32f, cy - s * 0.12f)
                    close()
                }
                drawPath(fin, color = Color(0xFF394A5C))
                val fin2 = Path().apply {
                    moveTo(w * 0.26f, cy + s * 0.12f)
                    lineTo(w * 0.12f, cy + s * 0.34f)
                    lineTo(w * 0.32f, cy + s * 0.12f)
                    close()
                }
                drawPath(fin2, color = Color(0xFF394A5C))
                drawRoundRect(
                    color = Color(0xFFE25A2B),
                    topLeft = Offset(w * 0.2f, cy - s * 0.17f),
                    size = Size(w * 0.52f, s * 0.34f),
                    cornerRadius = CornerRadius(s * 0.11f, s * 0.11f),
                )
                drawRoundRect(
                    color = Color(0xFF102030),
                    topLeft = Offset(w * 0.2f, cy - s * 0.17f),
                    size = Size(w * 0.52f, s * 0.34f),
                    cornerRadius = CornerRadius(s * 0.11f, s * 0.11f),
                    style = Stroke(s * 0.05f),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.4f),
                    start = Offset(w * 0.3f, cy - s * 0.07f),
                    end = Offset(w * 0.62f, cy - s * 0.07f),
                    strokeWidth = s * 0.05f,
                    cap = StrokeCap.Round,
                )
                val nose = Path().apply {
                    moveTo(w * 0.71f, cy - s * 0.18f)
                    lineTo(w * 0.98f, cy)
                    lineTo(w * 0.71f, cy + s * 0.18f)
                    close()
                }
                drawPath(nose, color = Color(0xFFFFD34E))
                drawPath(nose, color = Color(0xFF102030), style = Stroke(s * 0.05f, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
private fun FireButton(
    snapshot: GameSnapshot,
    playerTurn: Boolean,
    onFire: () -> Unit,
) {
    val (label, sublabel) = when {
        playerTurn -> "DISPARA!" to "Torn teu"
        snapshot.phase == Phase.AI_THINKING -> "PENSANT..." to "La màquina"
        snapshot.phase == Phase.AI_AIMING -> "APUNTANT" to "La màquina"
        snapshot.phase == Phase.FLYING -> "EN VOL!" to "Projectil"
        snapshot.phase == Phase.SETTLING -> "BOOM!" to "Explosió"
        snapshot.phase == Phase.GAME_OVER -> "FI" to "Partida"
        else -> "ESPERA" to "La màquina"
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "fireScale")
    val shape = RoundedCornerShape(18.dp)

    BoxWithConstraints(modifier = Modifier.fillMaxHeight()) {
        val fireWidth: Dp = if (maxWidth < 360.dp) 112.dp else 138.dp
        Box(
            modifier = Modifier
                .width(fireWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (playerTurn) 10.dp else 0.dp,
                    shape = shape,
                    ambientColor = Color(0xFFFF7A1A),
                    spotColor = Color(0xFFFF7A1A),
                )
                .clip(shape)
                .background(
                    if (playerTurn) {
                        Brush.linearGradient(listOf(Color(0xFFFFA62B), Color(0xFFF25A24), Color(0xFFDA2F2F)))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF243C55), Color(0xFF172B40)))
                    }
                )
                .border(
                    width = if (playerTurn) 2.dp else 1.dp,
                    color = if (playerTurn) Color(0xFFFFE08A).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.08f),
                    shape = shape,
                )
                .clickable(
                    enabled = playerTurn,
                    role = Role.Button,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onFire,
                )
                .semantics { contentDescription = "Dispara el projectil" },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                Canvas(modifier = Modifier.size(24.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val col = if (playerTurn) Color.White else Color(0xFF91A9BF)
                    val r = size.minDimension * 0.34f
                    drawCircle(col.copy(alpha = 0.9f), radius = r, center = c, style = Stroke(2.2.dp.toPx()))
                    drawCircle(col, radius = size.minDimension * 0.09f, center = c)
                    val inner = size.minDimension * 0.17f
                    val outer = size.minDimension * 0.47f
                    for (dx in floatArrayOf(-1f, 1f)) {
                        drawLine(col, Offset(c.x + dx * inner, c.y), Offset(c.x + dx * outer, c.y), 2.dp.toPx(), StrokeCap.Round)
                    }
                    for (dy in floatArrayOf(-1f, 1f)) {
                        drawLine(col, Offset(c.x, c.y + dy * inner), Offset(c.x, c.y + dy * outer), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    color = if (playerTurn) Color.White else Color(0xFFB6C8D9),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = sublabel,
                    color = if (playerTurn) Color(0xFFFFF3D6).copy(alpha = 0.9f) else Color(0xFF7F99B1),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
