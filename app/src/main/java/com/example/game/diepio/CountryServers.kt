package com.example.game.diepio

import java.util.Locale

data class CountryInfo(
    val code: String,
    val name: String,
    val flagEmoji: String
)

data class CountryPopulationStatus(
    val code: String,
    val activeBots: Int,
    val respawningBots: Int,
    val nextRespawnSec: Int,
    val botCap: Int = CountryDirectory.BOTS_PER_COUNTRY,
    val realPlayersCount: Int = 0
)

/**
 * Manages the full worldwide ISO country roster (~249 countries/territories) where every country
 * starts with up to 100 easy bots (never above 100). For every 2 real players entering, 1 bot is
 * removed; when 2 real players exit, 1 bot is added back (capped at 100). When a bot dies, its
 * slot enters a real 5-minute (300,000 ms) respawn cooldown before coming back online.
 */
object CountryDirectory {
    const val WORLD_COUNTRY_CODE = "WORLD"
    const val BOTS_PER_COUNTRY = 100
    const val BOT_RESPAWN_MS = 5 * 60 * 1000L // 5 minutes

    val worldServer = CountryInfo(
        code = WORLD_COUNTRY_CODE,
        name = "World (Global)",
        flagEmoji = "🌐"
    )

    fun isWorld(code: String): Boolean = code.equals(WORLD_COUNTRY_CODE, ignoreCase = true)

    private val priorityCodes = listOf(
        "IN", "US", "BR", "ID", "GB", "JP", "KR", "DE", "FR", "CA",
        "AU", "SG", "PH", "TH", "MY", "TR", "MX", "RU", "VN", "LK",
        "PK", "BD", "AE", "SA", "ES", "IT", "NL", "PL", "ZA", "NG"
    )

    val allCountries: List<CountryInfo> by lazy {
        val codes = Locale.getISOCountries()
        val list = ArrayList<CountryInfo>(codes.size)
        for (rawCode in codes) {
            val code = rawCode.uppercase(Locale.US)
            if (code.length != 2) continue
            val name = Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH)
            if (name.isBlank() || name == code) continue
            list.add(
                CountryInfo(
                    code = code,
                    name = name,
                    flagEmoji = toFlagEmoji(code)
                )
            )
        }
        val priorityIndex = priorityCodes.withIndex().associate { it.value to it.index }
        list.sortedWith(
            compareBy<CountryInfo>(
                { priorityIndex[it.code] ?: Int.MAX_VALUE },
                { it.name.lowercase(Locale.US) }
            )
        )
    }

    private val byCode: Map<String, CountryInfo> by lazy {
        allCountries.associateBy { it.code }
    }

    fun defaultCountryCode(): String {
        val device = Locale.getDefault().country.uppercase(Locale.US)
        return if (device in byCode) device else "IN"
    }

    fun findByCode(code: String): CountryInfo {
        val upper = code.uppercase(Locale.US)
        if (upper == WORLD_COUNTRY_CODE) return worldServer
        return byCode[upper] ?: allCountries.firstOrNull { it.code == "US" } ?: allCountries.first()
    }

    private fun toFlagEmoji(isoCode: String): String {
        if (isoCode.length != 2) return "🌐"
        val first = Character.codePointAt(isoCode, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(isoCode, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}

/**
 * Tracks per-country active easy bots (strictly <= 100 per country), removes 1 bot per 2 real
 * players entering (adds 1 back per 2 exiting), and manages exact 5-minute respawn timers using
 * wall-clock time so timers stay accurate across pauses, matches, and mode switches.
 */
class CountryBotPool {
    private val lock = Any()
    // countryCode -> list of epochMillis timestamps when each dead bot respawns
    private val respawnQueues = HashMap<String, ArrayDeque<Long>>()
    // countryCode -> current real (human) player count in that country
    private val realPlayersByCountry = HashMap<String, Int>()

    private fun pruneLocked(code: String, nowMs: Long): ArrayDeque<Long> {
        val queue = respawnQueues.getOrPut(code) { ArrayDeque() }
        while (queue.isNotEmpty() && queue.first() <= nowMs) {
            queue.removeFirst()
        }
        return queue
    }

    private fun botCapForPlayers(code: String, realPlayers: Int): Int {
        if (CountryDirectory.isWorld(code)) {
            val extra = (realPlayers.coerceAtLeast(1) - 1).coerceAtLeast(0)
            return (WORLD_MATCH_TOTAL_BASE_BOTS - extra).coerceIn(0, WORLD_MATCH_TOTAL_BASE_BOTS)
        }
        val removed = (realPlayers.coerceAtLeast(0)) / 2
        return (CountryDirectory.BOTS_PER_COUNTRY - removed).coerceIn(0, CountryDirectory.BOTS_PER_COUNTRY)
    }

    fun setRealPlayers(countryCode: String, realPlayers: Int) {
        val code = countryCode.uppercase(Locale.US)
        synchronized(lock) {
            realPlayersByCountry[code] = realPlayers.coerceAtLeast(0)
        }
    }

    fun recordBotDeath(countryCode: String, nowMs: Long = System.currentTimeMillis()): CountryPopulationStatus {
        val code = countryCode.uppercase(Locale.US)
        synchronized(lock) {
            val queue = pruneLocked(code, nowMs)
            val realPlayers = realPlayersByCountry[code] ?: 0
            val cap = botCapForPlayers(code, realPlayers)
            if (queue.size < cap) {
                queue.addLast(nowMs + CountryDirectory.BOT_RESPAWN_MS)
            }
            return statusFromQueueLocked(code, queue, nowMs, realPlayers)
        }
    }

    fun getStatus(countryCode: String, nowMs: Long = System.currentTimeMillis()): CountryPopulationStatus {
        val code = countryCode.uppercase(Locale.US)
        synchronized(lock) {
            val realPlayers = realPlayersByCountry[code] ?: 0
            val queue = respawnQueues[code]
            if (queue == null) {
                val cap = botCapForPlayers(code, realPlayers)
                return CountryPopulationStatus(code, cap, 0, 0, cap, realPlayers)
            }
            while (queue.isNotEmpty() && queue.first() <= nowMs) {
                queue.removeFirst()
            }
            return statusFromQueueLocked(code, queue, nowMs, realPlayers)
        }
    }

    fun totalActiveBotsGlobal(nowMs: Long = System.currentTimeMillis()): Int {
        val totalCap = CountryDirectory.allCountries.size * CountryDirectory.BOTS_PER_COUNTRY
        synchronized(lock) {
            var totalRemovedForPlayers = 0
            for (count in realPlayersByCountry.values) {
                totalRemovedForPlayers += count / 2
            }
            var totalDead = 0
            for (queue in respawnQueues.values) {
                while (queue.isNotEmpty() && queue.first() <= nowMs) {
                    queue.removeFirst()
                }
                totalDead += queue.size
            }
            return (totalCap - totalRemovedForPlayers - totalDead).coerceIn(0, totalCap)
        }
    }

    private fun statusFromQueueLocked(
        code: String,
        queue: ArrayDeque<Long>,
        nowMs: Long,
        realPlayers: Int
    ): CountryPopulationStatus {
        val cap = botCapForPlayers(code, realPlayers)
        val deadCount = if (CountryDirectory.isWorld(code)) 0 else queue.size.coerceIn(0, CountryDirectory.BOTS_PER_COUNTRY)
        val active = (cap - deadCount).coerceIn(0, cap)
        val nextSec = if (queue.isNotEmpty()) {
            (((queue.first() - nowMs) + 999L) / 1000L).toInt().coerceAtLeast(1)
        } else {
            0
        }
        return CountryPopulationStatus(
            code = code,
            activeBots = active,
            respawningBots = deadCount,
            nextRespawnSec = nextSec,
            botCap = cap,
            realPlayersCount = realPlayers
        )
    }
}

fun formatRespawnCountdown(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val mins = s / 60
    val secs = s % 60
    return "%d:%02d".format(mins, secs)
}
