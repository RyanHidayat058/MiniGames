package com.ryan.minigames.ui.common

import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.ui.common.arcadeGuide
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcadeGuidesTest {
    @Test fun everyNewGameHasAGoalAndGuideSteps() {
        val arcadeGames = TrackedGame.entries.dropWhile { it != TrackedGame.SNAKE }
        for (game in arcadeGames) {
            val guide = arcadeGuide(game)
            assertTrue(game.title, guide.goal.isNotBlank())
            assertTrue(game.title, guide.steps.size >= 3)
            assertTrue(game.title, guide.steps.none { it.isBlank() })
        }
    }
}
