package com.example.game.diepio

const val LEVEL_PASS_DURATION_MS: Long = 48L * 60L * 60L * 1000L // legacy base constant
const val MAX_PASS_STACK_DURATION_MS: Long = 90L * 24L * 60L * 60L * 1000L // allow up to 90 days safely
const val RESPAWN_KEEP_LEVEL_PRODUCT_ID = "respawn_keep_level"
const val RESPAWN_KEEP_LEVEL_PRICE = "$0.50"
const val RESPAWN_ADS_REQUIRED = 5
const val RESPAWN_LEVEL_PENALTY = 3
const val RESPAWN_HIGH_LEVEL_FLOOR = 20

enum class StorePlanCategory(val label: String) {
    LEVEL_PASS("LEVELS"),
    PET_BUNDLE("10 PETS"),
    COMBO("COMBOS")
}

enum class StorePlanGroup(val title: String, val category: StorePlanCategory, val accentHex: Long) {
    STARTER_PASS("Starter LV 15 Pass", StorePlanCategory.LEVEL_PASS, 0xFF43FF91),
    PRO_PASS("Pro LV 30 Pass", StorePlanCategory.LEVEL_PASS, 0xFF00D4FF),
    MASTER_PASS("Master LV 45 Pass", StorePlanCategory.LEVEL_PASS, 0xFFFFD54F),
    CELESTIAL_PASS("Celestial LV 60 Pass", StorePlanCategory.LEVEL_PASS, 0xFFFFAB40),
    ALL_PETS("All 10 Pets Bundle", StorePlanCategory.PET_BUNDLE, 0xFFFF80AB),
    STARTER_COMBO("Starter Combo (LV 15 + 10 Pets)", StorePlanCategory.COMBO, 0xFF69F0AE),
    PRO_COMBO("Pro Combo (LV 30 + 10 Pets)", StorePlanCategory.COMBO, 0xFF40C4FF),
    MASTER_VIP_COMBO("Master VIP Combo (LV 45 + 10 Pets)", StorePlanCategory.COMBO, 0xFFFFC107),
    CELESTIAL_VIP_COMBO("Celestial LV 60 VIP Combo", StorePlanCategory.COMBO, 0xFFFF6E40)
}

enum class LevelPassPlan(
    val code: String,
    val productId: String,
    val title: String,
    val group: StorePlanGroup,
    val durationDays: Int,
    val priceLabel: String,
    val targetLevel: Int,
    val includesAllPets: Boolean,
    val badgeLabel: String,
    val accentHex: Long
) {
    // ── STARTER LV 15 PASS (P1–P3) ──
    P1(
        code = "P1",
        productId = "plan_p1_lv15_7d",
        title = "Starter LV 15 Pass",
        group = StorePlanGroup.STARTER_PASS,
        durationDays = 7,
        priceLabel = "$2.99",
        targetLevel = 15,
        includesAllPets = false,
        badgeLabel = "P1",
        accentHex = 0xFF43FF91
    ),
    P2(
        code = "P2",
        productId = "plan_p2_lv15_15d",
        title = "Starter LV 15 Pass",
        group = StorePlanGroup.STARTER_PASS,
        durationDays = 15,
        priceLabel = "$5.99",
        targetLevel = 15,
        includesAllPets = false,
        badgeLabel = "P2",
        accentHex = 0xFF43FF91
    ),
    P3(
        code = "P3",
        productId = "plan_p3_lv15_30d",
        title = "Starter LV 15 Pass",
        group = StorePlanGroup.STARTER_PASS,
        durationDays = 30,
        priceLabel = "$9.99",
        targetLevel = 15,
        includesAllPets = false,
        badgeLabel = "P3 • BEST",
        accentHex = 0xFF43FF91
    ),

    // ── PRO LV 30 PASS (P4–P6) ──
    P4(
        code = "P4",
        productId = "plan_p4_lv30_7d",
        title = "Pro LV 30 Pass",
        group = StorePlanGroup.PRO_PASS,
        durationDays = 7,
        priceLabel = "$5.99",
        targetLevel = 30,
        includesAllPets = false,
        badgeLabel = "P4",
        accentHex = 0xFF00D4FF
    ),
    P5(
        code = "P5",
        productId = "plan_p5_lv30_15d",
        title = "Pro LV 30 Pass",
        group = StorePlanGroup.PRO_PASS,
        durationDays = 15,
        priceLabel = "$11.99",
        targetLevel = 30,
        includesAllPets = false,
        badgeLabel = "P5 • POP",
        accentHex = 0xFF00D4FF
    ),
    P6(
        code = "P6",
        productId = "plan_p6_lv30_30d",
        title = "Pro LV 30 Pass",
        group = StorePlanGroup.PRO_PASS,
        durationDays = 30,
        priceLabel = "$19.99",
        targetLevel = 30,
        includesAllPets = false,
        badgeLabel = "P6 • BEST",
        accentHex = 0xFF00D4FF
    ),

    // ── MASTER LV 45 PASS (P7–P9) ──
    P7(
        code = "P7",
        productId = "plan_p7_lv45_7d",
        title = "Master LV 45 Pass",
        group = StorePlanGroup.MASTER_PASS,
        durationDays = 7,
        priceLabel = "$8.99",
        targetLevel = 45,
        includesAllPets = false,
        badgeLabel = "P7",
        accentHex = 0xFFFFD54F
    ),
    P8(
        code = "P8",
        productId = "plan_p8_lv45_15d",
        title = "Master LV 45 Pass",
        group = StorePlanGroup.MASTER_PASS,
        durationDays = 15,
        priceLabel = "$17.99",
        targetLevel = 45,
        includesAllPets = false,
        badgeLabel = "P8",
        accentHex = 0xFFFFD54F
    ),
    P9(
        code = "P9",
        productId = "plan_p9_lv45_30d",
        title = "Master LV 45 Pass",
        group = StorePlanGroup.MASTER_PASS,
        durationDays = 30,
        priceLabel = "$29.99",
        targetLevel = 45,
        includesAllPets = false,
        badgeLabel = "P9 • MAX",
        accentHex = 0xFFFFD54F
    ),

    // ── CELESTIAL LV 60 PASS (P13–P15) ──
    P13(
        code = "P13",
        productId = "plan_p13_lv60_7d",
        title = "Celestial LV 60 Pass",
        group = StorePlanGroup.CELESTIAL_PASS,
        durationDays = 7,
        priceLabel = "$11.99",
        targetLevel = 60,
        includesAllPets = false,
        badgeLabel = "P13 • 60",
        accentHex = 0xFFFFAB40
    ),
    P14(
        code = "P14",
        productId = "plan_p14_lv60_15d",
        title = "Celestial LV 60 Pass",
        group = StorePlanGroup.CELESTIAL_PASS,
        durationDays = 15,
        priceLabel = "$21.99",
        targetLevel = 60,
        includesAllPets = false,
        badgeLabel = "P14 • 60",
        accentHex = 0xFFFFAB40
    ),
    P15(
        code = "P15",
        productId = "plan_p15_lv60_30d",
        title = "Celestial LV 60 Pass",
        group = StorePlanGroup.CELESTIAL_PASS,
        durationDays = 30,
        priceLabel = "$36.99",
        targetLevel = 60,
        includesAllPets = false,
        badgeLabel = "P15 • ★60",
        accentHex = 0xFFFFAB40
    ),

    // ── ALL 10 PETS BUNDLE (P10–P12) ──
    P10(
        code = "P10",
        productId = "plan_p10_pets_7d",
        title = "All 10 Pets Bundle",
        group = StorePlanGroup.ALL_PETS,
        durationDays = 7,
        priceLabel = "$4.99",
        targetLevel = 0,
        includesAllPets = true,
        badgeLabel = "P10",
        accentHex = 0xFFFF80AB
    ),
    P11(
        code = "P11",
        productId = "plan_p11_pets_15d",
        title = "All 10 Pets Bundle",
        group = StorePlanGroup.ALL_PETS,
        durationDays = 15,
        priceLabel = "$8.99",
        targetLevel = 0,
        includesAllPets = true,
        badgeLabel = "P11",
        accentHex = 0xFFFF80AB
    ),
    P12(
        code = "P12",
        productId = "plan_p12_pets_30d",
        title = "All 10 Pets Bundle",
        group = StorePlanGroup.ALL_PETS,
        durationDays = 30,
        priceLabel = "$14.99",
        targetLevel = 0,
        includesAllPets = true,
        badgeLabel = "P12 • SAVE",
        accentHex = 0xFFFF80AB
    ),

    // ── STARTER COMBO: LV 15 + 10 PETS (C1–C3) ──
    C1(
        code = "C1",
        productId = "plan_c1_combo15_7d",
        title = "Starter Combo (LV 15 + 10 Pets)",
        group = StorePlanGroup.STARTER_COMBO,
        durationDays = 7,
        priceLabel = "$6.99",
        targetLevel = 15,
        includesAllPets = true,
        badgeLabel = "C1",
        accentHex = 0xFF69F0AE
    ),
    C2(
        code = "C2",
        productId = "plan_c2_combo15_15d",
        title = "Starter Combo (LV 15 + 10 Pets)",
        group = StorePlanGroup.STARTER_COMBO,
        durationDays = 15,
        priceLabel = "$12.99",
        targetLevel = 15,
        includesAllPets = true,
        badgeLabel = "C2",
        accentHex = 0xFF69F0AE
    ),
    C3(
        code = "C3",
        productId = "plan_c3_combo15_30d",
        title = "Starter Combo (LV 15 + 10 Pets)",
        group = StorePlanGroup.STARTER_COMBO,
        durationDays = 30,
        priceLabel = "$21.99",
        targetLevel = 15,
        includesAllPets = true,
        badgeLabel = "C3 • SAVE",
        accentHex = 0xFF69F0AE
    ),

    // ── PRO COMBO: LV 30 + 10 PETS (C4–C6) ──
    C4(
        code = "C4",
        productId = "plan_c4_combo30_7d",
        title = "Pro Combo (LV 30 + 10 Pets)",
        group = StorePlanGroup.PRO_COMBO,
        durationDays = 7,
        priceLabel = "$9.99",
        targetLevel = 30,
        includesAllPets = true,
        badgeLabel = "C4",
        accentHex = 0xFF40C4FF
    ),
    C5(
        code = "C5",
        productId = "plan_c5_combo30_15d",
        title = "Pro Combo (LV 30 + 10 Pets)",
        group = StorePlanGroup.PRO_COMBO,
        durationDays = 15,
        priceLabel = "$18.99",
        targetLevel = 30,
        includesAllPets = true,
        badgeLabel = "C5 • POP",
        accentHex = 0xFF40C4FF
    ),
    C6(
        code = "C6",
        productId = "plan_c6_combo30_30d",
        title = "Pro Combo (LV 30 + 10 Pets)",
        group = StorePlanGroup.PRO_COMBO,
        durationDays = 30,
        priceLabel = "$29.99",
        targetLevel = 30,
        includesAllPets = true,
        badgeLabel = "C6 • BEST",
        accentHex = 0xFF40C4FF
    ),

    // ── MASTER VIP COMBO: LV 45 + 10 PETS (C7–C9) ──
    C7(
        code = "C7",
        productId = "plan_c7_vip45_7d",
        title = "Master VIP Combo (LV 45 + 10 Pets)",
        group = StorePlanGroup.MASTER_VIP_COMBO,
        durationDays = 7,
        priceLabel = "$12.99",
        targetLevel = 45,
        includesAllPets = true,
        badgeLabel = "C7",
        accentHex = 0xFFFFC107
    ),
    C8(
        code = "C8",
        productId = "plan_c8_vip45_15d",
        title = "Master VIP Combo (LV 45 + 10 Pets)",
        group = StorePlanGroup.MASTER_VIP_COMBO,
        durationDays = 15,
        priceLabel = "$23.99",
        targetLevel = 45,
        includesAllPets = true,
        badgeLabel = "C8",
        accentHex = 0xFFFFC107
    ),
    C9(
        code = "C9",
        productId = "plan_c9_vip45_30d",
        title = "Master VIP Combo (LV 45 + 10 Pets)",
        group = StorePlanGroup.MASTER_VIP_COMBO,
        durationDays = 30,
        priceLabel = "$39.99",
        targetLevel = 45,
        includesAllPets = true,
        badgeLabel = "C9 • VIP",
        accentHex = 0xFFFFC107
    ),

    // ── CELESTIAL LV 60 VIP COMBO (C10–C12) ──
    C10(
        code = "C10",
        productId = "plan_c10_vip60_7d",
        title = "Celestial LV 60 VIP Combo",
        group = StorePlanGroup.CELESTIAL_VIP_COMBO,
        durationDays = 7,
        priceLabel = "$14.99",
        targetLevel = 60,
        includesAllPets = true,
        badgeLabel = "C10 • 60",
        accentHex = 0xFFFF6E40
    ),
    C11(
        code = "C11",
        productId = "plan_c11_vip60_15d",
        title = "Celestial LV 60 VIP Combo",
        group = StorePlanGroup.CELESTIAL_VIP_COMBO,
        durationDays = 15,
        priceLabel = "$27.99",
        targetLevel = 60,
        includesAllPets = true,
        badgeLabel = "C11 • 60",
        accentHex = 0xFFFF6E40
    ),
    C12(
        code = "C12",
        productId = "plan_c12_vip60_30d",
        title = "Celestial LV 60 VIP Combo",
        group = StorePlanGroup.CELESTIAL_VIP_COMBO,
        durationDays = 30,
        priceLabel = "$44.99",
        targetLevel = 60,
        includesAllPets = true,
        badgeLabel = "C12 • ★VIP",
        accentHex = 0xFFFF6E40
    );

    val category: StorePlanCategory get() = group.category
    val durationHours: Int get() = durationDays * 24
    val durationMillis: Long get() = durationDays * 24L * 60L * 60L * 1000L
    val durationLabel: String get() = "$durationDays Days"
    val subtitle: String
        get() = when {
            targetLevel > 0 && includesAllPets -> "LV $targetLevel + All 10 Pets"
            includesAllPets -> "All 10 Pets Unlocked"
            else -> "Start LV $targetLevel (+${computeStatPointsForLevel(targetLevel)} pts)"
        }

    companion object {
        fun byGroup(group: StorePlanGroup): List<LevelPassPlan> =
            entries.filter { it.group == group }

        fun findByPersistedName(raw: String?): LevelPassPlan? {
            if (raw.isNullOrBlank()) return null
            entries.firstOrNull { it.name == raw || it.code == raw || it.productId == raw }?.let { return it }
            return when (raw) {
                "LV15_2DAYS" -> P1
                "LV30_2DAYS" -> P4
                "LV45_2DAYS" -> P7
                else -> null
            }
        }
    }
}

data class ActiveLevelPassState(
    val activePlan: LevelPassPlan? = null,
    val expiresAtMillis: Long = 0L
) {
    fun isActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        activePlan != null && activePlan.targetLevel > 0 && expiresAtMillis > nowMillis

    fun effectiveStartLevel(nowMillis: Long = System.currentTimeMillis()): Int =
        if (isActive(nowMillis)) activePlan!!.targetLevel else 0

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (expiresAtMillis - nowMillis).coerceAtLeast(0L)

    fun remainingLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val ms = remainingMillis(nowMillis)
        if (ms <= 0L) return "Expired"
        val totalMinutes = ms / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours >= 24L -> "${hours / 24L}d ${hours % 24L}h"
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L -> "${minutes}m"
            else -> "<1m"
        }
    }
}

data class RespawnAdState(
    val deathToken: Long = 0L,
    val adsWatched: Int = 0,
    val adsRequired: Int = RESPAWN_ADS_REQUIRED,
    val isPlayingAd: Boolean = false,
    val adCountdownSec: Int = 0
) {
    val unlockedKeepLevel: Boolean get() = adsWatched >= adsRequired
}

fun computePenaltyRespawnLevel(deathLevel: Int): Int =
    if (deathLevel >= RESPAWN_HIGH_LEVEL_FLOOR) {
        RESPAWN_HIGH_LEVEL_FLOOR
    } else {
        (deathLevel - RESPAWN_LEVEL_PENALTY).coerceAtLeast(0)
    }

fun computeStatPointsForLevel(level: Int): Int {
    val clamped = level.coerceIn(0, 60)
    var pts = 0
    for (lv in 1..clamped) {
        if (lv <= 28 || lv % 3 == 0) pts++
    }
    return pts.coerceAtMost(33)
}
