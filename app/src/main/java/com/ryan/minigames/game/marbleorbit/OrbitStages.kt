package com.ryan.minigames.game.marbleorbit

enum class OrbitStageDifficulty(val label: String) {
    EASY("Mudah"),
    MEDIUM("Sedang"),
    HARD("Sulit")
}

data class OrbitStageConfig(
    val stageNumber: Int,
    val difficulty: OrbitStageDifficulty,
    val entrances: Int,
    val ballsPerLane: Int,
    val speed: Float,
    val isSpiralBoss: Boolean,
    val mapSeed: Long
)

object OrbitStages {
    const val TOTAL_STAGES = 100

    fun isBossStage(stageNumber: Int): Boolean = stageNumber % 10 == 0

    fun getStage(stageNumber: Int): OrbitStageConfig {
        val st = stageNumber.coerceIn(1, TOTAL_STAGES)
        val tier = (st - 1) / 10 // 0..9
        val rem = st % 10
        val seed = 90001L + st * 7919L

        return when {
            rem in 1..3 -> OrbitStageConfig(
                stageNumber = st,
                difficulty = OrbitStageDifficulty.EASY,
                entrances = 1,
                ballsPerLane = (18 + tier / 2 + (rem - 1) * 2).coerceAtMost(26),
                speed = 0.032f + tier * 0.0007f + (rem - 1) * 0.001f,
                isSpiralBoss = false,
                mapSeed = seed
            )
            rem == 0 -> OrbitStageConfig(
                stageNumber = st,
                difficulty = OrbitStageDifficulty.HARD,
                entrances = 2,
                ballsPerLane = (17 + tier).coerceAtMost(25), // 34..50 planets total across 2 winding spiral lanes
                speed = 0.043f + tier * 0.0012f,
                isSpiralBoss = true,
                mapSeed = seed
            )
            else -> OrbitStageConfig(
                stageNumber = st,
                difficulty = OrbitStageDifficulty.MEDIUM,
                entrances = 2,
                ballsPerLane = (12 + tier / 2 + (rem - 4) / 2).coerceAtMost(19),
                speed = 0.035f + tier * 0.0009f + (rem - 4) * 0.0007f,
                isSpiralBoss = false,
                mapSeed = seed
            )
        }
    }
}
