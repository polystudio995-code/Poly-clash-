package com.example.game.data

import android.content.Context
import android.content.SharedPreferences

class GameStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("wildclash_prefs", Context.MODE_PRIVATE)

    fun load(): PlayerRecords {
        val champName = prefs.getString(KEY_CHAMP, ChampionType.VOLTFOX.name)
        val champ = ChampionType.entries.firstOrNull { it.name == champName }
            ?: ChampionType.VOLTFOX
        return PlayerRecords(
            trophies = prefs.getInt(KEY_TROPHIES, 0),
            wins = prefs.getInt(KEY_WINS, 0),
            bestKos = prefs.getInt(KEY_BEST_KOS, 0),
            matchesPlayed = prefs.getInt(KEY_MATCHES, 0),
            selectedChampion = champ,
            soundMuted = prefs.getBoolean(KEY_MUTED, false)
        )
    }

    fun saveSelectedChampion(champion: ChampionType) {
        prefs.edit().putString(KEY_CHAMP, champion.name).apply()
    }

    fun saveMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_MUTED, muted).apply()
    }

    fun recordMatch(result: MatchResult): PlayerRecords {
        val current = load()
        val updated = current.copy(
            trophies = (current.trophies + result.trophyDelta).coerceAtLeast(0),
            wins = current.wins + if (result.isVictory) 1 else 0,
            bestKos = maxOf(current.bestKos, result.kos),
            matchesPlayed = current.matchesPlayed + 1
        )
        prefs.edit()
            .putInt(KEY_TROPHIES, updated.trophies)
            .putInt(KEY_WINS, updated.wins)
            .putInt(KEY_BEST_KOS, updated.bestKos)
            .putInt(KEY_MATCHES, updated.matchesPlayed)
            .apply()
        return updated
    }

    companion object {
        private const val KEY_TROPHIES = "trophies"
        private const val KEY_WINS = "wins"
        private const val KEY_BEST_KOS = "best_kos"
        private const val KEY_MATCHES = "matches_played"
        private const val KEY_CHAMP = "selected_champion"
        private const val KEY_MUTED = "sound_muted"
    }
}
