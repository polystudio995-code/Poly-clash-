package com.example.game.diepio

const val PET_BUY_PRICE = "$0.50"
const val PET_BUY_ALL_PRICE = "$5.00"
const val MAX_EQUIPPED_PETS = 3
const val PET_BUY_DURATION_DAYS = 3
const val PET_BUY_DURATION_MS: Long = PET_BUY_DURATION_DAYS * 24L * 60L * 60L * 1000L // 3 days (72h)
const val PET_AD_DURATION_DAYS = 1
const val PET_AD_DURATION_MS: Long = PET_AD_DURATION_DAYS * 24L * 60L * 60L * 1000L // 1 day (24h)
const val PET_ADS_REQUIRED = 10
const val WORLD_MATCH_COIN_SCORE_STEP = 10_000
const val WORLD_MATCH_COINS_PER_STEP = 10
const val WORLD_MATCH_BASE_EASY_BOTS = 10
const val WORLD_MATCH_BASE_NORMAL_BOTS = 20
const val WORLD_MATCH_BASE_HARD_BOTS = 20
const val WORLD_MATCH_TOTAL_BASE_BOTS =
    WORLD_MATCH_BASE_EASY_BOTS + WORLD_MATCH_BASE_NORMAL_BOTS + WORLD_MATCH_BASE_HARD_BOTS
const val PET_WORLD_COIN_COST = 2_000
const val PET_WORLD_COIN_DURATION_HOURS = 6
const val PET_WORLD_COIN_DURATION_MS: Long = PET_WORLD_COIN_DURATION_HOURS * 60L * 60L * 1000L // strict 6 hours
const val PET_POWER_RATIO_LABEL = "All Modes • Max $MAX_EQUIPPED_PETS Pets in Match"

enum class PetTankType(
    val id: String,
    val page: Int,
    val displayName: String,
    val roleLabel: String,
    val abilitySummary: String,
    val bodyColorHex: Long,
    val strokeColorHex: Long,
    val accentColorHex: Long,
    val fireCooldown: Float,
    val bulletSpeed: Float,
    val bulletDamage: Float,
    val bulletRadius: Float,
    val range: Float,
    val barrelAnglesDeg: List<Float>,
    val barrelLength: Float = 1.6f,
    val barrelWidth: Float = 0.56f,
    val orbitDistance: Float = 76f,
    val healPerSec: Float = 0f,
    val shieldAura: Boolean = false,
    val isSplash: Boolean = false,
    val isLaser: Boolean = false,
    val isCrown: Boolean = false
) {
    // ── PAGE 1: COMBAT COMPANIONS (Balanced Equal Power) ──
    SPARK_PUP(
        id = "spark_pup",
        page = 1,
        displayName = "Spark Pup",
        roleLabel = "SCOUT",
        abilitySummary = "Fast auto-zap bolts",
        bodyColorHex = 0xFF00E5FF,
        strokeColorHex = 0xFF008BA3,
        accentColorHex = 0xFF80F3FF,
        fireCooldown = 0.42f,
        bulletSpeed = 590f,
        bulletDamage = 19f,
        bulletRadius = 7.5f,
        range = 460f,
        barrelAnglesDeg = listOf(0f),
        barrelLength = 1.55f,
        barrelWidth = 0.54f,
        orbitDistance = 72f
    ),
    TWIN_CUB(
        id = "twin_cub",
        page = 1,
        displayName = "Twin Cub",
        roleLabel = "DUAL",
        abilitySummary = "Twin rapid shot cannons",
        bodyColorHex = 0xFF43FF91,
        strokeColorHex = 0xFF1B9A53,
        accentColorHex = 0xFFA6FFD0,
        fireCooldown = 0.46f,
        bulletSpeed = 560f,
        bulletDamage = 10.5f,
        bulletRadius = 6.8f,
        range = 450f,
        barrelAnglesDeg = listOf(-8f, 8f),
        barrelLength = 1.65f,
        barrelWidth = 0.42f,
        orbitDistance = 76f
    ),
    SHIELD_TORTOISE(
        id = "shield_tortoise",
        page = 1,
        displayName = "Shield Shell",
        roleLabel = "GUARD",
        abilitySummary = "Damage shield aura",
        bodyColorHex = 0xFF69F0AE,
        strokeColorHex = 0xFF1B5E20,
        accentColorHex = 0xFFB9F6CA,
        fireCooldown = 0.78f,
        bulletSpeed = 480f,
        bulletDamage = 28f,
        bulletRadius = 9.2f,
        range = 420f,
        barrelAnglesDeg = listOf(0f),
        barrelLength = 1.38f,
        barrelWidth = 0.68f,
        orbitDistance = 66f,
        shieldAura = true
    ),
    SNIPER_HAWK(
        id = "sniper_hawk",
        page = 1,
        displayName = "Sniper Hawk",
        roleLabel = "RANGE",
        abilitySummary = "Long-range high crit",
        bodyColorHex = 0xFF40C4FF,
        strokeColorHex = 0xFF01579B,
        accentColorHex = 0xFFB3E5FC,
        fireCooldown = 0.90f,
        bulletSpeed = 860f,
        bulletDamage = 38f,
        bulletRadius = 7.2f,
        range = 620f,
        barrelAnglesDeg = listOf(0f),
        barrelLength = 2.05f,
        barrelWidth = 0.44f,
        orbitDistance = 82f
    ),
    FLAME_FOX(
        id = "flame_fox",
        page = 1,
        displayName = "Flame Fox",
        roleLabel = "SPREAD",
        abilitySummary = "3-way fire spread",
        bodyColorHex = 0xFFFF7043,
        strokeColorHex = 0xFFBF360C,
        accentColorHex = 0xFFFFCC80,
        fireCooldown = 0.56f,
        bulletSpeed = 540f,
        bulletDamage = 8.5f,
        bulletRadius = 7.0f,
        range = 440f,
        barrelAnglesDeg = listOf(-18f, 0f, 18f),
        barrelLength = 1.52f,
        barrelWidth = 0.42f,
        orbitDistance = 76f
    ),

    // ── PAGE 2: ELITE COMPANIONS (Balanced Equal Power) ──
    ROCKET_BEAR(
        id = "rocket_bear",
        page = 2,
        displayName = "Rocket Bear",
        roleLabel = "BLAST",
        abilitySummary = "Heavy splash shells",
        bodyColorHex = 0xFFFF5252,
        strokeColorHex = 0xFF8E0000,
        accentColorHex = 0xFFFFAB91,
        fireCooldown = 0.92f,
        bulletSpeed = 490f,
        bulletDamage = 40f,
        bulletRadius = 11.2f,
        range = 480f,
        barrelAnglesDeg = listOf(0f),
        barrelLength = 1.5f,
        barrelWidth = 0.80f,
        orbitDistance = 78f,
        isSplash = true
    ),
    LASER_CAT(
        id = "laser_cat",
        page = 2,
        displayName = "Laser Cat",
        roleLabel = "PULSE",
        abilitySummary = "Piercing energy bolts",
        bodyColorHex = 0xFFEA80FC,
        strokeColorHex = 0xFF6A1B9A,
        accentColorHex = 0xFFF3E5F5,
        fireCooldown = 0.44f,
        bulletSpeed = 820f,
        bulletDamage = 9.0f,
        bulletRadius = 6.4f,
        range = 520f,
        barrelAnglesDeg = listOf(-6f, 6f),
        barrelLength = 1.85f,
        barrelWidth = 0.36f,
        orbitDistance = 74f,
        isLaser = true
    ),
    STORM_WOLF(
        id = "storm_wolf",
        page = 2,
        displayName = "Storm Wolf",
        roleLabel = "QUAD",
        abilitySummary = "4-way flank turret",
        bodyColorHex = 0xFF536DFE,
        strokeColorHex = 0xFF1A237E,
        accentColorHex = 0xFF8C9EFF,
        fireCooldown = 0.58f,
        bulletSpeed = 580f,
        bulletDamage = 6.5f,
        bulletRadius = 7.0f,
        range = 460f,
        barrelAnglesDeg = listOf(0f, 90f, 180f, 270f),
        barrelLength = 1.48f,
        barrelWidth = 0.46f,
        orbitDistance = 80f
    ),
    HEAL_FAIRY(
        id = "heal_fairy",
        page = 2,
        displayName = "Heal Fairy",
        roleLabel = "MEDIC",
        abilitySummary = "Regens player HP",
        bodyColorHex = 0xFF64FFDA,
        strokeColorHex = 0xFF00695C,
        accentColorHex = 0xFFFF80AB,
        fireCooldown = 0.62f,
        bulletSpeed = 560f,
        bulletDamage = 10.5f,
        bulletRadius = 7.0f,
        range = 450f,
        barrelAnglesDeg = listOf(-12f, 12f),
        barrelLength = 1.45f,
        barrelWidth = 0.44f,
        orbitDistance = 68f,
        healPerSec = 9.0f
    ),
    KING_DRAGON(
        id = "king_dragon",
        page = 2,
        displayName = "King Dragon",
        roleLabel = "APEX",
        abilitySummary = "5-way golden crown fire",
        bodyColorHex = 0xFFFFD54F,
        strokeColorHex = 0xFFE65100,
        accentColorHex = 0xFFFFF59D,
        fireCooldown = 0.55f,
        bulletSpeed = 660f,
        bulletDamage = 4.5f,
        bulletRadius = 8.4f,
        range = 500f,
        barrelAnglesDeg = listOf(-26f, -12f, 0f, 12f, 26f),
        barrelLength = 1.72f,
        barrelWidth = 0.42f,
        orbitDistance = 84f,
        isCrown = true,
        healPerSec = 2.5f
    );

    companion object {
        fun forPage(page: Int): List<PetTankType> = entries.filter { it.page == page }
        fun findById(id: String?): PetTankType? = entries.firstOrNull { it.id == id }
    }
}

/** Free companion pets unlocked when reaching Level 60 in any match (or via a LV 60 Pass). */
val LEVEL_60_FREE_PETS: List<PetTankType> = listOf(
    PetTankType.SPARK_PUP,
    PetTankType.SHIELD_TORTOISE,
    PetTankType.HEAL_FAIRY
)

data class OwnedPetEntry(
    val pet: PetTankType,
    val expiresAtMillis: Long,
    val activationSource: String
) {
    fun isActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis > nowMillis

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (expiresAtMillis - nowMillis).coerceAtLeast(0L)

    fun remainingLabel(nowMillis: Long = System.currentTimeMillis()): String =
        formatPetRemaining(remainingMillis(nowMillis))
}

fun formatPetRemaining(ms: Long): String {
    if (ms <= 0L) return "Expired"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours >= 24L -> "${hours / 24L}d ${hours % 24L}h"
        hours > 0L -> String.format("%dh %02dm %02ds", hours, minutes, seconds)
        minutes > 0L -> String.format("%dm %02ds", minutes, seconds)
        else -> "${seconds.coerceAtLeast(1)}s"
    }
}

data class ActivePetState(
    val ownedPets: Map<String, OwnedPetEntry> = emptyMap(),
    val equippedPetIds: List<String> = emptyList()
) {
    fun activeOwnedMap(nowMillis: Long = System.currentTimeMillis()): Map<String, OwnedPetEntry> =
        ownedPets.filterValues { it.isActive(nowMillis) }

    fun activeOwnedPets(nowMillis: Long = System.currentTimeMillis()): List<OwnedPetEntry> =
        PetTankType.entries.mapNotNull { pet ->
            ownedPets[pet.id]?.takeIf { it.isActive(nowMillis) }
        }

    fun isOwned(pet: PetTankType, nowMillis: Long = System.currentTimeMillis()): Boolean =
        ownedPets[pet.id]?.isActive(nowMillis) == true

    fun ownedEntry(pet: PetTankType, nowMillis: Long = System.currentTimeMillis()): OwnedPetEntry? =
        ownedPets[pet.id]?.takeIf { it.isActive(nowMillis) }

    fun equippedPets(nowMillis: Long = System.currentTimeMillis()): List<PetTankType> =
        equippedPetIds
            .distinct()
            .mapNotNull { id -> ownedPets[id]?.takeIf { it.isActive(nowMillis) }?.pet }
            .take(MAX_EQUIPPED_PETS)

    fun isEquipped(pet: PetTankType, nowMillis: Long = System.currentTimeMillis()): Boolean =
        isOwned(pet, nowMillis) && equippedPetIds.take(MAX_EQUIPPED_PETS).contains(pet.id)

    fun equippedSlotIndex(pet: PetTankType, nowMillis: Long = System.currentTimeMillis()): Int {
        if (!isOwned(pet, nowMillis)) return -1
        return equippedPets(nowMillis).indexOf(pet)
    }

    fun hasAllPetsActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        PetTankType.entries.all { isOwned(it, nowMillis) }

    val pet: PetTankType?
        get() = equippedPets().firstOrNull() ?: activeOwnedPets().firstOrNull()?.pet

    val expiresAtMillis: Long
        get() = equippedPets().firstOrNull()?.let { ownedPets[it.id]?.expiresAtMillis }
            ?: activeOwnedPets().firstOrNull()?.expiresAtMillis
            ?: 0L

    val activationSource: String
        get() = equippedPets().firstOrNull()?.let { ownedPets[it.id]?.activationSource }
            ?: activeOwnedPets().firstOrNull()?.activationSource
            ?: ""

    fun isActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        ownedPets.values.any { it.isActive(nowMillis) }

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val target = equippedPets(nowMillis).firstOrNull()?.let { ownedPets[it.id] }
            ?: activeOwnedPets(nowMillis).firstOrNull()
            ?: return 0L
        return target.remainingMillis(nowMillis)
    }

    fun remainingLabel(nowMillis: Long = System.currentTimeMillis()): String =
        formatPetRemaining(remainingMillis(nowMillis))
}

data class PetAdWatchState(
    val countsByPet: Map<String, Int> = emptyMap(),
    val watchingPet: PetTankType? = null,
    val adCountdownSec: Int = 0
) {
    fun countFor(pet: PetTankType): Int = countsByPet[pet.id] ?: 0
    val isPlayingAd: Boolean get() = watchingPet != null
}

class ActivePetEntity(
    var x: Float = 0f,
    var y: Float = 0f,
    var angleRad: Float = 0f,
    var recoil: Float = 0f,
    var initialized: Boolean = false
)
