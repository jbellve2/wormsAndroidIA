package vicent.bellver.worms.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import vicent.bellver.worms.game.Difficulty
import vicent.bellver.worms.game.GameEngine
import vicent.bellver.worms.game.Phase
import vicent.bellver.worms.game.WORLD_HEIGHT
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun GameScreen(
    difficulty: Difficulty,
    matchKey: Int,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(GamePalette.Navy950)
    ) {
        val arenaHeight = (maxHeight - GameDimens.HudHeight - GameDimens.ControlsHeight).coerceAtLeast(120.dp)
        val worldWidth = (maxWidth.value / arenaHeight.value * WORLD_HEIGHT)
            .roundToInt()
            .coerceIn(600, 2400)

        val engine = remember(matchKey, worldWidth, difficulty) {
            GameEngine(worldWidth = worldWidth, difficulty = difficulty, seed = Random.nextLong())
        }
        var snapshot by remember(engine) { mutableStateOf(engine.snapshot) }
        var paused by remember(engine) { mutableStateOf(false) }
        val pausedState = rememberUpdatedState(paused)
        val haptics = LocalHapticFeedback.current

        // Back pauses or resumes the battle; on the result screen it returns to the menu.
        BackHandler {
            when {
                snapshot.phase == Phase.GAME_OVER -> onMenu()
                paused -> paused = false
                else -> paused = true
            }
        }

        // Drives the simulation once per display frame.
        LaunchedEffect(engine) {
            var last = withFrameNanos { it }
            while (isActive) {
                withFrameNanos { now ->
                    val dt = (now - last) / 1_000_000_000f
                    last = now
                    if (!pausedState.value) {
                        engine.update(dt)
                        snapshot = engine.snapshot
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            GameHud(
                snapshot = snapshot,
                onPause = { paused = true },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                ArenaCanvas(
                    snapshot = snapshot,
                    modifier = Modifier.fillMaxSize(),
                    interactive = true,
                    onAimDrag = { dx, dy, facing ->
                        engine.setAimFromDrag(dx, dy, facing)
                        snapshot = engine.snapshot
                    },
                )
                TurnBanner(
                    snapshot = snapshot,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                )
            }

            GameControls(
                snapshot = snapshot,
                onAngle = { angle ->
                    engine.setAim(angle = angle)
                    snapshot = engine.snapshot
                },
                onPower = { power ->
                    engine.setAim(power = power)
                    snapshot = engine.snapshot
                },
                onFlip = {
                    engine.flipFacing()
                    snapshot = engine.snapshot
                },
                onNudgeAngle = { delta ->
                    engine.nudgeAngle(delta)
                    snapshot = engine.snapshot
                },
                onNudgePower = { delta ->
                    engine.nudgePower(delta)
                    snapshot = engine.snapshot
                },
                onSelectWeapon = { weapon ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    engine.selectWeapon(weapon)
                    snapshot = engine.snapshot
                },
                onFire = {
                    if (snapshot.phase == Phase.PLAYER_AIM) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        engine.firePlayer()
                        snapshot = engine.snapshot
                    }
                },
            )
        }

        if (snapshot.phase == Phase.GAME_OVER) {
            GameOverOverlay(
                snapshot = snapshot,
                onRestart = onRestart,
                onMenu = onMenu,
            )
        } else if (paused) {
            PauseOverlay(
                onResume = { paused = false },
                onRestart = onRestart,
                onMenu = onMenu,
            )
        }
    }
}
