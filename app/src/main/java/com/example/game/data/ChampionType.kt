package com.example.game.data

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.MossAccent
import com.example.ui.theme.MossSecondary
import com.example.ui.theme.PyroAccent
import com.example.ui.theme.PyroSecondary
import com.example.ui.theme.TideAccent
import com.example.ui.theme.TideSecondary
import com.example.ui.theme.VoltAccent
import com.example.ui.theme.VoltSecondary

enum class ChampionType(
    val displayName: String,
    val role: String,
    val elementLabel: String,
    val attackName: String,
    val dashName: String,
    val ultName: String,
    val baseHp: Float,
    val baseSpeed: Float,
    val attackDamage: Float,
    val attackCooldown: Float,
    val attackRange: Float,
    val projSpeed: Float,
    val projCount: Int,
    val projSpreadDeg: Float,
    val dashCooldown: Float,
    val dashDistance: Float,
    val ultCooldown: Float,
    val primaryColor: Color,
    val secondaryColor: Color,
    val rgbPrimary: FloatArray,
    val rgbSecondary: FloatArray,
    val rgbAccent: FloatArray,
    @DrawableRes val portraitRes: Int
) {
    VOLTFOX(
        displayName = "Voltfox",
        role = "Striker",
        elementLabel = "VOLT",
        attackName = "Twin Bolt",
        dashName = "Spark Dash",
        ultName = "Thunder Nova",
        baseHp = 920f,
        baseSpeed = 8.4f,
        attackDamage = 108f,
        attackCooldown = 0.34f,
        attackRange = 12.5f,
        projSpeed = 24f,
        projCount = 2,
        projSpreadDeg = 9f,
        dashCooldown = 3.2f,
        dashDistance = 6.4f,
        ultCooldown = 10.5f,
        primaryColor = VoltAccent,
        secondaryColor = VoltSecondary,
        rgbPrimary = floatArrayOf(1.0f, 0.80f, 0.16f),
        rgbSecondary = floatArrayOf(0.14f, 0.88f, 1.0f),
        rgbAccent = floatArrayOf(0.24f, 0.28f, 0.56f),
        portraitRes = R.drawable.img_champ_voltfox_1797709369043
    ),
    PYROFANG(
        displayName = "Pyrofang",
        role = "Bruiser",
        elementLabel = "FIRE",
        attackName = "Ember Burst",
        dashName = "Blaze Leap",
        ultName = "Inferno Ring",
        baseHp = 1120f,
        baseSpeed = 7.4f,
        attackDamage = 92f,
        attackCooldown = 0.52f,
        attackRange = 10.2f,
        projSpeed = 19f,
        projCount = 3,
        projSpreadDeg = 18f,
        dashCooldown = 4.0f,
        dashDistance = 5.8f,
        ultCooldown = 12.0f,
        primaryColor = PyroAccent,
        secondaryColor = PyroSecondary,
        rgbPrimary = floatArrayOf(0.95f, 0.24f, 0.14f),
        rgbSecondary = floatArrayOf(1.0f, 0.72f, 0.10f),
        rgbAccent = floatArrayOf(0.20f, 0.18f, 0.26f),
        portraitRes = R.drawable.img_champ_pyrofang_1797709370313
    ),
    TIDEFIN(
        displayName = "Tidefin",
        role = "Ranger",
        elementLabel = "AQUA",
        attackName = "Hydro Orb",
        dashName = "Riptide Slide",
        ultName = "Maelstrom",
        baseHp = 980f,
        baseSpeed = 7.9f,
        attackDamage = 148f,
        attackCooldown = 0.44f,
        attackRange = 14.0f,
        projSpeed = 21f,
        projCount = 1,
        projSpreadDeg = 0f,
        dashCooldown = 3.5f,
        dashDistance = 6.2f,
        ultCooldown = 11.0f,
        primaryColor = TideAccent,
        secondaryColor = TideSecondary,
        rgbPrimary = floatArrayOf(0.08f, 0.80f, 0.86f),
        rgbSecondary = floatArrayOf(0.16f, 0.36f, 0.96f),
        rgbAccent = floatArrayOf(0.90f, 0.97f, 1.0f),
        portraitRes = R.drawable.img_champ_tidefin_1797709368826
    ),
    MOSSBACK(
        displayName = "Mossback",
        role = "Guardian",
        elementLabel = "LEAF",
        attackName = "Thorn Arc",
        dashName = "Vine Charge",
        ultName = "Bloom Quake",
        baseHp = 1380f,
        baseSpeed = 6.9f,
        attackDamage = 78f,
        attackCooldown = 0.60f,
        attackRange = 9.4f,
        projSpeed = 17.5f,
        projCount = 4,
        projSpreadDeg = 28f,
        dashCooldown = 4.2f,
        dashDistance = 5.4f,
        ultCooldown = 11.5f,
        primaryColor = MossAccent,
        secondaryColor = MossSecondary,
        rgbPrimary = floatArrayOf(0.18f, 0.68f, 0.34f),
        rgbSecondary = floatArrayOf(0.68f, 0.95f, 0.14f),
        rgbAccent = floatArrayOf(0.46f, 0.32f, 0.20f),
        portraitRes = R.drawable.img_champ_mossback_1797709369471
    )
}

enum class GamePhase {
    LOBBY,
    PLAYING,
    PAUSED,
    GAME_OVER
}

data class PlayerRecords(
    val trophies: Int = 0,
    val wins: Int = 0,
    val bestKos: Int = 0,
    val matchesPlayed: Int = 0,
    val selectedChampion: ChampionType = ChampionType.VOLTFOX,
    val soundMuted: Boolean = false
)

data class MatchResult(
    val isVictory: Boolean,
    val placement: Int,
    val totalPlayers: Int,
    val kos: Int,
    val orbsBanked: Int,
    val finalLevel: Int,
    val damageDealt: Int,
    val trophyDelta: Int,
    val survivalSeconds: Int,
    val champion: ChampionType
)
