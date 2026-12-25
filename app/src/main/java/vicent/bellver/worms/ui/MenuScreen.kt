package vicent.bellver.worms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vicent.bellver.worms.game.Difficulty
import vicent.bellver.worms.game.GameEngine
import vicent.bellver.worms.game.WORLD_HEIGHT
import vicent.bellver.worms.game.Weapon
import kotlin.math.roundToInt

@Composable
fun MenuScreen(
    selectedDifficulty: Difficulty,
    onDifficultySelected: (Difficulty) -> Unit,
    onStart: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(GamePalette.Navy950)
    ) {
        // The preview fills the whole menu, so match the full-screen aspect ratio.
        val worldWidth = (maxWidth.value / maxHeight.value * WORLD_HEIGHT)
            .roundToInt()
            .coerceIn(600, 2400)
        val previewSnapshot = remember(worldWidth) {
            GameEngine(worldWidth = worldWidth, difficulty = Difficulty.NORMAL, seed = 20261225L).snapshot
        }

        // Live-looking battlefield behind the menu.
        ArenaCanvas(
            snapshot = previewSnapshot,
            modifier = Modifier.fillMaxSize(),
            interactive = false,
        )

        // Readability scrims.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color(0xF2071422),
                        0.38f to Color(0xD90A1828),
                        0.68f to Color(0x660A1828),
                        1f to Color(0xA60A1828),
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x40000000),
                        0.55f to Color.Transparent,
                        1f to Color(0x99000000),
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // ---------------------------------------------------------- left column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Box {
                        Text(
                            text = "WORMS",
                            color = Color(0xFF3F2403),
                            fontSize = 60.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.5.sp,
                            lineHeight = 62.sp,
                            modifier = Modifier.offset(x = 2.5.dp, y = 3.5.dp),
                        )
                        Text(
                            text = "WORMS",
                            style = androidx.compose.ui.text.TextStyle(
                                brush = Brush.verticalGradient(
                                    listOf(Color(0xFFFFF3B0), Color(0xFFFFD34E), Color(0xFFFF9F1C))
                                ),
                                fontSize = 60.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.5.sp,
                                lineHeight = 62.sp,
                                shadow = Shadow(
                                    color = Color(0x99000000),
                                    offset = Offset(0f, 4f),
                                    blurRadius = 8f,
                                ),
                            ),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(2.dp)
                                .background(GamePalette.Orange)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "DUEL DE TRINXERES",
                            color = GamePalette.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.2.sp,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Cucs, bazookes i molt mala bava. Un clàssic per torns contra la màquina.",
                        color = Color(0xFFD3E4F4),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 15.sp,
                    )
                }

                Column {
                    Text(
                        text = "COM ES JUGA",
                        color = GamePalette.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.8.sp,
                    )
                    Spacer(Modifier.height(5.dp))
                    HowToRow(1, "Ajusta l'angle i la força amb els controls o arrossegant pel camp.")
                    HowToRow(2, "Tria l'arma, vigila el vent i prem DISPARA!")
                    HowToRow(3, "Elimina els tres cucs de la màquina abans que t'eliminin a tu.")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoPill("3 vs 3")
                        InfoPill("TERRENY DESTRUCTIBLE")
                        InfoPill("VENT REAL")
                    }
                }
            }

            Spacer(Modifier.width(18.dp))

            // ---------------------------------------------------------- right card
            Column(
                modifier = Modifier
                    .width(348.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xF516314C), Color(0xF20A1A2B)))
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFFFFA62B), Color(0xFFF25A24)))
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        WeaponIcon(Weapon.BAZOOKA, Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NOVA PARTIDA",
                            color = GamePalette.Text,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                            lineHeight = 21.sp,
                        )
                        Text(
                            text = "Tria la dificultat i comença la batalla",
                            color = GamePalette.Muted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                Spacer(Modifier.height(13.dp))
                Text(
                    text = "DIFICULTAT",
                    color = GamePalette.Muted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (d in Difficulty.entries) {
                        DifficultyChip(
                            difficulty = d,
                            selected = d == selectedDifficulty,
                            onClick = { onDifficultySelected(d) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = selectedDifficulty.blurb,
                    color = Color(0xFFFFE7A3),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(13.dp))
                PrimaryActionButton(
                    text = "COMENÇA LA BATALLA",
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    onClick = onStart,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Consell: apunta amb el dit des del cuc o fine-tuna amb les barres.",
                    color = Color(0xFF8FA8C0),
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun HowToRow(number: Int, text: String) {
    Row(
        modifier = Modifier.padding(vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0xFF23425F))
                .border(1.dp, GamePalette.Gold.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                color = GamePalette.Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = Color(0xFFE2EEF9),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 13.5.sp,
        )
    }
}

@Composable
private fun InfoPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC10263C))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = Color(0xFFB8D0E5),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun DifficultyChip(
    difficulty: Difficulty,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(Color(0xFFFFC34A), Color(0xFFFF9A1F)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF18324C), Color(0xFF102538)))
                }
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Color(0xFFFFF0B8) else Color.White.copy(alpha = 0.09f),
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = difficulty.label,
            color = if (selected) Color(0xFF2A1B00) else Color(0xFFD4E3F2),
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
    }
}
