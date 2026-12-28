package com.example.game.diepio

import java.util.concurrent.TimeUnit

const val SEASONAL_ENTRY_SCORE_REQUIRED = 40_000
const val SEASONAL_REWARD_1ST = 10_000
const val SEASONAL_REWARD_2ND = 8_000
const val SEASONAL_REWARD_3RD = 5_000
const val SEASONAL_REWARD_STEP = 100
const val SEASONAL_LEADERBOARD_TOTAL_RANKS = 55
const val SEASONAL_DURATION_DAYS = 30L
const val SEASONAL_DURATION_MS: Long = SEASONAL_DURATION_DAYS * 24L * 60L * 60L * 1000L

/**
 * Standard game modes available inside Seasonal Mode.
 * Lists Solo/FFA, 2 Teams, 3 Teams, 4 Teams first, followed by all other standard competitive modes.
 */
val SEASONAL_AVAILABLE_MODES: List<GameMode> = listOf(
    GameMode.FFA,
    GameMode.TEAMS_2,
    GameMode.TEAMS_3,
    GameMode.TEAMS_4,
    GameMode.BATTLE_ROYALE,
    GameMode.BOSS_RAID,
    GameMode.MAZE,
    GameMode.DOMINATION,
    GameMode.TAG,
    GameMode.CTF
)

/**
 * Strict Seasonal Leaderboard coin reward curve:
 * - 1st Place: 10,000 coins
 * - 2nd Place: 8,000 coins
 * - 3rd Place: 5,000 coins
 * - 4th Place+: decreases by 100 coins per rank (4th = 4,900, 5th = 4,800, ..., 52nd = 100, 53rd+ = 0)
 */
fun seasonalCoinRewardForRank(rank: Int): Int = when {
    rank <= 0 -> 0
    rank == 1 -> SEASONAL_REWARD_1ST
    rank == 2 -> SEASONAL_REWARD_2ND
    rank == 3 -> SEASONAL_REWARD_3RD
    else -> (SEASONAL_REWARD_3RD - (rank - 3) * SEASONAL_REWARD_STEP).coerceAtLeast(0)
}

fun isValidSeasonalMode(mode: GameMode): Boolean = mode in SEASONAL_AVAILABLE_MODES

data class SeasonalLeaderboardEntry(
    val rank: Int,
    val name: String,
    val score: Int,
    val rewardCoins: Int,
    val isPlayer: Boolean = false,
    val modeLabel: String = "",
    val isBotBenchmark: Boolean = false
)

data class SeasonalState(
    val seasonNumber: Int = 1,
    val seasonEndsAtMillis: Long = 0L,
    val regularScoreEarned: Int = 0,
    val seasonalBestScore: Int = 0,
    val seasonalBestMode: GameMode = GameMode.FFA,
    val selectedSeasonalMode: GameMode = GameMode.FFA,
    val seasonalMatchesPlayed: Int = 0,
    val isCurrentMatchSeasonal: Boolean = false,
    val pendingRewardCoins: Int = 0,
    val pendingRewardRank: Int = 0,
    val pendingRewardSeason: Int = 0,
    val playerName: String = "Player"
) {
    val isUnlocked: Boolean
        get() = regularScoreEarned >= SEASONAL_ENTRY_SCORE_REQUIRED

    val unlockProgressFrac: Float
        get() = (regularScoreEarned.toFloat() / SEASONAL_ENTRY_SCORE_REQUIRED.toFloat()).coerceIn(0f, 1f)

    val scoreRemainingToUnlock: Int
        get() = (SEASONAL_ENTRY_SCORE_REQUIRED - regularScoreEarned).coerceAtLeast(0)

    fun remainingTimeLabel(nowMs: Long = System.currentTimeMillis()): String {
        val diff = (seasonEndsAtMillis - nowMs).coerceAtLeast(0L)
        if (diff == 0L) return "Season Ended"
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff) % 24
        val mins = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
        return when {
            days > 0 -> "${days}d ${hours}h left"
            hours > 0 -> "${hours}h ${mins}m left"
            else -> "${mins.coerceAtLeast(1)}m left"
        }
    }

    fun buildLeaderboard(): List<SeasonalLeaderboardEntry> =
        buildSeasonalLeaderboard(
            playerName = playerName.ifBlank { "You" },
            playerBestScore = seasonalBestScore,
            playerBestModeLabel = seasonalBestMode.label,
            seasonNumber = seasonNumber
        )

    fun playerStanding(): SeasonalLeaderboardEntry {
        val board = buildLeaderboard()
        return board.firstOrNull { it.isPlayer }
            ?: SeasonalLeaderboardEntry(
                rank = SEASONAL_LEADERBOARD_TOTAL_RANKS + 1,
                name = playerName.ifBlank { "You" },
                score = seasonalBestScore,
                rewardCoins = 0,
                isPlayer = true,
                modeLabel = seasonalBestMode.label
            )
    }
}

private data class SeasonalContenderSeed(
    val name: String,
    val score: Int,
    val modeLabel: String
)

private val SEASONAL_BOT_NAMES = listOf(
    "ApexViper", "NovaCore", "IroncladX", "GhostBarrel", "CyberPulse",
    "TitanWing", "SolarFlare", "OmegaDrift", "PhantomTri", "HyperQuad",
    "NebulaHex", "PrismTank", "VoltStrike", "Kestrel9", "StormForge",
    "DeltaZero", "CobaltRay", "VortexOne", "AegisPrime", "EchoGuard",
    "CrimsonArc", "ZephyrOps", "OrbitByte", "RaptorTwo", "VectorMax",
    "PyroSpark", "FrostByte", "ObsidianK", "PulseWave", "BlitzGrid",
    "RuneCannon", "LancerX", "QuasarV", "SonicShell", "ChronoBot",
    "SteelFang", "AuroraSky", "TurboAim", "HelixCore", "MiragePro",
    "ZenithBot", "OnyxPrime", "Valkyrie7", "CometDash", "Brimstone",
    "PixelFury", "Magnetron", "GravityZ", "GlitchHex", "FalconEye",
    "NitroCore", "ShadowPin", "StratosX", "BorealAim", "EmberUnit"
)

private fun seasonalBenchmarkContenders(seasonNumber: Int): List<SeasonalContenderSeed> {
    val rotation = (seasonNumber - 1).coerceAtLeast(0) * 7
    val count = SEASONAL_LEADERBOARD_TOTAL_RANKS
    val list = ArrayList<SeasonalContenderSeed>(count)
    for (i in 0 until count) {
        val rank = i + 1
        val nameIdx = (i + rotation) % SEASONAL_BOT_NAMES.size
        val mode = SEASONAL_AVAILABLE_MODES[(i + seasonNumber) % SEASONAL_AVAILABLE_MODES.size]
        val score = when (rank) {
            1 -> 240_000
            2 -> 205_000
            3 -> 178_000
            else -> (168_000 - (rank - 4) * 2_950).coerceAtLeast(12_000)
        }
        list.add(
            SeasonalContenderSeed(
                name = SEASONAL_BOT_NAMES[nameIdx],
                score = score,
                modeLabel = mode.label
            )
        )
    }
    return list
}

/**
 * Produces the ranked Seasonal Leaderboard with exact coin rewards for every rank slot:
 * 1st = 10,000 | 2nd = 8,000 | 3rd = 5,000 | 4th = 4,900 | 5th = 4,800 | ... | 52nd = 100 | 53rd+ = 0.
 * Inserts the player's own Seasonal score dynamically into their earned rank when > 0, or marks
 * them at the bottom entry slot when they haven't played a seasonal match yet.
 */
fun buildSeasonalLeaderboard(
    playerName: String,
    playerBestScore: Int,
    playerBestModeLabel: String,
    seasonNumber: Int = 1
): List<SeasonalLeaderboardEntry> {
    val benchmarks = seasonalBenchmarkContenders(seasonNumber)
    val playerScore = playerBestScore.coerceAtLeast(0)

    if (playerScore <= 0) {
        val entries = ArrayList<SeasonalLeaderboardEntry>(benchmarks.size + 1)
        benchmarks.forEachIndexed { idx, seed ->
            val rank = idx + 1
            entries.add(
                SeasonalLeaderboardEntry(
                    rank = rank,
                    name = seed.name,
                    score = seed.score,
                    rewardCoins = seasonalCoinRewardForRank(rank),
                    isPlayer = false,
                    modeLabel = seed.modeLabel,
                    isBotBenchmark = true
                )
            )
        }
        val unrankedPos = benchmarks.size + 1
        entries.add(
            SeasonalLeaderboardEntry(
                rank = unrankedPos,
                name = playerName.ifBlank { "You" },
                score = 0,
                rewardCoins = seasonalCoinRewardForRank(unrankedPos),
                isPlayer = true,
                modeLabel = "Unranked",
                isBotBenchmark = false
            )
        )
        return entries
    }

    val combined = ArrayList<Pair<SeasonalContenderSeed, Boolean>>(benchmarks.size + 1)
    benchmarks.forEach { combined.add(it to false) }
    combined.add(
        SeasonalContenderSeed(
            name = playerName.ifBlank { "You" },
            score = playerScore,
            modeLabel = playerBestModeLabel.ifBlank { GameMode.FFA.label }
        ) to true
    )
    combined.sortWith(
        compareByDescending<Pair<SeasonalContenderSeed, Boolean>> { it.first.score }
            .thenByDescending { it.second }
    )
    return combined.mapIndexed { idx, (seed, isPlayer) ->
        val rank = idx + 1
        SeasonalLeaderboardEntry(
            rank = rank,
            name = seed.name,
            score = seed.score,
            rewardCoins = seasonalCoinRewardForRank(rank),
            isPlayer = isPlayer,
            modeLabel = seed.modeLabel,
            isBotBenchmark = !isPlayer
        )
    }
}
