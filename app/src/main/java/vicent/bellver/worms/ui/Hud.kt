package vicent.bellver.worms.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vicent.bellver.worms.game.Banner
import vicent.bellver.worms.game.GameSnapshot
import vicent.bellver.worms.game.Phase
import vicent.bellver.worms.game.TEAM_AI
import vicent.bellver.worms.game.TEAM_PLAYER
import vicent.bellver.worms.game.WormSnapshot
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun GameHud(
    snapshot: GameSnapshot,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(GameDimens.HudHeight)
            .background(Brush.verticalGradient(listOf(Color(0xFF0D2034), Color(0xFF081421))))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TeamPanel(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            team = TEAM_PLAYER,
            teamName = "BLAUS",
            worms = snapshot.worms.filter { it.team == TEAM_PLAYER },
            activeWormId = snapshot.activeWormId,
            isCurrent = snapshot.currentTeam == TEAM_PLAYER && snapshot.phase != Phase.GAME_OVER,
        )

        WindPill(snapshot = snapshot, modifier = Modifier.width(142.dp).fillMaxHeight())

        TeamPanel(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            team = TEAM_AI,
            teamName = "MÀQUINA",
            worms = snapshot.worms.filter { it.team == TEAM_AI },
            activeWormId = snapshot.activeWormId,
            isCurrent = snapshot.currentTeam == TEAM_AI && snapshot.phase != Phase.GAME_OVER,
        )

        PauseButton(onClick = onPause)
    }
}

@Composable
private fun TeamPanel(
    team: Int,
    teamName: String,
    worms: List<WormSnapshot>,
    activeWormId: Int,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
) {
    val isPlayer = team == TEAM_PLAYER
    val teamColor = if (isPlayer) GamePalette.Player else GamePalette.Ai
    val teamLight = if (isPlayer) GamePalette.PlayerLight else GamePalette.AiLight
    val activeName = worms.firstOrNull { it.id == activeWormId }?.name ?: ""
    val aliveCount = worms.count { it.alive }
    val shape = RoundedCornerShape(13.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (isCurrent) {
                    Brush.horizontalGradient(
                        listOf(teamColor.copy(alpha = 0.34f), Color(0xE612263B), teamColor.copy(alpha = 0.16f))
                    )
                } else {
                    Brush.horizontalGradient(listOf(Color(0xE612263B), Color(0xE60C1B2B)))
                }
            )
            .border(
                width = if (isCurrent) 1.5.dp else 1.dp,
                color = if (isCurrent) teamColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.07f),
                shape = shape,
            )
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(teamColor)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = teamName,
                color = GamePalette.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                maxLines = 1,
            )
            Text(
                text = "  ·  $activeName",
                color = teamLight,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$aliveCount/${worms.size}",
                color = if (isCurrent) teamLight else GamePalette.Muted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (w in worms) {
                val frac = (w.health / w.maxHealth).coerceIn(0f, 1f)
                val isActiveWorm = w.alive && w.id == activeWormId
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF071421))
                        .border(
                            width = if (isActiveWorm) 1.dp else 0.dp,
                            color = if (isActiveWorm) GamePalette.Gold.copy(alpha = 0.9f) else Color.Transparent,
                            shape = RoundedCornerShape(4.dp),
                        ),
                ) {
                    if (frac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(frac.coerceAtLeast(0.04f))
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            teamColor.copy(alpha = if (w.alive) 0.95f else 0.4f),
                                            teamLight.copy(alpha = if (w.alive) 0.95f else 0.4f),
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WindPill(snapshot: GameSnapshot, modifier: Modifier = Modifier) {
    val wind = snapshot.wind
    val strength = abs(wind).coerceIn(0f, 1f)
    val dir = if (wind >= 0f) 1 else -1
    val activeArrows = ceil(strength * 3f).toInt().coerceIn(1, 3)
    val shape = RoundedCornerShape(13.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF17304A), Color(0xFF0D1F32))))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "VENT",
                color = GamePalette.Muted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                maxLines = 1,
            )
            Text(
                text = String.format(Locale.US, "%.1f", strength),
                color = Color(0xFF9FE4FF),
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 16.sp,
                maxLines = 1,
            )
        }
        Canvas(modifier = Modifier.width(54.dp).height(22.dp)) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            val arrowW = 12.dp.toPx()
            val gap = 4.dp.toPx()
            val stroke = 2.2.dp.toPx()
            val pulse = ((snapshot.time * 2.6f) % 1f) * 0.35f
            for (i in 0 until 3) {
                val active = i < activeArrows
                val col = if (active) Color(0xFF9FE4FF).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.15f)
                val shift = if (active) pulse * 2.2.dp.toPx() else 0f
                val baseX = if (dir > 0) {
                    w - arrowW - 2.dp.toPx() - i * (arrowW * 0.62f + gap) + shift
                } else {
                    2.dp.toPx() + i * (arrowW * 0.62f + gap) - shift
                }
                val tipX = if (dir > 0) baseX + arrowW else baseX
                val tailX = if (dir > 0) baseX else baseX + arrowW
                drawLine(col, Offset(tailX, cy), Offset(tipX, cy), stroke, StrokeCap.Round)
                val back = arrowW * 0.52f
                val wing = h * 0.3f
                drawLine(col, Offset(tipX, cy), Offset(if (dir > 0) tipX - back else tipX + back, cy - wing), stroke, StrokeCap.Round)
                drawLine(col, Offset(tipX, cy), Offset(if (dir > 0) tipX - back else tipX + back, cy + wing), stroke, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun PauseButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .background(Color(0xFF17304A))
            .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Pausa" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val barW = size.width * 0.28f
            drawRoundRect(
                color = GamePalette.Text,
                topLeft = Offset(size.width * 0.14f, size.height * 0.12f),
                size = androidx.compose.ui.geometry.Size(barW, size.height * 0.76f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
            drawRoundRect(
                color = GamePalette.Text,
                topLeft = Offset(size.width * 0.58f, size.height * 0.12f),
                size = androidx.compose.ui.geometry.Size(barW, size.height * 0.76f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        }
    }
}

@Composable
fun TurnBanner(snapshot: GameSnapshot, modifier: Modifier = Modifier) {
    val banner: Banner = snapshot.banner ?: return
    val fadeIn = (banner.age / 0.18f).coerceIn(0f, 1f)
    val fadeOut = ((banner.duration - banner.age) / 0.35f).coerceIn(0f, 1f)
    val alpha = min(fadeIn, fadeOut)
    if (alpha <= 0.01f) return
    val isPlayer = banner.team == TEAM_PLAYER
    val color = if (isPlayer) GamePalette.Player else GamePalette.Ai
    val light = if (isPlayer) GamePalette.PlayerLight else GamePalette.AiLight
    val shape = RoundedCornerShape(14.dp)

    val dots = ".".repeat(1 + ((snapshot.time * 2.8f).toInt() % 3))
    val subtitle = when {
        banner.team == TEAM_AI && snapshot.phase == Phase.AI_THINKING -> "Calculant el millor tir$dots"
        banner.team == TEAM_AI && snapshot.phase == Phase.AI_AIMING -> "Enquadrant el tir$dots"
        else -> banner.subtitle
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                this.alpha = alpha
                translationY = (1f - fadeIn) * -16.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .shadow(8.dp, shape, ambientColor = color, spotColor = color)
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF0D2034), color.copy(alpha = 0.92f), Color(0xFF0D2034))
                    )
                )
                .border(1.5.dp, light.copy(alpha = 0.75f), shape)
                .padding(horizontal = 26.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = banner.title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.3.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
) {
    OverlayScrim {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF16304A), Color(0xFF0B1B2C))))
                .border(1.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "PAUSA",
                color = GamePalette.Gold,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                lineHeight = 32.sp,
            )
            Text(
                text = "La batalla està en pausa",
                color = GamePalette.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(14.dp))
            PrimaryActionButton(text = "CONTINUA", modifier = Modifier.fillMaxWidth(), onClick = onResume)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryActionButton(text = "REINICIA", modifier = Modifier.weight(1f), onClick = onRestart)
                SecondaryActionButton(text = "MENÚ", modifier = Modifier.weight(1f), onClick = onMenu)
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    snapshot: GameSnapshot,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
) {
    val winner = snapshot.winnerTeam
    val title: String
    val subtitle: String
    val accent: Color
    val accentLight: Color
    when (winner) {
        TEAM_PLAYER -> {
            title = "VICTÒRIA!"
            subtitle = "Els Blaus han netejat la trinxera. La màquina s'ha rendit!"
            accent = GamePalette.Player
            accentLight = GamePalette.PlayerLight
        }
        TEAM_AI -> {
            title = "DERROTA"
            subtitle = "La màquina ha guanyat aquesta batalla. Torna-ho a provar!"
            accent = GamePalette.Ai
            accentLight = GamePalette.AiLight
        }
        else -> {
            title = "EMPAT"
            subtitle = "Tots els cucs han caigut alhora. Ningú no guanya!"
            accent = GamePalette.Gold
            accentLight = Color(0xFFFFE9A6)
        }
    }
    val accuracy = if (snapshot.playerShots == 0) 0 else (snapshot.playerHits * 100f / snapshot.playerShots).roundToInt()

    OverlayScrim {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF17324D), Color(0xFF0A1929))))
                .border(1.5.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                color = accentLight,
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.5.sp,
                lineHeight = 38.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                color = GamePalette.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatTile("TIRS", snapshot.playerShots.toString(), Modifier.weight(1f))
                StatTile("ENCERTS", snapshot.playerHits.toString(), Modifier.weight(1f))
                StatTile("PRECISIÓ", "$accuracy%", Modifier.weight(1f))
                StatTile("TORNS", snapshot.turnNumber.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryActionButton(text = "TORNA A JUGAR", modifier = Modifier.weight(1.6f), onClick = onRestart)
                SecondaryActionButton(text = "MENÚ", modifier = Modifier.weight(1f), onClick = onMenu)
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B1D2F))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            color = GamePalette.Text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 20.sp,
            maxLines = 1,
        )
        Text(
            text = label,
            color = GamePalette.Muted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun OverlayScrim(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC040B14))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun PrimaryActionButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .shadow(6.dp, shape, ambientColor = Color(0xFFFF8A1F), spotColor = Color(0xFFFF8A1F))
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFFFA62B), Color(0xFFF25A24))))
            .border(1.5.dp, Color(0xFFFFE08A).copy(alpha = 0.8f), shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(Color(0xFF1A3652))
            .border(1.2.dp, Color.White.copy(alpha = 0.12f), shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = GamePalette.Text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
