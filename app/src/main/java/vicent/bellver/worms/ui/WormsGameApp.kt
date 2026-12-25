package vicent.bellver.worms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import vicent.bellver.worms.game.Difficulty

private enum class AppScreen { MENU, GAME }

@Composable
fun WormsGameApp() {
    var screen by remember { mutableStateOf(AppScreen.MENU) }
    var difficulty by remember { mutableStateOf(Difficulty.NORMAL) }
    var matchKey by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GamePalette.Navy950)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        when (screen) {
            AppScreen.MENU -> MenuScreen(
                selectedDifficulty = difficulty,
                onDifficultySelected = { difficulty = it },
                onStart = {
                    matchKey++
                    screen = AppScreen.GAME
                },
            )
            AppScreen.GAME -> GameScreen(
                difficulty = difficulty,
                matchKey = matchKey,
                onRestart = { matchKey++ },
                onMenu = { screen = AppScreen.MENU },
            )
        }
    }
}
